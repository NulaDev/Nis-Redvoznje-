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
    private const val CHANNEL_STRONG = "walk_alerts_strong"
    /** Long – short – long, three times: can't be mixed up with an ordinary notification. */
    private val STRONG_PATTERN = longArrayOf(0, 800, 200, 300, 200, 800, 500, 800, 200, 300, 200, 800)
    private const val EXTRA_ID = "alert_id"
    private const val EXTRA_DAY = "day"
    private const val EXTRA_KIND = "kind"
    private const val NONE = Long.MIN_VALUE
    private const val KIND_WALK = "walk"
    private const val KIND_BUS = "bus"
    private const val KIND_HEADS = "heads"
    /** Bus notification this many minutes before it's due. */
    const val BUS_BEFORE = 3

    private val json = Json { ignoreUnknownKeys = true }
    private val serializer = ListSerializer(WalkAlert.serializer())

    /** Changes when the list changes (the screen reads it again). */
    val version = MutableStateFlow(0)

    fun all(context: Context): List<WalkAlert> {
        val raw = PinStore.prefs(context).getString(KEY, null) ?: return emptyList()
        // Every bell on the screen asks: read the text only when it changed
        last?.let { (text, list) -> if (text == raw) return list }
        val list = runCatching { json.decodeFromString(serializer, raw) }.getOrDefault(emptyList())
        last = raw to list
        return list
    }

    @Volatile
    private var last: Pair<String, List<WalkAlert>>? = null

    @Synchronized
    private fun store(context: Context, list: List<WalkAlert>) {
        PinStore.prefs(context).edit(commit = true) { putString(KEY, json.encodeToString(serializer, list)) }
        version.value++
        com.nisredvoznje.app.widget.WalkAlertWidget.refreshSoon(context) // the widget shows the next leave time
    }

    fun newId(context: Context): Int = (all(context).maxOfOrNull { it.id } ?: 0) + 1

    // What each alarm is waiting for. Kept until it has rung, so a late alarm or a restart loses nothing.
    private fun waiting(context: Context) = context.getSharedPreferences("walk_alarms", Context.MODE_PRIVATE)
    private fun walkKey(id: Int) = "walk_$id" // day (epoch day)
    private fun busKey(id: Int) = "bus_$id" // when the bus is due (epoch ms)
    private fun busTextKey(id: Int) = "bus_text_$id"

    private fun forget(context: Context, id: Int) {
        waiting(context).edit(commit = true) { remove(walkKey(id)); remove(busKey(id)); remove(busTextKey(id)) }
        cancel(context, id)
    }

    /** Adds or replaces (an edited alert keeps its place in your order), and sets its alarm. */
    @Synchronized
    fun save(context: Context, alert: WalkAlert) {
        val list = all(context)
        val at = list.indexOfFirst { it.id == alert.id }
        store(context, if (at >= 0) list.toMutableList().also { it[at] = alert } else list + alert)
        forget(context, alert.id)
        schedule(context, alert)
        ChangeCheckWorker.scheduleForAlerts(context)
    }

    /** Your order (drag ⠿ on the walk alerts screen): alerts in [ids] order, any others after them. */
    @Synchronized
    fun setOrder(context: Context, ids: List<Int>) {
        val list = all(context)
        val sorted = list.sortedBy { a -> ids.indexOf(a.id).let { if (it < 0) Int.MAX_VALUE else it } }
        if (sorted != list) store(context, sorted)
    }

    /** Deleted from the My stops card: put it back ("Undo"), alarm included. */
    fun restore(context: Context, alert: WalkAlert) = save(context, alert)

    /**
     * The timetable changed (Zimski ↔ Letnji, a new timetable on jgpnis.rs, a different day type):
     * each alert's bus for weekdays / Saturday / Sunday moves to the same line's nearest bus on that day's
     * real timetable, so the leave time, the bus time and the widget follow. Off the main thread.
     * Returns true when an alert changed (its alarm is set again).
     */
    fun realign(context: Context, arrivals: StopArrivals = StopArrivals(context)): Boolean {
        var changed = false
        all(context).forEach { alert ->
            val stop = FavoriteStop(alert.stop, alert.lat, alert.lon)
            val today = LocalDate.now()
            val out = alert.buses.toMutableMap()
            alert.buses.forEach { (type, pick) ->
                // The next day this bus is caught on, with that day's own timetable
                val day = (0..21L).map { today.plusDays(it) }.firstOrNull {
                    it.dayOfWeek.value in alert.days && com.nisredvoznje.app.data.DayType.today(it) == type
                } ?: return@forEach
                val list = runCatching {
                    (0..1440 step 180).flatMap { arrivals.busesOn(stop, day, it) }
                        .distinctBy { Triple(it.lineId, it.dirIndex, it.minutes) }
                }.getOrNull().orEmpty()
                    .filter { alert.lines.isEmpty() || "${it.lineId}|${it.dirIndex}" in alert.lines }
                if (list.isEmpty()) return@forEach // no timetable here (yet): keep the pick
                fun key(b: StopBus) = "${b.lineId}|${b.dirIndex}"
                if (list.any { key(it) == pick.line && it.minutes == pick.minutes }) return@forEach
                val best = list.filter { key(it) == pick.line }.ifEmpty { list }
                    .minByOrNull { kotlin.math.abs(it.minutes - pick.minutes) }
                    ?.takeIf { kotlin.math.abs(it.minutes - pick.minutes) <= 90 } ?: return@forEach
                out[type] = PickedBus(best.minutes, key(best))
            }
            if (out != alert.buses) synchronized(this) {
                // Only if it's still the same alert (you may have edited it meanwhile: then keep your edit)
                val now = all(context).firstOrNull { it.id == alert.id }
                if (now == alert) {
                    save(context, alert.copy(buses = out))
                    changed = true
                }
            }
        }
        return changed
    }

    @Synchronized
    fun delete(context: Context, id: Int) {
        store(context, all(context).filter { it.id != id })
        forget(context, id)
        ChangeCheckWorker.scheduleForAlerts(context)
    }

    /**
     * After a restart, app update or clock change, and on opening the app: sets every alarm again and
     * rings the ones that should already have rung. Reads the timetable: not on the main thread.
     */
    fun scheduleAll(context: Context) = all(context).filter { it.on }.forEach { alert ->
        val day = waiting(context).getLong(walkKey(alert.id), NONE)
        if (day == NONE) synchronized(this) { schedule(context, alert) } else ringWalk(context, alert.id, LocalDate.ofEpochDay(day))
        ringBus(context, alert.id)
    }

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
        listOf(KIND_WALK, KIND_BUS, KIND_HEADS).forEach { am.cancel(pending(context, intent(context, id, it))) }
    }

    private fun setAlarm(context: Context, at: Long, i: Intent) {
        val am = context.getSystemService(AlarmManager::class.java)
        if (Reminders.canRemindExactly(context)) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending(context, i))
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending(context, i))
    }

    private fun schedule(context: Context, alert: WalkAlert, rung: LocalDate? = null) {
        val next = alert.nextWake(LocalDateTime.now(), rung)
        if (next == null) {
            waiting(context).edit(commit = true) { remove(walkKey(alert.id)) }
            return
        }
        val (at, day) = next
        waiting(context).edit(commit = true) { putLong(walkKey(alert.id), day.toEpochDay()) }
        setAlarm(context, millis(at), walkIntent(context, alert.id, day))
        // The heads-up: some minutes before the planned time to start walking
        if (alert.heads > 0) {
            val leave = day.atStartOfDay().plusMinutes((alert.arriveOn(day) - alert.walkMinutes).toLong())
            val early = millis(leave.minusMinutes(alert.heads.toLong()))
            if (early > System.currentTimeMillis()) {
                setAlarm(context, early, intent(context, alert.id, KIND_HEADS).putExtra(EXTRA_DAY, day.toEpochDay()))
            }
        }
    }

    /** "Get ready: leave in 10 min" (the heads-up before the walk alert). */
    private fun ringHeads(context: Context, id: Int, day: LocalDate) {
        val a = all(context).firstOrNull { it.id == id && it.on && it.heads > 0 } ?: return
        if (waiting(context).getLong(walkKey(id), NONE) != day.toEpochDay()) return // not this day's any more
        val leave = a.arriveOn(day) - a.walkMinutes
        val bus = a.busOn(day)
        notify(
            context, a, KIND_HEADS,
            context.getString(R.string.alert_heads_title, a.stop),
            context.getString(R.string.alert_heads_text, a.heads, TimeUtils.format(leave)) +
                (bus?.let { "\n" + context.getString(R.string.alert_heads_bus, TimeUtils.format(it.minutes)) } ?: ""),
        )
    }

    private fun walkIntent(context: Context, id: Int, day: LocalDate) =
        intent(context, id, KIND_WALK).putExtra(EXTRA_DAY, day.toEpochDay())

    /** May the app see where you are while it's closed? ("Allow all the time") */
    fun mayLocate(context: Context): Boolean {
        fun has(p: String) = ContextCompat.checkSelfPermission(context, p) == PackageManager.PERMISSION_GRANTED
        val any = has(Manifest.permission.ACCESS_FINE_LOCATION) || has(Manifest.permission.ACCESS_COARSE_LOCATION)
        // The Play version has no background location: walk alerts use the minutes you set
        if (!com.nisredvoznje.app.BuildConfig.BACKGROUND_LOCATION) return false
        return any && (Build.VERSION.SDK_INT < 29 || has(Manifest.permission.ACCESS_BACKGROUND_LOCATION))
    }

    /** Minutes on foot from where you are to the stop; null = not known. Quick: an alarm has only seconds. */
    private fun walkFromHere(context: Context, alert: WalkAlert): Int? = runCatching {
        kotlinx.coroutines.runBlocking {
            val here = kotlinx.coroutines.withTimeoutOrNull(4_000) { com.nisredvoznje.app.data.Locator.current(context) }
                ?: return@runBlocking null
            // An old position says nothing about where you are now
            if (System.currentTimeMillis() - here.time > 15 * 60_000) return@runBlocking null
            val quick = com.nisredvoznje.app.data.Http.client.newBuilder().callTimeout(3, java.util.concurrent.TimeUnit.SECONDS).build()
            val r = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                com.nisredvoznje.app.data.WalkingRouter(quick).route(here.latitude, here.longitude, alert.lat, alert.lon)
            }
            // Straight line (no internet): streets are longer
            kotlin.math.ceil(r.seconds / 60.0 * (if (r.exact) 1.0 else 1.3)).toInt().coerceAtLeast(1)
        }
    }.getOrNull()

    private val looking = java.util.Collections.synchronizedSet(HashSet<Int>())

    /** The picked bus (or the first watched one) at the stop when you get there, or later. */
    fun busFor(arrivals: StopArrivals, alert: WalkAlert, day: LocalDate, from: Int = alert.arriveOn(day)): StopBus? =
        alert.pickFrom(arrivals.busesOn(FavoriteStop(alert.stop, alert.lat, alert.lon), day, from), day)

    internal fun onAlarm(context: Context, i: Intent) {
        val id = i.getIntExtra(EXTRA_ID, -1)
        when (i.getStringExtra(EXTRA_KIND)) {
            KIND_BUS -> ringBus(context, id)
            KIND_HEADS -> ringHeads(context, id, LocalDate.ofEpochDay(i.getLongExtra(EXTRA_DAY, 0)))
            else -> ringWalk(context, id, LocalDate.ofEpochDay(i.getLongExtra(EXTRA_DAY, 0)))
        }
    }

    /** "Start walking" for [day], if that's what is being waited for and it's time; each one rings once. */
    private fun ringWalk(context: Context, id: Int, day: LocalDate) {
        if (!looking.add(id)) return // already looking where you are
        try {
            ringWalkOnce(context, id, day)
        } finally {
            looking.remove(id)
        }
    }

    private fun ringWalkOnce(context: Context, id: Int, day: LocalDate) {
        fun waitingAlert(): WalkAlert? = all(context).firstOrNull { it.id == id && it.on }
            ?.takeIf { waiting(context).getLong(walkKey(id), NONE) == day.toEpochDay() } // else it has rung already
        val first = synchronized(this) {
            val a = waitingAlert() ?: return
            when (a.due(day, LocalDateTime.now())) {
                WalkAlert.Due.WAIT -> { schedule(context, a); return }
                WalkAlert.Due.MISSED -> { schedule(context, a, day); return }
                WalkAlert.Due.NOW -> Unit
            }
            // In case looking fails: ring at the usual time anyway
            if (a.adaptive && a.leaveOn(day).isAfter(LocalDateTime.now())) {
                setAlarm(context, millis(minOf(a.leaveOn(day), LocalDateTime.now().plusMinutes(WalkAlert.LOOK_EVERY))), walkIntent(context, id, day))
            }
            a
        }
        val measured = if (first.adaptive && mayLocate(context)) walkFromHere(context, first) else null
        val walkMin = measured ?: first.walkMinutes
        val alert = synchronized(this) {
            val a = waitingAlert()?.takeIf { it == first } ?: return
            if (a.adaptive) a.lookAgain(day, LocalDateTime.now(), walkMin)?.let { at ->
                setAlarm(context, millis(at), walkIntent(context, id, day))
                return
            }
            schedule(context, a, day) // the next day
            a
        }
        // The first bus you can still catch
        val nowMin = java.time.Duration.between(day.atStartOfDay(), LocalDateTime.now()).toMinutes().toInt()
        val there = maxOf(alert.arriveOn(day), nowMin + walkMin)
        val bus = runCatching { busFor(StopArrivals(context), alert, day, there) }.getOrNull()
        val walk = context.getString(
            if (measured != null) R.string.alert_walk_here else R.string.alert_walk_text, walkMin, TimeUtils.format(there),
        )
        val busText = bus?.let { context.getString(R.string.alert_bus_text, it.badge, it.towards, TimeUtils.format(it.minutes)) }
        notify(
            context, alert, KIND_WALK,
            context.getString(R.string.alert_walk_title, alert.stop),
            walk + "\n" + (busText ?: context.getString(R.string.alert_no_bus)),
        )
        // The extra "bus soon" alert (3 min before the bus) was removed in 3.55.1
    }

    /** "Bus soon": sets the alarm, or rings when it's time; not after the bus has gone. */
    private fun ringBus(context: Context, id: Int) {
        val (alert, text) = synchronized(this) {
            val a = all(context).firstOrNull { it.id == id && it.on } ?: return
            val busAt = waiting(context).getLong(busKey(id), NONE)
            if (busAt == NONE) return
            val now = System.currentTimeMillis()
            val at = busAt - BUS_BEFORE * 60_000L
            if (at > now) {
                setAlarm(context, at, intent(context, id, KIND_BUS))
                return
            }
            val t = waiting(context).getString(busTextKey(id), null).orEmpty()
            waiting(context).edit(commit = true) { remove(busKey(id)); remove(busTextKey(id)) }
            if (now > busAt + 60_000) return
            a to t
        }
        notify(context, alert, KIND_BUS, context.getString(R.string.alert_bus_title, alert.stop), text)
    }

    fun mayNotify(context: Context) = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    @android.annotation.SuppressLint("MissingPermission") // checked by mayNotify
    private fun notify(context: Context, alert: WalkAlert, kind: String, title: String, text: String) {
        if (!mayNotify(context)) return
        // Accessibility → stronger vibration: its own channel (Android fixes a channel's vibration once made)
        val strong = com.nisredvoznje.app.data.A11yPrefs.strongVibration(context)
        // Walk (and the early heads-up) and "bus almost here" each have their own sound (Settings → Sound and vibration)
        val sound = if (kind == KIND_BUS) AppSounds.Kind.BUS else AppSounds.Kind.WALK
        val name = context.getString(if (strong) R.string.alerts_title_strong else R.string.alerts_title) +
            (if (sound == AppSounds.Kind.BUS) " · " + context.getString(R.string.sound_bus) else "")
        val channel = AppSounds.channel(
            context, if (strong) CHANNEL_STRONG else CHANNEL, name, NotificationManager.IMPORTANCE_HIGH, sound,
            strongPattern = if (strong) STRONG_PATTERN else null,
        )
        val open = PendingIntent.getActivity(
            context,
            ("alert" + alert.id).hashCode(),
            Intent(context, MainActivity::class.java)
                .putExtra(EXTRA_ROUTE, "station?lat=${alert.lat}&lon=${alert.lon}")
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(context, channel)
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
        // Also vibrate directly, in case the phone's notification settings mute the channel's vibration
        // The channel vibrates by itself; vibrate directly only if the phone's settings turned that off
        if (strong && AppSounds.buzz(context, sound) != AppSounds.Buzz.NONE &&
            context.getSystemService(NotificationManager::class.java).getNotificationChannel(channel)?.shouldVibrate() != true
        ) {
            vibrateStrong(context)
        }
    }

    /** The strong walk-alert vibration (also the "Try it" button in Settings → Accessibility). */
    fun vibrateStrong(context: Context) {
        runCatching {
            val v = if (Build.VERSION.SDK_INT >= 31) context.getSystemService(android.os.VibratorManager::class.java).defaultVibrator
            else @Suppress("DEPRECATION") context.getSystemService(android.os.Vibrator::class.java)
            v.vibrate(android.os.VibrationEffect.createWaveform(STRONG_PATTERN, -1))
        }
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
