package com.nisredvoznje.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nisredvoznje.app.data.UiStyle

/**
 * Styles change shapes and how cards stand out, never the hues: every color below is made
 * from the chosen color theme, so each style works with every theme (light, dark, pure black, wallpaper colors).
 */
val LocalUiStyle = staticCompositionLocalOf { UiStyle.MATERIAL }

/** Corner size of the big cards on each style. */
private fun cardCorner(style: UiStyle): Dp = when (style) {
    UiStyle.MATERIAL -> 24.dp
    UiStyle.SOFT -> 26.dp
    UiStyle.GLASS -> 22.dp
    UiStyle.CLEAR -> 32.dp
}

/** Shape for the big cards (bus rows, stops, alerts): follows the chosen style. */
@Composable
@ReadOnlyComposable
fun cardShape(): Shape = RoundedCornerShape(cardCorner(LocalUiStyle.current))

internal fun shapesFor(style: UiStyle): Shapes {
    fun s(a: Int, b: Int, c: Int, d: Int, e: Int) = Shapes(
        extraSmall = RoundedCornerShape(a.dp),
        small = RoundedCornerShape(b.dp),
        medium = RoundedCornerShape(c.dp),
        large = RoundedCornerShape(d.dp),
        extraLarge = RoundedCornerShape(e.dp),
    )
    return when (style) {
        UiStyle.MATERIAL -> s(8, 12, 20, 28, 36)
        UiStyle.SOFT -> s(10, 14, 22, 26, 32)
        UiStyle.GLASS -> s(8, 12, 18, 24, 30)
        UiStyle.CLEAR -> s(12, 16, 24, 32, 40)
    }
}

/** The theme's colors, arranged the way the style wants them. */
fun ColorScheme.styled(style: UiStyle, dark: Boolean): ColorScheme = when (style) {
    UiStyle.MATERIAL -> this

    // Plain backdrop, cards clearly lifted from it (light: grey page, white cards; dark: deeper page)
    UiStyle.SOFT -> {
        val back = if (dark) mix(background, Color.Black, 0.5f) else mix(background, onBackground, 0.05f)
        val card = if (dark) mix(surfaceContainerHigh, onSurface, 0.03f) else mix(background, Color.White, 0.85f)
        copy(
            background = back, surface = back,
            surfaceContainerLowest = if (dark) mix(back, card, 0.3f) else card,
            surfaceContainerLow = mix(back, card, 0.55f),
            surfaceContainer = mix(back, card, 0.8f),
            surfaceContainerHigh = card,
            surfaceContainerHighest = mix(card, onSurface, if (dark) 0.06f else 0.05f),
        )
    }

    // Frosted glass: every card carries a soft tint of the theme's main color
    UiStyle.GLASS -> {
        val back = mix(background, primary, if (dark) 0.03f else 0.02f)
        fun glass(t: Float) = mix(back, primary, t)
        copy(
            background = back, surface = back,
            surfaceContainerLowest = glass(if (dark) 0.04f else 0.03f),
            surfaceContainerLow = glass(if (dark) 0.07f else 0.05f),
            surfaceContainer = glass(if (dark) 0.10f else 0.08f),
            surfaceContainerHigh = glass(if (dark) 0.14f else 0.11f),
            surfaceContainerHighest = glass(if (dark) 0.19f else 0.15f),
            outlineVariant = mix(outlineVariant, primary, 0.2f),
        )
    }

    // See-through look: cards barely apart from the page, with a hint of the third theme color
    UiStyle.CLEAR -> {
        val tint = mix(background, tertiary, if (dark) 0.06f else 0.04f)
        fun clear(t: Float) = mix(background, mix(surfaceContainerHigh, tint, 0.5f), t)
        copy(
            surfaceContainerLowest = clear(0.15f),
            surfaceContainerLow = clear(0.3f),
            surfaceContainer = clear(0.45f),
            surfaceContainerHigh = clear(0.6f),
            surfaceContainerHighest = clear(0.8f),
        )
    }
}
