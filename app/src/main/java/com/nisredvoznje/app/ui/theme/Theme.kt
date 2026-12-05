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
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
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
            colorScheme = finalColors.animated(),
            motionScheme = MotionScheme.expressive(),
            shapes = ExpressiveShapes,
            typography = Typography(),
            content = content,
        )
    }
}

/** Accessibility choices the screens need to know about (Settings → Accessibility). */
data class A11y(val textScale: Float = 1f, val highContrast: Boolean = false, val simpleView: Boolean = false)

val LocalA11y = androidx.compose.runtime.staticCompositionLocalOf { A11y() }

/**
 * High contrast: the same theme colors, but grey text becomes full text color, outlines get much stronger
 * and text on colored boxes moves toward black / white. Readable in sunlight and with weak eyes.
 */
private fun ColorScheme.highContrast(dark: Boolean): ColorScheme {
    val max = if (dark) Color.White else Color.Black
    fun toward(c: Color, t: Float) = Color(
        c.red + (max.red - c.red) * t, c.green + (max.green - c.green) * t, c.blue + (max.blue - c.blue) * t, c.alpha,
    )
    return copy(
        onBackground = toward(onBackground, 0.6f),
        onSurface = toward(onSurface, 0.6f),
        onSurfaceVariant = toward(onSurface, 0.6f),
        onPrimaryContainer = toward(onPrimaryContainer, 0.6f),
        onSecondaryContainer = toward(onSecondaryContainer, 0.6f),
        onTertiaryContainer = toward(onTertiaryContainer, 0.6f),
        primary = toward(primary, 0.25f),
        outline = toward(outline, 0.6f),
        outlineVariant = toward(outlineVariant, 0.5f),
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
