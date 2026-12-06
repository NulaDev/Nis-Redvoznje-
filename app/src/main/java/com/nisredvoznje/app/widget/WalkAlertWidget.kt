package com.nisredvoznje.app.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.lifecycle.lifecycleScope
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.nisredvoznje.app.MainActivity
import com.nisredvoznje.app.R
import com.nisredvoznje.app.data.PinStore
import com.nisredvoznje.app.data.Prefs
import com.nisredvoznje.app.data.TimeUtils
import com.nisredvoznje.app.reminder.WalkAlert
import com.nisredvoznje.app.reminder.WalkAlerts
import com.nisredvoznje.app.ui.theme.NisRedvoznjeTheme
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.TextStyle as DayStyle

/**
 * Home screen widget: one walk alert, chosen when the widget is placed (long-press → reconfigure to change).
 * Shows the stop, the day and "Leave at 12:37": a clock time, so it's right even between refreshes.
 */
class WalkAlertWidget : GlanceAppWidget() {

    // Real size, so the text can shrink on a small widget instead of being cut
    override val sizeMode = androidx.glance.appwidget.SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val widgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val chosen = chosenAlert(context, widgetId)
        val all = WalkAlerts.all(context)
        val now = LocalDateTime.now()
        // The alert picked for this widget; if none was picked (or it was deleted): the next one to leave for
        val picked = chosen?.let { c -> all.firstOrNull { it.id == c } }
        val alert = picked ?: all.mapNotNull { a -> a.next(now)?.let { a to it.first } }.minByOrNull { it.second }?.first
        val next = alert?.next(now)
        // Serbian in this app is always Latin script (the phone's "sr" would give Cyrillic day names)
        val locale = context.resources.configuration.locales[0].let {
            if (it.language == "sr") java.util.Locale.forLanguageTag("sr-Latn") else it
        }
        val day = next?.let { (leave, _) ->
            val d = leave.toLocalDate()
            when (d) {
                LocalDate.now() -> context.getString(R.string.walk_widget_today)
                LocalDate.now().plusDays(1) -> context.getString(R.string.walk_widget_tomorrow)
                else -> d.dayOfWeek.getDisplayName(DayStyle.FULL, locale).replaceFirstChar { it.titlecase(locale) }
            }
        }
        val leaveAt = next?.first?.let { TimeUtils.format(it.hour * 60 + it.minute) }
        // When the bus comes (the one picked for that day; else the time to be at the stop)
        val bus = next?.let { (_, d) -> alert.busOn(d) }
        val busAt = next?.let { (_, d) -> TimeUtils.format(bus?.minutes ?: alert.arriveBy) }
        // "c-34|1" (line id | direction) → "34B"; only 34 has A/B (loop line)
        val badge = bus?.line?.takeIf { it.isNotBlank() }?.let { key ->
            val num = key.substringBefore('|').substringAfterLast('-')
            val dir = key.substringAfter('|', "").toIntOrNull()
            if (num == "34" && dir != null) num + (if (dir == 0) "A" else "B") else num
        }?.takeIf { it.length in 1..4 }
        val busLabel = if (badge != null) context.getString(R.string.walk_widget_bus, badge)
        else context.getString(R.string.walk_widget_bus_plain)
        // Android 12+: always the phone's own Material You colors (from the wallpaper), like the other home screen widgets
        val dynamic = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        val styleColors = com.nisredvoznje.app.ui.theme.widgetColorsFor(context)
        // Tap: the walk alerts in the app; with no alerts at all: the picker (it offers to make one)
        val open = if (alert == null) configIntent(context, widgetId)
        else Intent(context, MainActivity::class.java).putExtra(EXTRA_ROUTE, "alerts")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val title = alert?.stop ?: context.getString(R.string.walk_widget_name)
        val sub = when {
            alert == null -> context.getString(R.string.walk_widget_no_alerts)
            next == null -> context.getString(R.string.walk_widget_off)
            else -> day!!
        }
        val leaveLabel = context.getString(R.string.walk_widget_leave)
        provideContent {
            GlanceTheme(colors = if (dynamic) GlanceTheme.colors else styleColors) {
                Content(title, sub, leaveLabel, leaveAt, busLabel, busAt, open)
            }
        }
    }

    /**
     * Two tones (option W3): the stop and day on top; under it two halves, "Leave at" (bright) and
     * "Bus at". Small gaps between the parts, big round corners outside (Android 12+).
     */
    @Composable
    private fun Content(title: String, sub: String, leaveLabel: String, leaveAt: String?, busLabel: String, busAt: String?, open: Intent) {
        val colors = GlanceTheme.colors
        val h = androidx.glance.LocalSize.current.height
        // Small widget (2 rows on some launchers are ~100 dp): tighter bars, smaller numbers
        val tight = h < 120.dp
        val timeSize = if (h < 95.dp) 20.sp else if (tight) 24.sp else 30.sp
        val toneA = colors.widgetBackground
        val toneB = colors.primaryContainer
        Column(
            modifier = GlanceModifier.fillMaxSize().appWidgetBackground().cornerRadius(24.dp).clickable(actionStartActivity(open)),
        ) {
            // Top bar: walking icon, stop, day
            Row(
                modifier = GlanceModifier.fillMaxWidth().then(if (leaveAt == null) GlanceModifier.defaultWeight() else GlanceModifier)
                    .background(toneA).cornerRadius(6.dp).padding(horizontal = 16.dp, vertical = if (tight) 6.dp else 10.dp),
                verticalAlignment = androidx.glance.layout.Alignment.CenterVertically,
            ) {
                Image(
                    ImageProvider(R.drawable.ic_widget_walk), null,
                    modifier = GlanceModifier.size(22.dp),
                    colorFilter = ColorFilter.tint(colors.primary),
                )
                Spacer(GlanceModifier.width(10.dp))
                Text(title, maxLines = 1, modifier = GlanceModifier.defaultWeight(),
                    style = TextStyle(color = colors.onSurface, fontSize = 16.sp, fontWeight = androidx.glance.text.FontWeight.Bold))
                Spacer(GlanceModifier.width(8.dp))
                Text(sub, maxLines = 1, style = TextStyle(color = colors.onSurfaceVariant, fontSize = 13.sp))
            }
            if (leaveAt != null) {
                Spacer(GlanceModifier.height(3.dp))
                Row(GlanceModifier.fillMaxWidth().defaultWeight()) {
                    Half(leaveLabel, leaveAt, toneB, colors.onPrimaryContainer, colors.onPrimaryContainer, timeSize, tight)
                    Spacer(GlanceModifier.width(3.dp))
                    Half(busLabel, busAt ?: "–", toneA, colors.onSurfaceVariant, colors.primary, timeSize, tight)
                }
            }
        }
    }

    @Composable
    private fun androidx.glance.layout.RowScope.Half(
        label: String, time: String,
        bg: androidx.glance.unit.ColorProvider, labelColor: androidx.glance.unit.ColorProvider, timeColor: androidx.glance.unit.ColorProvider,
        timeSize: androidx.compose.ui.unit.TextUnit, tight: Boolean,
    ) {
        Column(
            GlanceModifier.defaultWeight().fillMaxHeight().background(bg).cornerRadius(6.dp)
                .padding(horizontal = 14.dp, vertical = if (tight) 2.dp else 8.dp),
            verticalAlignment = androidx.glance.layout.Alignment.CenterVertically,
        ) {
            Text(label, maxLines = 1, style = TextStyle(color = labelColor, fontSize = if (tight) 11.sp else 12.sp))
            Text(time, maxLines = 1, style = TextStyle(color = timeColor, fontSize = timeSize, fontWeight = androidx.glance.text.FontWeight.Bold))
        }
    }

    companion object {
        private fun key(widgetId: Int) = "walk_widget_$widgetId"

        fun chosenAlert(context: Context, widgetId: Int): Int? =
            PinStore.prefs(context).getInt(key(widgetId), -1).takeIf { it >= 0 }

        fun choose(context: Context, widgetId: Int, alertId: Int) = PinStore.prefs(context).edit { putInt(key(widgetId), alertId) }

        fun forget(context: Context, widgetIds: IntArray) = PinStore.prefs(context).edit { widgetIds.forEach { remove(key(it)) } }

        fun configIntent(context: Context, widgetId: Int): Intent = Intent(context, WalkAlertWidgetConfig::class.java)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        suspend fun refreshAll(context: Context) {
            runCatching { WalkAlertWidget().updateAll(context) }
        }

        /** Walk alerts changed (added, edited, rung): redraw soon, in the background. */
        fun refreshSoon(context: Context) {
            if (!WidgetRefreshWorker.hasWidgets(context)) return
            runCatching { WorkManager.getInstance(context).enqueue(OneTimeWorkRequestBuilder<WidgetRefreshWorker>().build()) }
        }
    }
}

class WalkAlertWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = WalkAlertWidget()

    // First widget placed: start the refresh. Last one removed: stop it (saves battery).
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
        WalkAlertWidget.forget(context, appWidgetIds)
    }
}

/** Opens when the widget is placed (and on long-press → settings): pick which walk alert it shows. */
class WalkAlertWidgetConfig : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val widgetId = intent?.extras?.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID
        // Backing out without a choice: the launcher doesn't place the widget
        setResult(RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) { finish(); return }
        val alerts = WalkAlerts.all(this)
        val settings = Prefs(this).settings.value
        setContent {
            val dark = when (settings.themeMode) {
                com.nisredvoznje.app.data.ThemeMode.LIGHT -> false
                com.nisredvoznje.app.data.ThemeMode.DARK -> true
                com.nisredvoznje.app.data.ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }
            NisRedvoznjeTheme(darkTheme = dark, dynamicColor = settings.dynamicColor, amoled = settings.amoled, style = settings.style) {
                Surface(Modifier.fillMaxSize()) {
                    Column(
                        Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState()).padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(stringResource(R.string.walk_widget_choose_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        if (alerts.isEmpty()) {
                            Text(stringResource(R.string.walk_widget_none), style = MaterialTheme.typography.bodyLarge)
                            Button(onClick = {
                                startActivity(Intent(this@WalkAlertWidgetConfig, MainActivity::class.java).putExtra(EXTRA_ROUTE, "alerts"))
                                finish()
                            }) { Text(stringResource(R.string.walk_widget_open)) }
                        }
                        alerts.forEach { a -> AlertChoice(a, selected = WalkAlertWidget.chosenAlert(this@WalkAlertWidgetConfig, widgetId) == a.id) { pick(widgetId, a.id) } }
                    }
                }
            }
        }
    }

    private fun pick(widgetId: Int, alertId: Int) {
        WalkAlertWidget.choose(this, widgetId, alertId)
        lifecycleScope.launch {
            runCatching {
                val glanceId = GlanceAppWidgetManager(this@WalkAlertWidgetConfig).getGlanceIdBy(widgetId)
                WalkAlertWidget().update(this@WalkAlertWidgetConfig, glanceId)
            }
            WidgetRefreshWorker.schedule(this@WalkAlertWidgetConfig)
            setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
            finish()
        }
    }
}

/** One walk alert to pick: the stop, its days and when to leave next. */
@Composable
private fun AlertChoice(a: WalkAlert, selected: Boolean, onClick: () -> Unit) {
    val next = a.next(LocalDateTime.now())
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    val days = (1..7).filter { it in a.days }.joinToString(" ") {
        java.time.DayOfWeek.of(it).getDisplayName(DayStyle.SHORT, locale)
    }
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(a.stop, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(days, style = MaterialTheme.typography.bodyMedium)
            }
            next?.first?.let {
                Text(TimeUtils.format(it.hour * 60 + it.minute), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}
