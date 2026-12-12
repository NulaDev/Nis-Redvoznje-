package com.nisredvoznje.app.update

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
import java.util.concurrent.TimeUnit

/**
 * In the background: asks GitHub for a new version and shows a notification once per version.
 * The public app checks once a day, Master every hour. Off when "Check automatically" is off,
 * and never in the Play version (Google Play updates it).
 */
class UpdateCheckWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val ctx = applicationContext
        if (!Updater.autoCheck(ctx)) return Result.success()
        val release = runCatching { Updater.check() }.getOrElse { return Result.retry() } ?: return Result.success()
        val prefs = ctx.getSharedPreferences("updates", Context.MODE_PRIVATE)
        if (prefs.getString(KEY_NOTIFIED, null) == release.version) return Result.success()
        if (notify(ctx, release.version)) {
            prefs.edit {
                putString(KEY_NOTIFIED, release.version)
                // Opening the app from the notification checks again right away and offers the update
                remove(Updater.KEY_LAST)
            }
        }
        return Result.success()
    }

    /** True when the notification was shown. */
    private fun notify(ctx: Context, version: String): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return false
        val channel = com.nisredvoznje.app.reminder.AppSounds.channel(
            ctx, CHANNEL, ctx.getString(R.string.update_channel), NotificationManager.IMPORTANCE_DEFAULT, com.nisredvoznje.app.reminder.AppSounds.Kind.INFO,
        )
        val open = PendingIntent.getActivity(
            ctx, NOTIFICATION_ID, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(ctx, channel)
            .setSmallIcon(R.drawable.ic_notification_bus)
            .setContentTitle(ctx.getString(R.string.update_title, version))
            .setContentText(ctx.getString(R.string.update_notify_text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .quietAtNight(ctx)
            .build()
        return runCatching { NotificationManagerCompat.from(ctx).notify(NOTIFICATION_ID, n) }.isSuccess
    }

    companion object {
        private const val CHANNEL = "app_updates"
        private const val WORK = "update-check"
        private const val KEY_NOTIFIED = "notified_version"
        private const val NOTIFICATION_ID = 7101

        fun schedule(context: Context) {
            if (!com.nisredvoznje.app.BuildConfig.SELF_UPDATE) { WorkManager.getInstance(context).cancelUniqueWork(WORK); return }
            val hours = if (Updater.isMaster) 1L else 24L // public app: once a day is plenty
            val request = PeriodicWorkRequestBuilder<UpdateCheckWorker>(hours, TimeUnit.HOURS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.UPDATE, request)
        }
    }
}
