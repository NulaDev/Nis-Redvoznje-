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
import androidx.compose.ui.unit.sp
import com.nisredvoznje.app.BuildConfig
import com.nisredvoznje.app.R
import com.nisredvoznje.app.data.AppSettings
import com.nisredvoznje.app.data.AppStyle
import com.nisredvoznje.app.data.UiStyle
import com.nisredvoznje.app.ui.theme.styled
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
        ) + AppStyle.entries.filter { it != AppStyle.MATERIAL }.map { Look(it, false, 0) }
    }
    fun chosen(l: Look) = l.style == settings.style &&
        (l.style != AppStyle.MATERIAL || l.dynamic == (settings.dynamicColor && Build.VERSION.SDK_INT >= 31))
    LazyRow(
        state = rememberLazyListState(initialFirstVisibleItemIndex = (looks.indexOfFirst(::chosen) - 1).coerceAtLeast(0)),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(looks) { l ->
            val colors = remember(l, dark, settings.amoled) { appColorScheme(context, dark, l.dynamic, settings.amoled, l.style) }
            ThemeCard(if (l.label != 0) stringResource(l.label) else l.style.label, colors, chosen(l)) {
                if (l.style == AppStyle.MATERIAL) vm.setDynamicColor(l.dynamic)
                vm.setStyle(l.style)
            }
        }
    }
}

/** Styles side by side, each drawn in the colors of the theme you use now; tap one to use it. */
@Composable
fun StyleCards(vm: MainViewModel, settings: AppSettings) {
    val context = LocalContext.current
    val dark = isSystemInDarkThemeFor(settings)
    val base = remember(dark, settings.dynamicColor, settings.amoled, settings.style) {
        appColorScheme(context, dark, settings.dynamicColor, settings.amoled, settings.style)
    }
    val labels = mapOf(
        UiStyle.MATERIAL to R.string.ui_style_material,
        UiStyle.SOFT to R.string.ui_style_soft,
        UiStyle.GLASS to R.string.ui_style_glass,
        UiStyle.CLEAR to R.string.ui_style_clear,
    )
    val corners = mapOf(UiStyle.MATERIAL to 18, UiStyle.SOFT to 20, UiStyle.GLASS to 16, UiStyle.CLEAR to 26)
    LazyRow(
        state = rememberLazyListState(initialFirstVisibleItemIndex = (UiStyle.entries.indexOf(settings.uiStyle) - 1).coerceAtLeast(0)),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(UiStyle.entries) { st ->
            val colors = remember(base, st, dark) { base.styled(st, dark) }
            ThemeCard(
                stringResource(labels.getValue(st)),
                colors,
                settings.uiStyle == st,
                corner = corners.getValue(st).dp,
                bigTitle = st == UiStyle.SOFT,
            ) { vm.setUiStyle(st) }
        }
    }
    Text(
        stringResource(
            when (settings.uiStyle) {
                UiStyle.MATERIAL -> R.string.ui_style_material_desc
                UiStyle.SOFT -> R.string.ui_style_soft_desc
                UiStyle.GLASS -> R.string.ui_style_glass_desc
                UiStyle.CLEAR -> R.string.ui_style_clear_desc
            },
        ),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Dark or light right now, the same way the app decides it. */
@Composable
private fun isSystemInDarkThemeFor(settings: AppSettings): Boolean = when (settings.themeMode) {
    com.nisredvoznje.app.data.ThemeMode.LIGHT -> false
    com.nisredvoznje.app.data.ThemeMode.DARK -> true
    com.nisredvoznje.app.data.ThemeMode.SYSTEM -> androidx.compose.foundation.isSystemInDarkTheme()
}

@Composable
private fun ThemeCard(
    label: String,
    c: ColorScheme,
    selected: Boolean,
    corner: androidx.compose.ui.unit.Dp = 18.dp,
    bigTitle: Boolean = false,
    onClick: () -> Unit,
) {
    Column(
        Modifier.width(112.dp).selectable(selected, role = Role.RadioButton, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val shape = RoundedCornerShape(corner)
        Column(
            Modifier
                .fillMaxWidth()
                .height(190.dp)
                .border(4.dp, if (selected) c.primary else c.outlineVariant, shape)
                .clip(shape)
                .background(c.background),
        ) {
            // A tiny Lines screen: title + buttons, search, City / Suburban / All, two lines
            Column(Modifier.padding(horizontal = 10.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                if (bigTitle) Spacer(Modifier.height(10.dp)) // Soft: tall title area
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Bar(c.onBackground, Modifier.width(if (bigTitle) 50.dp else 34.dp).height(if (bigTitle) 15.dp else 11.dp))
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
                Row(Modifier.fillMaxWidth().height(15.dp).border(1.dp, c.outline, CircleShape).clip(CircleShape)) {
                    Box(Modifier.weight(1f).fillMaxHeight().background(c.secondaryContainer))
                    Box(Modifier.width(1.dp).fillMaxHeight().background(c.outline))
                    Spacer(Modifier.weight(1f))
                    Box(Modifier.width(1.dp).fillMaxHeight().background(c.outline))
                    Spacer(Modifier.weight(1f))
                }
                listOf("1", "2").forEach { n ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(corner * 0.6f)).background(c.surfaceContainerHigh).padding(6.dp),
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
