package com.nisredvoznje.app.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.RowScope
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.nisredvoznje.app.MainActivity
import com.nisredvoznje.app.R
import com.nisredvoznje.app.data.Arrival
import com.nisredvoznje.app.data.FavoriteStop
import com.nisredvoznje.app.data.PinStore
import com.nisredvoznje.app.data.SavedPlaces
import com.nisredvoznje.app.data.StopArrivals
import com.nisredvoznje.app.data.TimeUtils
import com.nisredvoznje.app.data.TripPlanner

/*
 * Home screen widgets for your stops (all times from the timetable, like the app):
 *  A StopBoardWidget  (4×2) one favourite stop, its next 3 buses; › goes to the next favourite stop
 *  B BigBusWidget     (2×2) one line at one stop, big
 *  C HomeWorkWidget   (4×1) the next bus at your Home stop (to Work) and at your Work stop (to Home)
 *  E StripWidget      (4×1) a stop and its next buses as small chips
 * A widget can't count down by itself and is redrawn only every few minutes, so the clock time is the big number
 * ("21:01") and "in 6 min" is small; right after a shown bus leaves, the widgets are redrawn ([WidgetTick]).
 */

/** What the widgets read: your stops and the next buses at a stop. */
internal object StopWidgetData {
    fun stopKey(widgetId: Int) = "w_stop_$widgetId"
    fun rowKey(widgetId: Int) = "w_row_$widgetId"

    fun favorites(context: Context): List<FavoriteStop> = StopArrivals.favorites(context)

    /** The stop picked for this widget (or the first favourite if none was picked, or it was removed). */
    fun stopFor(context: Context, widgetId: Int): FavoriteStop? {
        val all = favorites(context)
        val key = PinStore.prefs(context).getString(stopKey(widgetId), null)
        return all.firstOrNull { it.key == key } ?: all.firstOrNull()
    }

    fun choose(context: Context, widgetId: Int, stop: FavoriteStop, row: String? = null) = PinStore.prefs(context).edit {
        putString(stopKey(widgetId), stop.key)
        if (row != null) putString(rowKey(widgetId), row) else remove(rowKey(widgetId))
    }

    fun row(context: Context, widgetId: Int): String? = PinStore.prefs(context).getString(rowKey(widgetId), null)

    fun forget(context: Context, ids: IntArray) = PinStore.prefs(context).edit {
        ids.forEach { remove(stopKey(it)); remove(rowKey(it)) }
    }

    /** One bus: [inMin] minutes from now, [clock] "21:01". */
    class Bus(val a: Arrival, val inMin: Int, val clock: String) {
        val row: String get() = a.lineId + "|" + a.dirIndex
    }

    /** The next buses at [stop], soonest first. */
    fun next(context: Context, stop: FavoriteStop, perDirection: Int = 3): List<Bus> {
        val now = TimeUtils.nowMinutes()
        return runCatching { StopArrivals(context).arrivals(stop, now = now, perDirection = perDirection) }.getOrDefault(emptyList())
            .map { a ->
                var d = a.minutes - now
                if (d < 0) d += 24 * 60
                Bus(a.copy(towards = a.towards.removePrefix("→").trim()), d, TimeUtils.format(a.minutes % (24 * 60)))
            }
            .filter { it.inMin < 24 * 60 }
            .sortedBy { it.inMin }
    }

    /** The favourite stop marked as Home / Work (within 40 m of that place), like My stops shows it. */
    fun placeStop(context: Context, kind: String): FavoriteStop? {
        val p = SavedPlaces.all(context)[kind] ?: return null
        return favorites(context).firstOrNull { TripPlanner.metres(p.lat, p.lon, it.lat, it.lon) <= 40.0 }
    }

    /** Lines (with direction) that also stop at [other]: the ones that take you there. */
    fun towards(context: Context, at: List<Bus>, other: FavoriteStop?): List<Bus> {
        if (other == null) return at
        val there = runCatching { StopArrivals(context).servingDirections(other) }.getOrDefault(emptyList())
            .map { (line, dir) -> line.id + "|" + dir }.toSet()
        return at.filter { it.row in there }.ifEmpty { at }
    }

    fun inMinutes(context: Context, m: Int) =
        if (m <= 0) context.getString(R.string.sw_now) else context.getString(R.string.sw_in_min, m)

    fun openApp(context: Context, route: String = "favorites"): Intent = Intent(context, MainActivity::class.java)
        .putExtra(EXTRA_ROUTE, route).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)

    fun openStation(context: Context, stop: FavoriteStop) = openApp(context, "station?lat=${stop.lat}&lon=${stop.lon}")

    fun openLine(context: Context, b: Bus, stop: FavoriteStop) = openApp(
        context,
        "line/${b.a.lineId}?dir=${b.a.dirIndex}&stop=${android.net.Uri.encode(stop.name)}&offset=${b.a.offset}",
    )

    /** Android 12+: the phone's own colours (from the wallpaper), like the walk alert widget; older: the app's theme. */
    fun dynamic() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    suspend fun refreshAll(context: Context) {
        runCatching { StopBoardWidget().updateAll(context) }
        runCatching { BigBusWidget().updateAll(context) }
        runCatching { HomeWorkWidget().updateAll(context) }
        runCatching { StripWidget().updateAll(context) }
    }
}

/** Redraws the widgets just after the next shown bus has left (one inexact alarm; cheap on battery). */
object WidgetTick {
    private const val KEY = "w_tick_at"

    /** Wants a redraw at [atMillis]; keeps the earliest one still ahead. */
    fun want(context: Context, atMillis: Long) {
        val now = System.currentTimeMillis()
        val at = atMillis.coerceAtLeast(now + 60_000L)
        val prefs = PinStore.prefs(context)
        val set = prefs.getLong(KEY, 0L)
        if (set in (now + 1)..at) return
        prefs.edit { putLong(KEY, at) }
        runCatching {
            val am = context.getSystemService(AlarmManager::class.java) ?: return
            val pi = PendingIntent.getBroadcast(
                context, 7401, Intent(context, WidgetTickReceiver::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            am.set(AlarmManager.RTC, at, pi)
        }
    }

    /** A bus shown at [inMin] minutes: redraw half a minute after it left. */
    fun after(context: Context, inMin: Int?) {
        if (inMin == null) return
        want(context, System.currentTimeMillis() + (inMin + 1) * 60_000L - 30_000L)
    }
}

class WidgetTickReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        PinStore.prefs(context).edit { remove("w_tick_at") }
        WalkAlertWidget.refreshSoon(context)
    }
}

// ---------- shared pieces ----------

@Composable
private fun Badge(text: String, size: TextUnit = 14.sp, bg: ColorProvider? = null, fg: ColorProvider? = null) {
    val c = GlanceTheme.colors
    Box(
        GlanceModifier.background(bg ?: c.primaryContainer).cornerRadius(10.dp).padding(horizontal = 8.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, maxLines = 1, style = TextStyle(color = fg ?: c.onPrimaryContainer, fontSize = size, fontWeight = FontWeight.Bold))
    }
}

@Composable
private fun Icon(res: Int, tint: ColorProvider, size: Dp = 18.dp) =
    Image(ImageProvider(res), null, modifier = GlanceModifier.size(size), colorFilter = ColorFilter.tint(tint))

@Composable
private fun Empty(text: String, open: Intent) {
    val c = GlanceTheme.colors
    Box(
        GlanceModifier.fillMaxSize().appWidgetBackground().background(c.widgetBackground).cornerRadius(24.dp)
            .padding(14.dp).clickable(actionStartActivity(open)),
        contentAlignment = Alignment.Center,
    ) { Text(text, maxLines = 3, style = TextStyle(color = c.onSurfaceVariant, fontSize = 13.sp)) }
}

/** The colours every widget here uses: Material You on Android 12+, else the app's own theme. */
@Composable
private fun Themed(context: Context, content: @Composable () -> Unit) {
    val colors = if (StopWidgetData.dynamic()) GlanceTheme.colors else com.nisredvoznje.app.ui.theme.widgetColorsFor(context)
    GlanceTheme(colors = colors) { content() }
}

// ---------- A · stop board ----------

class StopBoardWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val widgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val stop = StopWidgetData.stopFor(context, widgetId)
        val buses = stop?.let { StopWidgetData.next(context, it).take(3) }.orEmpty()
        val many = StopWidgetData.favorites(context).size > 1
        buses.firstOrNull()?.let { WidgetTick.after(context, it.inMin) }
        val updated = TimeUtils.format(TimeUtils.nowMinutes())
        provideContent {
            Themed(context) {
                if (stop == null) Empty(context.getString(R.string.sw_no_stops), StopWidgetData.openApp(context))
                else Board(context, stop, buses, many, updated)
            }
        }
    }

    @Composable
    private fun Board(context: Context, stop: FavoriteStop, buses: List<StopWidgetData.Bus>, many: Boolean, updated: String) {
        val c = GlanceTheme.colors
        val h = LocalSize.current.height
        val rows = when { h < 120.dp -> 1; h < 170.dp -> 2; else -> 3 }
        Column(
            GlanceModifier.fillMaxSize().appWidgetBackground().background(c.widgetBackground).cornerRadius(24.dp)
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(GlanceModifier.size(26.dp).background(c.primary).cornerRadius(13.dp), contentAlignment = Alignment.Center) {
                    Icon(R.drawable.ic_widget_star, c.onPrimary, 15.dp)
                }
                Spacer(GlanceModifier.width(8.dp))
                Column(GlanceModifier.defaultWeight().clickable(actionStartActivity(StopWidgetData.openStation(context, stop)))) {
                    Text(stop.name, maxLines = 1, style = TextStyle(color = c.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Bold))
                    Text(context.getString(R.string.sw_updated, updated), maxLines = 1, style = TextStyle(color = c.onSurfaceVariant, fontSize = 11.sp))
                }
                if (many) Box(
                    GlanceModifier.size(34.dp).background(c.secondaryContainer).cornerRadius(17.dp)
                        .clickable(actionRunCallback<NextStopAction>()),
                    contentAlignment = Alignment.Center,
                ) { Icon(R.drawable.ic_widget_chevron, c.onSecondaryContainer, 20.dp) }
            }
            Spacer(GlanceModifier.height(6.dp))
            if (buses.isEmpty()) {
                Text(context.getString(R.string.sw_no_buses), style = TextStyle(color = c.onSurfaceVariant, fontSize = 13.sp))
            }
            buses.take(rows).forEach { b ->
                Row(
                    GlanceModifier.fillMaxWidth().defaultWeight().clickable(actionStartActivity(StopWidgetData.openLine(context, b, stop))),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Badge(b.a.badge, 15.sp)
                    Spacer(GlanceModifier.width(10.dp))
                    Text(b.a.towards, maxLines = 1, modifier = GlanceModifier.defaultWeight(),
                        style = TextStyle(color = c.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium))
                    Spacer(GlanceModifier.width(8.dp))
                    Column(horizontalAlignment = Alignment.End) {
                        Text(b.clock, maxLines = 1, style = TextStyle(color = c.primary, fontSize = 18.sp, fontWeight = FontWeight.Bold))
                        Text(StopWidgetData.inMinutes(context, b.inMin), maxLines = 1, style = TextStyle(color = c.onSurfaceVariant, fontSize = 11.sp))
                    }
                }
            }
        }
    }
}

/** › on the stop board: the next favourite stop (round and round). */
class NextStopAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val widgetId = GlanceAppWidgetManager(context).getAppWidgetId(glanceId)
        val all = StopWidgetData.favorites(context)
        if (all.size < 2) return
        val cur = StopWidgetData.stopFor(context, widgetId)
        val next = all[(all.indexOfFirst { it.key == cur?.key } + 1).mod(all.size)]
        StopWidgetData.choose(context, widgetId, next)
        StopBoardWidget().update(context, glanceId)
    }
}

class StopBoardWidgetReceiver : StopWidgetReceiverBase() { override val glanceAppWidget: GlanceAppWidget = StopBoardWidget() }

// ---------- B · one bus, big ----------

class BigBusWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val widgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val stop = StopWidgetData.stopFor(context, widgetId)
        val all = stop?.let { StopWidgetData.next(context, it, perDirection = 4) }.orEmpty()
        val row = StopWidgetData.row(context, widgetId)
        val mine = all.filter { row == null || it.row == row }.ifEmpty { all }
        val first = mine.firstOrNull()
        WidgetTick.after(context, first?.inMin)
        provideContent {
            Themed(context) {
                if (stop == null) Empty(context.getString(R.string.sw_no_stops), StopWidgetData.openApp(context))
                else Big(context, stop, first, mine.drop(1).take(2))
            }
        }
    }

    @Composable
    private fun Big(context: Context, stop: FavoriteStop, first: StopWidgetData.Bus?, then: List<StopWidgetData.Bus>) {
        val c = GlanceTheme.colors
        val small = LocalSize.current.height < 140.dp
        // In the theme's main colour, readable from across the room
        Column(
            GlanceModifier.fillMaxSize().appWidgetBackground().background(c.primary).cornerRadius(28.dp)
                .padding(14.dp).clickable(actionStartActivity(first?.let { StopWidgetData.openLine(context, it, stop) } ?: StopWidgetData.openApp(context))),
        ) {
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (first != null) Badge(first.a.badge, 17.sp, c.primaryContainer, c.onPrimaryContainer)
                Spacer(GlanceModifier.width(8.dp))
                Text(first?.a?.towards ?: "", maxLines = 1, modifier = GlanceModifier.defaultWeight(),
                    style = TextStyle(color = c.onPrimary, fontSize = 11.sp))
            }
            Spacer(GlanceModifier.defaultWeight())
            if (first == null) {
                Text(context.getString(R.string.sw_no_buses), maxLines = 2, style = TextStyle(color = c.onPrimary, fontSize = 14.sp))
            } else {
                Text(first.clock, maxLines = 1, style = TextStyle(color = c.onPrimary, fontSize = if (small) 30.sp else 40.sp, fontWeight = FontWeight.Bold))
                Text(StopWidgetData.inMinutes(context, first.inMin) + " · " + stop.name, maxLines = 1,
                    style = TextStyle(color = c.onPrimary, fontSize = 12.sp))
            }
            Spacer(GlanceModifier.defaultWeight())
            if (then.isNotEmpty() && !small) Text(
                context.getString(R.string.sw_then, then.joinToString(" · ") { it.clock }), maxLines = 1,
                style = TextStyle(color = c.onPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold),
            )
        }
    }
}

class BigBusWidgetReceiver : StopWidgetReceiverBase() { override val glanceAppWidget: GlanceAppWidget = BigBusWidget() }

// ---------- C · Home ⇄ Work ----------

class HomeWorkWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val home = StopWidgetData.placeStop(context, "home")
        val work = StopWidgetData.placeStop(context, "work")
        // From the Home stop: the buses that also stop at Work; from the Work stop: the ones to Home
        val toWork = home?.let { StopWidgetData.towards(context, StopWidgetData.next(context, it), work).firstOrNull() }
        val toHome = work?.let { StopWidgetData.towards(context, StopWidgetData.next(context, it), home).firstOrNull() }
        WidgetTick.after(context, listOfNotNull(toWork?.inMin, toHome?.inMin).minOrNull())
        // Mornings: to Work first; from 14:00: home first
        val morning = TimeUtils.nowMinutes() < 14 * 60
        provideContent {
            Themed(context) {
                if (home == null && work == null) Empty(context.getString(R.string.sw_no_places), StopWidgetData.openApp(context))
                else {
                    val work1: @Composable RowScope.() -> Unit = { Half(context, R.string.sw_to_work, R.drawable.ic_widget_work, home, toWork, true) }
                    val home1: @Composable RowScope.() -> Unit = { Half(context, R.string.sw_to_home, R.drawable.ic_widget_home, work, toHome, false) }
                    Row(GlanceModifier.fillMaxSize().appWidgetBackground().cornerRadius(24.dp)) {
                        if (morning) { work1(); Spacer(GlanceModifier.width(4.dp)); home1() } else { home1(); Spacer(GlanceModifier.width(4.dp)); work1() }
                    }
                }
            }
        }
    }

    @Composable
    private fun RowScope.Half(context: Context, label: Int, icon: Int, stop: FavoriteStop?, bus: StopWidgetData.Bus?, strong: Boolean) {
        val c = GlanceTheme.colors
        val bg = if (strong) c.primary else c.widgetBackground
        val fg = if (strong) c.onPrimary else c.onSurface
        val sub = if (strong) c.onPrimary else c.onSurfaceVariant
        Column(
            GlanceModifier.defaultWeight().fillMaxHeight().background(bg).cornerRadius(20.dp).padding(horizontal = 12.dp, vertical = 6.dp)
                .clickable(actionStartActivity(if (bus != null && stop != null) StopWidgetData.openLine(context, bus, stop) else StopWidgetData.openApp(context))),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, sub, 13.dp)
                Spacer(GlanceModifier.width(4.dp))
                Text(context.getString(label), maxLines = 1, style = TextStyle(color = sub, fontSize = 11.sp, fontWeight = FontWeight.Bold))
            }
            if (bus == null) {
                Text(context.getString(if (stop == null) R.string.sw_mark_place else R.string.sw_no_buses), maxLines = 1,
                    style = TextStyle(color = sub, fontSize = 12.sp))
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Badge(bus.a.badge, 13.sp)
                    Spacer(GlanceModifier.width(6.dp))
                    Text(bus.clock, maxLines = 1, style = TextStyle(color = fg, fontSize = 18.sp, fontWeight = FontWeight.Bold))
                    Spacer(GlanceModifier.width(4.dp))
                    Text(StopWidgetData.inMinutes(context, bus.inMin), maxLines = 1, style = TextStyle(color = sub, fontSize = 11.sp))
                }
            }
        }
    }
}

class HomeWorkWidgetReceiver : StopWidgetReceiverBase() { override val glanceAppWidget: GlanceAppWidget = HomeWorkWidget() }

// ---------- E · thin strip ----------

class StripWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val widgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val stop = StopWidgetData.stopFor(context, widgetId)
        val buses = stop?.let { StopWidgetData.next(context, it) }.orEmpty()
        WidgetTick.after(context, buses.firstOrNull()?.inMin)
        provideContent {
            Themed(context) {
                if (stop == null) Empty(context.getString(R.string.sw_no_stops), StopWidgetData.openApp(context))
                else Strip(context, stop, buses)
            }
        }
    }

    @Composable
    private fun Strip(context: Context, stop: FavoriteStop, buses: List<StopWidgetData.Bus>) {
        val c = GlanceTheme.colors
        val size = LocalSize.current
        // Tall enough (most launchers give ~90 dp+): the stop name on its own line, the buses under it.
        // Very thin: one row, and the name always keeps room (fewer chips instead of a cut name).
        val twoLines = size.height >= 80.dp
        val room = size.width - 24.dp - (if (twoLines) 0.dp else 120.dp)
        val chips = (room.value / 86f).toInt().coerceIn(1, 4)
        val open = actionStartActivity(StopWidgetData.openStation(context, stop))
        val name: @Composable () -> Unit = {
            Text(stop.name, maxLines = 1, style = TextStyle(color = c.onSurface, fontSize = if (twoLines) 15.sp else 13.sp, fontWeight = FontWeight.Bold))
        }
        val row: @Composable () -> Unit = {
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (buses.isEmpty()) Text(context.getString(R.string.sw_no_buses), maxLines = 1, style = TextStyle(color = c.onSurfaceVariant, fontSize = 12.sp))
                buses.take(chips).forEachIndexed { i, b ->
                    if (i > 0) Spacer(GlanceModifier.width(6.dp))
                    Row(
                        GlanceModifier.defaultWeight().background(c.secondaryContainer).cornerRadius(16.dp)
                            .padding(start = 4.dp, end = 8.dp, top = 4.dp, bottom = 4.dp)
                            .clickable(actionStartActivity(StopWidgetData.openLine(context, b, stop))),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Badge(b.a.badge, 12.sp)
                        Spacer(GlanceModifier.defaultWeight())
                        Text(b.clock, maxLines = 1, style = TextStyle(color = c.onSecondaryContainer, fontSize = 14.sp, fontWeight = FontWeight.Bold))
                        Spacer(GlanceModifier.defaultWeight())
                    }
                }
            }
        }
        val box = GlanceModifier.fillMaxSize().appWidgetBackground().background(c.widgetBackground).cornerRadius(24.dp)
            .padding(horizontal = 12.dp, vertical = 8.dp).clickable(open)
        if (twoLines) {
            Column(box, verticalAlignment = Alignment.CenterVertically) {
                Box(GlanceModifier.padding(start = 4.dp)) { name() }
                Spacer(GlanceModifier.height(8.dp))
                row()
            }
        } else {
            Row(box, verticalAlignment = Alignment.CenterVertically) {
                Box(GlanceModifier.width(112.dp)) { name() }
                Spacer(GlanceModifier.width(8.dp))
                Box(GlanceModifier.defaultWeight()) { row() }
            }
        }
    }
}

class StripWidgetReceiver : StopWidgetReceiverBase() { override val glanceAppWidget: GlanceAppWidget = StripWidget() }

/** Starts / stops the shared refresh with the first / last widget, and forgets a removed widget's stop. */
abstract class StopWidgetReceiverBase : GlanceAppWidgetReceiver() {
    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        WidgetRefreshWorker.schedule(context)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        WidgetRefreshWorker.schedule(context)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        StopWidgetData.forget(context, appWidgetIds)
    }
}
