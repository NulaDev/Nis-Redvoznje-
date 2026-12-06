package com.nisredvoznje.app.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.nisredvoznje.app.data.BatteryPrefs
import java.time.LocalTime
import java.util.concurrent.TimeUnit

/**
 * Redraws the walk alert widget every 15, 30 or 60 minutes (Settings → Advanced → Battery), so it shows the next leave time.
 * Runs only while a widget is on the home screen, and skips the quiet night hours when no buses run.
 */
class WidgetRefreshWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        if (!hasWidgets(applicationContext)) {
            WorkManager.getInstance(applicationContext).cancelUniqueWork(WORK)
            return Result.success()
        }
        if (isNight()) return Result.success()
        // Bus times follow today's real timetable (Zimski / Letnji, weekday / Saturday / Sunday)
        runCatching { com.nisredvoznje.app.reminder.WalkAlerts.realign(applicationContext) }
        WalkAlertWidget.refreshAll(applicationContext)
        return Result.success()
    }

    companion object {
        private const val WORK = "widget_refresh"

        /** 02:00–04:30: no buses, nothing to update. */
        private fun isNight(now: LocalTime = LocalTime.now()) = now >= LocalTime.of(2, 0) && now < LocalTime.of(4, 30)

        fun hasWidgets(context: Context): Boolean {
            val manager = AppWidgetManager.getInstance(context) ?: return false
            return listOf(WalkAlertWidgetReceiver::class.java).any {
                runCatching { manager.getAppWidgetIds(ComponentName(context, it)).isNotEmpty() }.getOrDefault(false)
            }
        }

        /** Starts (or changes) the refresh when there are widgets, stops it when there are none. */
        fun schedule(context: Context, changed: Boolean = false) {
            val wm = WorkManager.getInstance(context)
            if (!hasWidgets(context)) {
                wm.cancelUniqueWork(WORK)
                return
            }
            wm.enqueueUniquePeriodicWork(
                WORK,
                if (changed) ExistingPeriodicWorkPolicy.UPDATE else ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<WidgetRefreshWorker>(BatteryPrefs.widgetMinutes(context).toLong(), TimeUnit.MINUTES).build(),
            )
        }
    }
}
