package com.nisredvoznje.app.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.nisredvoznje.app.MainActivity
import com.nisredvoznje.app.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Master: is jgpnis.rs still readable? The whole app depends on reading their pages, so when they change
 * the layout, the owner should know before riders see wrong times.
 * No internet is NOT a problem here; a page that loads but can't be read, far fewer lines than before,
 * or a line without departure times is.
 */
object SourceHealth {
    class Status(val ok: Boolean, val problem: String?, val lines: Int, val at: Long)

    private const val FILE = "source_health"
    private const val KEY_AT = "at"
    private const val KEY_OK = "ok"
    private const val KEY_PROBLEM = "problem"
    private const val KEY_LINES = "lines"
    private const val KEY_NOTIFIED = "notified"

    private fun prefs(context: Context) = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    /** The last check (null = never checked). */
    fun last(context: Context): Status? = prefs(context).let { p ->
        if (!p.contains(KEY_AT)) null
        else Status(p.getBoolean(KEY_OK, true), p.getString(KEY_PROBLEM, null), p.getInt(KEY_LINES, 0), p.getLong(KEY_AT, 0))
    }

    /** The reader reports "HTTP 404 — …" as an IOException too: that is the site, not the internet. */
    private fun IOException.fromSite() = message?.startsWith("HTTP ") == true || message?.startsWith("Empty response") == true

    /** Reads the lines page and one city line. Returns null when there was no internet (nothing learned). */
    suspend fun check(context: Context): Status? = withContext(Dispatchers.IO) {
        val source = JgpNisSource(Http.client)
        val before = prefs(context).getInt(KEY_LINES, 0)
        fun problem(text: String, lines: Int = 0) = save(context, Status(false, text, lines, System.currentTimeMillis()))
        val lines = try {
            source.fetchLineIndex()
        } catch (e: IOException) {
            if (e.fromSite()) return@withContext problem("Lines page: " + e.message?.substringBefore(" — "))
            return@withContext null
        } catch (e: Exception) {
            return@withContext problem("Lines page: " + (e.message ?: e.javaClass.simpleName))
        }
        if (lines.isEmpty()) return@withContext problem("No lines found on the lines page")
        if (before > 0 && lines.size < before * 0.7) return@withContext problem("Only ${lines.size} lines (was $before)", lines.size)
        val sample = lines.firstOrNull { it.group == LineGroup.CITY } ?: lines.first()
        val detail = try {
            source.fetchLineDetail(sample)
        } catch (e: IOException) {
            if (e.fromSite()) return@withContext problem("Line ${sample.number}: " + e.message?.substringBefore(" — "), lines.size)
            return@withContext null
        } catch (e: Exception) {
            return@withContext problem("Line ${sample.number}: " + (e.message ?: e.javaClass.simpleName), lines.size)
        }
        val times = detail.directions.sumOf { it.weekday.size + it.saturday.size + it.sunday.size }
        if (detail.directions.isEmpty() || times == 0) return@withContext problem("Line ${sample.number}: no departure times", lines.size)
        save(context, Status(true, null, lines.size, System.currentTimeMillis()))
    }

    private fun save(context: Context, s: Status): Status {
        prefs(context).edit {
            putLong(KEY_AT, s.at)
            putBoolean(KEY_OK, s.ok)
            putString(KEY_PROBLEM, s.problem)
            // The usual number of lines only from a good check
            if (s.ok) putInt(KEY_LINES, s.lines)
            if (s.ok) remove(KEY_NOTIFIED)
        }
        return s
    }

    /** A notification once per new problem. */
    internal fun notifyProblem(context: Context, s: Status) {
        val text = s.problem ?: return
        if (prefs(context).getString(KEY_NOTIFIED, null) == text) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val channel = com.nisredvoznje.app.reminder.AppSounds.channel(
            context, CHANNEL, context.getString(R.string.source_channel), NotificationManager.IMPORTANCE_HIGH,
            com.nisredvoznje.app.reminder.AppSounds.Kind.INFO,
        )
        val open = PendingIntent.getActivity(
            context, 7201,
            Intent(context, MainActivity::class.java)
                .putExtra(com.nisredvoznje.app.widget.EXTRA_ROUTE, "settings/help")
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_notification_bus)
            .setContentTitle(context.getString(R.string.source_problem_title))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(context.getString(R.string.source_problem_text, text)))
            .setContentIntent(open)
            .setAutoCancel(true)
            .quietAtNight(context)
            .build()
        if (runCatching { NotificationManagerCompat.from(context).notify(7201, n) }.isSuccess) {
            prefs(context).edit { putString(KEY_NOTIFIED, text) }
        }
    }

    private const val CHANNEL = "source_health"
    private const val WORK = "source-health"

    /** Master only: check every 6 hours while online. */
    fun schedule(context: Context) {
        val request = PeriodicWorkRequestBuilder<SourceHealthWorker>(6, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.KEEP, request)
    }
}

class SourceHealthWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val s = SourceHealth.check(applicationContext) ?: return Result.retry()
        if (!s.ok) SourceHealth.notifyProblem(applicationContext, s)
        return Result.success()
    }
}
