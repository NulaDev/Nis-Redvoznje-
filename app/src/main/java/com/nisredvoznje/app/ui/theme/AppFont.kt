package com.nisredvoznje.app.ui.theme

import android.content.Context
import android.os.Build
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.core.content.edit
import com.nisredvoznje.app.R
import com.nisredvoznje.app.data.PinStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * The app's font (Settings → Look → Font). PHONE = the phone's own font: on Samsung that's the font picked in
 * Samsung's Settings → Font style, so it's called "Samsung font" there. The fancy ones come with the app
 * (res/font, Latin letters only; licenses in assets/licenses). Widgets can't use them (Android limit).
 */
enum class AppFont(val key: String, val res: Int?, val name0: String, val maxWeight: Int, val variable: Boolean) {
    PHONE("phone", null, "", 900, false),
    /** Comfortaa: round and geometric */
    ROUND("comfortaa", R.font.comfortaa, "Comfortaa", 700, true),
    /** Baloo 2: soft and bubbly */
    BUBBLE("baloo", R.font.baloo, "Baloo 2", 800, true),
    /** Caveat: handwritten */
    HAND("caveat", R.font.caveat, "Caveat", 700, true),
    /** Righteous: retro signs (one weight) */
    RETRO("righteous", R.font.righteous, "Righteous", 400, false);

    /** The font family, every weight from the one file (variable fonts; one-weight fonts are drawn bolder by Android). */
    @OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
    val family: FontFamily by lazy {
        val r = res ?: return@lazy FontFamily.Default
        if (!variable) return@lazy FontFamily(Font(r, FontWeight.Normal))
        FontFamily(
            listOf(400, 500, 600, 700, 800, 900).map { w ->
                Font(r, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w.coerceAtMost(maxWeight))))
            },
        )
    }

    companion object {
        private const val KEY = "app_font"
        private var flow: MutableStateFlow<AppFont>? = null

        val isSamsung: Boolean get() = Build.MANUFACTURER.equals("samsung", ignoreCase = true)

        fun of(key: String?) = entries.firstOrNull { it.key == key } ?: PHONE

        fun state(context: Context): StateFlow<AppFont> =
            flow ?: MutableStateFlow(of(PinStore.prefs(context).getString(KEY, null))).also { flow = it }

        fun set(context: Context, font: AppFont) {
            PinStore.prefs(context).edit { putString(KEY, font.key) }
            (state(context) as MutableStateFlow).value = font
        }
    }
}

/** Material's text styles, all in [family]. */
fun typographyFor(font: AppFont): Typography {
    val base = Typography()
    if (font == AppFont.PHONE) return base
    val f = font.family
    fun TextStyle.w() = copy(fontFamily = f)
    return Typography(
        displayLarge = base.displayLarge.w(), displayMedium = base.displayMedium.w(), displaySmall = base.displaySmall.w(),
        headlineLarge = base.headlineLarge.w(), headlineMedium = base.headlineMedium.w(), headlineSmall = base.headlineSmall.w(),
        titleLarge = base.titleLarge.w(), titleMedium = base.titleMedium.w(), titleSmall = base.titleSmall.w(),
        bodyLarge = base.bodyLarge.w(), bodyMedium = base.bodyMedium.w(), bodySmall = base.bodySmall.w(),
        labelLarge = base.labelLarge.w(), labelMedium = base.labelMedium.w(), labelSmall = base.labelSmall.w(),
    )
}
