package com.nisredvoznje.app.ui.theme

import android.content.Context
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.glance.material3.ColorProviders
import com.nisredvoznje.app.data.AppStyle
import com.nisredvoznje.app.data.PinStore

/*
 * App styles inspired by phone makers' own looks (colors and corner shapes only —
 * no logos, icons or fonts of theirs). MATERIAL = the default Material 3 Expressive look.
 */

// ---------- Samsung-like (One UI): bright blue, pure white cards on light grey, black in dark ----------
private val OneUiLight = lightColorScheme(
    primary = Color(0xFF0381FE), onPrimary = Color.White,
    primaryContainer = Color(0xFFD9ECFF), onPrimaryContainer = Color(0xFF002E5C),
    secondary = Color(0xFF5E6A78), onSecondary = Color.White,
    secondaryContainer = Color(0xFFE6EEF7), onSecondaryContainer = Color(0xFF1F2A36),
    tertiary = Color(0xFFB4447A), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFD9E6), onTertiaryContainer = Color(0xFF4A0F2C),
    background = Color(0xFFF6F6F6), onBackground = Color(0xFF000000),
    surface = Color(0xFFF6F6F6), onSurface = Color(0xFF000000),
    surfaceVariant = Color(0xFFEDEDED), onSurfaceVariant = Color(0xFF6E6E6E),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White,
    surfaceContainer = Color.White, surfaceContainerHigh = Color(0xFFFFFFFF),
    surfaceContainerHighest = Color(0xFFEDEDED),
    outline = Color(0xFFBDBDBD), outlineVariant = Color(0xFFE3E3E3),
)
private val OneUiDark = darkColorScheme(
    primary = Color(0xFF3E91FF), onPrimary = Color(0xFF00213F),
    primaryContainer = Color(0xFF0F3E6E), onPrimaryContainer = Color(0xFFD6E8FF),
    secondary = Color(0xFFB7C3D1), onSecondary = Color(0xFF1F2A36),
    secondaryContainer = Color(0xFF252B33), onSecondaryContainer = Color(0xFFDDE6F0),
    tertiary = Color(0xFFFF8FB8), onTertiary = Color(0xFF4A0F2C),
    tertiaryContainer = Color(0xFF5E2240), onTertiaryContainer = Color(0xFFFFD9E6),
    background = Color.Black, onBackground = Color(0xFFFAFAFA),
    surface = Color.Black, onSurface = Color(0xFFFAFAFA),
    surfaceVariant = Color(0xFF252525), onSurfaceVariant = Color(0xFFA3A3A3),
    surfaceContainerLowest = Color.Black, surfaceContainerLow = Color(0xFF171717),
    surfaceContainer = Color(0xFF1E1E1E), surfaceContainerHigh = Color(0xFF1E1E1E),
    surfaceContainerHighest = Color(0xFF2E2E2E),
    outline = Color(0xFF5A5A5A), outlineVariant = Color(0xFF333333),
)

// ---------- Huawei-like (HarmonyOS): deep blue, cool grey background, softer corners ----------
private val HarmonyLight = lightColorScheme(
    primary = Color(0xFF0A59F7), onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE7FE), onPrimaryContainer = Color(0xFF002A7A),
    secondary = Color(0xFF5B6270), onSecondary = Color.White,
    secondaryContainer = Color(0xFFE6ECF5), onSecondaryContainer = Color(0xFF1B2433),
    tertiary = Color(0xFFE84026), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFE1DB), onTertiaryContainer = Color(0xFF5C1208),
    background = Color(0xFFF1F3F5), onBackground = Color(0xFF182431),
    surface = Color(0xFFF1F3F5), onSurface = Color(0xFF182431),
    surfaceVariant = Color(0xFFE5E8EC), onSurfaceVariant = Color(0xFF66727F),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White,
    surfaceContainer = Color.White, surfaceContainerHigh = Color.White,
    surfaceContainerHighest = Color(0xFFE0E3E7),
    outline = Color(0xFFC6CCD2), outlineVariant = Color(0xFFE0E3E7),
)
private val HarmonyDark = darkColorScheme(
    primary = Color(0xFF317AF7), onPrimary = Color.White,
    primaryContainer = Color(0xFF15336B), onPrimaryContainer = Color(0xFFD8E4FF),
    secondary = Color(0xFFB4BDCB), onSecondary = Color(0xFF1B2433),
    secondaryContainer = Color(0xFF262A30), onSecondaryContainer = Color(0xFFDDE3EC),
    tertiary = Color(0xFFFF6E54), onTertiary = Color(0xFF5C1208),
    tertiaryContainer = Color(0xFF6B2216), onTertiaryContainer = Color(0xFFFFE1DB),
    background = Color.Black, onBackground = Color(0xFFE5E8EB),
    surface = Color.Black, onSurface = Color(0xFFE5E8EB),
    surfaceVariant = Color(0xFF2A2C2F), onSurfaceVariant = Color(0xFF9AA2AB),
    surfaceContainerLowest = Color.Black, surfaceContainerLow = Color(0xFF1A1B1D),
    surfaceContainer = Color(0xFF202224), surfaceContainerHigh = Color(0xFF202224),
    surfaceContainerHighest = Color(0xFF333538),
    outline = Color(0xFF4A4F55), outlineVariant = Color(0xFF2E3135),
)

// ---------- Xiaomi-like (HyperOS): clean white/black, blue accent, orange highlights ----------
private val HyperLight = lightColorScheme(
    primary = Color(0xFF3482FF), onPrimary = Color.White,
    primaryContainer = Color(0xFFE1ECFF), onPrimaryContainer = Color(0xFF0B2A5E),
    secondary = Color(0xFF5F6368), onSecondary = Color.White,
    secondaryContainer = Color(0xFFF0F1F3), onSecondaryContainer = Color(0xFF202124),
    tertiary = Color(0xFFFF6A00), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFE6D5), onTertiaryContainer = Color(0xFF5A2300),
    background = Color(0xFFF7F7F7), onBackground = Color.Black,
    surface = Color(0xFFF7F7F7), onSurface = Color.Black,
    surfaceVariant = Color(0xFFEFEFEF), onSurfaceVariant = Color(0xFF8C8C8C),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White,
    surfaceContainer = Color.White, surfaceContainerHigh = Color.White,
    surfaceContainerHighest = Color(0xFFE6E6E6),
    outline = Color(0xFFCCCCCC), outlineVariant = Color(0xFFE6E6E6),
)
private val HyperDark = darkColorScheme(
    primary = Color(0xFF4C93FF), onPrimary = Color(0xFF0B2A5E),
    primaryContainer = Color(0xFF16325C), onPrimaryContainer = Color(0xFFDCE8FF),
    secondary = Color(0xFFBDBDBD), onSecondary = Color(0xFF202124),
    secondaryContainer = Color(0xFF242426), onSecondaryContainer = Color(0xFFE6E6E6),
    tertiary = Color(0xFFFF8A3D), onTertiary = Color(0xFF5A2300),
    tertiaryContainer = Color(0xFF6B3000), onTertiaryContainer = Color(0xFFFFE6D5),
    background = Color.Black, onBackground = Color.White,
    surface = Color.Black, onSurface = Color.White,
    surfaceVariant = Color(0xFF242426), onSurfaceVariant = Color(0xFF8C8C8C),
    surfaceContainerLowest = Color.Black, surfaceContainerLow = Color(0xFF141414),
    surfaceContainer = Color(0xFF1C1C1E), surfaceContainerHigh = Color(0xFF1C1C1E),
    surfaceContainerHighest = Color(0xFF2C2C2E),
    outline = Color(0xFF4D4D4D), outlineVariant = Color(0xFF2C2C2E),
)

// ---------- Honor-like (MagicOS): vivid blue, violet highlights, very round cards ----------
private val MagicLight = lightColorScheme(
    primary = Color(0xFF256FFF), onPrimary = Color.White,
    primaryContainer = Color(0xFFDDE7FF), onPrimaryContainer = Color(0xFF00296E),
    secondary = Color(0xFF5C6273), onSecondary = Color.White,
    secondaryContainer = Color(0xFFEAEDF5), onSecondaryContainer = Color(0xFF1C2130),
    tertiary = Color(0xFF8A4BFF), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFEDE1FF), onTertiaryContainer = Color(0xFF30106B),
    background = Color(0xFFF2F2F2), onBackground = Color(0xFF111111),
    surface = Color(0xFFF2F2F2), onSurface = Color(0xFF111111),
    surfaceVariant = Color(0xFFE8E8EA), onSurfaceVariant = Color(0xFF75777D),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White,
    surfaceContainer = Color.White, surfaceContainerHigh = Color.White,
    surfaceContainerHighest = Color(0xFFE6E6E8),
    outline = Color(0xFFC8C9CE), outlineVariant = Color(0xFFE3E4E8),
)
private val MagicDark = darkColorScheme(
    primary = Color(0xFF5A90FF), onPrimary = Color(0xFF00296E),
    primaryContainer = Color(0xFF173A80), onPrimaryContainer = Color(0xFFDDE7FF),
    secondary = Color(0xFFBEC3D2), onSecondary = Color(0xFF1C2130),
    secondaryContainer = Color(0xFF26282E), onSecondaryContainer = Color(0xFFE0E3EC),
    tertiary = Color(0xFFB794FF), onTertiary = Color(0xFF30106B),
    tertiaryContainer = Color(0xFF4A2A8A), onTertiaryContainer = Color(0xFFEDE1FF),
    background = Color.Black, onBackground = Color(0xFFF0F0F0),
    surface = Color.Black, onSurface = Color(0xFFF0F0F0),
    surfaceVariant = Color(0xFF26272A), onSurfaceVariant = Color(0xFF9EA1A8),
    surfaceContainerLowest = Color.Black, surfaceContainerLow = Color(0xFF161618),
    surfaceContainer = Color(0xFF1E1E20), surfaceContainerHigh = Color(0xFF1E1E20),
    surfaceContainerHighest = Color(0xFF2E2E31),
    outline = Color(0xFF55575D), outlineVariant = Color(0xFF2F3034),
)

// ---------- Motorola-like: close to plain Android, deep teal accent, coral highlights ----------
private val MotoLight = lightColorScheme(
    primary = Color(0xFF00687A), onPrimary = Color.White,
    primaryContainer = Color(0xFFB2EBF5), onPrimaryContainer = Color(0xFF001F26),
    secondary = Color(0xFF4B6268), onSecondary = Color.White,
    secondaryContainer = Color(0xFFCEE7EE), onSecondaryContainer = Color(0xFF061F24),
    tertiary = Color(0xFFD9534F), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFDAD6), onTertiaryContainer = Color(0xFF410003),
    background = Color(0xFFF5FAFB), onBackground = Color(0xFF171D1E),
    surface = Color(0xFFF5FAFB), onSurface = Color(0xFF171D1E),
    surfaceVariant = Color(0xFFDBE4E6), onSurfaceVariant = Color(0xFF3F484A),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFEFF5F6),
    surfaceContainer = Color(0xFFE9EFF0), surfaceContainerHigh = Color(0xFFE3E9EA),
    surfaceContainerHighest = Color(0xFFDEE3E5),
    outline = Color(0xFF6F797A), outlineVariant = Color(0xFFBFC8CA),
)
private val MotoDark = darkColorScheme(
    primary = Color(0xFF55D6EE), onPrimary = Color(0xFF003640),
    primaryContainer = Color(0xFF004E5C), onPrimaryContainer = Color(0xFFB2EBF5),
    secondary = Color(0xFFB2CBD2), onSecondary = Color(0xFF1D3439),
    secondaryContainer = Color(0xFF334A50), onSecondaryContainer = Color(0xFFCEE7EE),
    tertiary = Color(0xFFFFB4AB), onTertiary = Color(0xFF690005),
    tertiaryContainer = Color(0xFF93000A), onTertiaryContainer = Color(0xFFFFDAD6),
    background = Color(0xFF0E1415), onBackground = Color(0xFFDEE3E5),
    surface = Color(0xFF0E1415), onSurface = Color(0xFFDEE3E5),
    surfaceVariant = Color(0xFF3F484A), onSurfaceVariant = Color(0xFFBFC8CA),
    surfaceContainerLowest = Color(0xFF090F10), surfaceContainerLow = Color(0xFF171D1E),
    surfaceContainer = Color(0xFF1B2122), surfaceContainerHigh = Color(0xFF252B2C),
    surfaceContainerHighest = Color(0xFF303637),
    outline = Color(0xFF899294), outlineVariant = Color(0xFF3F484A),
)

/** Colors for a style; null = Material (normal palette or wallpaper colors). */
fun styleScheme(style: AppStyle, dark: Boolean): ColorScheme? = when (style) {
    AppStyle.MATERIAL -> null
    AppStyle.ONE_UI -> if (dark) OneUiDark else OneUiLight
    AppStyle.HARMONY -> if (dark) HarmonyDark else HarmonyLight
    AppStyle.HYPER -> if (dark) HyperDark else HyperLight
    AppStyle.MAGIC -> if (dark) MagicDark else MagicLight
    AppStyle.MOTO -> if (dark) MotoDark else MotoLight
}

private fun shapes(xs: Int, s: Int, m: Int, l: Int, xl: Int) = Shapes(
    extraSmall = RoundedCornerShape(xs.dp),
    small = RoundedCornerShape(s.dp),
    medium = RoundedCornerShape(m.dp),
    large = RoundedCornerShape(l.dp),
    extraLarge = RoundedCornerShape(xl.dp),
)

/** Corner shapes per style (One UI = very round, HarmonyOS = softer, HyperOS = in between). */
fun styleShapes(style: AppStyle): Shapes? = when (style) {
    AppStyle.MATERIAL -> null
    AppStyle.ONE_UI -> shapes(10, 16, 22, 26, 30)
    AppStyle.HARMONY -> shapes(8, 12, 16, 20, 24)
    AppStyle.HYPER -> shapes(10, 14, 20, 24, 28)
    AppStyle.MAGIC -> shapes(12, 18, 24, 28, 32)
    AppStyle.MOTO -> shapes(6, 10, 14, 20, 24)
}

/** Widget colors that match the chosen style (Material falls back to the normal palette). */
fun widgetColorsFor(context: Context): androidx.glance.color.ColorProviders {
    val style = AppStyle.read(PinStore.prefs(context))
    return ColorProviders(
        light = styleScheme(style, false) ?: LightColors,
        dark = styleScheme(style, true) ?: DarkColors,
    )
}
