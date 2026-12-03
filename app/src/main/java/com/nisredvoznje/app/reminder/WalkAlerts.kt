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
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import com.nisredvoznje.app.MainActivity
import com.nisredvoznje.app.R
import com.nisredvoznje.app.data.FavoriteStop
import com.nisredvoznje.app.data.PinStore
import com.nisredvoznje.app.data.StopArrivals
import com.nisredvoznje.app.data.StopBus
import com.nisredvoznje.app.data.TimeUtils
import com.nisredvoznje.app.widget.EXTRA_ROUTE
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.concurrent.thread

/**
 * Walk alerts: saved on the phone, set off by Android's alarms (no server).
 * Each alarm sets the next one; the bus is looked up when it goes off, so timetable changes count.
 */
object WalkAlerts {
    private const val KEY = "walk_alerts"
    private const val CHANNEL = "walk_alerts"
    private const val EXTRA_ID = "alert_id"
    private const val EXTRA_DAY = "day"
    private const val EXTRA_KIND = "kind"
    private const val EXTRA_TEXT = "text"
    private const val EXTRA_BUS_AT = "bus_at"
    private const val KIND_WALK = "walk"
    private const val KIND_BUS = "bus"
    /** Bus notification this many minutes before it's due. */
    const val BUS_BEFORE = 3

    private val json = Json { ignoreUnknownKeys = true }
    private val serializer = ListSerializer(WalkAlert.serializer())

    /** Changes when the list changes (the screen reads it again). */
    val version = MutableStateFlow(0)

    fun all(context: Context): List<WalkAlert> = runCatching {
        json.decodeFromString(serializer, PinStore.prefs(context).getString(KEY, null) ?: return emptyList())
    }.getOrDefault(emptyList())

    @Synchronized
    private fun store(context: Context, list: List<WalkAlert>) {
        PinStore.prefs(context).edit(commit = true) { putString(KEY, json.encodeToString(serializer, list)) }
        version.value++
    }

    fun newId(context: Context): Int = (all(context).maxOfOrNull { it.id } ?: 0) + 1

    /** Adds or replaces, and sets its alarm. */
    fun save(context: Context, alert: WalkAlert) {
        store(context, all(context).filter { it.id != alert.id } + alert)
        cancel(context, alert.id)
        schedule(context, alert)
    }

    fun delete(context: Context, id: Int) {
        store(context, all(context).filter { it.id != id })
        cancel(context, id)
    }

    /** After a restart, app update or clock change, and on opening the app. */
    fun scheduleAll(context: Context) = all(context).forEach { schedule(context, it) }

    private fun millis(t: LocalDateTime) = t.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun intent(context: Context, id: Int, kind: String) =
        Intent(context, WalkAlertReceiver::class.java)
            .setAction("$kind-$id") // its own alarm per alert and kind
            .putExtra(EXTRA_ID, id)
            .putExtra(EXTRA_KIND, kind)

    private fun pending(context: Context, i: Intent) =
        PendingIntent.getBroadcast(context, 0, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    private fun cancel(context: Context, id: Int) {
        val am = context.getSystemService(AlarmManager::class.java)
        listOf(KIND_WALK, KIND_BUS).forEach { am.cancel(pending(context, intent(context, id, it))) }
    }

    private fun setAlarm(context: Context, at: Long, i: Intent) {
        val am = context.getSystemService(AlarmManager::class.java)
        if (Reminders.canRemindExactly(context)) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending(context, i))
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending(context, i))
    }

    private fun schedule(context: Context, alert: WalkAlert) {
        val (at, day) = alert.next(LocalDateTime.now()) ?: return
        setAlarm(context, millis(at), intent(context, alert.id, KIND_WALK).putExtra(EXTRA_DAY, day.toEpochDay()))
    }

    /** The first watched bus at the stop when you get there, or later. */
    fun busFor(arrivals: StopArrivals, alert: WalkAlert, day: LocalDate): StopBus? =
        arrivals.busesOn(FavoriteStop(alert.stop, alert.lat, alert.lon), day, alert.arriveBy)
            .firstOrNull { alert.lines.isEmpty() || "${it.lineId}|${it.dirIndex}" in alert.lines }

    internal fun onAlarm(context: Context, i: Intent) {
        val alert = all(context).firstOrNull { it.id == i.getIntExtra(EXTRA_ID, -1) && it.on } ?: return
        if (i.getStringExtra(EXTRA_KIND) == KIND_BUS) {
            // Delivered late (battery saving) and the bus has gone: nothing useful to say
            if (System.currentTimeMillis() > i.getLongExtra(EXTRA_BUS_AT, 0) + 60_000) return
            notify(context, alert, KIND_BUS, context.getString(R.string.alert_bus_title, alert.stop), i.getStringExtra(EXTRA_TEXT).orEmpty())
            return
        }
        schedule(context, alert) // the next day
        val day = LocalDate.ofEpochDay(i.getLongExtra(EXTRA_DAY, LocalDate.now().toEpochDay()))
        // Much too late to walk there
        if (LocalDateTime.now().isAfter(day.atStartOfDay().plusMinutes(alert.arriveBy + 15L))) return
        val bus = runCatching { busFor(StopArrivals(context), alert, day) }.getOrNull()
        val walk = context.getString(R.string.alert_walk_text, alert.walkMinutes, TimeUtils.format(alert.arriveBy))
        val busText = bus?.let { context.getString(R.string.alert_bus_text, it.badge, it.towards, TimeUtils.format(it.minutes)) }
        notify(
            context, alert, KIND_WALK,
            context.getString(R.string.alert_walk_title, alert.stop),
            walk + "\n" + (busText ?: context.getString(R.string.alert_no_bus)),
        )
        if (alert.busAlert && bus != null && busText != null) {
            val busAt = day.atStartOfDay().plusMinutes(bus.minutes.toLong())
            val at = busAt.minusMinutes(BUS_BEFORE.toLong())
            if (at.isAfter(LocalDateTime.now())) {
                setAlarm(
                    context, millis(at),
                    intent(context, alert.id, KIND_BUS).putExtra(EXTRA_TEXT, busText).putExtra(EXTRA_BUS_AT, millis(busAt)),
                )
            }
        }
    }

    fun mayNotify(context: Context) = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun notify(context: Context, alert: WalkAlert, kind: String, title: String, text: String) {
        if (!mayNotify(context)) return
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, context.getString(R.string.alerts_title), NotificationManager.IMPORTANCE_HIGH),
        )
        val open = PendingIntent.getActivity(
            context,
            ("alert" + alert.id).hashCode(),
            Intent(context, MainActivity::class.java)
                .putExtra(EXTRA_ROUTE, "station?lat=${alert.lat}&lon=${alert.lon}")
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification_bus)
            .setContentTitle(title)
            .setContentText(text.lines().last())
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify("$kind-${alert.id}", 1, n) }
    }
}

class WalkAlertReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        // Reads the timetable: not on the main thread
        val result = goAsync()
        thread {
            try {
                runCatching { WalkAlerts.onAlarm(context.applicationContext, intent) }
            } finally {
                result.finish()
            }
        }
    }
}
