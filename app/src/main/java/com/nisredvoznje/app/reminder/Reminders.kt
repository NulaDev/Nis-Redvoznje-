package com.nisredvoznje.app.reminder

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import com.nisredvoznje.app.data.quietAtNight
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.nisredvoznje.app.MainActivity
import com.nisredvoznje.app.R
import com.nisredvoznje.app.data.DayType
import com.nisredvoznje.app.data.TimeUtils
import com.nisredvoznje.app.widget.EXTRA_LINE_ID
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** "Remind me X minutes before this bus leaves." */
object Reminders {
    private const val CHANNEL = "departures"
    private const val EXTRA_ID = "reminder_id"
    private const val EXTRA_NUMBER = "number"
    private const val EXTRA_DIRECTION = "direction"
    private const val EXTRA_TIME = "time"
    private const val EXTRA_BEFORE = "before"

    /**
     * Schedules a notification [before] minutes before [departure] (minutes since midnight,
     * may be ≥ 24:00) on the next date that uses the [day] timetable.
     * Returns the departure date-time, or null if it's already too late.
     */
    fun schedule(
        context: Context,
        lineId: String,
        lineNumber: String,
        direction: String,
        departure: Int,
        day: DayType,
        before: Int,
        /** Weekday time picked from the school-break timetable (true) or the school-day one (false). */
        schoolFree: Boolean? = null,
    ): LocalDateTime? {
        val now = LocalDateTime.now()
        // Start from yesterday: just after midnight, last night's "24:15" bus belongs to yesterday's timetable.
        val date = (-1..21).asSequence()
            .map { LocalDate.now().plusDays(it.toLong()) }
            .firstOrNull { d ->
                DayType.today(d) == day &&
                    // a weekday time only on a day using the same weekday timetable (school / break)
                    (day != DayType.WEEKDAY || schoolFree == null || com.nisredvoznje.app.data.SchoolCalendar.isSchoolFree(d) == schoolFree) &&
                    d.atStartOfDay().plusMinutes((departure - before).toLong()).isAfter(now)
            } ?: return null
        val depart = date.atStartOfDay().plusMinutes(departure.toLong())
        val at = depart.minusMinutes(before.toLong())
        val reminder = SavedReminder(
            id = "$lineId|$departure|$date".hashCode(),
            lineId = lineId,
            number = lineNumber,
            direction = direction,
            time = TimeUtils.format(departure),
            before = before,
            at = at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
            departAt = depart.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
        )
        ReminderStore.put(context, reminder)
        setAlarm(context, reminder)
        return depart
    }

    private fun intentFor(context: Context, r: SavedReminder) =
        Intent(context, ReminderReceiver::class.java)
            .putExtra(EXTRA_ID, r.id)
            .putExtra(EXTRA_LINE_ID, r.lineId)
            .putExtra(EXTRA_NUMBER, r.number)
            .putExtra(EXTRA_DIRECTION, r.direction)
            .putExtra(EXTRA_TIME, r.time)
            .putExtra(EXTRA_BEFORE, r.before)

    private fun setAlarm(context: Context, r: SavedReminder) {
        val millis = r.at
        val pi = PendingIntent.getBroadcast(
            context,
            r.id,
            intentFor(context, r),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val am = context.getSystemService(AlarmManager::class.java)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pi)
        } else {
            // Without "Alarms & reminders" permission Android may deliver it a few minutes late.
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pi)
        }
    }

    /** Android forgets alarms when the phone restarts: set the saved ones again. */
    fun restore(context: Context) {
        val now = System.currentTimeMillis()
        ReminderStore.all(context).forEach { r ->
            when {
                r.departAt <= now -> ReminderStore.remove(context, r.id) // the bus has left
                r.at > now -> setAlarm(context, r)
                else -> {
                    // Its time passed while the phone was off, but the bus hasn't left yet
                    val left = ((r.departAt - now) / 60_000).toInt()
                    show(context, intentFor(context, r.copy(before = left)))
                }
            }
        }
    }

    /**
     * Live notification counting down to a departure today (the system updates the timer itself).
     * It disappears by itself when the bus leaves.
     */
    fun liveCountdown(context: Context, lineId: String, lineNumber: String, direction: String, departure: Int) {
        ensureChannel(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        // "24:15" tapped at 00:05 is 10 minutes away, not tomorrow night.
        val dep = if (departure >= 1440 && TimeUtils.nowMinutes() < 300) departure - 1440 else departure
        val departAt = LocalDate.now().atStartOfDay().plusMinutes(dep.toLong())
            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val remaining = departAt - System.currentTimeMillis()
        if (remaining <= 0) return
        val open = PendingIntent.getActivity(
            context,
            lineId.hashCode(),
            Intent(context, MainActivity::class.java)
                .putExtra(EXTRA_LINE_ID, lineId)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification_bus)
            .setContentTitle(context.getString(R.string.reminder_title, lineNumber, TimeUtils.format(departure)))
            .setContentText(direction)
            .setWhen(departAt)
            .setShowWhen(true)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setTimeoutAfter(remaining + 60_000)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setContentIntent(open)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(LIVE_ID, n) }
    }

    private const val LIVE_ID = 4242

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(CHANNEL, context.getString(R.string.reminder_channel), NotificationManager.IMPORTANCE_HIGH),
            )
        }
    }

    fun canRemindExactly(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

    internal fun show(context: Context, intent: Intent) {
        ReminderStore.remove(context, intent.getIntExtra(EXTRA_ID, 0))
        val nm = context.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, context.getString(R.string.reminder_channel), NotificationManager.IMPORTANCE_HIGH),
            )
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return

        val lineId = intent.getStringExtra(EXTRA_LINE_ID).orEmpty()
        val number = intent.getStringExtra(EXTRA_NUMBER).orEmpty()
        val open = PendingIntent.getActivity(
            context,
            lineId.hashCode(),
            Intent(context, MainActivity::class.java)
                .putExtra(EXTRA_LINE_ID, lineId)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification_bus)
            .setContentTitle(context.getString(R.string.reminder_title, number, intent.getStringExtra(EXTRA_TIME).orEmpty()))
            .setContentText(
                context.getString(R.string.reminder_text, intent.getIntExtra(EXTRA_BEFORE, 0), intent.getStringExtra(EXTRA_DIRECTION).orEmpty()),
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(open)
            .setAutoCancel(true)
            .quietAtNight(context)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(intent.hashCode(), notification) }
    }
}

/** After a restart (or app update): sets the reminders again. */
class BootReceiver : BroadcastReceiver() {
    private companion object {
        val ALERT_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED,
        )
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED || intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            Reminders.restore(context)
        }
        // Any of these (also a changed clock or time zone): walk alerts ring at the right local time
        if (intent.action in ALERT_ACTIONS) {
            val result = goAsync()
            kotlin.concurrent.thread {
                try {
                    runCatching { WalkAlerts.scheduleAll(context.applicationContext) }
                } finally {
                    result.finish()
                }
            }
        }
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = Reminders.show(context, intent)
}
