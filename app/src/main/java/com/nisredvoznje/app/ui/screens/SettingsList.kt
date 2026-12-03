package com.nisredvoznje.app.ui.screens

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import com.nisredvoznje.app.BuildConfig
import com.nisredvoznje.app.R
import com.nisredvoznje.app.data.AppSettings
import com.nisredvoznje.app.data.AppStyle
import com.nisredvoznje.app.data.searchKey
import com.nisredvoznje.app.ui.AppTopBar
import com.nisredvoznje.app.ui.MainViewModel
import com.nisredvoznje.app.ui.theme.appColorScheme

class SettingsPage(val id: String, val icon: ImageVector, val title: Int, val desc: Int)

val settingsPages = listOf(
    SettingsPage("appearance", Icons.Outlined.Palette, R.string.set_appearance, R.string.set_appearance_desc),
    SettingsPage("timetable", Icons.Outlined.CalendarMonth, R.string.set_timetable, R.string.set_timetable_desc),
    SettingsPage("updates", Icons.Outlined.SystemUpdate, R.string.update_settings, R.string.set_updates_desc),
    SettingsPage("news", Icons.Outlined.Lightbulb, R.string.changelog_title, R.string.set_news_desc),
    SettingsPage("sources", Icons.Outlined.Storage, R.string.sources_title, R.string.set_sources_desc),
    SettingsPage("advanced", Icons.Outlined.Code, R.string.advanced, R.string.set_advanced_desc),
    SettingsPage("about", Icons.Outlined.Info, R.string.about, R.string.set_about_desc),
)

/** Settings: one row per category, with search. */
@Composable
fun SettingsList(onBack: () -> Unit, onOpen: (String) -> Unit) {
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
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
                items(settingsPages, key = { it.id }) { p ->
                    val title = stringResource(p.title)
                    val desc = if (p.id == "about") stringResource(R.string.version, BuildConfig.VERSION_NAME) else stringResource(p.desc)
                    // Also found by the words describing what's inside
                    if (key.isEmpty() || key in (title + " " + stringResource(p.desc)).searchKey()) Row(
                        Modifier.fillMaxWidth().clickable { onOpen(p.id) }.padding(horizontal = 20.dp, vertical = 18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(p.icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp))
                        Spacer(Modifier.width(24.dp))
                        Column {
                            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                desc,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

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
            // ordered by how common the phones are in Serbia (Statcounter 2026)
            Look(AppStyle.ONE_UI, false, R.string.style_one_ui),
            Look(AppStyle.HYPER, false, R.string.style_hyper),
            Look(AppStyle.MAGIC, false, R.string.style_magic),
            Look(AppStyle.MOTO, false, R.string.style_moto),
            Look(AppStyle.HARMONY, false, R.string.style_harmony),
        )
    }
    fun chosen(l: Look) = l.style == settings.style &&
        (l.style != AppStyle.MATERIAL || l.dynamic == (settings.dynamicColor && Build.VERSION.SDK_INT >= 31))
    LazyRow(
        state = rememberLazyListState(initialFirstVisibleItemIndex = (looks.indexOfFirst(::chosen) - 1).coerceAtLeast(0)),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(looks) { l ->
            val colors = remember(l, dark, settings.amoled) { appColorScheme(context, dark, l.dynamic, settings.amoled, l.style) }
            ThemeCard(stringResource(l.label), colors, chosen(l)) {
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
        Column(
            Modifier
                .fillMaxWidth()
                .height(190.dp)
                .border(4.dp, if (selected) c.primary else c.outlineVariant, shape)
                .clip(shape)
                .background(c.background),
        ) {
            // Title bar
            Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 10.dp, top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Bar(c.onBackground, Modifier.width(52.dp).height(18.dp))
                Spacer(Modifier.weight(1f))
                if (selected) Icon(Icons.Rounded.CheckCircle, null, tint = c.primary, modifier = Modifier.size(22.dp))
            }
            // A line card with its badge
            Box(Modifier.padding(start = 12.dp, top = 12.dp).size(48.dp, 72.dp).clip(RoundedCornerShape(10.dp)).background(c.surfaceContainerHighest)) {
                Row(Modifier.padding(5.dp).clip(RoundedCornerShape(5.dp))) {
                    Box(Modifier.size(12.dp, 16.dp).background(c.tertiary))
                    Box(Modifier.size(12.dp, 16.dp).background(c.secondary))
                }
            }
            Spacer(Modifier.weight(1f))
            // Bottom tabs
            Row(
                Modifier.fillMaxWidth().background(c.surfaceContainer).padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(17.dp).clip(CircleShape).background(c.primary))
                Spacer(Modifier.width(8.dp))
                Bar(c.onSurfaceVariant.copy(alpha = 0.7f), Modifier.fillMaxWidth().height(17.dp))
            }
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
