package com.nisredvoznje.app.widget

import android.content.Context
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionStartActivity
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.material3.ColorProviders
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.nisredvoznje.app.MainActivity
import com.nisredvoznje.app.R
import com.nisredvoznje.app.data.Arrival
import com.nisredvoznje.app.data.FavoriteStop
import com.nisredvoznje.app.data.LiveBus
import com.nisredvoznje.app.data.PinStore
import com.nisredvoznje.app.data.StopArrivals
import com.nisredvoznje.app.data.TimeUtils
import com.nisredvoznje.app.ui.theme.DarkColors
import com.nisredvoznje.app.ui.theme.LightColors

private val StopWidgetColors = ColorProviders(light = LightColors, dark = DarkColors)

/** Home screen widget: your favorite stops and when the next buses get there. */
class StopArrivalsWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val favorites = StopArrivals.favorites(context)
        val calc = StopArrivals(context)
        val lines = calc.savedLines()
        val now = TimeUtils.nowMinutes()
        val lineColors = runCatching { com.nisredvoznje.app.data.Prefs(context).lineColors.value }.getOrDefault(emptyMap())
        val stops = favorites.map { stop ->
            val scheduled = calc.arrivals(stop, lines, now, perDirection = 2)
            val all = LiveBus.arrivalsOrScheduled(context, stop, scheduled)
            // One row per line + direction, like in the app: soonest bus, then the one after it
            val rows = all.groupBy { it.rowKey }.values
                .sortedBy { g -> g.minOf { it.minutes } }
                .take(3)
                .map { g ->
                    val first = g.minBy { it.minutes }
                    WidgetArrival(
                        a = first,
                        later = g.map { it.minutes }.filter { it != first.minutes }.minOrNull(),
                        color = com.nisredvoznje.app.data.LineColors.of(lineColors[first.lineId]),
                    )
                }
            WidgetStop(stop, subtitle(context, choiceFor(calc, stop)), rows)
        }
        val dynamic = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            PinStore.prefs(context).getBoolean("dynamic_color", false) &&
            com.nisredvoznje.app.data.AppStyle.read(PinStore.prefs(context)) == com.nisredvoznje.app.data.AppStyle.MATERIAL
        val styleColors = com.nisredvoznje.app.ui.theme.widgetColorsFor(context)
        val updated = TimeUtils.format(now)
        provideContent {
            GlanceTheme(colors = if (dynamic) GlanceTheme.colors else styleColors) {
                Content(stops, hasData = lines.isNotEmpty(), updated = updated, now = now)
            }
        }
    }

    companion object {
        suspend fun refreshAll(context: Context) {
            runCatching { StopArrivalsWidget().updateAll(context) }
        }
    }
}

class StopArrivalsWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = StopArrivalsWidget()

    // First widget placed: start the refresh. Last one removed: stop it (saves battery).
    override fun onEnabled(context: android.content.Context) {
        super.onEnabled(context)
        WidgetRefreshWorker.schedule(context)
    }

    override fun onDisabled(context: android.content.Context) {
        super.onDisabled(context)
        WidgetRefreshWorker.schedule(context)
    }
}

class RefreshStopsAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        StopArrivalsWidget().update(context, glanceId)
    }
}

private class WidgetArrival(val a: Arrival, val later: Int?, val color: androidx.compose.ui.graphics.Color?)
private class WidgetStop(val stop: FavoriteStop, val subtitle: String?, val rows: List<WidgetArrival>)

/** "Ka centru · sledeća: Marger" — same line as under the stop name in the app. */
private fun subtitle(context: Context, c: com.nisredvoznje.app.data.StopChoice?): String? {
    if (c == null) return null
    val side = when (c.toCenter) {
        true -> context.getString(R.string.to_center)
        false -> context.getString(R.string.from_center)
        null -> null
    }
    val next = c.towards?.let { context.getString(R.string.next_stop_is, it) }
    return listOfNotNull(side, next).joinToString(" · ").ifEmpty { null }
}

/** The city stop for a saved one: same spot, or the closest within ~8 m (saved from a slightly different spot). */
private fun choiceFor(calc: StopArrivals, stop: FavoriteStop): com.nisredvoznje.app.data.StopChoice? {
    fun d2(c: com.nisredvoznje.app.data.StopChoice): Double {
        val dLat = (c.lat - stop.lat) * 111_320.0
        val dLon = (c.lon - stop.lon) * 111_320.0 * kotlin.math.cos(Math.toRadians(stop.lat))
        return dLat * dLat + dLon * dLon
    }
    return calc.allStops.firstOrNull { it.key == stop.key }
        ?: calc.allStops.minByOrNull(::d2)?.takeIf { d2(it) <= 64.0 }
}

private fun stationRoute(s: FavoriteStop) = "station?lat=${s.lat}&lon=${s.lon}"
private fun lineRoute(a: Arrival, stop: FavoriteStop) =
    "line/${android.net.Uri.encode(a.lineId)}?dir=${a.dirIndex}&stop=${android.net.Uri.encode(stop.name)}&offset=${a.offset}"

@Composable
private fun Content(stops: List<WidgetStop>, hasData: Boolean, updated: String, now: Int) {
    val context = LocalContext.current
    val colors = GlanceTheme.colors
    val sc = widgetScale()
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .background(
                // Settings → Appearance → Widgets: solid, or see-through over the wallpaper
                if (com.nisredvoznje.app.data.GeneralPrefs.widgetSeeThrough(context))
                    androidx.glance.unit.ColorProvider(colors.widgetBackground.getColor(context).copy(alpha = 0.55f))
                else colors.widgetBackground,
            )
            .cornerRadius(24.dp)
            .padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
        if (!sc.compact) {
            Row(
                modifier = GlanceModifier.fillMaxWidth().clickable(actionStartActivity<MainActivity>()),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    context.getString(R.string.stop_widget_title),
                    style = TextStyle(color = colors.onSurface, fontSize = sc.sp(15f), fontWeight = FontWeight.Bold),
                    modifier = GlanceModifier.defaultWeight().padding(start = 4.dp),
                )
                Text(updated, style = TextStyle(color = colors.onSurfaceVariant, fontSize = sc.sp(12f)))
                Spacer(GlanceModifier.width(4.dp))
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_refresh),
                    contentDescription = context.getString(R.string.refresh),
                    colorFilter = ColorFilter.tint(colors.onSurfaceVariant),
                    modifier = GlanceModifier.size(26.dp).padding(2.dp).clickable(actionRunCallback<RefreshStopsAction>()),
                )
            }
            Spacer(GlanceModifier.height(4.dp))
        }
        val message = when {
            !hasData -> context.getString(R.string.widget_no_data)
            stops.isEmpty() -> context.getString(R.string.stop_widget_empty)
            else -> null
        }
        if (message != null) {
            Text(
                message,
                style = TextStyle(color = colors.onSurfaceVariant, fontSize = sc.sp(14f)),
                modifier = GlanceModifier.clickable(actionStartActivity<MainActivity>()),
            )
        } else {
            LazyColumn {
                items(stops, itemId = { it.stop.key.hashCode().toLong() }) { ws ->
                    StopBlock(ws, now, sc)
                }
            }
        }
    }
}

@Composable
private fun StopBlock(ws: WidgetStop, now: Int, sc: WidgetScale) {
    val context = LocalContext.current
    val colors = GlanceTheme.colors
    val stop = ws.stop
    Column(
        modifier = GlanceModifier
            .fillMaxWidth()
            .padding(bottom = 5.dp)
            .background(colors.secondaryContainer)
            .cornerRadius(20.dp)
            .padding(horizontal = 6.dp, vertical = 6.dp),
    ) {
        // Tap the name: the station on the map (walking path from you, every line there)
        Column(
            modifier = GlanceModifier
                .fillMaxWidth()
                .cornerRadius(12.dp)
                .padding(horizontal = 4.dp, vertical = 2.dp)
                .clickable(actionStartActivity<MainActivity>(actionParametersOf(RouteKey to stationRoute(stop)))),
        ) {
            Text(
                "★ " + stop.name,
                style = TextStyle(color = colors.onSecondaryContainer, fontSize = sc.sp(14f), fontWeight = FontWeight.Bold),
                maxLines = 1,
            )
            if (ws.subtitle != null && !sc.compact) {
                Text(
                    ws.subtitle,
                    style = TextStyle(color = colors.primary, fontSize = sc.sp(11f), fontWeight = FontWeight.Bold),
                    maxLines = 1,
                )
            }
        }
        if (ws.rows.isEmpty()) {
            Text(
                context.getString(R.string.bus_at_stop_none),
                style = TextStyle(color = colors.onSurfaceVariant, fontSize = sc.sp(13f)),
                modifier = GlanceModifier.padding(horizontal = 4.dp),
            )
        }
        ws.rows.forEach { r -> ArrivalRow(r, stop, now, sc) }
    }
}

/** Same as a bus row in the app: number, direction letter, where it goes, ≈ time · in N min, then the next one. */
@Composable
private fun ArrivalRow(r: WidgetArrival, stop: FavoriteStop, now: Int, sc: WidgetScale) {
    val context = LocalContext.current
    val colors = GlanceTheme.colors
    val a = r.a
    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .padding(top = 4.dp)
            .cornerRadius(14.dp)
            .background(colors.surface)
            .padding(horizontal = 5.dp, vertical = 4.dp)
            .clickable(actionStartActivity<MainActivity>(actionParametersOf(RouteKey to lineRoute(a, stop)))),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = GlanceModifier.height(sc.dp(26f)).width(sc.dp(if (a.badge.length > 2) 42f else 32f))
                .background(r.color?.let { androidx.glance.unit.ColorProvider(it) } ?: colors.primaryContainer)
                .cornerRadius(8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                a.badge, // "34B" for loop lines, plain number otherwise; no A/B chip
                style = TextStyle(
                    color = if (r.color != null) androidx.glance.unit.ColorProvider(androidx.compose.ui.graphics.Color.White) else colors.onPrimaryContainer,
                    fontSize = sc.sp(14f),
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
            )
        }
        Spacer(GlanceModifier.width(6.dp))
        Text(
            a.towards,
            style = TextStyle(color = colors.onSurface, fontSize = sc.sp(13f)),
            maxLines = 1,
            modifier = GlanceModifier.defaultWeight(),
        )
        Column(horizontalAlignment = Alignment.End) {
            Text(
                // Clock time only: a widget isn't redrawn every minute, so "in 2 min" would go stale
                (if (a.live) context.getString(R.string.live_label) + " " else "≈ ") + TimeUtils.format(a.minutes),
                style = TextStyle(color = colors.onSurface, fontSize = sc.sp(13f), fontWeight = FontWeight.Bold),
                maxLines = 1,
            )
            if (r.later != null && !sc.compact) {
                Text(
                    context.getString(R.string.then_at, TimeUtils.format(r.later)),
                    style = TextStyle(color = colors.onSurfaceVariant, fontSize = sc.sp(11f)),
                    maxLines = 1,
                )
            }
        }
    }
}
