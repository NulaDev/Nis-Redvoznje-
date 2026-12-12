package com.nisredvoznje.app.ui

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nisredvoznje.app.BuildConfig
import com.nisredvoznje.app.R
import com.nisredvoznje.app.update.Updater

/** One feature: what it does and how to use it. [route] = screen that "Try it" opens ("" = none). */
class GuideItem(val id: String, val version: String, val route: String, val title: Int, val what: Int, val steps: Int)

/** Newest first. Texts are in res/values…/guide.xml. */
val guide: List<GuideItem> = listOf(
    GuideItem("fonts", "4.17.0", "settings/appearance?focus=font", R.string.guide_fonts_title, R.string.guide_fonts_what, R.array.guide_fonts_steps),
    GuideItem("widgets", "4.16.0", "", R.string.guide_widgets_title, R.string.guide_widgets_what, R.array.guide_widgets_steps),
    GuideItem("restore", "4.9.0", "settings/data", R.string.guide_restore_title, R.string.guide_restore_what, R.array.guide_restore_steps),
    GuideItem("sounds", "4.4.0", "settings/quiet?focus=app_sounds", R.string.guide_sounds_title, R.string.guide_sounds_what, R.array.guide_sounds_steps),
    GuideItem("stop_timeline", "3.96.0", "nearby", R.string.guide_strip_title, R.string.guide_strip_what, R.array.guide_strip_steps),
    GuideItem("map_auto", "3.90.0", "settings/maps", R.string.guide_map_auto_title, R.string.guide_map_auto_what, R.array.guide_map_auto_steps),
    GuideItem("arrive_by", "3.88.0", "trip", R.string.guide_arrive_by_title, R.string.guide_arrive_by_what, R.array.guide_arrive_by_steps),
    GuideItem("trip_steps", "3.84.0", "trip", R.string.guide_trip_steps_title, R.string.guide_trip_steps_what, R.array.guide_trip_steps_steps),
    GuideItem("welcome", "3.79.0", "welcome", R.string.guide_welcome_title, R.string.guide_welcome_what, R.array.guide_welcome_steps),
    GuideItem("report", "3.77.0", "settings/help?focus=report", R.string.guide_report_title, R.string.guide_report_what, R.array.guide_report_steps),
    GuideItem("news_links", "3.76.0", "settings/news", R.string.guide_news_links_title, R.string.guide_news_links_what, R.array.guide_news_links_steps),
    GuideItem("quiet", "3.74.0", "settings/quiet", R.string.guide_quiet_title, R.string.guide_quiet_what, R.array.guide_quiet_steps),
    GuideItem("myplaces", "3.99.0", "favorites", R.string.guide_myplaces_title, R.string.guide_myplaces_what, R.array.guide_myplaces_steps),
    GuideItem("light", "3.67.0", "settings/phone", R.string.guide_light_title, R.string.guide_light_what, R.array.guide_light_steps),
    GuideItem("alert_order", "3.63.0", "alerts", R.string.guide_alert_order_title, R.string.guide_alert_order_what, R.array.guide_alert_order_steps),
    GuideItem("bell", "3.60.0", "lines", R.string.guide_bell_title, R.string.guide_bell_what, R.array.guide_bell_steps),
    GuideItem("start_last", "3.57.0", "settings/timetable", R.string.guide_start_last_title, R.string.guide_start_last_what, R.array.guide_start_last_steps),
    GuideItem("walk_widget", "3.54.0", "", R.string.guide_walk_widget_title, R.string.guide_walk_widget_what, R.array.guide_walk_widget_steps),
    GuideItem("general", "3.53.0", "settings/timetable", R.string.guide_general_title, R.string.guide_general_what, R.array.guide_general_steps),
    GuideItem("a11y", "3.48.0", "settings/accessibility", R.string.guide_a11y_title, R.string.guide_a11y_what, R.array.guide_a11y_steps),
    GuideItem("smart_shortcuts", "3.47.0", "", R.string.guide_smart_shortcuts_title, R.string.guide_smart_shortcuts_what, R.array.guide_smart_shortcuts_steps),
    GuideItem("smart_search", "3.47.0", "lines", R.string.guide_smart_search_title, R.string.guide_smart_search_what, R.array.guide_smart_search_steps),
    GuideItem("offline", "3.32.0", "settings/maps", R.string.guide_offline_title, R.string.guide_offline_what, R.array.guide_offline_steps),
    GuideItem("alerts", "3.16.0", "alerts", R.string.guide_alerts_title, R.string.guide_alerts_what, R.array.guide_alerts_steps),
    GuideItem("search", "3.14.0", "trip", R.string.guide_search_title, R.string.guide_search_what, R.array.guide_search_steps),
    GuideItem("places", "3.12.0", "trip", R.string.guide_places_title, R.string.guide_places_what, R.array.guide_places_steps),
    GuideItem("adapt", "3.12.0", "alerts", R.string.guide_adapt_title, R.string.guide_adapt_what, R.array.guide_adapt_steps),
    GuideItem("settings", "3.8.0", "settings", R.string.guide_settings_title, R.string.guide_settings_what, R.array.guide_settings_steps),
    GuideItem("guide", "3.7.0", "guide", R.string.guide_guide_title, R.string.guide_guide_what, R.array.guide_guide_steps),
    GuideItem("updates", "3.5.0", "settings/updates", R.string.guide_updates_title, R.string.guide_updates_what, R.array.guide_updates_steps),
    GuideItem("riding", "3.4.0", "", R.string.guide_riding_title, R.string.guide_riding_what, R.array.guide_riding_steps),
    GuideItem("pins", "3.3.0", "lines", R.string.guide_pins_title, R.string.guide_pins_what, R.array.guide_pins_steps),
    GuideItem("theme", "3.3.0", "settings/appearance", R.string.guide_theme_title, R.string.guide_theme_what, R.array.guide_theme_steps),
    GuideItem("location", "3.2.0", "nearby", R.string.guide_location_title, R.string.guide_location_what, R.array.guide_location_steps),
    GuideItem("trip", "3.1.0", "trip", R.string.guide_trip_title, R.string.guide_trip_what, R.array.guide_trip_steps),
    GuideItem("reminder", "3.1.0", "lines", R.string.guide_reminder_title, R.string.guide_reminder_what, R.array.guide_reminder_steps),
)

/** Remembers the last version whose news was shown. */
object GuideSeen {
    private const val KEY = "last_version"
    /** The last version without this system that the public had. */
    private const val BEFORE = "3.4.0"

    private fun prefs(context: Context) = context.getSharedPreferences("guide", Context.MODE_PRIVATE)

    /** Features added since the version used before; nothing on a new install. */
    fun unseen(context: Context): List<GuideItem> {
        val last = prefs(context).getString(KEY, null) ?: run {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            if (info.firstInstallTime == info.lastUpdateTime) BuildConfig.VERSION_NAME else BEFORE
        }
        return between(last, BuildConfig.VERSION_NAME)
    }

    internal fun between(last: String, current: String) =
        guide.filter { Updater.compare(it.version, last) > 0 && Updater.compare(it.version, current) <= 0 }
            .filter { com.nisredvoznje.app.BuildConfig.SELF_UPDATE || it.id != "updates" } // no update settings on Play

    fun markSeen(context: Context) = prefs(context).edit { putString(KEY, BuildConfig.VERSION_NAME) }
}

@Composable
private fun Steps(item: GuideItem) {
    Text(stringResource(R.string.guide_how), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
    stringArrayResource(item.steps).forEachIndexed { i, s -> Text("${i + 1}. $s", style = MaterialTheme.typography.bodyMedium) }
}

/** After an update: the new features one by one. */
@Composable
fun WhatsNew(onTry: (String) -> Unit) {
    val context = LocalContext.current
    val offer by Updater.offer.collectAsStateWithLifecycle()
    var open by rememberSaveable { mutableStateOf(true) }
    var index by rememberSaveable { mutableIntStateOf(0) }
    val items = remember { GuideSeen.unseen(context) }
    LaunchedEffect(Unit) { if (items.isEmpty()) GuideSeen.markSeen(context) }
    // One window at a time: an offered update comes first
    if (!open || items.isEmpty() || offer != null) return
    val item = items[index.coerceIn(0, items.lastIndex)]
    fun close() {
        GuideSeen.markSeen(context)
        open = false
    }
    val last = index >= items.lastIndex
    AlertDialog(
        onDismissRequest = { close() },
        title = { Text(stringResource(item.title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    stringResource(R.string.guide_whats_new, index + 1, items.size),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(stringResource(item.what))
                Steps(item)
                if (item.route.isNotEmpty()) {
                    FilledTonalButton(onClick = { close(); onTry(item.route) }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.guide_try))
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { if (last) close() else index++ }) {
                Text(stringResource(if (last) R.string.guide_done else R.string.guide_next))
            }
        },
        dismissButton = if (last) null else ({
            TextButton(onClick = { close() }) { Text(stringResource(R.string.guide_skip)) }
        }),
    )
}

/** Settings: every feature with its steps. */
@Composable
fun GuideScreen(onBack: () -> Unit, onTry: (String) -> Unit) {
    var opened by rememberSaveable { mutableStateOf("") }
    Scaffold(topBar = { AppTopBar(title = stringResource(R.string.guide_title), onBack = onBack) }) { inner ->
        LazyColumn(
            Modifier.fillMaxSize().padding(inner),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(guide.filter { com.nisredvoznje.app.BuildConfig.SELF_UPDATE || it.id != "updates" }, key = { it.id }) { g ->
                val isOpen = opened == g.id
                Card(
                    onClick = { opened = if (isOpen) "" else g.id },
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                ) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(stringResource(g.title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    stringResource(R.string.guide_new_in, g.version),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            Icon(if (isOpen) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null)
                        }
                        Text(stringResource(g.what), style = MaterialTheme.typography.bodyMedium)
                        if (isOpen) {
                            Steps(g)
                            // "Try it" for the guide itself would open this same screen
                            if (g.route.isNotEmpty() && g.route != "guide") {
                                FilledTonalButton(onClick = { onTry(g.route) }) { Text(stringResource(R.string.guide_try)) }
                            }
                        }
                    }
                }
            }
        }
    }
}
