package com.nisredvoznje.app.ui

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nisredvoznje.app.MainActivity
import com.nisredvoznje.app.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Home screen icon choice (Settings → Appearance → App icon).
 * Every icon is an <activity-alias> of MainActivity in the manifest; exactly one is turned on.
 * The pictures are made by tools/build_app_icons.py (styles Glow / Big / Pastel / Neon × 4 colors).
 */
object AppIcons {
    enum class Style(val id: String, val label: Int) {
        ORIGINAL("default", R.string.icon_style_original),
        GLOW("glow", R.string.icon_style_glow),
        BIG("big", R.string.icon_style_big),
        PASTEL("pastel", R.string.icon_style_pastel),
        NEON("neon", R.string.icon_style_neon),
    }

    enum class Tint(val id: String, val label: Int, val swatch: Color) {
        BLUE("blue", R.string.icon_color_blue, Color(0xFF2F5BC0)),
        TEAL("teal", R.string.icon_color_teal, Color(0xFF13897A)),
        ORANGE("orange", R.string.icon_color_orange, Color(0xFFE2611F)),
        PURPLE("purple", R.string.icon_color_purple, Color(0xFF7240D8)),
    }

    data class Choice(val style: Style, val tint: Tint)

    val ORIGINAL = Choice(Style.ORIGINAL, Tint.BLUE)

    /** Every icon in the manifest; the first is the normal one. */
    val all: List<Choice> = listOf(ORIGINAL) +
        Style.entries.filter { it != Style.ORIGINAL }.flatMap { s -> Tint.entries.map { Choice(s, it) } }

    private val FG = mapOf(
        Choice(Style.GLOW, Tint.BLUE) to R.drawable.ic_alt_fg_glow_blue,
        Choice(Style.GLOW, Tint.TEAL) to R.drawable.ic_alt_fg_glow_teal,
        Choice(Style.GLOW, Tint.ORANGE) to R.drawable.ic_alt_fg_glow_orange,
        Choice(Style.GLOW, Tint.PURPLE) to R.drawable.ic_alt_fg_glow_purple,
        Choice(Style.BIG, Tint.BLUE) to R.drawable.ic_alt_fg_big_blue,
        Choice(Style.BIG, Tint.TEAL) to R.drawable.ic_alt_fg_big_teal,
        Choice(Style.BIG, Tint.ORANGE) to R.drawable.ic_alt_fg_big_orange,
        Choice(Style.BIG, Tint.PURPLE) to R.drawable.ic_alt_fg_big_purple,
        Choice(Style.PASTEL, Tint.BLUE) to R.drawable.ic_alt_fg_pastel_blue,
        Choice(Style.PASTEL, Tint.TEAL) to R.drawable.ic_alt_fg_pastel_teal,
        Choice(Style.PASTEL, Tint.ORANGE) to R.drawable.ic_alt_fg_pastel_orange,
        Choice(Style.PASTEL, Tint.PURPLE) to R.drawable.ic_alt_fg_pastel_purple,
        Choice(Style.NEON, Tint.BLUE) to R.drawable.ic_alt_fg_neon_blue,
        Choice(Style.NEON, Tint.TEAL) to R.drawable.ic_alt_fg_neon_teal,
        Choice(Style.NEON, Tint.ORANGE) to R.drawable.ic_alt_fg_neon_orange,
        Choice(Style.NEON, Tint.PURPLE) to R.drawable.ic_alt_fg_neon_purple,
    )
    private val BG = mapOf(
        Choice(Style.GLOW, Tint.BLUE) to R.drawable.ic_alt_bg_grad_blue,
        Choice(Style.GLOW, Tint.TEAL) to R.drawable.ic_alt_bg_grad_teal,
        Choice(Style.GLOW, Tint.ORANGE) to R.drawable.ic_alt_bg_grad_orange,
        Choice(Style.GLOW, Tint.PURPLE) to R.drawable.ic_alt_bg_grad_purple,
        Choice(Style.BIG, Tint.BLUE) to R.drawable.ic_alt_bg_grad_blue,
        Choice(Style.BIG, Tint.TEAL) to R.drawable.ic_alt_bg_grad_teal,
        Choice(Style.BIG, Tint.ORANGE) to R.drawable.ic_alt_bg_grad_orange,
        Choice(Style.BIG, Tint.PURPLE) to R.drawable.ic_alt_bg_grad_purple,
        Choice(Style.PASTEL, Tint.BLUE) to R.drawable.ic_alt_bg_pastel_blue,
        Choice(Style.PASTEL, Tint.TEAL) to R.drawable.ic_alt_bg_pastel_teal,
        Choice(Style.PASTEL, Tint.ORANGE) to R.drawable.ic_alt_bg_pastel_orange,
        Choice(Style.PASTEL, Tint.PURPLE) to R.drawable.ic_alt_bg_pastel_purple,
        Choice(Style.NEON, Tint.BLUE) to R.drawable.ic_alt_bg_neon,
        Choice(Style.NEON, Tint.TEAL) to R.drawable.ic_alt_bg_neon,
        Choice(Style.NEON, Tint.ORANGE) to R.drawable.ic_alt_bg_neon,
        Choice(Style.NEON, Tint.PURPLE) to R.drawable.ic_alt_bg_neon,
    )

    /** Foreground picture of the icon (the normal one: this app's own, so Beta shows its B). */
    fun foreground(c: Choice): Int = FG[c] ?: R.drawable.ic_launcher_foreground

    /** Background picture; 0 = the normal icon's plain color. */
    fun background(c: Choice): Int = BG[c] ?: 0

    private fun cap(s: String) = s.replaceFirstChar { it.uppercase() }

    /** Class names are relative to the code's package, not the app id (Beta has ".master" on its id). */
    private fun component(context: Context, c: Choice): ComponentName {
        val pkg = MainActivity::class.java.name.substringBeforeLast('.')
        val name = if (c.style == Style.ORIGINAL) "IconDefault" else "Icon" + cap(c.style.id) + cap(c.tint.id)
        return ComponentName(context.packageName, "$pkg.$name")
    }

    private fun isOn(context: Context, c: Choice): Boolean =
        when (context.packageManager.getComponentEnabledSetting(component(context, c))) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
            PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> c.style == Style.ORIGINAL // as in the manifest
            else -> false
        }

    fun current(context: Context): Choice =
        runCatching { all.firstOrNull { isOn(context, it) } }.getOrNull() ?: ORIGINAL

    // The last choice is also saved: Android may close the app halfway through a switch,
    // which could leave two icons on the home screen (or the wrong one marked in Settings).
    private const val PREFS = "app_icon"
    private const val KEY = "choice"

    private fun idOf(c: Choice) = c.style.id + "_" + c.tint.id

    private fun saved(context: Context): Choice? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
            ?.let { id -> all.firstOrNull { idOf(it) == id } }

    /** Finishes a switch that was cut short (two icons on, or not the chosen one). Off the main thread. */
    fun repair(context: Context) {
        val want = saved(context) ?: return
        val on = runCatching { all.filter { isOn(context, it) } }.getOrNull() ?: return
        if (on != listOf(want)) set(context, want)
    }

    /**
     * Turns the chosen icon on first, then the one(s) that were on off, so there is never no icon at all.
     * Talks to Android once per icon: call it off the main thread (it made Settings stutter).
     */
    @Synchronized
    fun set(context: Context, choice: Choice) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, idOf(choice)).commit()
        val pm = context.packageManager
        runCatching {
            if (!isOn(context, choice)) pm.setComponentEnabledSetting(
                component(context, choice),
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP,
            )
            all.filter { it != choice && isOn(context, it) }.forEach {
                pm.setComponentEnabledSetting(
                    component(context, it),
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP,
                )
            }
        }
    }
}

/** Style row (small icons), then the color dots (not for the normal icon). Changes the icon at once. */
@Composable
fun AppIconPicker(onChanged: () -> Unit) {
    val app = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    // Asking Android which icon is on takes a moment: do it in the background, show the row at once
    var chosen by remember { mutableStateOf<AppIcons.Choice?>(null) } // null = still asking: nothing marked yet
    var lastTint by remember { mutableStateOf(AppIcons.Tint.BLUE) }
    LaunchedEffect(Unit) {
        val now = withContext(Dispatchers.IO) { AppIcons.repair(app); AppIcons.current(app) }
        chosen = now
        if (now.style != AppIcons.Style.ORIGINAL) lastTint = now.tint
    }
    fun pick(c: AppIcons.Choice) {
        if (chosen == null || c == chosen) return
        chosen = c // the picker answers right away; the home screen follows
        if (c.style != AppIcons.Style.ORIGINAL) lastTint = c.tint
        scope.launch {
            withContext(Dispatchers.IO) { AppIcons.set(app, c) }
            onChanged()
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(stringResource(R.string.icon_style), style = MaterialTheme.typography.titleSmall)
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            AppIcons.Style.entries.forEach { s ->
                val c = if (s == AppIcons.Style.ORIGINAL) AppIcons.ORIGINAL else AppIcons.Choice(s, lastTint)
                val selected = chosen?.style == s
                Column(
                    Modifier
                        .padding(4.dp)
                        .selectable(selected, role = Role.RadioButton, onClick = { pick(c) }),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        Modifier
                            .border(3.dp, if (selected) MaterialTheme.colorScheme.primary else Color.Transparent, CircleShape)
                            .padding(5.dp),
                    ) { AppIconPreview(c, 56.dp) }
                    Text(
                        stringResource(s.label),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        val current = chosen
        if (current != null && current.style != AppIcons.Style.ORIGINAL) {
            Text(stringResource(R.string.icon_color), style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.padding(start = 4.dp)) {
                AppIcons.Tint.entries.forEach { t ->
                    val selected = current.tint == t
                    val label = stringResource(t.label)
                    Box(
                        Modifier
                            .size(48.dp)
                            .border(3.dp, if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent, CircleShape)
                            .padding(5.dp)
                            .clip(CircleShape)
                            .background(t.swatch)
                            .selectable(selected, role = Role.RadioButton, onClick = { pick(AppIcons.Choice(current.style, t)) })
                            .semantics { contentDescription = label },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (selected) Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
        Text(
            stringResource(R.string.icon_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** The icon as a launcher draws it: round, showing the middle 2/3 of the 108 dp layers. */
@Composable
fun AppIconPreview(c: AppIcons.Choice, size: Dp) {
    Box(Modifier.size(size).clip(CircleShape), contentAlignment = Alignment.Center) {
        val layer = Modifier.requiredSize(size * 1.5f)
        val bg = AppIcons.background(c)
        if (bg == 0) Box(layer.background(colorResource(R.color.ic_launcher_background)))
        else Image(painterResource(bg), null, layer)
        Image(painterResource(AppIcons.foreground(c)), null, layer)
    }
}
