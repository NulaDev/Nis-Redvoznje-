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
    /** Christmas: pine green, berry red, gold and snow white (label translated in Settings). */
    CHRISTMAS("Christmas"),
    /** Niš: the city's colours: flag blue, fortress stone, the crown's gold and the coat of arms' red. */
    NIS("Niš"),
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

/** General setting keys. */
object GeneralPrefs {
    const val START = "start_screen"
    const val HIDE_SUBURBAN = "hide_suburban"
    const val HAPTICS = "haptics"
    /** Ask "Exit the app?" when back is pressed on Lines. */
    const val CONFIRM_EXIT = "confirm_exit"
    const val BACK_PREVIEW = "back_preview"
    const val HIDE_NIGHT = "tt_hide_night"
    const val SHOW_MISSED = "tt_show_missed"
}

/** Accessibility setting keys; also read outside the screens (walk alerts). */
object A11yPrefs {
    const val TEXT_SCALE = "a11y_text_scale"
    const val HIGH_CONTRAST = "a11y_high_contrast"
    const val STRONG_VIBRATION = "a11y_strong_vibration"
    /** Old "Simple view" switch (before 3.64.0); only read once to set [DETAILED_VIEW]. */
    const val SIMPLE_VIEW = "a11y_simple_view"
    /** "Detailed view" (3.64.0+): off = My stops shows only the next bus of each line, big. */
    const val DETAILED_VIEW = "a11y_detailed_view"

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
    /** The look in use now: the chosen one, or Christmas in the Christmas season (see [ChristmasSeason]). */
    val style: AppStyle = AppStyle.MATERIAL,
    /** Settings → Look: the Christmas look by itself from 15 December to 15 January. */
    val autoChristmas: Boolean = true,
    /** Moving screens and buttons; off = everything changes at once. */
    val animations: Boolean = true,
    /** How screens change, a TransitionStyle key (default: the expressive spring). */
    val transitionStyle: String = "spring",
    /** How the bottom tabs show the chosen one: "grow", "side" or "slide" (Settings → Look). */
    val tabStyle: String = "slide",
    // Accessibility (Settings → Accessibility), all off until the user turns them on
    /** Text size inside the app, on top of the phone's own (1 = normal). */
    val textScale: Float = 1f,
    /** Stronger text and outlines, nothing faded. */
    val highContrast: Boolean = false,
    /** A long, strong vibration for walk alerts ("leave now"). */
    val strongVibration: Boolean = false,
    /** My stops: more departures and extra info for each line (off: only the next bus of each line, big). */
    val detailedView: Boolean = false,
    // General (Settings → General)
    /** Which tab opens first: "auto" (My stops when something is saved there), "lines", "favorites", "nearby". */
    val startScreen: String = "auto",
    /** Lines shows only city lines (the City / Suburban / All switch goes away). */
    val hideSuburban: Boolean = false,
    /** Small vibrations on taps, the time wheel and drag and drop. */
    val haptics: Boolean = true,
    /** Back on Lines asks "Exit the app?" first. */
    val confirmExit: Boolean = true,
    /** Back gesture: the screen shrinks toward your finger while you drag (every screen except maps). */
    val backPreview: Boolean = true,
    /** Light mode for older phones ([LightMode]) as it is right now: [lightManual], or battery saver with [lightAuto]. */
    val lightMode: Boolean = false,
    /** Your own Light mode switch. */
    val lightManual: Boolean = false,
    /** "Turn on with battery saver" (default on). */
    val lightAuto: Boolean = true,
    /** The phone's battery saver is on right now. */
    val batterySaver: Boolean = false,
    // Timetable (Settings → Timetable)
    /** Line timetables leave out the buses after midnight (00:00–03:59 and "24:xx"). */
    val hideNight: Boolean = false,
    /** Line timetables keep today's buses that already left, greyed out (as before); off = they are left out. */
    val showMissed: Boolean = true,
    // Quiet hours (Settings → General, [QuietHours])
    val quietHours: Boolean = false,
    val quietFrom: Int = QuietHours.DEFAULT_FROM,
    val quietUntil: Int = QuietHours.DEFAULT_UNTIL,
) {
    /** Animations that actually play: the Animations switch, and never in light mode. */
    val animate: Boolean get() = animations && !lightMode
    /** My stops in the short form (the opposite of [detailedView]). */
    val simpleView: Boolean get() = !detailedView
}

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

    /** Works out light mode again (your switch, battery saver) and tells the app if it changed. */
    fun refreshLight() {
        val saver = LightMode.saverOn(appContext)
        val cur = _settings.value
        val on = cur.lightManual || (cur.lightAuto && saver)
        if (on != cur.lightMode || saver != cur.batterySaver) {
            _settings.value = cur.copy(lightMode = on, batterySaver = saver)
            com.nisredvoznje.app.widget.WidgetRefreshWorker.schedule(appContext, changed = true)
        }
    }

    fun setPinOrder(order: List<String>) = PinStore.setOrder(sp, order)

    private fun read() = AppSettings(
        themeMode = runCatching { ThemeMode.valueOf(sp.getString(KEY_THEME, null) ?: "SYSTEM") }
            .getOrDefault(ThemeMode.SYSTEM),
        dynamicColor = sp.getBoolean(KEY_DYNAMIC, false),
        customDataUrl = sp.getString(KEY_URL, "").orEmpty(),
        amoled = sp.getBoolean(KEY_AMOLED, false),
        style = ChristmasSeason.effective(sp, AppStyle.read(sp)),
        autoChristmas = sp.getBoolean(ChristmasSeason.KEY_AUTO, true),
        animations = sp.getBoolean(KEY_ANIMATIONS, true),
        transitionStyle = sp.getString(KEY_TRANSITION, "spring") ?: "spring",
        tabStyle = sp.getString(KEY_TAB_STYLE, "slide") ?: "slide",
        textScale = sp.getFloat(A11yPrefs.TEXT_SCALE, 1f),
        highContrast = sp.getBoolean(A11yPrefs.HIGH_CONTRAST, false),
        strongVibration = sp.getBoolean(A11yPrefs.STRONG_VIBRATION, false),
        detailedView = detailedView(),
        startScreen = sp.getString(GeneralPrefs.START, "auto") ?: "auto",
        hideSuburban = sp.getBoolean(GeneralPrefs.HIDE_SUBURBAN, false),
        haptics = sp.getBoolean(GeneralPrefs.HAPTICS, true),
        confirmExit = sp.getBoolean(GeneralPrefs.CONFIRM_EXIT, true),
        backPreview = sp.getBoolean(GeneralPrefs.BACK_PREVIEW, true),
        lightManual = lightMode(),
        lightAuto = sp.getBoolean(LightMode.AUTO_SAVER, true),
        batterySaver = LightMode.saverOn(appContext),
        lightMode = lightMode() || (sp.getBoolean(LightMode.AUTO_SAVER, true) && LightMode.saverOn(appContext)),
        hideNight = sp.getBoolean(GeneralPrefs.HIDE_NIGHT, false),
        showMissed = sp.getBoolean(GeneralPrefs.SHOW_MISSED, true),
        quietHours = sp.getBoolean(QuietHours.ON, false),
        quietFrom = sp.getInt(QuietHours.FROM, QuietHours.DEFAULT_FROM),
        quietUntil = sp.getInt(QuietHours.UNTIL, QuietHours.DEFAULT_UNTIL),
    )

    /** First start: on for a weak phone (saved, so the switch decides after that). */
    private fun lightMode(): Boolean {
        if (sp.contains(LightMode.KEY)) return sp.getBoolean(LightMode.KEY, false)
        val on = LightMode.weakPhone(appContext)
        sp.edit { putBoolean(LightMode.KEY, on) }
        return on
    }

    /**
     * "Detailed view" replaced "Simple view" (3.64.0) and is off by default. People who already used the app
     * keep the screen they had: Simple view off (or never touched) → Detailed view on. Worked out once, then saved.
     */
    private fun detailedView(): Boolean {
        if (sp.contains(A11yPrefs.DETAILED_VIEW)) return sp.getBoolean(A11yPrefs.DETAILED_VIEW, false)
        val updated = runCatching {
            val info = appContext.packageManager.getPackageInfo(appContext.packageName, 0)
            info.lastUpdateTime > info.firstInstallTime
        }.getOrDefault(false)
        val on = when {
            sp.contains(A11yPrefs.SIMPLE_VIEW) -> !sp.getBoolean(A11yPrefs.SIMPLE_VIEW, false)
            else -> updated // an update: they had the full view; a new install: the short one
        }
        sp.edit { putBoolean(A11yPrefs.DETAILED_VIEW, on) }
        return on
    }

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

    fun setDetailedView(on: Boolean) {
        sp.edit { putBoolean(A11yPrefs.DETAILED_VIEW, on) }
        _settings.value = _settings.value.copy(detailedView = on)
    }

    fun setLightMode(on: Boolean) {
        sp.edit { putBoolean(LightMode.KEY, on) }
        _settings.value = _settings.value.copy(lightManual = on)
        refreshLight()
        _settings.value = _settings.value.copy(lightMode = on || (_settings.value.lightAuto && _settings.value.batterySaver))
    }

    fun setLightAuto(on: Boolean) {
        sp.edit { putBoolean(LightMode.AUTO_SAVER, on) }
        _settings.value = _settings.value.copy(lightAuto = on)
        _settings.value = _settings.value.copy(lightMode = _settings.value.lightManual || (on && LightMode.saverOn(appContext)))
        com.nisredvoznje.app.widget.WidgetRefreshWorker.schedule(appContext, changed = true)
    }

    fun setHideNight(on: Boolean) {
        sp.edit { putBoolean(GeneralPrefs.HIDE_NIGHT, on) }
        _settings.value = _settings.value.copy(hideNight = on)
    }

    fun setShowMissed(on: Boolean) {
        sp.edit { putBoolean(GeneralPrefs.SHOW_MISSED, on) }
        _settings.value = _settings.value.copy(showMissed = on)
    }

    fun setQuietHours(on: Boolean) {
        sp.edit { putBoolean(QuietHours.ON, on) }
        _settings.value = _settings.value.copy(quietHours = on)
    }

    fun setQuietFrom(min: Int) {
        sp.edit { putInt(QuietHours.FROM, min) }
        _settings.value = _settings.value.copy(quietFrom = min)
    }

    fun setQuietUntil(min: Int) {
        sp.edit { putInt(QuietHours.UNTIL, min) }
        _settings.value = _settings.value.copy(quietUntil = min)
    }

    fun setBackPreview(on: Boolean) {
        sp.edit { putBoolean(GeneralPrefs.BACK_PREVIEW, on) }
        _settings.value = _settings.value.copy(backPreview = on)
    }

    fun setConfirmExit(on: Boolean) {
        sp.edit { putBoolean(GeneralPrefs.CONFIRM_EXIT, on) }
        _settings.value = _settings.value.copy(confirmExit = on)
    }

    fun setAnimations(enabled: Boolean) {
        sp.edit { putBoolean(KEY_ANIMATIONS, enabled) }
        _settings.value = _settings.value.copy(animations = enabled)
    }

    fun setTransitionStyle(key: String) {
        sp.edit { putString(KEY_TRANSITION, key) }
        _settings.value = _settings.value.copy(transitionStyle = key)
    }

    fun setTabStyle(key: String) {
        sp.edit { putString(KEY_TAB_STYLE, key) }
        _settings.value = _settings.value.copy(tabStyle = key)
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
        val season = ChristmasSeason.season()
        val auto = sp.getBoolean(ChristmasSeason.KEY_AUTO, true)
        sp.edit {
            when {
                // In the season, picking Christmas (already on by itself) keeps your own look for after the season
                // (Christmas is never saved as your own look: it's a once-a-year thing)
                season != null && style == AppStyle.CHRISTMAS -> { remove(ChristmasSeason.KEY_SKIP); putBoolean(ChristmasSeason.KEY_AUTO, true) }
                season == null && style == AppStyle.CHRISTMAS -> {}
                // Picking another look in the season: that look, and no Christmas look again until next season
                season != null && style != AppStyle.CHRISTMAS -> { putString(AppStyle.KEY, style.name); putInt(ChristmasSeason.KEY_SKIP, season) }
                else -> putString(AppStyle.KEY, style.name)
            }
        }
        _settings.value = _settings.value.copy(
            style = ChristmasSeason.effective(sp, AppStyle.read(sp)),
            autoChristmas = sp.getBoolean(ChristmasSeason.KEY_AUTO, true),
        )
    }

    fun setAutoChristmas(on: Boolean) {
        sp.edit { putBoolean(ChristmasSeason.KEY_AUTO, on); if (on) remove(ChristmasSeason.KEY_SKIP) }
        _settings.value = _settings.value.copy(autoChristmas = on, style = ChristmasSeason.effective(sp, AppStyle.read(sp)))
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
        const val KEY_TRANSITION = "transition_style"
        const val KEY_TAB_STYLE = "tab_style"
        const val KEY_LINE_COLOR = "line_color_"
    }
}

/**
 * The Christmas season, 15 December to 15 January (both Christmases and both New Years): the Christmas look comes
 * on by itself, unless that is switched off in Settings → Look, or another look was picked during this season.
 * Uses the app's date, so Beta's pretend date can test it.
 */
object ChristmasSeason {
    const val KEY_AUTO = "xmas_auto"
    /** The season (its December's year) in which another look was picked. */
    const val KEY_SKIP = "xmas_skip"

    /** This season's year (the December it starts in), or null outside the season. */
    fun season(d: java.time.LocalDate = AppClock.today()): Int? = when {
        d.month == java.time.Month.DECEMBER && d.dayOfMonth >= 15 -> d.year
        d.month == java.time.Month.JANUARY && d.dayOfMonth <= 15 -> d.year - 1
        else -> null
    }

    /** The look to use: Christmas in the season (unless turned off or skipped), else the chosen one. */
    fun effective(sp: android.content.SharedPreferences, chosen: AppStyle): AppStyle {
        // Outside the season there's no Christmas look at all (also if it was saved by an older version)
        val s = season() ?: return if (chosen == AppStyle.CHRISTMAS) AppStyle.MATERIAL else chosen
        if (!sp.getBoolean(KEY_AUTO, true) || sp.getInt(KEY_SKIP, -1) == s) return if (chosen == AppStyle.CHRISTMAS) AppStyle.MATERIAL else chosen
        return AppStyle.CHRISTMAS
    }
}
