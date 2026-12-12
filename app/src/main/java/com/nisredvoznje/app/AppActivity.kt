package com.nisredvoznje.app

import android.content.Intent
import android.os.Bundle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import androidx.activity.compose.setContent
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import android.content.res.Configuration
import android.content.res.Resources
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nisredvoznje.app.data.Prefs
import com.nisredvoznje.app.data.ThemeMode
import com.nisredvoznje.app.ui.MainViewModel
import com.nisredvoznje.app.ui.NisRedvoznjeApp
import com.nisredvoznje.app.ui.theme.NisRedvoznjeTheme
import com.nisredvoznje.app.widget.EXTRA_LINE_ID
import com.nisredvoznje.app.widget.EXTRA_ROUTE
import org.maplibre.android.MapLibre
import com.nisredvoznje.app.reminder.ChangeCheckWorker

// AppCompatActivity is used so the in-app language switch (English / Srpski) works
// on every Android version via AppCompatDelegate.setApplicationLocales.
class AppActivity : AppCompatActivity() {
    /** Line to open when the app is started from the widget. */
    private val openLineId = mutableStateOf<String?>(null)
    /** Screen to open when a widget's stop or bus row was tapped. */
    private val openRoute = mutableStateOf<String?>(null)

    /**
     * The phone's own dark mode. Read from the system (not the app's configuration, which
     * AppCompat overrides after "Light"/"Dark" was picked), and updated live when it changes.
     */
    private val systemDark = mutableStateOf(false)
    private fun readSystemDark() =
        (Resources.getSystem().configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        systemDark.value = readSystemDark()
    }

    override fun onDestroy() {
        com.nisredvoznje.app.data.FrameMeter.stop(this)
        super.onDestroy()
    }

    override fun onResume() {
        super.onResume()
        systemDark.value = readSystemDark() // changed while the app was in the background
    }

    override fun onStop() {
        super.onStop()
        // Leaving the app: widgets show the latest times and changes made in the app
        lifecycleScope.launch {
            com.nisredvoznje.app.widget.WalkAlertWidget.refreshAll(applicationContext)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.getStringExtra(EXTRA_LINE_ID)?.let { openLineId.value = it }
        intent.getStringExtra(EXTRA_ROUTE)?.let { openRoute.value = it }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // New version? Save a copy of the settings first, before anything below can change them
        com.nisredvoznje.app.data.AutoBackup.onAppStart(applicationContext)
        // Follow the phone's light/dark setting by default (or the choice made in Settings),
        // applied before the window is drawn so there's no white flash in dark mode.
        Prefs(this).settings.value.themeMode.applyNightMode()
        // New install: Serbian by default
        com.nisredvoznje.app.ui.Welcome.applyDefaultLanguage(this)
        // Start screen in the colors of the chosen app icon (Android 8–11 draw it here; 13+ in syncSplash below)
        if (android.os.Build.VERSION.SDK_INT < 31) {
            val theme = com.nisredvoznje.app.ui.AppIcons.startTheme(this)
            if (theme != 0) setTheme(theme)
        }
        // Start screen (app icon) until the first frame; then it fades out instead of cutting away
        installSplashScreen().setOnExitAnimationListener { splash ->
            splash.view.animate().alpha(0f).setDuration(180L).withEndAction { splash.remove() }.start()
        }
        super.onCreate(savedInstanceState)
        com.nisredvoznje.app.ui.AppIcons.syncSplash(this)
        com.nisredvoznje.app.ui.Premium.load(this)
        com.nisredvoznje.app.ui.Billing.start(this) // Play app: what you own (Supporter pack); nothing elsewhere
        enableEdgeToEdge()
        MapLibre.getInstance(this) // map engine (OpenFreeMap tiles, no API key)
        val app = applicationContext
        com.nisredvoznje.app.data.CrashLog.install(app)
        com.nisredvoznje.app.data.AppClock.load(app)
        com.nisredvoznje.app.data.FakeLocation.load(app)
        // Faster first screen: start reading the bundled routes now, alongside the window being drawn
        kotlin.concurrent.thread(priority = Thread.NORM_PRIORITY) { runCatching { com.nisredvoznje.app.data.GtfsData.get(app) } }
        kotlin.concurrent.thread { runCatching { com.nisredvoznje.app.reminder.WalkAlerts.scheduleAll(app) } }
        // Faster maps: saved map style + bigger tile cache, refreshed in the background
        kotlin.concurrent.thread { runCatching { com.nisredvoznje.app.data.MapStyleCache.warmUp(app) } }
        com.nisredvoznje.app.data.OfflineMapAuto.schedule(app) // offline map by itself (if chosen), carries on if unfinished
        ChangeCheckWorker.scheduleForAlerts(this)
        ChangeCheckWorker.schedule(this) // weekly check for timetable changes of pinned lines
        com.nisredvoznje.app.update.UpdateCheckWorker.schedule(this) // notification when a new version is out
        com.nisredvoznje.app.widget.WidgetRefreshWorker.schedule(this) // widgets: next buses (only while a widget is placed)
        // Master: count stutter per screen (Settings → Advanced → Testing → Smoothness)
        // Everyone: count stutter until it's decided whether to offer Light mode (Beta always counts)
        if (!com.nisredvoznje.app.ui.HAS_MASTER_TOOLS && !com.nisredvoznje.app.data.LightMode.isOn(this) &&
            !com.nisredvoznje.app.data.LightMode.asked(this)
        ) com.nisredvoznje.app.data.FrameMeter.start(this)
        if (com.nisredvoznje.app.ui.HAS_MASTER_TOOLS) {
            // Beta: GitHub calls use the saved token (own limit instead of the shared one on mobile data)
            com.nisredvoznje.app.update.Updater.tokenProvider = { com.nisredvoznje.app.ui.githubToken(app) }
            com.nisredvoznje.app.data.FrameMeter.start(this)
            // Master: warn when jgpnis.rs can't be read any more (checks every 6 hours)
            com.nisredvoznje.app.data.SourceHealth.schedule(this)
        }

        systemDark.value = readSystemDark()
        if (savedInstanceState == null) {
            openLineId.value = intent?.getStringExtra(EXTRA_LINE_ID)
            openRoute.value = intent?.getStringExtra(EXTRA_ROUTE)
        }

        setContent {
            val vm: MainViewModel = viewModel()
            val settings by vm.settings.collectAsStateWithLifecycle()
            val dark = when (settings.themeMode) {
                ThemeMode.SYSTEM -> systemDark.value
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            LaunchedEffect(dark) {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
            NisRedvoznjeTheme(
                darkTheme = dark,
                dynamicColor = settings.dynamicColor,
                amoled = settings.amoled,
                style = settings.style,
                a11y = com.nisredvoznje.app.ui.theme.A11y(settings.textScale, settings.highContrast, settings.simpleView),
                fadeColors = !settings.lightMode, // light mode: colors change at once
            ) {
                NisRedvoznjeApp(
                    vm,
                    openLineId = openLineId.value,
                    onLineOpened = { openLineId.value = null },
                    openRoute = openRoute.value,
                    onRouteOpened = { openRoute.value = null },
                )
            }
        }
    }
}
