package com.nisredvoznje.app.ui.screens

import com.nisredvoznje.app.ui.AppTopBar
import com.nisredvoznje.app.data.AppStyle
import com.nisredvoznje.app.ui.theme.styleScheme
import com.nisredvoznje.app.ui.theme.DarkColors
import com.nisredvoznje.app.ui.theme.LightColors
import androidx.compose.ui.graphics.luminance
import androidx.compose.foundation.background
import android.os.Build
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material3.Button
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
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
    onBack: () -> Unit = {},
    onOpenPage: (String) -> Unit = {},
    onOpenGuide: () -> Unit = {},
) {
    if (page.isEmpty()) {
        SettingsList(onBack, onOpenPage)
        return
    }
    val settings by vm.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    var url by rememberSaveable(settings.customDataUrl) { mutableStateOf(settings.customDataUrl) }

    val version = remember(context) {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "1.0"
    }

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
            // Light / dark, then one card per look (a small picture of the app in its colors), applied at once
            SettingsCard(stringResource(R.string.theme)) {
                val modes = ThemeMode.entries
                val labels = listOf(R.string.theme_system, R.string.theme_light, R.string.theme_dark)
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    modes.forEachIndexed { i, mode ->
                        SegmentedButton(
                            selected = settings.themeMode == mode,
                            onClick = { vm.setThemeMode(mode) },
                            shape = SegmentedButtonDefaults.itemShape(i, modes.size),
                        ) { Text(stringResource(labels[i])) }
                    }
                }
                ThemeCards(vm, settings)
                SwitchRow(
                    title = stringResource(R.string.amoled),
                    subtitle = stringResource(R.string.amoled_desc),
                    checked = settings.amoled,
                    onChange = vm::setAmoled,
                )
                SwitchRow(
                    title = stringResource(R.string.animations),
                    subtitle = stringResource(R.string.animations_desc),
                    checked = settings.animations,
                    onChange = vm::setAnimations,
                )
            }

            // Language
            SettingsCard(stringResource(R.string.language)) {
                val tags = listOf("", "en", "sr")
                val labels = listOf(R.string.lang_system, R.string.lang_english, R.string.lang_serbian)
                // Re-read when the language changes in place (no screen reload any more).
                val configuration = LocalConfiguration.current
                val current = remember(configuration) { AppCompatDelegate.getApplicationLocales().toLanguageTags() }
                val selected = when {
                    current.startsWith("sr") -> 2
                    current.startsWith("en") -> 1
                    else -> 0
                }
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    labels.forEachIndexed { i, label ->
                        SegmentedButton(
                            selected = selected == i,
                            onClick = {
                                AppCompatDelegate.setApplicationLocales(
                                    if (tags[i].isEmpty()) LocaleListCompat.getEmptyLocaleList()
                                    else LocaleListCompat.forLanguageTags(tags[i]),
                                )
                            },
                            shape = SegmentedButtonDefaults.itemShape(i, labels.size),
                        ) { Text(stringResource(label)) }
                    }
                }
            }

            }
            if (page == "timetable") {
            // Weekday timetable: school days (full) or school break (reduced); automatic by the school calendar
            SettingsCard(stringResource(R.string.weekday_timetable)) {
                val ctx = androidx.compose.ui.platform.LocalContext.current
                var mode by remember { mutableStateOf(com.nisredvoznje.app.data.SchoolCalendar.mode) }
                val modes = com.nisredvoznje.app.data.SchoolCalendar.Mode.entries
                val labels = listOf(R.string.mode_auto, R.string.mode_school, R.string.mode_break)
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    modes.forEachIndexed { i, m ->
                        SegmentedButton(
                            selected = mode == m,
                            onClick = { mode = m; vm.setWeekdayMode(ctx, m) },
                            shape = SegmentedButtonDefaults.itemShape(i, modes.size),
                        ) { Text(stringResource(labels[i]), maxLines = 1) }
                    }
                }
                Text(
                    stringResource(
                        R.string.weekday_timetable_desc,
                        stringResource(
                            if (remember(mode) { com.nisredvoznje.app.data.SchoolCalendar.isSchoolFree() }) R.string.mode_break
                            else R.string.mode_school,
                        ),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                // Next switch and the coming school breaks (from the school calendar)
                val cal = com.nisredvoznje.app.data.SchoolCalendar
                val change = remember { cal.nextChange() }
                if (change != null) {
                    Text(
                        stringResource(
                            if (change.second) R.string.next_change_break else R.string.next_change_school,
                            com.nisredvoznje.app.ui.longDate(change.first),
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Text(stringResource(R.string.school_breaks), style = MaterialTheme.typography.titleSmall)
                val fmt = com.nisredvoznje.app.ui.rememberDateFormat("d. MMM yyyy.")
                val short = com.nisredvoznje.app.ui.rememberDateFormat("d. MMM")
                remember { cal.upcomingBreaks() }.forEach { b ->
                    val same = b.start == b.endInclusive
                    Text(
                        "• " + (if (same) fmt.format(b.start) else short.format(b.start) + " – " + fmt.format(b.endInclusive)) +
                            if (cal.isEstimated(b.start)) " " + stringResource(R.string.estimated_dates) else "",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Text(
                    stringResource(R.string.school_calendar_source),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            }
            if (page == "updates") {
            SettingsCard(stringResource(R.string.update_settings)) {
                if (com.nisredvoznje.app.ui.HAS_CHANNEL_PANEL) {
                    // Master: switch, version card, Approve, then the check pill, token link last
                    com.nisredvoznje.app.ui.UpdateAutoSwitch()
                    com.nisredvoznje.app.ui.ChannelPanel { com.nisredvoznje.app.ui.UpdateCheckPill(showInstalled = false) }
                } else com.nisredvoznje.app.ui.UpdateSettings()
            }

            }
            if (page == "news") {
            // What's new: the newest version, the rest behind a button
            SettingsCard(stringResource(R.string.changelog_title)) {
                Button(onClick = onOpenGuide, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.guide_open)) }
                var all by rememberSaveable { mutableStateOf(false) }
                val shown = if (all) com.nisredvoznje.app.ui.changelog else com.nisredvoznje.app.ui.changelog.take(1)
                shown.forEach { (name, items) ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        androidx.compose.ui.res.stringArrayResource(items).forEach {
                            Text("• $it", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                TextButton(onClick = { all = !all }) {
                    Icon(if (all) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(if (all) R.string.show_less else R.string.changelog_all))
                }
            }

            }
            if (page == "sources") {
            // Where every piece of data comes from (tap to open)
            SettingsCard(stringResource(R.string.sources_title)) {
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
            if (page == "advanced") {
            // Advanced: live data key + custom data source (most people never need these)
            run {
                // Live bus data (space for a future API key)
                SettingsCard(stringResource(R.string.live_data)) {
                    var liveKey by rememberSaveable { mutableStateOf(vm.liveApiKey()) }
                    Text(
                        stringResource(R.string.live_data_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = liveKey,
                        onValueChange = { liveKey = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(20.dp),
                        label = { Text(stringResource(R.string.live_api_key)) },
                    )
                    Button(onClick = { vm.setLiveApiKey(liveKey) }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.save))
                    }
                }

                // Data source
                SettingsCard(stringResource(R.string.data_source)) {
                    Text(
                        stringResource(R.string.data_source_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = url,
                        onValueChange = { url = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(20.dp),
                        label = { Text(stringResource(R.string.custom_url)) },
                        placeholder = { Text("https://…/timetable.json") },
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = { vm.setCustomUrl(url) }, modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.save_refresh))
                        }
                        OutlinedButton(onClick = { vm.clearCacheAndRefresh() }, modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.clear_cache))
                        }
                    }
                }
            }

            }
            if (page == "about") {
            // About
            SettingsCard(stringResource(R.string.about)) {
                Text(stringResource(R.string.about_body), style = MaterialTheme.typography.bodyMedium)
                Text(
                    stringResource(R.string.version, version),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = { uriHandler.openUri(JgpNisSource.TIMETABLE_URL) }) {
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, null)
                    Spacer(Modifier.width(8.dp))
                    Text("jgpnis.rs")
                }
            }
            // Who makes the app, and where to send ideas and problems (hidden for now: SHOW_AUTHOR)
            if (SHOW_AUTHOR) SettingsCard(stringResource(R.string.about_developer)) {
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
            }
        }
    }
}

/** The "Autor" section in About is hidden for now; set to true to bring it back. */
private const val SHOW_AUTHOR = false

private const val GITHUB_PROFILE = "https://github.com/acicstefan-svg"
private const val GITHUB_REPO = "https://github.com/acicstefan-svg/Nis-Redvoznje-"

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

/** A section: small colored title, then its settings (no box around it). */
@Composable
private fun SettingsCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.tertiary,
        )
        content()
    }
}

@Composable
private fun SwitchRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
