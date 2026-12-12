package com.nisredvoznje.app.ui.theme

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

// Calm Material blue palette (Material Theme Builder default blue).
internal val LightColors = lightColorScheme(
    primary = Color(0xFF415F91),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD6E3FF),
    onPrimaryContainer = Color(0xFF284777),
    secondary = Color(0xFF565F71),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFDAE2F9),
    onSecondaryContainer = Color(0xFF3E4759),
    tertiary = Color(0xFF705575),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFAD8FD),
    onTertiaryContainer = Color(0xFF573E5C),
    background = Color(0xFFF9F9FF),
    onBackground = Color(0xFF191C20),
    surface = Color(0xFFF9F9FF),
    onSurface = Color(0xFF191C20),
    surfaceVariant = Color(0xFFE0E2EC),
    onSurfaceVariant = Color(0xFF44474E),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF3F3FA),
    surfaceContainer = Color(0xFFEDEDF4),
    surfaceContainerHigh = Color(0xFFE7E8EE),
    surfaceContainerHighest = Color(0xFFE2E2E9),
    outline = Color(0xFF74777F),
    outlineVariant = Color(0xFFC4C6D0),
)

internal val DarkColors = darkColorScheme(
    primary = Color(0xFFAAC7FF),
    onPrimary = Color(0xFF0A305F),
    primaryContainer = Color(0xFF284777),
    onPrimaryContainer = Color(0xFFD6E3FF),
    secondary = Color(0xFFBEC6DC),
    onSecondary = Color(0xFF283141),
    secondaryContainer = Color(0xFF3E4759),
    onSecondaryContainer = Color(0xFFDAE2F9),
    tertiary = Color(0xFFDDBCE0),
    onTertiary = Color(0xFF3F2844),
    tertiaryContainer = Color(0xFF573E5C),
    onTertiaryContainer = Color(0xFFFAD8FD),
    background = Color(0xFF111318),
    onBackground = Color(0xFFE2E2E9),
    surface = Color(0xFF111318),
    onSurface = Color(0xFFE2E2E9),
    surfaceVariant = Color(0xFF44474E),
    onSurfaceVariant = Color(0xFFC4C6D0),
    surfaceContainerLowest = Color(0xFF0C0E13),
    surfaceContainerLow = Color(0xFF191C20),
    surfaceContainer = Color(0xFF1D2024),
    surfaceContainerHigh = Color(0xFF282A2F),
    surfaceContainerHighest = Color(0xFF33353A),
    outline = Color(0xFF8E9099),
    outlineVariant = Color(0xFF44474E),
)

// Expressive = bigger, rounder corners.
private val ExpressiveShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp),
)

/** The colors of a look (also for its small preview in Settings). */
fun appColorScheme(
    context: android.content.Context,
    darkTheme: Boolean,
    dynamicColor: Boolean,
    amoled: Boolean,
    style: com.nisredvoznje.app.data.AppStyle,
): ColorScheme {
    val styled = styleScheme(style, darkTheme)
    val colors = when {
        styled != null -> styled
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        darkTheme -> DarkColors
        else -> LightColors
    }
    // Pure black backgrounds in dark mode (OLED screens save battery).
    return if (darkTheme && amoled) colors.copy(
        background = Color.Black,
        surface = Color.Black,
        surfaceContainerLowest = Color.Black,
        surfaceContainerLow = Color(0xFF0B0B0D),
        surfaceContainer = Color(0xFF121215),
        surfaceContainerHigh = Color(0xFF1A1A1E),
        surfaceContainerHighest = Color(0xFF232328),
    ) else colors
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun NisRedvoznjeTheme(
    darkTheme: Boolean,
    dynamicColor: Boolean,
    amoled: Boolean = false,
    style: com.nisredvoznje.app.data.AppStyle = com.nisredvoznje.app.data.AppStyle.MATERIAL,
    /** Accessibility: text size in the app (1 = normal), high contrast, simple view. */
    a11y: A11y = A11y(),
    /** Fade colors when the theme changes (off in light mode). */
    fadeColors: Boolean = true,
    content: @Composable () -> Unit,
) {
    // Supporter pack: a premium look falls back to Default for non-supporters
    @Suppress("NAME_SHADOWING") val style = com.nisredvoznje.app.ui.Premium.style(style)
    val context = LocalContext.current
    val savedFont by AppFont.state(context).collectAsState()
    // Supporter pack: a premium font or look falls back to the free one for non-supporters
    val font = com.nisredvoznje.app.ui.Premium.font(savedFont)
    val typography = androidx.compose.runtime.remember(font) { typographyFor(font) }
    val base = appColorScheme(context, darkTheme, dynamicColor, amoled, style)
    val finalColors = if (a11y.highContrast) base.highContrast(darkTheme) else base
    // Bigger text: scales every text in the app, on top of the phone's own text size
    val density = androidx.compose.ui.platform.LocalDensity.current
    val scaled = androidx.compose.ui.unit.Density(density.density, density.fontScale * a11y.textScale)
    androidx.compose.runtime.CompositionLocalProvider(
        LocalA11y provides a11y,
        androidx.compose.ui.platform.LocalDensity provides scaled,
    ) {
        MaterialExpressiveTheme(
            colorScheme = if (fadeColors) finalColors.animated() else finalColors,
            motionScheme = MotionScheme.expressive(),
            shapes = ExpressiveShapes,
            typography = typography,
        ) {
            // Text without a style of its own follows the chosen font too
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.material3.LocalTextStyle provides androidx.compose.material3.LocalTextStyle.current.copy(
                    fontFamily = if (font == AppFont.PHONE) null else font.family,
                ),
                content = content,
            )
        }
    }
}

/** Accessibility choices the screens need to know about (Settings → Accessibility). */
data class A11y(val textScale: Float = 1f, val highContrast: Boolean = false, val simpleView: Boolean = false)

// A normal (not static) local: rows that read it, also inside lazy lists, redraw as soon as a switch changes
val LocalA11y = androidx.compose.runtime.compositionLocalOf { A11y() }

/**
 * High contrast: the same theme colors, but grey text becomes full text color, outlines get much stronger
 * and text on colored boxes moves toward black / white. Readable in sunlight and with weak eyes.
 */
private fun ColorScheme.highContrast(dark: Boolean): ColorScheme {
    // Text goes all the way toward black (light) / white (dark); the page the other way
    val ink = if (dark) Color.White else Color.Black
    val paper = if (dark) Color.Black else Color.White
    fun mix(c: Color, to: Color, t: Float) = Color(
        c.red + (to.red - c.red) * t, c.green + (to.green - c.green) * t, c.blue + (to.blue - c.blue) * t, c.alpha,
    )
    val page = mix(background, paper, if (dark) 0.6f else 0.75f)
    val text = mix(onSurface, ink, 0.9f)
    return copy(
        background = page, surface = page,
        onBackground = text, onSurface = text,
        onSurfaceVariant = mix(onSurface, ink, 0.8f), // no grey "small print"
        onPrimaryContainer = mix(onPrimaryContainer, ink, 0.85f),
        onSecondaryContainer = mix(onSecondaryContainer, ink, 0.85f),
        onTertiaryContainer = mix(onTertiaryContainer, ink, 0.85f),
        primary = mix(primary, ink, 0.35f),
        secondary = mix(secondary, ink, 0.35f),
        tertiary = mix(tertiary, ink, 0.35f),
        outline = mix(onSurface, ink, 0.7f),
        outlineVariant = mix(outline, ink, 0.55f),
    )
}

/** Fades every color to the new theme instead of switching at once (no flash). */
@Composable
private fun ColorScheme.animated(): ColorScheme {
    val spec = tween<Color>(durationMillis = 450)
    @Composable
    fun a(c: Color): Color = animateColorAsState(c, spec, label = "themeColor").value
    return copy(
        primary = a(primary),
        onPrimary = a(onPrimary),
        primaryContainer = a(primaryContainer),
        onPrimaryContainer = a(onPrimaryContainer),
        secondary = a(secondary),
        onSecondary = a(onSecondary),
        secondaryContainer = a(secondaryContainer),
        onSecondaryContainer = a(onSecondaryContainer),
        tertiary = a(tertiary),
        onTertiary = a(onTertiary),
        tertiaryContainer = a(tertiaryContainer),
        onTertiaryContainer = a(onTertiaryContainer),
        background = a(background),
        onBackground = a(onBackground),
        surface = a(surface),
        onSurface = a(onSurface),
        surfaceVariant = a(surfaceVariant),
        onSurfaceVariant = a(onSurfaceVariant),
        surfaceContainerLowest = a(surfaceContainerLowest),
        surfaceContainerLow = a(surfaceContainerLow),
        surfaceContainer = a(surfaceContainer),
        surfaceContainerHigh = a(surfaceContainerHigh),
        surfaceContainerHighest = a(surfaceContainerHighest),
        outline = a(outline),
        outlineVariant = a(outlineVariant),
    )
}
