package com.nisredvoznje.app.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Color theme: Material (default or wallpaper colors) or a popular palette. Older saved names fall back to Material. */
enum class AppStyle(val label: String) {
    MATERIAL(""),
    CATPPUCCIN("Catppuccin"),
    DRACULA("Dracula"),
    NORD("Nord"),
    TOKYO_NIGHT("Tokyo Night"),
    GRUVBOX("Gruvbox"),
    ROSE_PINE("Rosé Pine"),
    EVERFOREST("Everforest"),
    SOLARIZED("Solarized"),
    ONE_DARK("One Dark"),
    MONOKAI("Monokai"),
    KANAGAWA("Kanagawa"),
    AYU("Ayu"),
    NIGHT_OWL("Night Owl"),
    GITHUB("GitHub"),
    HORIZON("Horizon"),
    MATERIAL_OCEAN("Ocean"),
    SYNTHWAVE("Synthwave");

    companion object {
        const val KEY = "app_style"
        fun read(sp: SharedPreferences): AppStyle =
            runCatching { valueOf(sp.getString(KEY, null) ?: "MATERIAL") }.getOrDefault(MATERIAL)
    }
}

/** General setting keys; the widget look is also read by the widgets. */
object GeneralPrefs {
    const val START = "start_screen"
    const val HIDE_SUBURBAN = "hide_suburban"
    const val HAPTICS = "haptics"
    const val WIDGET_SEE_THROUGH = "widget_see_through"

    fun widgetSeeThrough(context: Context) = PinStore.prefs(context).getBoolean(WIDGET_SEE_THROUGH, false)
}

/** Accessibility setting keys; also read outside the screens (walk alerts). */
object A11yPrefs {
    const val TEXT_SCALE = "a11y_text_scale"
    const val HIGH_CONTRAST = "a11y_high_contrast"
    const val STRONG_VIBRATION = "a11y_strong_vibration"
    const val SIMPLE_VIEW = "a11y_simple_view"

    /** Text size choices: normal, bigger, large, largest. */
    val textScales = listOf(1f, 1.15f, 1.3f, 1.5f)

    fun strongVibration(context: Context) = PinStore.prefs(context).getBoolean(STRONG_VIBRATION, false)
}

enum class ThemeMode {
    SYSTEM, LIGHT, DARK;

    /** Applies the mode to the whole app (window background, dialogs, system bars). */
    fun applyNightMode() = androidx.appcompat.app.AppCompatDelegate.setDefaultNightMode(
        when (this) {
            SYSTEM -> androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
            LIGHT -> androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_NO
            DARK -> androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_YES
        },
    )
}

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = false,
    val customDataUrl: String = "",
    /** Pure black dark mode (OLED screens). */
    val amoled: Boolean = false,
    val style: AppStyle = AppStyle.MATERIAL,
    /** Moving screens and buttons; off = everything changes at once. */
    val animations: Boolean = true,
    // Accessibility (Settings → Accessibility), all off until the user turns them on
    /** Text size inside the app, on top of the phone's own (1 = normal). */
    val textScale: Float = 1f,
    /** Stronger text and outlines, nothing faded. */
    val highContrast: Boolean = false,
    /** A long, strong vibration for walk alerts ("leave now"). */
    val strongVibration: Boolean = false,
    /** My stops: only the next bus of each line, big; fewer extras. */
    val simpleView: Boolean = false,
    // General (Settings → General)
    /** Which tab opens first: "auto" (My stops when something is saved there), "lines", "favorites", "nearby". */
    val startScreen: String = "auto",
    /** Lines shows only city lines (the City / Suburban / All switch goes away). */
    val hideSuburban: Boolean = false,
    /** Small vibrations on taps, the time wheel and drag and drop. */
    val haptics: Boolean = true,
    /** Home screen widgets with a see-through background. */
    val widgetSeeThrough: Boolean = false,
)

class Prefs(context: Context) {
    private val appContext = context.applicationContext
    private val sp = PinStore.prefs(context)

    /** Stops saved with ☆ on the map. */
    private val _favoriteStops = MutableStateFlow(StopArrivals.favorites(appContext))
    val favoriteStops: StateFlow<List<FavoriteStop>> = _favoriteStops.asStateFlow()

    private val _settings = MutableStateFlow(read())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private val _favorites = MutableStateFlow(PinStore.pins(sp))
    val favorites: StateFlow<Set<String>> = _favorites.asStateFlow()

    /** Pinned lines in the user's order. */
    private val _pinOrder = MutableStateFlow(PinStore.ordered(sp))
    val pinOrder: StateFlow<List<String>> = _pinOrder.asStateFlow()

    // The widget can change pins/order too (⬆ button); keep the app in sync.
    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        when (key) {
            PinStore.KEY_PINS, PinStore.KEY_ORDER -> {
                _favorites.value = PinStore.pins(sp)
                _pinOrder.value = PinStore.ordered(sp)
            }
            "favorite_stops" -> _favoriteStops.value = StopArrivals.favorites(appContext)
        }
    }

    init {
        sp.registerOnSharedPreferenceChangeListener(listener)
        SchoolCalendar.load(appContext)
    }

    fun setPinOrder(order: List<String>) = PinStore.setOrder(sp, order)

    private fun read() = AppSettings(
        themeMode = runCatching { ThemeMode.valueOf(sp.getString(KEY_THEME, null) ?: "SYSTEM") }
            .getOrDefault(ThemeMode.SYSTEM),
        dynamicColor = sp.getBoolean(KEY_DYNAMIC, false),
        customDataUrl = sp.getString(KEY_URL, "").orEmpty(),
        amoled = sp.getBoolean(KEY_AMOLED, false),
        style = AppStyle.read(sp),
        animations = sp.getBoolean(KEY_ANIMATIONS, true),
        textScale = sp.getFloat(A11yPrefs.TEXT_SCALE, 1f),
        highContrast = sp.getBoolean(A11yPrefs.HIGH_CONTRAST, false),
        strongVibration = sp.getBoolean(A11yPrefs.STRONG_VIBRATION, false),
        simpleView = sp.getBoolean(A11yPrefs.SIMPLE_VIEW, false),
        startScreen = sp.getString(GeneralPrefs.START, "auto") ?: "auto",
        hideSuburban = sp.getBoolean(GeneralPrefs.HIDE_SUBURBAN, false),
        haptics = sp.getBoolean(GeneralPrefs.HAPTICS, true),
        widgetSeeThrough = sp.getBoolean(GeneralPrefs.WIDGET_SEE_THROUGH, false),
    )

    fun setStartScreen(v: String) {
        sp.edit { putString(GeneralPrefs.START, v) }
        _settings.value = _settings.value.copy(startScreen = v)
    }

    fun setHideSuburban(on: Boolean) {
        sp.edit { putBoolean(GeneralPrefs.HIDE_SUBURBAN, on) }
        _settings.value = _settings.value.copy(hideSuburban = on)
    }

    fun setHaptics(on: Boolean) {
        sp.edit { putBoolean(GeneralPrefs.HAPTICS, on) }
        _settings.value = _settings.value.copy(haptics = on)
    }

    fun setWidgetSeeThrough(on: Boolean) {
        sp.edit { putBoolean(GeneralPrefs.WIDGET_SEE_THROUGH, on) }
        _settings.value = _settings.value.copy(widgetSeeThrough = on)
    }

    fun setTextScale(scale: Float) {
        sp.edit { putFloat(A11yPrefs.TEXT_SCALE, scale) }
        _settings.value = _settings.value.copy(textScale = scale)
    }

    fun setHighContrast(on: Boolean) {
        sp.edit { putBoolean(A11yPrefs.HIGH_CONTRAST, on) }
        _settings.value = _settings.value.copy(highContrast = on)
    }

    fun setStrongVibration(on: Boolean) {
        sp.edit { putBoolean(A11yPrefs.STRONG_VIBRATION, on) }
        _settings.value = _settings.value.copy(strongVibration = on)
    }

    fun setSimpleView(on: Boolean) {
        sp.edit { putBoolean(A11yPrefs.SIMPLE_VIEW, on) }
        _settings.value = _settings.value.copy(simpleView = on)
    }

    fun setAnimations(enabled: Boolean) {
        sp.edit { putBoolean(KEY_ANIMATIONS, enabled) }
        _settings.value = _settings.value.copy(animations = enabled)
    }

    fun setAmoled(enabled: Boolean) {
        sp.edit { putBoolean(KEY_AMOLED, enabled) }
        _settings.value = _settings.value.copy(amoled = enabled)
    }

    // ---- line badge colors ----
    private val _lineColors = MutableStateFlow(readLineColors())
    val lineColors: StateFlow<Map<String, Int>> = _lineColors.asStateFlow()

    private fun readLineColors(): Map<String, Int> =
        sp.all.filterKeys { it.startsWith(KEY_LINE_COLOR) }
            .mapNotNull { (k, v) -> (v as? Int)?.let { k.removePrefix(KEY_LINE_COLOR) to it } }
            .toMap()

    fun setLineColor(lineId: String, index: Int?) {
        sp.edit { if (index == null) remove(KEY_LINE_COLOR + lineId) else putInt(KEY_LINE_COLOR + lineId, index) }
        _lineColors.value = readLineColors()
    }

    fun toggleFavorite(id: String) = PinStore.toggle(sp, id)

    fun setThemeMode(mode: ThemeMode) {
        sp.edit { putString(KEY_THEME, mode.name) }
        _settings.value = _settings.value.copy(themeMode = mode)
    }

    fun setStyle(style: AppStyle) {
        sp.edit { putString(AppStyle.KEY, style.name) }
        _settings.value = _settings.value.copy(style = style)
    }

    fun setDynamicColor(enabled: Boolean) {
        sp.edit { putBoolean(KEY_DYNAMIC, enabled) }
        _settings.value = _settings.value.copy(dynamicColor = enabled)
    }

    fun setCustomUrl(url: String) {
        sp.edit { putString(KEY_URL, url.trim()) }
        _settings.value = _settings.value.copy(customDataUrl = url.trim())
    }

    private companion object {
        const val KEY_THEME = "theme_mode"
        const val KEY_DYNAMIC = "dynamic_color"
        const val KEY_URL = "custom_data_url"
        const val KEY_AMOLED = "amoled"
        const val KEY_ANIMATIONS = "animations"
        const val KEY_LINE_COLOR = "line_color_"
    }
}
