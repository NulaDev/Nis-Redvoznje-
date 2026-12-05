package com.nisredvoznje.app.widget

import com.nisredvoznje.app.data.upcomingAt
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
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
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
import com.nisredvoznje.app.data.BusLine
import com.nisredvoznje.app.data.DayType
import com.nisredvoznje.app.data.LINES_CACHE_FILE
import com.nisredvoznje.app.data.LineGroup
import com.nisredvoznje.app.data.PinStore
import com.nisredvoznje.app.data.StopArrivals
import com.nisredvoznje.app.data.TimeUtils
import com.nisredvoznje.app.ui.theme.DarkColors
import com.nisredvoznje.app.ui.theme.LightColors
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File

/** Extra put on the launch intent when a widget row is tapped. */
const val EXTRA_LINE_ID = "lineId"
/** Any app screen to open from a widget tap, e.g. "station?lat=..&lon=..". */
const val EXTRA_ROUTE = "route"
val RouteKey = ActionParameters.Key<String>(EXTRA_ROUTE)
private val LineIdKey = ActionParameters.Key<String>(EXTRA_LINE_ID)

private val WidgetColors = ColorProviders(light = LightColors, dark = DarkColors)

/**
 * Home screen widget: next departures of your favorite lines (both directions).
 * Uses the timetable the app already saved, so it works offline.
 */
class DeparturesWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val state = WidgetState.load(context)
        // Same rule as the app: wallpaper colors (Material You) when "Dynamic color" is on, else orange.
        val dynamic = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            context.getSharedPreferences("nisredvoznje", Context.MODE_PRIVATE).getBoolean("dynamic_color", false) &&
            com.nisredvoznje.app.data.AppStyle.read(com.nisredvoznje.app.data.PinStore.prefs(context)) == com.nisredvoznje.app.data.AppStyle.MATERIAL
        val styleColors = com.nisredvoznje.app.ui.theme.widgetColorsFor(context)
        provideContent {
            GlanceTheme(colors = if (dynamic) GlanceTheme.colors else styleColors) {
                WidgetContent(state)
            }
        }
    }

    companion object {
        suspend fun refreshAll(context: Context) {
            runCatching { DeparturesWidget().updateAll(context) }
        }
    }
}

class DeparturesWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = DeparturesWidget()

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

class RefreshWidgetAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        DeparturesWidget().update(context, glanceId)
    }
}

// ---------------- data ----------------

data class WidgetDirection(val badge: String, val to: String, val times: List<String>)
data class WidgetLine(
    val id: String,
    val number: String,
    val suburban: Boolean,
    val directions: List<WidgetDirection>,
    /** Minutes until the soonest departure in any direction (for "Soonest" order). */
    val soonest: Int?,
    /** Badge color picked for this line in the app (null = theme color). */
    val color: androidx.compose.ui.graphics.Color? = null,
)

data class WidgetState(
    val lines: List<WidgetLine>,
    val hasFavorites: Boolean,
    val hasData: Boolean,
    val updated: String,
) {
    companion object {
        private val json = Json { ignoreUnknownKeys = true }
        private val DASH = Regex("""\s+[-–]\s+""")

        fun load(context: Context): WidgetState {
            val sp = PinStore.prefs(context)
            val order = PinStore.ordered(sp)
            val favorites = order.toSet()
            // Same lines as the app, with the right weekday timetable (school days / school break)
            val all = StopArrivals(context).savedLines()

            val now = TimeUtils.nowMinutes()
            val byId = all.associateBy { it.id }
            val lineColors = runCatching { com.nisredvoznje.app.data.Prefs(context).lineColors.value }.getOrDefault(emptyMap())
            val names = StopArrivals(context)
            val pinned = order.mapNotNull { byId[it] }.map { line ->
                val dirs = line.directions.take(2).mapIndexed { i, d -> Triple(d, d.upcomingAt(0, now, 2), names.describe(line, i)) }
                WidgetLine(
                    id = line.id,
                    number = line.number,
                    suburban = line.group == LineGroup.SUBURBAN,
                    directions = dirs.map { (_, times, info) ->
                        WidgetDirection(
                            badge = info.badge,
                            to = info.text,
                            times = times.map(TimeUtils::format),
                        )
                    },
                    soonest = dirs.flatMap { it.second }.minOrNull()?.let { it - now },
                    color = com.nisredvoznje.app.data.LineColors.of(lineColors[line.id]),
                )
            }
            // Same order as the pinned list in the app (drag and drop there).
            val lines = pinned
            return WidgetState(lines, favorites.isNotEmpty(), all.isNotEmpty(), TimeUtils.format(now))
        }

    }
}

// ---------------- UI ----------------

@Composable
private fun WidgetContent(state: WidgetState) {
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
                    context.getString(R.string.widget_title),
                    style = TextStyle(color = colors.onSurface, fontSize = sc.sp(15f), fontWeight = FontWeight.Bold),
                    modifier = GlanceModifier.defaultWeight().padding(start = 4.dp),
                )
                Text(state.updated, style = TextStyle(color = colors.onSurfaceVariant, fontSize = sc.sp(12f)))
                Spacer(GlanceModifier.width(4.dp))
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_refresh),
                    contentDescription = context.getString(R.string.refresh),
                    colorFilter = ColorFilter.tint(colors.onSurfaceVariant),
                    modifier = GlanceModifier.size(26.dp).padding(2.dp).clickable(actionRunCallback<RefreshWidgetAction>()),
                )
            }
            Spacer(GlanceModifier.height(4.dp))
        }

        val message = when {
            !state.hasData -> context.getString(R.string.widget_no_data)
            !state.hasFavorites || state.lines.isEmpty() -> context.getString(R.string.widget_empty)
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
                items(state.lines, itemId = { it.id.hashCode().toLong() }) { line ->
                    LineRow(line, context.getString(R.string.widget_no_more), sc)
                }
            }
        }
    }
}

@Composable
private fun LineRow(line: WidgetLine, noMore: String, sc: WidgetScale) {
    val colors = GlanceTheme.colors
    Column(modifier = GlanceModifier.fillMaxWidth().padding(bottom = 4.dp)) {
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .background(colors.surfaceVariant)
                .cornerRadius(16.dp)
                .padding(horizontal = 6.dp, vertical = 5.dp)
                .clickable(actionStartActivity<MainActivity>(actionParametersOf(LineIdKey to line.id))),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = GlanceModifier
                    .size(sc.dp(38f))
                    .background(
                        line.color?.let { androidx.glance.unit.ColorProvider(it) }
                            ?: if (line.suburban) colors.tertiaryContainer else colors.primaryContainer,
                    )
                    .cornerRadius(12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    line.number,
                    style = TextStyle(
                        color = when {
                            line.color != null -> androidx.glance.unit.ColorProvider(androidx.compose.ui.graphics.Color.White)
                            line.suburban -> colors.onTertiaryContainer
                            else -> colors.onPrimaryContainer
                        },
                        fontSize = sc.sp(if (line.number.length > 3) 12f else 15f),
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 1,
                )
            }
            Spacer(GlanceModifier.width(8.dp))
            Column(modifier = GlanceModifier.defaultWeight()) {
                line.directions.forEachIndexed { di, d ->
                    Row(modifier = GlanceModifier.padding(vertical = 1.dp), verticalAlignment = Alignment.CenterVertically) {
                        // Direction letter in a small chip, like every bus row in the app (34B → [B])
                        // Letter chip only for the loop lines (34A / 34B); otherwise the destination says it
                        val letter = d.badge.removePrefix(line.number)
                        if (d.badge != line.number) Box(
                            modifier = GlanceModifier.size(sc.dp(18f)).background(colors.secondaryContainer).cornerRadius(6.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(letter, style = TextStyle(color = colors.onSecondaryContainer, fontSize = sc.sp(10f), fontWeight = FontWeight.Bold), maxLines = 1)
                        }
                        if (d.badge != line.number) Spacer(GlanceModifier.width(5.dp))
                        Text(
                            d.to,
                            style = TextStyle(color = colors.onSurfaceVariant, fontSize = sc.sp(13f)),
                            maxLines = 1,
                            modifier = GlanceModifier.defaultWeight(),
                        )
                        Text(
                            if (d.times.isEmpty()) noMore else d.times.joinToString(" · "),
                            style = TextStyle(color = colors.onSurface, fontSize = sc.sp(14f), fontWeight = FontWeight.Bold),
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}
