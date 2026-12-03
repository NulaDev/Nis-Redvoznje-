package com.nisredvoznje.app.ui.theme

import com.nisredvoznje.app.data.AppStyle
import org.junit.Assert.assertTrue
import org.junit.Test

/** Text must be readable in every theme, light and dark (4.5 : 1). */
class ThemeContrastTest {
    @Test fun readable() {
        val bad = mutableListOf<String>()
        for (style in AppStyle.entries) for (dark in listOf(true, false)) {
            val c = styleScheme(style, dark) ?: continue
            listOf(
                Triple("text", c.onSurface, c.surfaceContainerHighest), Triple("text bg", c.onBackground, c.background),
                Triple("muted", c.onSurfaceVariant, c.surfaceContainerHighest), Triple("muted bg", c.onSurfaceVariant, c.background),
                Triple("primary", c.primary, c.surfaceContainerHighest), Triple("primary bg", c.primary, c.background),
                Triple("primary on secondary box", c.primary, c.secondaryContainer),
                Triple("tertiary", c.tertiary, c.surfaceContainerHighest), Triple("tertiary bg", c.tertiary, c.background),
                Triple("onPrimary", c.onPrimary, c.primary), Triple("onSecondary", c.onSecondary, c.secondary), Triple("onTertiary", c.onTertiary, c.tertiary),
                Triple("primary box", c.onPrimaryContainer, c.primaryContainer),
                Triple("secondary box", c.onSecondaryContainer, c.secondaryContainer),
                Triple("tertiary box", c.onTertiaryContainer, c.tertiaryContainer),
            ).forEach { (n, a, b) -> contrast(a, b).let { if (it < 4.5f) bad += "$style dark=$dark $n $it" } }
        }
        assertTrue(bad.joinToString("\n"), bad.isEmpty())
    }

    @Test fun everyThemeHasColors() =
        assertTrue(AppStyle.entries.filter { it != AppStyle.MATERIAL }.all { styleScheme(it, true) != null && styleScheme(it, false) != null })
}
