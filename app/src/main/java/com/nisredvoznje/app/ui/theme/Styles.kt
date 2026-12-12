package com.nisredvoznje.app.ui.theme

import android.content.Context
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.glance.material3.ColorProviders
import com.nisredvoznje.app.data.AppStyle
import com.nisredvoznje.app.data.PinStore

/** The base colors of a theme. */
private class Palette(
    val bg: Color, val surface: Color, val text: Color, val muted: Color,
    val primary: Color, val secondary: Color, val tertiary: Color,
)

private fun palette(bg: Int, surface: Int, text: Int, muted: Int, primary: Int, secondary: Int, tertiary: Int): Palette {
    fun c(v: Int) = Color(0xFF000000.toInt() or v)
    return Palette(c(bg), c(surface), c(text), c(muted), c(primary), c(secondary), c(tertiary))
}

/** Popular color themes: dark, light. */
private val palettes: Map<AppStyle, Pair<Palette, Palette>> = mapOf(
    // Christmas: dark = night in a pine forest (red, gold, green on deep green); light = snow with red and green
    AppStyle.CHRISTMAS to (
        palette(0x0F1F17, 0x1B3326, 0xF4EFE6, 0xB9C7BC, 0xE5484D, 0xE8B84A, 0x5FBF7A) to
            palette(0xFBF7F0, 0xEDE3D3, 0x1D2B22, 0x4F5E53, 0xB3261E, 0x8A6100, 0x2E7D4F)
        ),
    // Niš: dark = the fortress at night over the Nišava (flag blue, lit stone gold, red);
    // light = the fortress walls by day (warm limestone, the flag's dark blue, crown gold, coat of arms red)
    AppStyle.NIS to (
        palette(0x0E1A2E, 0x1B2A44, 0xEEF2F8, 0xAFBBD0, 0x82AEF0, 0xDDBB72, 0xF07A6E) to
            palette(0xF6F2EA, 0xE7DFD0, 0x14223A, 0x4A566C, 0x1F3F7A, 0x8A6A1F, 0xB3261E)
        ),
    AppStyle.CATPPUCCIN to (
        palette(0x1E1E2E, 0x313244, 0xCDD6F4, 0xA6ADC8, 0xCBA6F7, 0x89B4FA, 0xA6E3A1) to
            palette(0xEFF1F5, 0xCCD0DA, 0x4C4F69, 0x6C6F85, 0x8839EF, 0x1E66F5, 0x40A02B)
        ),
    AppStyle.DRACULA to (
        palette(0x282A36, 0x44475A, 0xF8F8F2, 0xBFC3D9, 0xBD93F9, 0x8BE9FD, 0xFF79C6) to
            palette(0xFFFBEB, 0xE2DDCB, 0x1F1F1F, 0x6C664B, 0x644AC9, 0x036A96, 0xA3144D)
        ),
    AppStyle.NORD to (
        palette(0x2E3440, 0x434C5E, 0xECEFF4, 0xD8DEE9, 0x88C0D0, 0x81A1C1, 0xA3BE8C) to
            palette(0xECEFF4, 0xD8DEE9, 0x2E3440, 0x4C566A, 0x5E81AC, 0x4C566A, 0x8A5F84)
        ),
    AppStyle.TOKYO_NIGHT to (
        palette(0x1A1B26, 0x292E42, 0xC0CAF5, 0xA9B1D6, 0x7AA2F7, 0xBB9AF7, 0x9ECE6A) to
            palette(0xE1E2E7, 0xC4C8DA, 0x343B58, 0x4C5578, 0x2E5FBF, 0x7847BD, 0x587539)
        ),
    AppStyle.GRUVBOX to (
        palette(0x282828, 0x3C3836, 0xEBDBB2, 0xBDAE93, 0xFABD2F, 0x83A598, 0xFE8019) to
            palette(0xFBF1C7, 0xEBDBB2, 0x3C3836, 0x665C54, 0xAF3A03, 0x076678, 0x79740E)
        ),
    AppStyle.ROSE_PINE to (
        palette(0x191724, 0x26233A, 0xE0DEF4, 0x908CAA, 0xEBBCBA, 0xC4A7E7, 0x9CCFD8) to
            palette(0xFAF4ED, 0xF2E9E1, 0x575279, 0x6E6A86, 0xB4637A, 0x907AA9, 0x286983)
        ),
    AppStyle.EVERFOREST to (
        palette(0x2D353B, 0x3D484D, 0xD3C6AA, 0x9DA9A0, 0xA7C080, 0x7FBBB3, 0xDBBC7F) to
            palette(0xFDF6E3, 0xEFEBD4, 0x4F5B62, 0x5C6A72, 0x8DA101, 0x3A94C5, 0xDFA000)
        ),
    AppStyle.SOLARIZED to (
        palette(0x002B36, 0x073642, 0xEEE8D5, 0x93A1A1, 0x268BD2, 0x2AA198, 0xB58900) to
            palette(0xFDF6E3, 0xEEE8D5, 0x073642, 0x586E75, 0x268BD2, 0x2AA198, 0xB58900)
        ),
    AppStyle.ONE_DARK to (
        palette(0x282C34, 0x3A404B, 0xD7DAE0, 0xABB2BF, 0x61AFEF, 0xC678DD, 0x98C379) to
            palette(0xFAFAFA, 0xE5E5E6, 0x383A42, 0x696C77, 0x4078F2, 0xA626A4, 0x50A14F)
        ),
    AppStyle.MONOKAI to (
        palette(0x272822, 0x3E3D32, 0xF8F8F2, 0xCFCFC2, 0xA6E22E, 0x66D9EF, 0xFD971F) to
            palette(0xFAFAF0, 0xE8E8DC, 0x272822, 0x5F5E52, 0x4A7A00, 0x0B7285, 0xC2185B)
        ),
    AppStyle.KANAGAWA to (
        palette(0x1F1F28, 0x2A2A37, 0xDCD7BA, 0xC8C093, 0x7E9CD8, 0x957FB8, 0x98BB6C) to
            palette(0xF2ECBC, 0xE5DDB0, 0x545464, 0x716E61, 0x4D699B, 0x624C83, 0x6F894E)
        ),
    AppStyle.AYU to (
        palette(0x1F2430, 0x2D3343, 0xCCCAC2, 0x8A9199, 0xFFCC66, 0x73D0FF, 0xF28779) to
            palette(0xFCFCFC, 0xE8E9EB, 0x5C6166, 0x787B80, 0xFA8D3E, 0x399EE6, 0xF07171)
        ),
    AppStyle.NIGHT_OWL to (
        palette(0x011627, 0x0B2942, 0xD6DEEB, 0x8BA7C0, 0x82AAFF, 0xC792EA, 0xADDB67) to
            palette(0xFBFBFB, 0xE0E7EA, 0x403F53, 0x5F6475, 0x4876D6, 0x994CC3, 0x2AA298)
        ),
    AppStyle.GITHUB to (
        palette(0x0D1117, 0x21262D, 0xE6EDF3, 0x8B949E, 0x58A6FF, 0xBC8CFF, 0x3FB950) to
            palette(0xFFFFFF, 0xEAEEF2, 0x1F2328, 0x59636E, 0x0969DA, 0x8250DF, 0x1A7F37)
        ),
    AppStyle.HORIZON to (
        palette(0x1C1E26, 0x2E303E, 0xE0E0E0, 0xA0A1A7, 0xE95678, 0x25B0BC, 0xFAB795) to
            palette(0xFDF0ED, 0xF5DCD5, 0x1C1E26, 0x6F6F70, 0xDA103F, 0x1D8991, 0xF6661E)
        ),
    AppStyle.MATERIAL_OCEAN to (
        palette(0x0F111A, 0x1F2233, 0xEEFFFF, 0x8F93A2, 0x84FFFF, 0x82AAFF, 0xC3E88D) to
            palette(0xF4FAFF, 0xDCE8F2, 0x263238, 0x546E7A, 0x00838F, 0x3F51B5, 0x558B2F)
        ),
    AppStyle.SYNTHWAVE to (
        palette(0x262335, 0x34294F, 0xF4EEE4, 0xB6B1C9, 0xFF7EDB, 0x36F9F6, 0xFEDE5D) to
            palette(0xFBF3FF, 0xEBDDF5, 0x2A2139, 0x6B5B7B, 0xC2177F, 0x00838F, 0xB26B00)
        ),
)

internal fun contrast(a: Color, b: Color): Float {
    val x = a.luminance() + 0.05f
    val y = b.luminance() + 0.05f
    return if (x > y) x / y else y / x
}

private fun mix(a: Color, b: Color, t: Float) =
    Color(a.red + (b.red - a.red) * t, a.green + (b.green - a.green) * t, a.blue + (b.blue - a.blue) * t)

/** [color] moved toward white / black only as far as needed to be readable on [on]. */
private fun readable(color: Color, on: Color, dark: Boolean): Color {
    var t = 0f
    var c = color
    while (contrast(c, on) < 4.6f && t < 1f) {
        t += 0.04f
        c = mix(color, if (dark) Color.White else Color.Black, t.coerceAtMost(1f))
    }
    return c
}

/** Text on a filled color: dark or light, whichever reads better. */
private fun textOn(c: Color): Color {
    val d = Color(0xFF14141A)
    return if (contrast(c, d) >= contrast(c, Color.White)) d else Color.White
}

private fun Palette.scheme(dark: Boolean): ColorScheme {
    val highest = surface
    val high = mix(bg, surface, 0.75f)
    val mid = mix(bg, surface, 0.5f)
    val low = mix(bg, surface, 0.3f)
    val lowest = if (dark) mix(bg, Color.Black, 0.2f) else mix(bg, Color.White, 0.6f)
    val text = readable(text, highest, dark)
    val muted = readable(muted, highest, dark)
    val p = readable(primary, highest, dark)
    val s = readable(secondary, highest, dark)
    val t = readable(tertiary, highest, dark)
    // Boxes in a soft version of the color
    fun box(c: Color) = mix(bg, c, if (dark) 0.28f else 0.22f)
    val pBox = box(p)
    val sBox = box(s)
    val tBox = box(t)
    // Headings in the main color also sit on these boxes
    val pp = readable(p, sBox, dark)
    return if (dark) darkColorScheme(
        primary = pp, onPrimary = textOn(pp), primaryContainer = pBox, onPrimaryContainer = readable(text, pBox, true),
        secondary = s, onSecondary = textOn(s), secondaryContainer = sBox, onSecondaryContainer = readable(text, sBox, true),
        tertiary = t, onTertiary = textOn(t), tertiaryContainer = tBox, onTertiaryContainer = readable(text, tBox, true),
        background = bg, onBackground = text, surface = bg, onSurface = text,
        surfaceVariant = highest, onSurfaceVariant = muted, surfaceContainerLowest = lowest, surfaceContainerLow = low,
        surfaceContainer = mid, surfaceContainerHigh = high, surfaceContainerHighest = highest,
        outline = muted, outlineVariant = mix(bg, muted, 0.4f), inversePrimary = mix(p, Color.Black, 0.4f),
    ) else lightColorScheme(
        primary = pp, onPrimary = textOn(pp), primaryContainer = pBox, onPrimaryContainer = readable(text, pBox, false),
        secondary = s, onSecondary = textOn(s), secondaryContainer = sBox, onSecondaryContainer = readable(text, sBox, false),
        tertiary = t, onTertiary = textOn(t), tertiaryContainer = tBox, onTertiaryContainer = readable(text, tBox, false),
        background = bg, onBackground = text, surface = bg, onSurface = text,
        surfaceVariant = highest, onSurfaceVariant = muted, surfaceContainerLowest = lowest, surfaceContainerLow = low,
        surfaceContainer = mid, surfaceContainerHigh = high, surfaceContainerHighest = highest,
        outline = muted, outlineVariant = mix(bg, muted, 0.4f), inversePrimary = mix(p, Color.White, 0.4f),
    )
}

private val schemes: Map<AppStyle, Pair<ColorScheme, ColorScheme>> by lazy {
    palettes.mapValues { (_, v) -> v.first.scheme(true) to v.second.scheme(false) }
}

/** Colors of a theme; null = Material (normal palette or wallpaper colors). */
fun styleScheme(style: AppStyle, dark: Boolean): ColorScheme? = schemes[style]?.let { if (dark) it.first else it.second }

/** Widget colors that match the chosen theme (Material falls back to the normal palette). */
fun widgetColorsFor(context: Context): androidx.glance.color.ColorProviders {
    val style = com.nisredvoznje.app.data.ChristmasSeason.effective(PinStore.prefs(context), AppStyle.read(PinStore.prefs(context)))
    return ColorProviders(
        light = styleScheme(style, false) ?: LightColors,
        dark = styleScheme(style, true) ?: DarkColors,
    )
}
