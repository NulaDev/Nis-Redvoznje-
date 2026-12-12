package com.nisredvoznje.app.ui.screens

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nisredvoznje.app.BuildConfig
import com.nisredvoznje.app.R
import com.nisredvoznje.app.data.AppSettings
import com.nisredvoznje.app.data.AppStyle
import com.nisredvoznje.app.data.searchKey
import com.nisredvoznje.app.ui.AppTopBar
import com.nisredvoznje.app.ui.MainViewModel
import com.nisredvoznje.app.ui.theme.appColorScheme

/** [listed] false = opened from another page (Help and about), not a row on the first screen. */
class SettingsPage(val id: String, val icon: ImageVector, val title: Int, val desc: Int, val group: Int, val listed: Boolean = true)

// Two levels: everyday things first (each row shows its current value), then the rest under More
val settingsPages = listOfNotNull(
    SettingsPage("appearance", Icons.Outlined.Palette, R.string.set_look, R.string.set_look_desc, R.string.set_group_everyday),
    SettingsPage("language", Icons.Outlined.Language, R.string.language, R.string.set_language_desc, R.string.set_group_everyday),
    SettingsPage("timetable", Icons.Outlined.CalendarMonth, R.string.set_timetable, R.string.set_timetable_desc, R.string.set_group_everyday),
    // Sound and vibration (id stays "quiet" so old links still open it): quiet hours + every vibration
    SettingsPage("quiet", Icons.AutoMirrored.Outlined.VolumeUp, R.string.set_sound, R.string.set_sound_desc, R.string.set_group_everyday),
    SettingsPage("maps", Icons.Outlined.Map, R.string.set_maps, R.string.set_maps_desc, R.string.set_group_everyday),
    SettingsPage("phone", Icons.Outlined.PhoneAndroid, R.string.set_phone, R.string.set_phone_desc, R.string.set_group_more),
    SettingsPage("help", Icons.AutoMirrored.Outlined.HelpOutline, R.string.set_help, R.string.set_help_desc, R.string.set_group_more),
    SettingsPage("beta", Icons.Outlined.Science, R.string.adv_tab_beta, R.string.set_beta_desc, R.string.set_group_more)
        .takeIf { com.nisredvoznje.app.ui.HAS_MASTER_TOOLS },
    // Opened from Help and about
    SettingsPage("news", Icons.Outlined.Lightbulb, R.string.changelog_title, R.string.set_news_desc, R.string.set_group_more, listed = false),
    SettingsPage("updates", Icons.Outlined.SystemUpdate, R.string.update_settings, R.string.set_updates_desc, R.string.set_group_more, listed = false),
    SettingsPage("sources", Icons.Outlined.Storage, R.string.sources_title, R.string.set_sources_desc, R.string.set_group_more, listed = false),
    SettingsPage("privacy", Icons.Outlined.PrivacyTip, R.string.privacy_title, R.string.privacy_desc, R.string.set_group_more, listed = false),
    SettingsPage("report", Icons.Outlined.BugReport, R.string.report_title, R.string.report_row_desc, R.string.set_group_more, listed = false),
    // Opened from the gold Supporter card in Look
    SettingsPage("supporter", Icons.Outlined.FavoriteBorder, R.string.sup_title, R.string.sup_desc, R.string.set_group_more, listed = false),
    SettingsPage("aboutapp", Icons.Outlined.Info, R.string.pitch_title, R.string.about_row_desc, R.string.set_group_more, listed = false),
)

/** Language: the three choices right on the row (no page of its own). */
@Composable
private fun LanguageRow(p: SettingsPage) {
    val tags = listOf("", "en", "sr")
    val current = remember(androidx.compose.ui.platform.LocalConfiguration.current) {
        androidx.appcompat.app.AppCompatDelegate.getApplicationLocales().toLanguageTags()
    }
    val selected = when { current.startsWith("sr") -> 2; current.startsWith("en") -> 1; else -> 0 }
    Column(Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(p.icon, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(26.dp))
            Spacer(Modifier.width(20.dp))
            Text(stringResource(p.title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        com.nisredvoznje.app.ui.PillToggle(
            options = listOf(R.string.lang_system, R.string.lang_english, R.string.lang_serbian).map { stringResource(it) },
            icons = com.nisredvoznje.app.ui.PillIcons.language,
            short = listOf(null, "EN", "SR"),
            selected = selected,
            onSelect = { i ->
                androidx.appcompat.app.AppCompatDelegate.setApplicationLocales(
                    if (tags[i].isEmpty()) androidx.core.os.LocaleListCompat.getEmptyLocaleList()
                    else androidx.core.os.LocaleListCompat.forLanguageTags(tags[i]),
                )
            },
            pill = MaterialTheme.colorScheme.secondary,
            onPill = MaterialTheme.colorScheme.onSecondary,
            modifier = Modifier.padding(top = 10.dp),
        )
    }
}

/** The value shown under an everyday row ("Dark", "Srpski", "Ready · 17 MB"…); null = its description. */
@Composable
private fun settingValue(id: String, s: AppSettings): String? {
    val ctx = LocalContext.current
    return when (id) {
        "appearance" -> stringResource(
            when (s.themeMode) {
                com.nisredvoznje.app.data.ThemeMode.LIGHT -> R.string.theme_light
                com.nisredvoznje.app.data.ThemeMode.DARK -> R.string.theme_dark
                else -> R.string.theme_system
            },
        )
        "timetable" -> stringResource(
            if (com.nisredvoznje.app.data.SchoolCalendar.isSchoolFree()) R.string.mode_today_break else R.string.mode_today_school,
        )
        "quiet" -> if (s.quietHours) stringResource(
            R.string.quiet_value,
            com.nisredvoznje.app.data.TimeUtils.format(s.quietFrom) + "–" + com.nisredvoznje.app.data.TimeUtils.format(s.quietUntil),
        ) else null
        "maps" -> {
            // Only what is on: the map download choice (Manual / Wi-Fi / Data), then a running download,
            // data saver and an own timetable source if they're on
            LaunchedEffect(Unit) { com.nisredvoznje.app.data.OfflineMap.refresh(ctx) }
            val p by com.nisredvoznje.app.data.OfflineMap.progress.collectAsState()
            val pp = p
            listOfNotNull(
                stringResource(
                    when (com.nisredvoznje.app.data.OfflineMapAuto.mode(ctx)) {
                        com.nisredvoznje.app.data.OfflineMapAuto.WIFI -> R.string.when_short_wifi
                        com.nisredvoznje.app.data.OfflineMapAuto.ANY -> R.string.when_short_any
                        else -> R.string.when_short_off
                    },
                ),
                if (pp != null && pp < 1f) stringResource(R.string.offline_map_downloading, (pp * 100).toInt()) else null,
                if (com.nisredvoznje.app.data.DataSaver.enabled(ctx)) stringResource(R.string.data_saver) else null,
                if (s.customDataUrl.isNotBlank()) stringResource(R.string.maps_on_custom) else null,
            ).joinToString(" · ")
        }
        "help" -> stringResource(R.string.version, BuildConfig.VERSION_NAME)
        else -> null
    }
}

/** Settings: Everyday (with current values) and More, with search. */
@Composable
fun SettingsList(vm: MainViewModel, onBack: () -> Unit, onOpen: (String) -> Unit) {
    val settings by vm.settings.collectAsState()
    var searching by rememberSaveable { mutableStateOf(false) }
    var q by rememberSaveable { mutableStateOf("") }
    val key = q.searchKey()
    Scaffold(
        topBar = {
            AppTopBar(title = stringResource(R.string.settings_title), onBack = onBack, actions = {
                IconButton(onClick = { searching = !searching; q = "" }) {
                    Icon(
                        if (searching) Icons.Rounded.Close else Icons.Rounded.Search,
                        stringResource(if (searching) R.string.close else R.string.set_search),
                    )
                }
            })
        },
    ) { inner ->
        Column(Modifier.fillMaxSize().padding(inner)) {
            if (searching) SearchBarField(
                query = q,
                onQueryChange = { q = it },
                placeholder = stringResource(R.string.set_search),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
            val shown = settingsPages.filter { p ->
                (p.listed || key.isNotEmpty()) &&
                    (key.isEmpty() || key in (stringResource(p.title) + " " + stringResource(p.desc)).searchKey())
            }
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            ) {
                // Updates first: your version, a newer one if there is one, and the button to check / install
                // (not in the Play version: Google Play updates it)
                if (key.isEmpty() && com.nisredvoznje.app.BuildConfig.SELF_UPDATE) item(key = "update") {
                    com.nisredvoznje.app.ui.UpdateSettingsRows(
                        onOpenSettings = { onOpen("updates") },
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    )
                }
                // A smart tip when something needs you (notifications off, battery saver); ✕ hides it for good
                if (key.isEmpty()) item(key = "tip") { SmartTip(vm, settings) }
                shown.groupBy { it.group }.forEach { (group, pages) ->
                    item(key = "g$group") {
                        Text(
                            stringResource(group),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp),
                        )
                    }
                    items(pages, key = { it.id }) { p ->
                        val i = pages.indexOf(p)
                        val big = 24.dp
                        val small = 6.dp
                        val value = settingValue(p.id, settings)
                        Surface(
                            onClick = { if (p.id != "language") onOpen(p.id) },
                            shape = RoundedCornerShape(
                                topStart = if (i == 0) big else small, topEnd = if (i == 0) big else small,
                                bottomStart = if (i == pages.lastIndex) big else small, bottomEnd = if (i == pages.lastIndex) big else small,
                            ),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth().padding(bottom = 3.dp),
                        ) {
                            if (p.id == "language") LanguageRow(p) else
                            Row(Modifier.padding(horizontal = 20.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(p.icon, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(26.dp))
                                Spacer(Modifier.width(20.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(stringResource(p.title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    // Everyday rows: the current value in the accent color; More: what's inside
                                    Text(
                                        value ?: stringResource(p.desc),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (value != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** [label] 0 = the theme's own name (the same in every language). */
private class Look(val style: AppStyle, val dynamic: Boolean, val label: Int)

/** Looks side by side; tap one to use it. */
@Composable
fun ThemeCards(vm: MainViewModel, settings: AppSettings) {
    val context = LocalContext.current
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val looks = remember {
        listOfNotNull(
            Look(AppStyle.MATERIAL, false, R.string.look_default),
            Look(AppStyle.MATERIAL, true, R.string.look_dynamic).takeIf { Build.VERSION.SDK_INT >= 31 },
        ) + AppStyle.entries.filter { it != AppStyle.MATERIAL }
            // The Christmas look is a once-a-year surprise: only in the picker during the season (15 Dec – 15 Jan)
            .filter { it != AppStyle.CHRISTMAS || com.nisredvoznje.app.data.ChristmasSeason.season() != null }
            .map { Look(it, false, if (it == AppStyle.CHRISTMAS) R.string.look_christmas else 0) }
    }
    fun chosen(l: Look) = l.style == com.nisredvoznje.app.ui.Premium.style(settings.style) &&
        (l.style != AppStyle.MATERIAL || l.dynamic == (settings.dynamicColor && Build.VERSION.SDK_INT >= 31))
    LazyRow(
        state = rememberLazyListState(initialFirstVisibleItemIndex = (looks.indexOfFirst(::chosen) - 1).coerceAtLeast(0)),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(looks, key = { it.style.name + it.dynamic }) { l ->
            val colors = remember(l, dark, settings.amoled) { appColorScheme(context, dark, l.dynamic, settings.amoled, l.style) }
            // Default, Dynamic, Niš and Christmas are free; the other looks are in the Supporter pack (🔒)
            val locked = !com.nisredvoznje.app.ui.Premium.unlocked && !com.nisredvoznje.app.ui.Premium.styleFree(l.style)
            val name = if (l.label != 0) stringResource(l.label) else l.style.label
            ThemeCard(if (locked) "$name 🔒" else name, colors, chosen(l)) {
                if (locked) {
                    com.nisredvoznje.app.ui.eggToast(context, context.getString(R.string.sup_locked))
                    return@ThemeCard
                }
                if (l.style == AppStyle.MATERIAL) vm.setDynamicColor(l.dynamic)
                vm.setStyle(l.style)
            }
        }
    }
}

@Composable
private fun ThemeCard(label: String, c: ColorScheme, selected: Boolean, onClick: () -> Unit) {
    Column(
        Modifier.width(112.dp).selectable(selected, role = Role.RadioButton, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val shape = RoundedCornerShape(18.dp)
        // The bottom like the person's own phone: gesture line or ◁ ○ □
        val buttons = com.nisredvoznje.app.ui.usesButtonNav()
        Column(
            Modifier
                .fillMaxWidth()
                .height(if (buttons) 220.dp else 212.dp)
                .border(4.dp, if (selected) c.primary else c.outlineVariant, shape)
                .clip(shape)
                .background(c.background),
        ) {
            // A tiny Lines screen: title + buttons, search, City / Suburban / All, two lines
            Column(Modifier.padding(horizontal = 10.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Bar(c.onBackground, Modifier.width(34.dp).height(11.dp))
                    Spacer(Modifier.weight(1f))
                    if (selected) Icon(Icons.Rounded.CheckCircle, null, tint = c.primary, modifier = Modifier.size(18.dp))
                    else repeat(3) {
                        Spacer(Modifier.width(4.dp))
                        Box(Modifier.size(7.dp).clip(CircleShape).background(c.onSurfaceVariant))
                    }
                }
                Row(
                    Modifier.fillMaxWidth().height(20.dp).border(1.dp, c.outline, CircleShape).clip(CircleShape)
                        .background(c.surfaceContainerHigh).padding(horizontal = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(7.dp).clip(CircleShape).background(c.primary))
                    Spacer(Modifier.width(5.dp))
                    Bar(c.onSurfaceVariant.copy(alpha = 0.6f), Modifier.width(38.dp).height(5.dp))
                }
                // The pill switch as it looks now: the chosen part wide and solid (secondary), the others small icons
                Row(
                    Modifier.fillMaxWidth().height(16.dp).clip(CircleShape).background(c.surfaceContainerHigh).padding(2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier.weight(1.8f).fillMaxHeight().clip(CircleShape).background(c.secondary),
                        contentAlignment = Alignment.Center,
                    ) { Bar(c.onSecondary, Modifier.width(18.dp).height(4.dp)) }
                    repeat(2) {
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            Box(Modifier.size(5.dp).clip(CircleShape).background(c.onSurfaceVariant))
                        }
                    }
                }
                listOf("1", "2").forEach { n ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(11.dp)).background(c.surfaceContainerLow).padding(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier.size(22.dp).clip(RoundedCornerShape(7.dp)).background(c.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) { Text(n, color = c.onPrimaryContainer, fontWeight = FontWeight.Black, fontSize = 11.sp, lineHeight = 12.sp) }
                        Spacer(Modifier.width(6.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Bar(c.onSurface, Modifier.width(44.dp).height(6.dp))
                            Bar(c.primary, Modifier.width(28.dp).height(5.dp))
                        }
                    }
                }
                // The bottom menu: the chosen tab solid (secondary), the other two its icons
                Row(
                    Modifier.fillMaxWidth().height(18.dp).clip(CircleShape).background(c.surfaceContainer).padding(2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        Box(Modifier.size(6.dp).clip(CircleShape).background(c.secondary))
                    }
                    Box(
                        Modifier.weight(1.3f).fillMaxHeight().clip(CircleShape).background(c.secondary),
                        contentAlignment = Alignment.Center,
                    ) { Box(Modifier.size(6.dp).clip(CircleShape).background(c.onSecondary)) }
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        Box(Modifier.size(6.dp).clip(CircleShape).background(c.secondary))
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            com.nisredvoznje.app.ui.MiniNavHint(
                buttons, c.onSurfaceVariant,
                Modifier.align(Alignment.CenterHorizontally).padding(bottom = if (buttons) 4.dp else 5.dp),
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}

@Composable
private fun Bar(color: Color, modifier: Modifier) = Box(modifier.clip(RoundedCornerShape(8.dp)).background(color))

/**
 * One tip at the top of Settings, only when it helps:
 *  - notifications are off → walk alerts and reminders can't reach you (Allow opens Android's page for the app)
 *  - battery saver is on and Light mode is off → turn on Light mode too
 * Checked again every time you come back to the app; ✕ hides that tip for good.
 */
@Composable
private fun SmartTip(vm: MainViewModel, settings: AppSettings) {
    val ctx = LocalContext.current
    var check by remember { mutableStateOf(0) }
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) { check++; onPauseOrDispose { } }
    val sp = remember { com.nisredvoznje.app.data.PinStore.prefs(ctx) }
    var hidden by remember { mutableStateOf(sp.getStringSet(TIPS_HIDDEN, emptySet()).orEmpty().toSet()) }
    val notifOff = remember(check) { !androidx.core.app.NotificationManagerCompat.from(ctx).areNotificationsEnabled() }
    val saver = remember(check) {
        runCatching { ctx.getSystemService(android.os.PowerManager::class.java).isPowerSaveMode }.getOrDefault(false)
    }
    val tip = when {
        notifOff && "notif" !in hidden -> "notif"
        saver && !settings.lightMode && "battery" !in hidden -> "battery"
        else -> null
    }
    androidx.compose.animation.AnimatedVisibility(tip != null) {
        val t = tip ?: return@AnimatedVisibility
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.tertiaryContainer,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        ) {
            Row(Modifier.padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    if (t == "notif") Icons.Outlined.NotificationsOff else Icons.Outlined.BatterySaver,
                    null,
                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                )
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(if (t == "notif") R.string.tip_notif else R.string.tip_battery),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                    )
                    FilledTonalButton(
                        onClick = {
                            if (t == "notif") runCatching {
                                ctx.startActivity(
                                    android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                        .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, ctx.packageName)
                                        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
                                )
                            } else vm.setLightMode(true)
                        },
                        modifier = Modifier.padding(top = 6.dp),
                    ) { Text(stringResource(if (t == "notif") R.string.tip_notif_btn else R.string.tip_battery_btn)) }
                }
                IconButton(onClick = {
                    hidden = hidden + t
                    sp.edit().putStringSet(TIPS_HIDDEN, hidden).apply()
                }) {
                    Icon(Icons.Rounded.Close, stringResource(R.string.close), tint = MaterialTheme.colorScheme.onTertiaryContainer)
                }
            }
        }
    }
}

private const val TIPS_HIDDEN = "settings_tips_hidden"
