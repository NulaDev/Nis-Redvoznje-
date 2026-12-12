package com.nisredvoznje.app.ui.screens

import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.ViewWeek
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.foundation.layout.heightIn
import androidx.compose.animation.togetherWith
import com.nisredvoznje.app.ui.previewEnter
import com.nisredvoznje.app.ui.previewExit
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.WavingHand
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Accessibility
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.NotificationsPaused
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.DirectionsBus
import com.nisredvoznje.app.ui.AppTopBar
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
import android.os.Build
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.LocationCity
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material3.Button
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nisredvoznje.app.R
import com.nisredvoznje.app.data.JgpNisSource
import com.nisredvoznje.app.data.ThemeMode
import com.nisredvoznje.app.ui.MainViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    vm: MainViewModel,
    /** "" = the list of categories, otherwise one of [settingsPages]. */
    page: String = "",
    /** One setting to scroll to and flash ("" = none), see [settingFocus]. */
    focus: String = "",
    onBack: () -> Unit = {},
    onOpenPage: (String) -> Unit = {},
    onOpenGuide: () -> Unit = {},
    onOpenWelcome: () -> Unit = {},
    /** Opens any screen by route (What's new: tap a change). */
    onOpenFeature: (String) -> Unit = {},
) {
    // Old page names (guide, changelog, notifications) → the new pages
    val page = when (page) {
        "general" -> if (focus == "quiet") "quiet" else "timetable"
        "advanced" -> if (focus == "report") "report" else "maps"
        "help" -> if (focus == "report") "report" else "help"
        "about" -> "help"
        // Merged pages (4.28.0): Accessibility is in Look, Your data in Maps and data
        "accessibility" -> "appearance"
        "data" -> "maps"
        else -> page
    }
    if (page.isEmpty()) {
        SettingsList(vm, onBack) { id ->
            when (id) { "guide" -> onOpenGuide(); "welcome" -> onOpenWelcome(); else -> onOpenPage(id) }
        }
        return
    }
    val settings by vm.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    var url by rememberSaveable(settings.customDataUrl) { mutableStateOf(settings.customDataUrl) }

    val version = remember(context) {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "1.0"
    }

    androidx.compose.runtime.CompositionLocalProvider(LocalSettingFocus provides focus) {
    Scaffold(
        topBar = {
            AppTopBar(title = stringResource(settingsPages.firstOrNull { it.id == page }?.title ?: R.string.settings_title), onBack = onBack)
        },
    ) { inner ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(inner)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (page == "appearance") {
            // Look: the Supporter pack on top, then light/dark, colors, text and contrast, motion (all free but the extras)
            com.nisredvoznje.app.ui.SupporterCard(onOpenExtras = { onOpenPage("supporter") })
            SettingsCard(stringResource(R.string.light_dark_title), Icons.Rounded.Contrast) {
                val modes = ThemeMode.entries
                val labels = listOf(R.string.theme_system, R.string.theme_light, R.string.theme_dark)
                com.nisredvoznje.app.ui.PillToggle(
                    options = labels.map { stringResource(it) },
                    selected = modes.indexOf(settings.themeMode).coerceAtLeast(0),
                    onSelect = { vm.setThemeMode(modes[it]) },
                    icons = com.nisredvoznje.app.ui.PillIcons.theme,
                    // Same colour as every other pill switch in Settings
                    pill = MaterialTheme.colorScheme.secondary,
                    onPill = MaterialTheme.colorScheme.onSecondary,
                )
                // Pure black only means something in dark mode: greyed out (and shown off) while the app is light.
                // Your choice is kept and comes back when you switch to dark.
                val darkOn = when (settings.themeMode) {
                    com.nisredvoznje.app.data.ThemeMode.DARK -> true
                    com.nisredvoznje.app.data.ThemeMode.LIGHT -> false
                    com.nisredvoznje.app.data.ThemeMode.SYSTEM -> androidx.compose.foundation.isSystemInDarkTheme()
                }
                SwitchRow(
                    title = stringResource(R.string.amoled),
                    icon = Icons.Rounded.DarkMode,
                    subtitle = stringResource(if (darkOn) R.string.amoled_desc else R.string.amoled_needs_dark),
                    checked = settings.amoled && darkOn,
                    enabled = darkOn,
                    onChange = vm::setAmoled,
                )
            }
            // Easter egg: tap the Colors icon 10 times → a rainbow bus
            SettingsCard(stringResource(R.string.colors_title), Icons.Rounded.Palette, onIconTap = { com.nisredvoznje.app.ui.Eggs.colorsTap() }) {
                ThemeCards(vm, settings)
                // The Christmas look by itself in the Christmas season: a surprise, so the switch only shows
                // during the season (15 Dec – 15 Jan), when the look is on and people may want to turn it off.
                // The Christmas look card above can always be picked by hand.
                if (com.nisredvoznje.app.data.ChristmasSeason.season() != null) SwitchRow(
                    title = stringResource(R.string.xmas_auto),
                    icon = Icons.Rounded.AutoAwesome,
                    subtitle = stringResource(R.string.xmas_auto_desc),
                    checked = settings.autoChristmas,
                    focusKey = "xmas_auto",
                    onChange = vm::setAutoChristmas,
                )
            }

            SettingsCard(stringResource(R.string.text_contrast_title), Icons.Rounded.Accessibility, focusKey = "a11y") {
                Text(stringResource(R.string.a11y_intro), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                // Live preview: a stop like on My stops, drawn with the choices below (changes as you tap)
                A11yPreview(vm)
                // 1. Text size inside the app
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.a11y_text_size), style = MaterialTheme.typography.titleSmall)
                    Text(stringResource(R.string.a11y_text_size_desc), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    val scales = com.nisredvoznje.app.data.A11yPrefs.textScales
                    com.nisredvoznje.app.ui.PillToggle(
                        options = scales.map { "${(it * 100).toInt()}%" },
                        selected = scales.indexOfFirst { kotlin.math.abs(it - settings.textScale) < 0.01f }.coerceAtLeast(0),
                        onSelect = { vm.setTextScale(scales[it]) },
                        pill = MaterialTheme.colorScheme.secondary,
                        onPill = MaterialTheme.colorScheme.onSecondary,
                    )
                }
                // 2. High contrast
                SwitchRow(
                    title = stringResource(R.string.a11y_contrast),
                    icon = Icons.Rounded.Contrast,
                    subtitle = stringResource(R.string.a11y_contrast_desc),
                    checked = settings.highContrast,
                    onChange = vm::setHighContrast,
                )
                // 6. Detailed view (off: My stops shows only the next bus of each line, big)
                SwitchRow(
                    title = stringResource(R.string.a11y_detailed),
                    icon = Icons.Rounded.ViewAgenda,
                    subtitle = stringResource(R.string.a11y_detailed_desc),
                    checked = settings.detailedView,
                    onChange = vm::setDetailedView,
                )
            }
            SettingsCard(stringResource(R.string.motion_title), Icons.Rounded.Animation) {
                // Light mode or the phone's "Remove animations" switch them off: show that, instead of a switch that does nothing
                val sysOff = com.nisredvoznje.app.ui.LocalSystemAnimOff.current
                SwitchRow(
                    title = stringResource(R.string.animations),
                    icon = Icons.Rounded.Animation,
                    subtitle = stringResource(
                        when {
                            settings.lightMode -> R.string.anim_off_light
                            sysOff -> R.string.anim_off_system
                            else -> R.string.animations_desc
                        },
                    ),
                    checked = settings.animations && !settings.lightMode && !sysOff,
                    enabled = !settings.lightMode && !sysOff,
                    onChange = vm::setAnimations,
                )
            }



            }

            // The Supporter pack's extras in one place (opened from the gold card in Look)
            if (page == "supporter") {
            com.nisredvoznje.app.ui.SupporterCard(onOpenExtras = {})
            // App icon: six icons, five of them in the Supporter pack (AppIcons.kt)
            SettingsCard(stringResource(R.string.icon_title), Icons.Rounded.Apps, focusKey = "app_icon") {
                com.nisredvoznje.app.ui.AppIconPicker()
            }

            // Font: each choice as a small card showing a bus row in that font (applied at once)
            SettingsCard(stringResource(R.string.font), Icons.Rounded.TextFields, focusKey = "font") {
                FontPicker()
            }

            SettingsCard(stringResource(R.string.tr_card), Icons.Rounded.Animation, focusKey = "transitions") {
                // Which screen transition to use (only while animations are on)
                // Motion: one preview for both the screen transition (Beta, with animations on) and the bottom tabs
                MotionPicker(
                    transition = com.nisredvoznje.app.ui.TransitionStyle.of(settings.transitionStyle)
                        .takeIf { settings.animations },
                    onTransition = { vm.setTransitionStyle(it.key) },
                    tabStyle = settings.tabStyle,
                    onTabStyle = vm::setTabStyle,
                )
            }
            // Beta and Preview: see the app as someone who hasn't bought the pack
            if (com.nisredvoznje.app.ui.HAS_MASTER_TOOLS) SettingsCard(stringResource(R.string.sup_test_card), Icons.Rounded.Science) {
                val supCtx = LocalContext.current
                SwitchRow(
                    title = stringResource(R.string.sup_test),
                    icon = Icons.Rounded.Lock,
                    subtitle = stringResource(R.string.sup_test_desc),
                    checked = com.nisredvoznje.app.ui.Premium.testLocked,
                    onChange = { com.nisredvoznje.app.ui.Premium.setTestLocked(supCtx, it) },
                )
            }
            }

            if (page == "quiet") {
            // Quiet hours: notifications without sound at night (walk alerts still ring)
            SettingsCard(stringResource(R.string.quiet_title_card), Icons.Rounded.NotificationsPaused) {
                SwitchRow(
                    title = stringResource(R.string.quiet_hours),
                    icon = Icons.Rounded.Bedtime,
                    subtitle = stringResource(R.string.quiet_hours_desc),
                    checked = settings.quietHours,
                    focusKey = "quiet",
                    onChange = vm::setQuietHours,
                )
                if (settings.quietHours) {
                    var editing by remember { mutableIntStateOf(0) } // 0 = none, 1 = from, 2 = until
                    Row(Modifier.fillMaxWidth().padding(start = 40.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        listOf(
                            Triple(1, R.string.quiet_from, settings.quietFrom),
                            Triple(2, R.string.quiet_until, settings.quietUntil),
                        ).forEach { (which, label, min) ->
                            OutlinedButton(onClick = { editing = which }, modifier = Modifier.weight(1f)) {
                                Text(stringResource(label) + "  " + com.nisredvoznje.app.data.TimeUtils.format(min))
                            }
                        }
                    }
                    Text(
                        stringResource(R.string.quiet_walk_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.padding(start = 40.dp),
                    )
                    if (editing != 0) {
                        com.nisredvoznje.app.ui.TimeWheelDialog(
                            initial = if (editing == 1) settings.quietFrom else settings.quietUntil,
                            onPick = { m -> if (editing == 1) vm.setQuietFrom(m) else vm.setQuietUntil(m); editing = 0 },
                            onDismiss = { editing = 0 },
                        )
                    }
                }
                // The phone's own Do Not Disturb already silences the app; say so (and when it is on right now)
                val dndOn = remember { com.nisredvoznje.app.data.QuietHours.phoneDnd(context) }
                Text(
                    stringResource(if (dndOn) R.string.quiet_dnd_now else R.string.quiet_dnd_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 40.dp),
                )
            }
            // Notification sounds: a row per kind of notice; tap it to pick its sound and vibration (▶ to try)
            SettingsCard(stringResource(R.string.sounds_card), Icons.Rounded.NotificationsActive, focusKey = "app_sounds") {
                SoundRows()
                Text(
                    stringResource(R.string.sounds_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 40.dp),
                )
            }
            // Vibration, all in one place (before: taps under Phone and battery, walk alerts under Accessibility)
            SettingsCard(stringResource(R.string.set_vibration_card), Icons.Rounded.Vibration) {
                SwitchRow(
                    title = stringResource(R.string.gen_haptics),
                    icon = Icons.Rounded.TouchApp,
                    subtitle = stringResource(R.string.gen_haptics_desc),
                    checked = settings.haptics,
                    onChange = vm::setHaptics,
                )
                // Stronger walk-alert vibration, with a button to feel it
                SwitchRow(
                    title = stringResource(R.string.a11y_vibration),
                    icon = Icons.Rounded.Vibration,
                    subtitle = stringResource(R.string.a11y_vibration_desc),
                    checked = settings.strongVibration,
                    focusKey = "strong_vibration",
                    onChange = vm::setStrongVibration,
                )
                OutlinedButton(onClick = { com.nisredvoznje.app.reminder.WalkAlerts.vibrateStrong(context) }) {
                    Text(stringResource(R.string.a11y_vibration_try))
                }
            }
            }
            // Accessibility: its own page (More → Accessibility)
            if (page == "timetable") {
            // Lines first: which tab opens, city lines only, recent searches; then the timetable choices
            SettingsCard(stringResource(R.string.tab_lines), Icons.Rounded.DirectionsBus) {
                // 2. Which tab opens first
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.gen_start), style = MaterialTheme.typography.titleSmall)
                    Text(stringResource(R.string.gen_start_desc), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    val starts = listOf("auto", "lines", "favorites", "nearby", "last")
                    com.nisredvoznje.app.ui.PillToggle(
                        options = listOf(R.string.gen_start_auto, R.string.tab_lines, R.string.tab_favorites, R.string.tab_nearby, R.string.gen_start_last)
                            .map { stringResource(it) },
                        icons = listOf(Icons.Rounded.AutoAwesome, Icons.Rounded.DirectionsBus, Icons.Rounded.Star, Icons.Rounded.Place, Icons.Rounded.History),
                        selected = starts.indexOf(settings.startScreen).coerceAtLeast(0),
                        onSelect = { vm.setStartScreen(starts[it]) },
                        pill = MaterialTheme.colorScheme.secondary,
                        onPill = MaterialTheme.colorScheme.onSecondary,
                    )
                }
                // 3. City lines only
                SwitchRow(
                    title = stringResource(R.string.gen_hide_suburban),
                    icon = Icons.Rounded.LocationCity,
                    subtitle = stringResource(R.string.gen_hide_suburban_desc),
                    checked = settings.hideSuburban,
                    onChange = vm::setHideSuburban,
                )
                // Back on Lines: "Exit the app?" (turned off by "Don't show this again" in that dialog)
                SwitchRow(
                    title = stringResource(R.string.gen_confirm_exit),
                    icon = Icons.AutoMirrored.Rounded.Logout,
                    subtitle = stringResource(R.string.gen_confirm_exit_desc),
                    checked = settings.confirmExit,
                    onChange = vm::setConfirmExit,
                )
                // 8. Forget recent searches
                var searches by remember { mutableIntStateOf(com.nisredvoznje.app.data.RecentSearches.count(context)) }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.History, null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.secondary)
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(stringResource(R.string.gen_search_history), style = MaterialTheme.typography.titleSmall)
                        Text(
                            if (searches == 0) stringResource(R.string.gen_search_history_empty)
                            else androidx.compose.ui.res.pluralStringResource(R.plurals.gen_search_history_count, searches, searches),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    OutlinedButton(
                        enabled = searches > 0,
                        onClick = { com.nisredvoznje.app.data.RecentSearches.clear(context); searches = 0 },
                    ) { Text(stringResource(R.string.gen_clear)) }
                }
            }
            // Weekday timetable (Zimski / Letnji): a countdown to the next change, three big buttons, all periods folded
            SettingsCard(stringResource(R.string.weekday_timetable), Icons.Rounded.CalendarMonth) {
                com.nisredvoznje.app.ui.TimetableTiles(vm)
            }
            // What line timetables show
            SettingsCard(stringResource(R.string.tt_view), Icons.Rounded.Schedule) {
                SwitchRow(
                    title = stringResource(R.string.tt_hide_night),
                    icon = Icons.Rounded.Bedtime,
                    subtitle = stringResource(R.string.tt_hide_night_desc),
                    checked = settings.hideNight,
                    focusKey = "hide_night",
                    onChange = vm::setHideNight,
                )
                SwitchRow(
                    title = stringResource(R.string.tt_show_missed),
                    icon = Icons.Rounded.History,
                    subtitle = stringResource(R.string.tt_show_missed_desc),
                    checked = settings.showMissed,
                    focusKey = "show_missed",
                    onChange = vm::setShowMissed,
                )
            }

            }
            if (page == "updates") {
            SettingsCard(stringResource(R.string.update_settings), Icons.Rounded.SystemUpdate) {
                if (com.nisredvoznje.app.ui.HAS_CHANNEL_PANEL) {
                    // Master: the path GitHub → this phone → everyone, Make public, check, token; the switch last
                    com.nisredvoznje.app.ui.ChannelPanel { com.nisredvoznje.app.ui.UpdateRingPill() }
                    com.nisredvoznje.app.ui.UpdateAutoSwitch()
                } else {
                    // Public app: the big ring first, the switch under it
                    com.nisredvoznje.app.ui.UpdateRingPill()
                    com.nisredvoznje.app.ui.UpdateAutoSwitch()
                }
            }

            }
            if (page == "news") {
            // What's new: a filter, then every version's changes as tiles (the guide is its own row in Settings)
            com.nisredvoznje.app.ui.ChangelogFeed(onOpen = onOpenFeature)

            }
            if (page == "privacy") {
            // The privacy policy, in the app (Google Play asks for it here too; the same text as the web page)
            SettingsCard(stringResource(R.string.privacy_title), Icons.Rounded.PrivacyTip) {
                Text(stringResource(R.string.privacy_body), style = MaterialTheme.typography.bodyMedium)
                if (com.nisredvoznje.app.ui.PRIVACY_URL.isNotEmpty()) {
                    val uri = androidx.compose.ui.platform.LocalUriHandler.current
                    OutlinedButton(onClick = { runCatching { uri.openUri(com.nisredvoznje.app.ui.PRIVACY_URL) } }) {
                        Text(stringResource(R.string.privacy_online))
                    }
                }
            }
            }
            if (page == "sources") {
            // Where every piece of data comes from (tap to open)
            SettingsCard(stringResource(R.string.sources_title), Icons.Rounded.Storage) {
                listOf(
                    Triple(R.string.src_timetable, R.string.src_timetable_desc, "https://jgpnis.rs/red-voznje/"),
                    Triple(R.string.src_gtfs, R.string.src_gtfs_desc, "https://data.gov.rs/sr/datasets/gtfs-nish/"),
                    Triple(R.string.src_school, R.string.src_school_desc, "https://prosveta.gov.rs"),
                    Triple(R.string.src_holidays, R.string.src_holidays_desc, "https://www.paragraf.rs/propisi/zakon_o_drzavnim_i_drugim_praznicima_u_republici_srbiji.html"),
                    Triple(R.string.src_map, R.string.src_map_desc, "https://www.openstreetmap.org/copyright"),
                    Triple(R.string.src_tiles, R.string.src_tiles_desc, "https://openfreemap.org"),
                    Triple(R.string.src_walk, R.string.src_walk_desc, "https://routing.openstreetmap.de"),
                    Triple(R.string.src_suburban, R.string.src_suburban_desc, "https://gitlab.com/vekejsn/gtfs-generators"),
                ).forEach { (title, desc, link) ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { uriHandler.openUri(link) }
                            .padding(vertical = 6.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                stringResource(desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(
                            Icons.AutoMirrored.Rounded.OpenInNew,
                            null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                }
            }

            }
            val ctx = LocalContext.current
            // Beta only: the tools for testing (pretend date, fake location, smoothness, logs…)
            if (page == "beta") {
            com.nisredvoznje.app.ui.TestModeBanner()
            if (com.nisredvoznje.app.ui.HAS_MASTER_TOOLS) com.nisredvoznje.app.ui.MasterTools()
            }
            // Phone and battery: Android's battery rules, widgets and Light mode
            if (page == "phone") {
            com.nisredvoznje.app.ui.BatteryAlertCard() // Android may delay walk alerts
            SettingsCard(stringResource(R.string.battery_widgets_card), Icons.Rounded.BatteryChargingFull) {
                // Widget refresh: the choice only matters while a widget is on the home screen
                var minutes by remember { mutableStateOf(com.nisredvoznje.app.data.BatteryPrefs.widgetMinutes(ctx)) }
                val hasWidgets = remember { com.nisredvoznje.app.widget.WidgetRefreshWorker.hasWidgets(ctx) }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.widget_refresh), style = MaterialTheme.typography.titleSmall)
                    Text(
                        if (hasWidgets) stringResource(R.string.widget_refresh_desc, minutes) else stringResource(R.string.widget_refresh_none),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (hasWidgets) {
                        val choices = com.nisredvoznje.app.data.BatteryPrefs.widgetChoices
                        com.nisredvoznje.app.ui.PillToggle(
                            options = choices.map { stringResource(R.string.min_short, it) },
                            selected = choices.indexOf(minutes).coerceAtLeast(0),
                            onSelect = {
                                minutes = choices[it]
                                com.nisredvoznje.app.data.BatteryPrefs.setWidgetMinutes(ctx, choices[it])
                                com.nisredvoznje.app.widget.WidgetRefreshWorker.schedule(ctx, changed = true)
                            },
                            pill = MaterialTheme.colorScheme.secondary,
                            onPill = MaterialTheme.colorScheme.onSecondary,
                        )
                    }
                }
                com.nisredvoznje.app.ui.BatteryCheckRow() // a quiet ✓ when all is fine
            }

            SettingsCard(stringResource(R.string.light_card), Icons.Rounded.Speed) {
                // Light mode for older phones (on by itself on a weak phone)
                // While battery saver turned it on by itself, the switch shows on and waits (it turns off with saver)
                val bySaver = !settings.lightManual && settings.lightAuto && settings.batterySaver
                SwitchRow(
                    title = stringResource(R.string.gen_light),
                    icon = Icons.Rounded.Speed,
                    subtitle = stringResource(if (bySaver) R.string.gen_light_by_saver else R.string.gen_light_desc),
                    checked = settings.lightMode,
                    enabled = !bySaver,
                    onChange = vm::setLightMode,
                )
                SwitchRow(
                    title = stringResource(R.string.gen_light_auto),
                    icon = Icons.Rounded.BatterySaver,
                    subtitle = stringResource(R.string.gen_light_auto_desc),
                    checked = settings.lightAuto,
                    onChange = vm::setLightAuto,
                )
            }
            }
            // Map and data: first a big answer to "does my map work without internet?", then when it downloads,
            // then data (data saver, cache) and, last, the timetable source for experts
            if (page == "maps") {
            var mapMode by remember { mutableStateOf(com.nisredvoznje.app.data.OfflineMapAuto.mode(ctx)) }
            com.nisredvoznje.app.ui.OfflineMapHero(onDeleted = { mapMode = com.nisredvoznje.app.data.OfflineMapAuto.OFF })
            SettingsCard(stringResource(R.string.when_title), Icons.Rounded.Download) {
                com.nisredvoznje.app.ui.OfflineMapWhen(mapMode) { mapMode = it }
            }
            SettingsCard(stringResource(R.string.map_card), Icons.Rounded.Map) {
                // Precise location on maps
                var precise by remember { mutableStateOf(com.nisredvoznje.app.data.BatteryPrefs.preciseLocation(ctx)) }
                SwitchRow(
                    title = stringResource(R.string.precise_location),
                    icon = Icons.Rounded.MyLocation,
                    subtitle = stringResource(if (precise) R.string.precise_location_on else R.string.precise_location_off),
                    checked = precise,
                    onChange = {
                        precise = it
                        com.nisredvoznje.app.data.BatteryPrefs.setPreciseLocation(ctx, it)
                    },
                )
            }
            // Backup and reset (was its own page "Your data")
            SettingsCard(stringResource(R.string.your_data), Icons.Rounded.Folder, focusKey = "your_data") {
                com.nisredvoznje.app.ui.YourDataTools()
            }
            SettingsCard(stringResource(R.string.set_data_card), Icons.Rounded.Storage) {
                com.nisredvoznje.app.ui.DataSaverRow()
                // Cache: how much is saved, and a clear button (says so after clearing)
                var cleared by remember { mutableIntStateOf(0) }
                val cacheBytes = remember(cleared) {
                    ctx.filesDir.listFiles { f -> f.name.endsWith(".json") }?.sumOf { it.length() } ?: 0L
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(stringResource(R.string.cache_title), style = MaterialTheme.typography.titleSmall)
                        Text(
                            if (cleared > 0) stringResource(R.string.cache_cleared)
                            else stringResource(R.string.cache_size, android.text.format.Formatter.formatShortFileSize(ctx, cacheBytes)),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    OutlinedButton(onClick = { vm.clearCacheAndRefresh(); cleared++ }) { Text(stringResource(R.string.delete)) }
                }
            }

            }
            // Help and about (option B): the app card on top (opens About this app), Help rows, then Legal
            if (page == "help") {
            // App card: icon, name, version. Tap = About this app. Secret: tap the little bus 7 times
            TileGroup {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).clickable { onOpenPage("aboutapp") }
                        .padding(horizontal = 16.dp, vertical = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier.size(56.dp).clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.tertiaryContainer)
                            .clickable(
                                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                                indication = null,
                            ) { com.nisredvoznje.app.ui.SecretBus.tap() },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.DirectionsBus, null, Modifier.size(32.dp), tint = MaterialTheme.colorScheme.onTertiaryContainer)
                    }
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(
                            stringResource(R.string.version, version) + " · jgpnis.rs",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            // Easter egg hunt: shows once you've found the first secret (never which ones are left)
            com.nisredvoznje.app.ui.Hunt.init(LocalContext.current)
            val eggsFound = com.nisredvoznje.app.ui.Hunt.count
            if (eggsFound > 0) TileGroup {
                val all = com.nisredvoznje.app.ui.Hunt.ALL.size
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("🥚", fontSize = 26.sp)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.hunt_title, eggsFound, all), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            stringResource(if (eggsFound >= all) R.string.hunt_done else R.string.hunt_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(6.dp))
                        androidx.compose.material3.LinearProgressIndicator(
                            progress = { eggsFound / all.toFloat() },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
            SettingsCard(stringResource(R.string.set_help_card), Icons.AutoMirrored.Rounded.HelpOutline) {
                HelpRow(Icons.Rounded.MenuBook, stringResource(R.string.guide_open), stringResource(R.string.set_guide_desc)) { onOpenGuide() }
                HelpRow(Icons.Rounded.WavingHand, stringResource(R.string.welcome_again), stringResource(R.string.set_welcome_desc)) { onOpenWelcome() }
                HelpRow(Icons.Rounded.Lightbulb, stringResource(R.string.changelog_title), stringResource(R.string.set_news_desc)) { onOpenPage("news") }
                HelpRow(Icons.Rounded.BugReport, stringResource(R.string.report_title), stringResource(R.string.report_row_desc)) { onOpenPage("report") }
            }
            SettingsCard(stringResource(R.string.legal_title), Icons.Rounded.Gavel) {
                HelpRow(Icons.Rounded.Storage, stringResource(R.string.sources_title), stringResource(R.string.set_sources_desc)) { onOpenPage("sources") }
                HelpRow(Icons.Rounded.PrivacyTip, stringResource(R.string.privacy_title), stringResource(R.string.privacy_desc)) { onOpenPage("privacy") }
            }
            }
            // Report a problem: its own page, opened from Help and about
            if (page == "report") {
            // Report a problem by email (in Beta too, next to its own Send log on the Beta tab)
            run {
                SettingsCard(stringResource(R.string.report_title), Icons.Rounded.BugReport, focusKey = "report") {
                    val crashed = remember { com.nisredvoznje.app.data.CrashLog.read(ctx) != null }
                    Text(
                        stringResource(if (crashed) R.string.report_desc_crash else R.string.report_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (crashed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    val scope = rememberCoroutineScope()
                    // Email the developer (address filled in), or share it another way (Viber, WhatsApp …)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { scope.launch { com.nisredvoznje.app.ui.shareProblemReport(ctx, byEmail = true) } },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Rounded.Email, null, Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.report_button))
                        }
                        OutlinedButton(
                            onClick = { scope.launch { com.nisredvoznje.app.ui.shareProblemReport(ctx, byEmail = false) } },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Rounded.Share, null, Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.report_share_other))
                        }
                        Text(
                            stringResource(R.string.report_email_line, com.nisredvoznje.app.ui.DEV_EMAIL),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.align(Alignment.CenterHorizontally),
                        )
                    }
                }
            }
            }
            // About this app: what it does + share (not in Play) + About, opened from the app card
            if (page == "aboutapp") {
            // About this app: what it does, in a few lines (also for showing it to the city's bus company)
            // Secret: tap this little bus 7 times and a bus drives across the screen, honking
            SettingsCard(stringResource(R.string.pitch_title), Icons.Rounded.DirectionsBus) {
                Text(stringResource(R.string.pitch_intro), style = MaterialTheme.typography.bodyLarge)
                listOf(
                    Icons.Rounded.DirectionsBus to R.string.pitch_lines,
                    Icons.Rounded.Star to R.string.pitch_stops,
                    Icons.Rounded.Map to R.string.pitch_map,
                    Icons.Rounded.NotificationsActive to R.string.pitch_alerts,
                    Icons.Rounded.Route to R.string.pitch_trip,
                    Icons.Rounded.CloudOff to R.string.pitch_offline,
                    Icons.Rounded.Accessibility to R.string.pitch_access,
                ).forEach { (icon, text) ->
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 2.dp).size(22.dp))
                        Spacer(Modifier.width(14.dp))
                        Text(stringResource(text), style = MaterialTheme.typography.bodyMedium)
                    }
                }
                // Two ways to share: the link (any app), or a QR code for a friend standing next to you.
                // Not in the Play version: the link points to the GitHub download, Play has its own share.
                if (com.nisredvoznje.app.BuildConfig.SHARE_APP) {
                var showQr by rememberSaveable { mutableStateOf(false) }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            val send = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain")
                                .putExtra(android.content.Intent.EXTRA_TEXT, context.getString(R.string.pitch_share_text, PUBLIC_DOWNLOAD))
                            runCatching { context.startActivity(android.content.Intent.createChooser(send, null)) }
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Rounded.Share, null, Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.pitch_share_link), maxLines = 1)
                    }
                    androidx.compose.material3.FilledTonalButton(
                        onClick = { showQr = true },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Rounded.QrCode2, null, Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.pitch_qr), maxLines = 1)
                    }
                }
                if (showQr) com.nisredvoznje.app.ui.ShareQrSheet(PUBLIC_DOWNLOAD) { showQr = false }
                }
            }
            // About
            SettingsCard(stringResource(R.string.about), Icons.Rounded.Info) {
                Text(stringResource(R.string.about_body), style = MaterialTheme.typography.bodyMedium)
                // Easter egg: tap the version 7 times for the bus game
                Text(
                    stringResource(R.string.version, version),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.clickable(
                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                        indication = null,
                    ) { com.nisredvoznje.app.ui.Eggs.versionTap() },
                )
                TextButton(onClick = { uriHandler.openUri(JgpNisSource.TIMETABLE_URL) }) {
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, null)
                    Spacer(Modifier.width(8.dp))
                    Text("jgpnis.rs")
                }
            }
            // Who makes the app, and where to send ideas and problems (hidden for now: SHOW_AUTHOR)
            if (SHOW_AUTHOR) SettingsCard(stringResource(R.string.about_developer), Icons.Rounded.Person) {
                Text(stringResource(R.string.about_made_by), style = MaterialTheme.typography.bodyMedium)
                val report = remember(version) {
                    android.net.Uri.parse("$GITHUB_REPO/issues/new").buildUpon()
                        .appendQueryParameter(
                            "body",
                            "${context.getString(R.string.version, version)} · Android ${android.os.Build.VERSION.RELEASE} · " +
                                "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}\n\n",
                        )
                        .build().toString()
                }
                Column {
                    AboutLink(Icons.Rounded.BugReport, stringResource(R.string.about_report), stringResource(R.string.about_report_note)) {
                        uriHandler.openUri(report)
                    }
                    AboutLink(Icons.Rounded.Person, stringResource(R.string.about_github), GITHUB_PROFILE.removePrefix("https://")) {
                        uriHandler.openUri(GITHUB_PROFILE)
                    }
                    AboutLink(Icons.Rounded.Code, stringResource(R.string.about_source), GITHUB_REPO.removePrefix("https://")) {
                        uriHandler.openUri(GITHUB_REPO)
                    }
                }
            }
            } // end of About this app
            // For experts, last on Offline map and data: where the timetables come from (before: under Help)
            if (page == "maps" && com.nisredvoznje.app.ui.HAS_MASTER_TOOLS) {
            // For experts (Beta only: a wrong link here breaks the timetables): folded rows, one open at a time
            SettingsCard(stringResource(R.string.adv_connections), Icons.Rounded.Link) {
                var opened by rememberSaveable { mutableStateOf("") }
                fun toggle(id: String) { opened = if (opened == id) "" else id }
                // (Live bus data: no key field until it's decided how live data will work; LiveBus.kt stays ready)
                // Timetable source: the link field, and a way back to jgpnis.rs
                com.nisredvoznje.app.ui.FoldRow(
                    stringResource(R.string.data_source),
                    settings.customDataUrl.ifBlank { stringResource(R.string.source_default) },
                    open = opened == "source",
                ) { toggle("source") }
                androidx.compose.animation.AnimatedVisibility(opened == "source") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(stringResource(R.string.data_source_desc), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        OutlinedTextField(
                            value = url,
                            onValueChange = { url = it },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = RoundedCornerShape(20.dp),
                            label = { Text(stringResource(R.string.custom_url)) },
                            placeholder = { Text("https://…/timetable.json") },
                        )
                        Button(onClick = { vm.setCustomUrl(url); opened = "" }, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.save_refresh))
                        }
                        if (settings.customDataUrl.isNotBlank()) OutlinedButton(
                            onClick = { url = ""; vm.setCustomUrl(""); opened = "" },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text(stringResource(R.string.source_back_default)) }
                    }
                }
            }

            }
        }
    }
    } // LocalSettingFocus
}

/** The first city lines exactly as on Lines (live next buses), so text size and contrast can be seen at once. */
@Composable
private fun A11yPreview(vm: MainViewModel) {
    val state by vm.lines.collectAsStateWithLifecycle()
    val lineColors by vm.lineColors.collectAsStateWithLifecycle()
    val now by com.nisredvoznje.app.ui.rememberNowMinutes()
    val countdown = lineCountdown(now)
    val sample = (state as? com.nisredvoznje.app.ui.UiState.Ready)?.data
        ?.filter { it.group == com.nisredvoznje.app.data.LineGroup.CITY }?.take(2).orEmpty()
    if (sample.isEmpty()) return
    Text(stringResource(R.string.a11y_preview), style = MaterialTheme.typography.titleSmall)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        sample.forEach { line ->
            com.nisredvoznje.app.ui.LineCard(
                line = line,
                isFavorite = false,
                onClick = {},
                subtitle = countdown(line),
                badgeColor = com.nisredvoznje.app.data.LineColors.of(lineColors[line.id]),
            )
        }
    }
}

/** The "Autor" section in About is hidden for now; set to true to bring it back. */
private const val SHOW_AUTHOR = false

private const val GITHUB_PROFILE = "https://github.com/NulaDev"
/** The public app's newest release (download page for friends). */
private const val PUBLIC_DOWNLOAD = "https://github.com/NulaDev/Nis-Redvoznje-/releases/latest"
private const val GITHUB_REPO = "https://github.com/NulaDev/Nis-Redvoznje-"

/** A row that opens a web page: icon, title, small text under it. */
@Composable
private fun AboutLink(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, sub: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).clickable(onClick = onClick).padding(vertical = 12.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** A section: small colored title, then its settings as rounded tiles stuck together. */
@Composable
private fun SettingsCard(
    title: String,
    icon: ImageVector? = null,
    focusKey: String? = null,
    /** A quiet tap on the small icon (no ripple): used by a secret. */
    onIconTap: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Column(
        Modifier.fillMaxWidth().settingFocus(focusKey).padding(top = 4.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(Modifier.padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(
                    icon, null,
                    Modifier.size(18.dp).then(
                        if (onIconTap == null) Modifier
                        else Modifier.clickable(
                            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                            indication = null,
                            onClick = onIconTap,
                        ),
                    ),
                    tint = MaterialTheme.colorScheme.tertiary,
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.tertiary,
            )
        }
        TileGroup(content)
    }
}

/**
 * Every child is its own tile: big round corners on the group's top and bottom, small ones between,
 * a thin gap of page color between tiles (like Android's own settings).
 */
@Composable
internal fun TileGroup(content: @Composable () -> Unit) {
    val tile = MaterialTheme.colorScheme.surfaceContainer
    var tiles by remember { mutableStateOf(emptyList<androidx.compose.ui.geometry.Rect>()) }
    androidx.compose.ui.layout.Layout(
        content,
        Modifier.fillMaxWidth().drawBehind {
            val big = androidx.compose.ui.geometry.CornerRadius(24.dp.toPx())
            val small = androidx.compose.ui.geometry.CornerRadius(6.dp.toPx())
            tiles.forEachIndexed { i, r ->
                val top = if (i == 0) big else small
                val bottom = if (i == tiles.lastIndex) big else small
                drawPath(
                    androidx.compose.ui.graphics.Path().apply {
                        addRoundRect(androidx.compose.ui.geometry.RoundRect(r, top, top, bottom, bottom))
                    },
                    tile,
                )
            }
        },
    ) { measurables, c ->
        val padH = 16.dp.roundToPx()
        val padV = 14.dp.roundToPx()
        val gap = 3.dp.roundToPx()
        val w = c.maxWidth
        val inner = androidx.compose.ui.unit.Constraints(maxWidth = (w - 2 * padH).coerceAtLeast(0))
        val placeables = measurables.map { it.measure(inner) }
        // Hidden parts (folded away) take no tile
        val shown = placeables.filter { it.height > 0 }
        var y = 0
        val tops = ArrayList<Int>(shown.size)
        val rects = ArrayList<androidx.compose.ui.geometry.Rect>(shown.size)
        shown.forEach { p ->
            tops += y
            rects += androidx.compose.ui.geometry.Rect(0f, y.toFloat(), w.toFloat(), (y + p.height + 2 * padV).toFloat())
            y += p.height + 2 * padV + gap
        }
        if (rects != tiles) tiles = rects
        layout(w, (y - gap).coerceAtLeast(0)) {
            shown.forEachIndexed { i, p -> p.place(padH, tops[i] + padV) }
            placeables.filter { it.height == 0 }.forEach { it.place(0, 0) }
        }
    }
}

@Composable
private fun SwitchRow(
    title: String, subtitle: String, checked: Boolean, icon: ImageVector? = null,
    /** false = greyed out (the subtitle says why). */
    enabled: Boolean = true,
    /** Name for What's new links ("settings/timetable?focus=hide_night"). */
    focusKey: String? = null,
    onChange: (Boolean) -> Unit,
) {
    Row(Modifier.settingFocus(focusKey), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.secondary) // menu icons: same colour as the pills
            Spacer(Modifier.width(16.dp))
        }
        Column(Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = onChange, enabled = enabled)
    }
}


/** The setting a What's new link points to ("" = none). */
internal val LocalSettingFocus = androidx.compose.runtime.staticCompositionLocalOf { "" }

/**
 * If [key] is the setting a What's new link asked for: scroll it into view and flash it three times
 * so it is easy to find. Does nothing otherwise.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun Modifier.settingFocus(key: String?): Modifier {
    val hit = key != null && LocalSettingFocus.current == key
    val requester = remember { androidx.compose.foundation.relocation.BringIntoViewRequester() }
    val flash = remember { androidx.compose.animation.core.Animatable(0f) }
    var done by rememberSaveable { mutableStateOf(false) } // not again after turning the phone
    LaunchedEffect(hit) {
        if (!hit || done) return@LaunchedEffect
        done = true
        kotlinx.coroutines.delay(350) // let the page lay out first
        requester.bringIntoView()
        repeat(3) {
            flash.animateTo(1f, androidx.compose.animation.core.tween(220))
            flash.animateTo(0f, androidx.compose.animation.core.tween(380))
        }
    }
    if (!hit) return this
    val color = MaterialTheme.colorScheme.primary
    return this
        .bringIntoViewRequester(requester)
        .drawBehind {
            drawRoundRect(
                color.copy(alpha = 0.28f * flash.value),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(16.dp.toPx()),
            )
        }
}


/**
 * Motion: one little phone shows both choices: a screen opens and closes with the chosen transition, then its
 * bottom menu switches tabs in the chosen tab style. Under it the two pill switches, each with a short label.
 * [transition] is null where the transition can't be picked (public app, or animations off): then only the tabs.
 */
@Composable
private fun MotionPicker(
    transition: com.nisredvoznje.app.ui.TransitionStyle?,
    onTransition: (com.nisredvoznje.app.ui.TransitionStyle) -> Unit,
    tabStyle: String,
    onTabStyle: (String) -> Unit,
) {
    val styles = com.nisredvoznje.app.ui.TransitionStyle.entries
    val tabStyles = listOf("grow", "side", "slide")
    val label = MaterialTheme.typography.labelLarge
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        TransitionPreview(transition, tabStyle, Modifier.align(Alignment.CenterHorizontally))
        if (transition != null) {
            Text(stringResource(R.string.tr_title), style = label, color = muted, modifier = Modifier.padding(start = 4.dp, top = 4.dp))
            // Bounce is free; the other styles are premium (🔒 in the Play app until it can be bought)
            val pickCtx = LocalContext.current
            fun locked(t: com.nisredvoznje.app.ui.TransitionStyle) =
                t != com.nisredvoznje.app.ui.TransitionStyle.SPRING && !com.nisredvoznje.app.ui.Premium.unlocked
            com.nisredvoznje.app.ui.PillToggle(
                options = styles.map { stringResource(it.short) + if (locked(it)) " 🔒" else "" },
                selected = styles.indexOf(transition),
                onSelect = {
                    if (locked(styles[it])) com.nisredvoznje.app.ui.eggToast(pickCtx, pickCtx.getString(R.string.sup_locked))
                    else onTransition(styles[it])
                },
                icons = com.nisredvoznje.app.ui.PillIcons.transitions,
                pill = MaterialTheme.colorScheme.secondary,
                onPill = MaterialTheme.colorScheme.onSecondary,
            )
            Text(stringResource(transition.desc), style = MaterialTheme.typography.bodySmall, color = muted, modifier = Modifier.padding(horizontal = 4.dp))
        }
    }
}

/** A small phone: a list, then a stop opens, then back, over and over, with [style]. */
@Composable
private fun TransitionPreview(style: com.nisredvoznje.app.ui.TransitionStyle?, tabStyle: String, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    var page by androidx.compose.runtime.remember(style) { androidx.compose.runtime.mutableIntStateOf(0) }
    var tab by androidx.compose.runtime.remember(style, tabStyle) { androidx.compose.runtime.mutableIntStateOf(0) }
    // Like the person's own phone: the gesture line, or ◁ ○ □ (◁ lights up when the preview goes back)
    val buttons = com.nisredvoznje.app.ui.usesButtonNav()
    var backLit by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    // Open and close a screen (the transition), then switch tabs and back (the tab style), over and over
    androidx.compose.runtime.LaunchedEffect(style, tabStyle) {
        kotlinx.coroutines.delay(500)
        while (true) {
            if (style != null) {
                page = 1; kotlinx.coroutines.delay(1400)
                backLit = true; page = 0; kotlinx.coroutines.delay(450)
                backLit = false; kotlinx.coroutines.delay(750)
            }
            tab = 1; kotlinx.coroutines.delay(1200)
            tab = 0; kotlinx.coroutines.delay(1200)
        }
    }
    val screenStyle = style ?: com.nisredvoznje.app.ui.TransitionStyle.FADE_THROUGH
    androidx.compose.material3.Surface(
        shape = RoundedCornerShape(24.dp),
        color = cs.surface,
        border = androidx.compose.foundation.BorderStroke(4.dp, cs.outlineVariant),
        modifier = modifier.size(width = 132.dp, height = 210.dp),
    ) { androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()) {
        androidx.compose.animation.AnimatedContent(
            targetState = page,
            transitionSpec = {
                val dir = if (targetState > initialState) 1 else -1
                (screenStyle.previewEnter(dir) togetherWith screenStyle.previewExit(dir))
                    .apply { targetContentZIndex = if (dir > 0) 1f else 0f }
            },
            modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(20.dp)),
            label = "trPreview",
        ) { p ->
            Column(
                Modifier.fillMaxSize().background(cs.surface).padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                if (p == 0) {
                    // Lines: a title, a search bar and three rows with numbers
                    androidx.compose.foundation.layout.Box(Modifier.size(46.dp, 10.dp).clip(RoundedCornerShape(50)).background(cs.onSurface.copy(alpha = 0.8f)))
                    androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth().height(16.dp).clip(RoundedCornerShape(50)).background(cs.surfaceContainerHigh))
                    listOf("1", "2", "3").forEach { n ->
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(cs.surfaceContainer).padding(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            androidx.compose.foundation.layout.Box(
                                Modifier.size(20.dp).clip(RoundedCornerShape(6.dp)).background(cs.primary),
                                contentAlignment = Alignment.Center,
                            ) { Text(n, color = cs.onPrimary, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold) }
                            Spacer(Modifier.width(6.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                androidx.compose.foundation.layout.Box(Modifier.size(44.dp, 5.dp).clip(RoundedCornerShape(50)).background(cs.onSurface.copy(alpha = 0.7f)))
                                androidx.compose.foundation.layout.Box(Modifier.size(28.dp, 5.dp).clip(RoundedCornerShape(50)).background(cs.primary.copy(alpha = 0.7f)))
                            }
                        }
                    }
                } else {
                    // A line opened: back button, big number, times
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.foundation.layout.Box(Modifier.size(14.dp).clip(RoundedCornerShape(50)).background(cs.onSurface.copy(alpha = 0.6f)))
                        Spacer(Modifier.width(6.dp))
                        androidx.compose.foundation.layout.Box(Modifier.size(40.dp, 9.dp).clip(RoundedCornerShape(50)).background(cs.onSurface.copy(alpha = 0.8f)))
                    }
                    androidx.compose.foundation.layout.Box(
                        Modifier.fillMaxWidth().height(54.dp).clip(RoundedCornerShape(12.dp)).background(cs.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) { Text("14 min", color = cs.onPrimaryContainer, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold) }
                    repeat(3) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            androidx.compose.foundation.layout.Box(Modifier.size(50.dp, 6.dp).clip(RoundedCornerShape(50)).background(cs.onSurface.copy(alpha = 0.5f)))
                            androidx.compose.foundation.layout.Box(Modifier.size(22.dp, 6.dp).clip(RoundedCornerShape(50)).background(cs.secondary.copy(alpha = 0.7f)))
                        }
                    }
                }
            }
        }
        PreviewTabBar(tab, tabStyle, bottom = if (buttons) 22.dp else 14.dp)
        com.nisredvoznje.app.ui.MiniNavHint(
            buttons, cs.onSurfaceVariant,
            Modifier.align(Alignment.BottomCenter).padding(bottom = if (buttons) 4.dp else 3.dp),
            backLit = backLit, lit = cs.primary,
        )
    } }
}



/** The little phone's bottom menu: three tabs, the chosen one shown the way [tabStyle] does it. */
@Composable
private fun androidx.compose.foundation.layout.BoxScope.PreviewTabBar(selected: Int, tabStyle: String, bottom: androidx.compose.ui.unit.Dp = 8.dp) {
    val cs = MaterialTheme.colorScheme
    val spring = androidx.compose.animation.core.spring<Float>(dampingRatio = 0.62f, stiffness = 420f)
    androidx.compose.foundation.layout.BoxWithConstraints(
        Modifier.align(Alignment.BottomCenter).padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = bottom).fillMaxWidth().height(24.dp)
            .clip(RoundedCornerShape(50)).background(cs.surfaceContainerHigh).padding(2.dp),
    ) {
        if (tabStyle == "slide") {
            val slot = maxWidth / 3
            val x by androidx.compose.animation.core.animateDpAsState(
                slot * selected, androidx.compose.animation.core.spring(dampingRatio = 0.62f, stiffness = 420f), label = "pvSlide",
            )
            androidx.compose.foundation.layout.Box(
                // offset, not padding: the spring overshoots a little past the edge (below 0), which padding can't take
                Modifier.offset(x = x).width(slot).fillMaxHeight().clip(RoundedCornerShape(50)).background(cs.secondary),
            )
        }
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            repeat(3) { i ->
                val on = i == selected
                val grow by androidx.compose.animation.core.animateFloatAsState(
                    when { !on || tabStyle == "slide" -> 1f; tabStyle == "side" -> 2.1f; else -> 1.6f }, spring, label = "pvGrow",
                )
                val bg by androidx.compose.animation.animateColorAsState(
                    if (on && tabStyle != "slide") cs.secondary else androidx.compose.ui.graphics.Color.Transparent, label = "pvBg",
                )
                val fg = if (on) cs.onSecondary else cs.secondary
                androidx.compose.foundation.layout.Box(
                    Modifier.weight(grow).fillMaxHeight().clip(RoundedCornerShape(50)).background(bg),
                    contentAlignment = Alignment.Center,
                ) {
                    if (on && tabStyle == "side") Row(verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.foundation.layout.Box(Modifier.size(7.dp).clip(RoundedCornerShape(50)).background(fg))
                        Spacer(Modifier.width(3.dp))
                        androidx.compose.foundation.layout.Box(Modifier.size(14.dp, 3.dp).clip(RoundedCornerShape(50)).background(fg))
                    } else Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        androidx.compose.foundation.layout.Box(Modifier.size(7.dp).clip(RoundedCornerShape(50)).background(fg))
                        Spacer(Modifier.height(2.dp))
                        androidx.compose.foundation.layout.Box(Modifier.size(10.dp, 2.dp).clip(RoundedCornerShape(50)).background(fg.copy(alpha = 0.8f)))
                    }
                }
            }
        }
    }
}

/** A row on Help and about: icon, title, a short line, and an arrow. */
@Composable
private fun HelpRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, sub: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(vertical = 10.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.secondary)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}


/**
 * Settings → Look → Font (option A): one big preview of a bus row in the chosen font, and a pill row under it.
 * The phone's font is called "Samsung" on Samsung phones (it follows Samsung's Settings → Font style).
 */
@Composable
private fun FontPicker() {
    val context = LocalContext.current
    val saved by com.nisredvoznje.app.ui.theme.AppFont.state(context).collectAsState()
    val current = com.nisredvoznje.app.ui.Premium.font(saved)
    val fonts = com.nisredvoznje.app.ui.theme.AppFont.entries
    val samsung = com.nisredvoznje.app.ui.theme.AppFont.isSamsung
    val scheme = MaterialTheme.colorScheme
    val family = current.family
    val desc = when (current) {
        com.nisredvoznje.app.ui.theme.AppFont.PHONE -> stringResource(if (samsung) R.string.font_samsung_desc else R.string.font_phone_desc)
        com.nisredvoznje.app.ui.theme.AppFont.ROUND -> current.name0 + " · " + stringResource(R.string.font_round_desc)
        com.nisredvoznje.app.ui.theme.AppFont.BUBBLE -> current.name0 + " · " + stringResource(R.string.font_bubble_desc)
        com.nisredvoznje.app.ui.theme.AppFont.HAND -> current.name0 + " · " + stringResource(R.string.font_hand_desc)
        com.nisredvoznje.app.ui.theme.AppFont.RETRO -> current.name0 + " · " + stringResource(R.string.font_retro_desc)
    }
    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // The preview: a bus row as the app shows it, with Serbian letters
        Surface(shape = RoundedCornerShape(20.dp), color = scheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.clip(RoundedCornerShape(10.dp)).background(scheme.primary).padding(horizontal = 9.dp, vertical = 2.dp)) {
                        Text("34B", fontFamily = family, fontWeight = FontWeight.Bold, color = scheme.onPrimary, style = MaterialTheme.typography.titleSmall)
                    }
                    Spacer(Modifier.width(10.dp))
                    Text("Trg kralja Milana", fontFamily = family, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f), maxLines = 1)
                    Text("11:24", fontFamily = family, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.headlineSmall)
                }
                Spacer(Modifier.height(4.dp))
                Text(stringResource(R.string.font_preview_next), fontFamily = family, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
            }
        }
        com.nisredvoznje.app.ui.PillToggle(
            options = fonts.map {
                stringResource(
                    when (it) {
                        com.nisredvoznje.app.ui.theme.AppFont.PHONE -> if (samsung) R.string.font_pill_samsung else R.string.font_pill_phone
                        com.nisredvoznje.app.ui.theme.AppFont.ROUND -> R.string.font_pill_round
                        com.nisredvoznje.app.ui.theme.AppFont.BUBBLE -> R.string.font_pill_bubble
                        com.nisredvoznje.app.ui.theme.AppFont.HAND -> R.string.font_pill_hand
                        com.nisredvoznje.app.ui.theme.AppFont.RETRO -> R.string.font_pill_retro
                    },
                ) + if (com.nisredvoznje.app.ui.Premium.unlocked || com.nisredvoznje.app.ui.Premium.fontFree(it)) "" else " 🔒"
            },
            selected = fonts.indexOf(current),
            onSelect = {
                // Fancy fonts are in the Supporter pack; the phone's font is free
                if (com.nisredvoznje.app.ui.Premium.unlocked || com.nisredvoznje.app.ui.Premium.fontFree(fonts[it]))
                    com.nisredvoznje.app.ui.theme.AppFont.set(context, fonts[it])
                else com.nisredvoznje.app.ui.eggToast(context, context.getString(R.string.sup_locked))
            },
            pill = scheme.secondary,
            onPill = scheme.onSecondary,
        )
        Text(desc, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp))
        Text(stringResource(R.string.font_widgets_note), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp))
    }
}
