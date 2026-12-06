package com.nisredvoznje.app.reminder

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import com.nisredvoznje.app.data.quietAtNight
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.nisredvoznje.app.MainActivity
import com.nisredvoznje.app.R
import com.nisredvoznje.app.data.Http
import com.nisredvoznje.app.data.JgpNisSource
import com.nisredvoznje.app.data.PinStore
import com.nisredvoznje.app.data.Prefs
import com.nisredvoznje.app.data.TransitRepository
import java.util.concurrent.TimeUnit

/** Once a week: if the timetable of a pinned line changed on jgpnis.rs, show a notification. */
class ChangeCheckWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val ctx = applicationContext
        val pinned = PinStore.pins(PinStore.prefs(ctx))
        val prefs = Prefs(ctx)
        val repo = TransitRepository(ctx, JgpNisSource(Http.client), prefs)
        // Walk alerts need a fresh timetable even if the app isn't opened for a long time
        if (pinned.isEmpty() || prefs.settings.value.customDataUrl.isNotBlank()) {
            runCatching { repo.loadLines(force = true) }
            return Result.success()
        }
        val changed = runCatching { repo.checkPinnedChanges(pinned) }.getOrElse { return Result.retry() }
        if (changed.isNotEmpty()) notify(ctx, changed)
        return Result.success()
    }

    private fun notify(ctx: Context, lines: List<String>) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, ctx.getString(R.string.changes_channel), NotificationManager.IMPORTANCE_DEFAULT),
            )
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val open = PendingIntent.getActivity(
            ctx, 7001, Intent(ctx, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification_bus)
            .setContentTitle(ctx.getString(R.string.changes_title))
            .setContentText(ctx.getString(R.string.changes_text, lines.joinToString(", ")))
            .setContentIntent(open)
            .setAutoCancel(true)
            .quietAtNight(ctx)
            .build()
        runCatching { NotificationManagerCompat.from(ctx).notify(7001, n) }
    }

    companion object {
        private const val CHANNEL = "timetable_changes"
        private const val WORK = "weekly-timetable-check"
        private const val WORK_ALERTS = "daily-timetable-for-alerts"

        /** With a walk alert on: the same check every day. */
        fun scheduleForAlerts(context: Context) {
            val wm = WorkManager.getInstance(context)
            if (WalkAlerts.all(context).none { it.on }) {
                wm.cancelUniqueWork(WORK_ALERTS)
                return
            }
            val request = PeriodicWorkRequestBuilder<ChangeCheckWorker>(1, TimeUnit.DAYS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            wm.enqueueUniquePeriodicWork(WORK_ALERTS, ExistingPeriodicWorkPolicy.KEEP, request)
        }

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<ChangeCheckWorker>(7, TimeUnit.DAYS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
