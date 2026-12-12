@file:OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class)

package com.nisredvoznje.app.ui

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.selection.selectable
import android.net.Uri
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.outlined.DirectionsBus
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.nisredvoznje.app.R
import com.nisredvoznje.app.ui.screens.LineDetailScreen
import com.nisredvoznje.app.ui.screens.LinesScreen
import com.nisredvoznje.app.ui.screens.MapScreen
import com.nisredvoznje.app.ui.screens.NewsDetailScreen
import com.nisredvoznje.app.ui.screens.NewsScreen
import com.nisredvoznje.app.ui.screens.NearbyScreen
import com.nisredvoznje.app.ui.screens.StationMapScreen
import com.nisredvoznje.app.ui.screens.SettingsScreen

private object Routes {
    const val LINES = "lines"
    const val FAVORITES = "favorites"
    const val NEARBY = "nearby"
    const val NEWS = "news"
    const val TRIP = "trip"
    const val GUIDE = "guide"
    const val WELCOME = "welcome"
    const val ALERTS = "alerts?lat={lat}&lon={lon}&pick={pick}"
    const val SETTINGS = "settings"
    const val SETTINGS_PAGE = "settings/{page}?focus={focus}"
    const val LINE = "line/{id}?dir={dir}&stop={stop}&offset={offset}"
    const val MAP = "map/{id}/{dir}?lat={lat}&lon={lon}"
    const val STATION = "station?lat={lat}&lon={lon}"
    const val NEWS_ITEM = "newsItem/{id}"
}

private data class Tab(
    val route: String,
    @StringRes val label: Int,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
)

@Composable
fun NisRedvoznjeApp(
    vm: MainViewModel,
    openLineId: String? = null,
    onLineOpened: () -> Unit = {},
    openRoute: String? = null,
    onRouteOpened: () -> Unit = {},
) {
    val nav = rememberNavController()
    // Off in light mode too, and when the phone itself has "Remove animations" on (checked again on every return)
    val ctxAnim = androidx.compose.ui.platform.LocalContext.current
    var sysAnimOff by remember { mutableStateOf(systemAnimationsOff(ctxAnim)) }
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        sysAnimOff = systemAnimationsOff(ctxAnim)
        onPauseOrDispose { }
    }
    val animate = vm.settings.collectAsStateWithLifecycle().value.animate && !sysAnimOff
    // Beta can try every style (Settings → Appearance); the public app always uses the default one
    val trStyleKey = vm.settings.collectAsStateWithLifecycle().value.transitionStyle
    val trStyle = if (com.nisredvoznje.app.update.Updater.isMaster) TransitionStyle.of(trStyleKey) else TransitionStyle.SPRING
    val haptics = vm.settings.collectAsStateWithLifecycle().value.haptics
    val realHaptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    androidx.compose.runtime.CompositionLocalProvider(
        LocalAnimations provides animate,
        LocalSystemAnimOff provides sysAnimOff,
        // Settings → Look → Božić: snow, lights and the other Christmas decorations
        LocalChristmas provides (vm.settings.collectAsStateWithLifecycle().value.style == com.nisredvoznje.app.data.AppStyle.CHRISTMAS),
        // Settings → General → Vibration off: every tap, wheel tick and drag stays silent
        androidx.compose.ui.platform.LocalHapticFeedback provides if (haptics) realHaptics else NoHaptics,
    ) {
    // A week before school holidays start / end: small pop-up about the weekday timetable change
    ScheduleChangeNotice()
    LightModeOffer(vm)
    val openFeature: (String) -> Unit = { r ->
        if (r == Routes.LINES || r == Routes.FAVORITES || r == Routes.NEARBY) {
            // A bottom tab: same as tapping it
            if (nav.currentDestination?.route != r) nav.navigate(r) {
                popUpTo(nav.graph.id) { inclusive = true }
                launchSingleTop = true
            }
        } else nav.navigate(r) { launchSingleTop = true }
    }
    // Not when a widget or notification opened a certain screen
    val plainStart = androidx.compose.runtime.saveable.rememberSaveable { openRoute == null && openLineId == null }
    // A new install: the first-start steps (language, location, notifications, places, lines, look)
    val ctxWelcome = androidx.compose.ui.platform.LocalContext.current
    val showWelcome = androidx.compose.runtime.saveable.rememberSaveable { plainStart && Welcome.shouldShow(ctxWelcome) }
    LaunchedEffect(Unit) { if (showWelcome && nav.currentDestination?.route != Routes.WELCOME) runCatching { nav.navigate(Routes.WELCOME) } }
    if (plainStart && !showWelcome) WhatsNew(onTry = openFeature)
    // Public app: closed because of an error last time? Offer to send a report (only on a tap)
    if (plainStart) CrashReportOffer()
    // From the widget: a station on the map, or a line with times at a stop
    LaunchedEffect(openRoute) {
        if (openRoute != null) {
            // A tab (app-icon shortcut "My stops"): like tapping the tab; anything else opens on top
            runCatching { openFeature(openRoute) }
            onRouteOpened()
        }
    }
    LaunchedEffect(openLineId) {
        if (openLineId != null) {
            nav.navigate("line/${Uri.encode(openLineId)}") { launchSingleTop = true }
            onLineOpened()
        }
    }
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    androidx.compose.runtime.SideEffect { com.nisredvoznje.app.data.FrameMeter.screen = route.orEmpty() } // Master: smoothness per screen

    val tabs = remember {
        listOf(
            Tab(Routes.LINES, R.string.tab_lines, Icons.Outlined.DirectionsBus, Icons.Filled.DirectionsBus),
            Tab(Routes.FAVORITES, R.string.tab_favorites, Icons.Outlined.StarOutline, Icons.Filled.Star),
            // A "place" pin for Nearby (the arrow looked like "directions");
            // News isn't a tab any more: it's the 📰 button at the top, next to settings
            Tab(Routes.NEARBY, R.string.tab_nearby, Icons.Outlined.Place, Icons.Filled.Place),
        )
    }
    val appContext = androidx.compose.ui.platform.LocalContext.current.applicationContext
    // Settings → General → Start screen; "auto": My stops when something is saved there, otherwise Lines.
    val startRoute = remember {
        when (vm.settings.value.startScreen) {
            "lines" -> Routes.LINES
            "favorites" -> Routes.FAVORITES
            "nearby" -> Routes.NEARBY
            // "Last used": the tab you were on last time (Lines the very first time)
            "last" -> appContext.getSharedPreferences("start", android.content.Context.MODE_PRIVATE)
                .getString("last_tab", null)?.takeIf { it == Routes.LINES || it == Routes.FAVORITES || it == Routes.NEARBY } ?: Routes.LINES
            else -> if (vm.favorites.value.isNotEmpty() || vm.favoriteStops.value.isNotEmpty()) Routes.FAVORITES else Routes.LINES
        }
    }
    // Which tab a timetable/map was opened from, so it stays highlighted.
    var lastTab by remember { mutableStateOf(startRoute) }
    LaunchedEffect(route) {
        if (route == Routes.FAVORITES || route == Routes.LINES || route == Routes.NEARBY) {
            lastTab = route
            appContext.getSharedPreferences("start", android.content.Context.MODE_PRIVATE).edit().putString("last_tab", route).apply()
        }
    }
    val openSettings: () -> Unit = { nav.navigate(Routes.SETTINGS) { launchSingleTop = true } }
    // From a station (Moje stanice): a map of that station with every bus through it — not tied to one line
    val openStopMap: (String, Int, Double, Double) -> Unit = { _, _, lat, lon ->
        nav.navigate("station?lat=$lat&lon=$lon")
    }
    val openLine: (String) -> Unit = { id -> nav.navigate("line/${Uri.encode(id)}") }
    /** From a stop: that line, in the bus's direction, with times at the stop. */
    val openLineAt: (String, Int, String, Int) -> Unit = { id, dir, stop, offset ->
        nav.navigate("line/${Uri.encode(id)}?dir=$dir&stop=${Uri.encode(stop)}&offset=$offset")
    }

    val openNews: () -> Unit = { nav.navigate(Routes.NEWS) { launchSingleTop = true } }
    val openAlert: (Double, Double) -> Unit = { la, lo -> nav.navigate("alerts?lat=$la&lon=$lo") }
    val openPlanner: () -> Unit = { nav.navigate(Routes.TRIP) { launchSingleTop = true } }
    val bellNews = (vm.news.collectAsStateWithLifecycle().value as? UiState.Ready)?.data.orEmpty()
    androidx.compose.runtime.CompositionLocalProvider(
        LocalOpenNews provides openNews, LocalOpenPlanner provides openPlanner, LocalOpenAlert provides openAlert,
        LocalBellNews provides bellNews,
        LocalOpenRoute provides { r: String -> nav.navigate(r) { launchSingleTop = true } },
    ) {
    val showTabs = route != Routes.MAP && route != Routes.STATION && route != Routes.SETTINGS && route != Routes.SETTINGS_PAGE &&
        route != Routes.NEWS && route != Routes.TRIP && route != Routes.GUIDE && route != Routes.WELCOME && route != Routes.ALERTS && route != Routes.NEWS_ITEM
    // Room the tab pill takes at the bottom, so lists can scroll their last row above it
    val bottomSpace = androidx.compose.foundation.layout.WindowInsets.navigationBars
        .asPaddingValues().calculateBottomPadding() + pillHeight() + 16.dp
    // Tab pill shrinks to just icons while you scroll down a list, and grows back as soon as you scroll up.
    var tabsSmall by remember { mutableStateOf(false) }
    var scrolledBy by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    LaunchedEffect(route) { tabsSmall = false; scrolledBy = 0f } // every screen starts with the full pill
    val tabsScroll = remember {
        object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
            override fun onPostScroll(
                consumed: androidx.compose.ui.geometry.Offset,
                available: androidx.compose.ui.geometry.Offset,
                source: androidx.compose.ui.input.nestedscroll.NestedScrollSource,
            ): androidx.compose.ui.geometry.Offset {
                // consumed.y < 0: the list moved up (you scrolled down)
                scrolledBy = (scrolledBy + consumed.y).coerceAtMost(0f)
                when {
                    consumed.y < -1f && scrolledBy < -24f -> tabsSmall = true
                    // consumed.y > 0: you scrolled back up (anywhere in the list), or hit the top
                    consumed.y > 1f || available.y > 0f || scrolledBy >= 0f -> tabsSmall = false
                }
                return androidx.compose.ui.geometry.Offset.Zero
            }
        }
    }
    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { padding ->
        Box(Modifier.fillMaxSize().nestedScroll(tabsScroll)) {
        androidx.compose.runtime.CompositionLocalProvider(LocalBottomBarSpace provides if (showTabs) bottomSpace else 0.dp) {
        // Back on a tab (set up before the screens, so a screen's own back — closing search, a sheet — goes first):
        // My stops / Nearby → Lines; Lines → "Exit the app?" (or straight out). Works with the predictive back gesture.
        val onTab = route == Routes.LINES || route == Routes.FAVORITES || route == Routes.NEARBY
        var askExit by remember { mutableStateOf(false) }
        val activity = androidx.activity.compose.LocalActivity.current
        val confirmExit = vm.settings.collectAsStateWithLifecycle().value.confirmExit
        val backPreview = vm.settings.collectAsStateWithLifecycle().value.backPreview
        // Predictive back: while you drag, the screen shrinks a little and moves toward your finger, so you see
        // the gesture is going somewhere; let go to go back, swipe back to cancel. On Lines with "ask before
        // exit" off, Android itself handles it (the preview of the home screen).
        var backProgress by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
        var backFromLeft by remember { mutableStateOf(true) }
        androidx.activity.compose.PredictiveBackHandler(enabled = onTab && (route != Routes.LINES || confirmExit)) { events ->
            try {
                events.collect { e ->
                    backProgress = e.progress
                    backFromLeft = e.swipeEdge == androidx.activity.BackEventCompat.EDGE_LEFT
                }
                backProgress = 0f
                if (route != Routes.LINES) {
                    nav.navigate(Routes.LINES) {
                        popUpTo(nav.graph.id) { inclusive = true }
                        launchSingleTop = true
                    }
                } else askExit = true
            } catch (e: kotlin.coroutines.cancellation.CancellationException) {
                backProgress = 0f
                throw e
            }
        }
        if (askExit) ExitDialog(
            onExit = { dontAsk ->
                askExit = false
                if (dontAsk) vm.setConfirmExit(false)
                activity?.finish()
            },
            onCancel = { askExit = false },
        )
        // Shared elements: the top bar stays put between Lines and My stops; the line badge flight (Beta only).
        // Off with animations off.
        val sharedOn = animate && com.nisredvoznje.app.update.Updater.isMaster
        androidx.compose.animation.SharedTransitionLayout {
        androidx.compose.runtime.CompositionLocalProvider(LocalSharedScope provides (if (sharedOn) this else null)) {
            NavHost(
                navController = nav,
                startDestination = startRoute,
                modifier = Modifier.padding(padding).consumeWindowInsets(padding).graphicsLayer {
                    // The predictive back shrink (tabs → Lines, and the exit question)
                    val p = if (animate && backPreview) backProgress else 0f
                    if (p > 0f) {
                        val scale = 1f - 0.1f * p
                        scaleX = scale
                        scaleY = scale
                        translationX = (if (backFromLeft) 1f else -1f) * 24.dp.toPx() * p
                        shape = androidx.compose.foundation.shape.RoundedCornerShape((32 * p).dp)
                        clip = true
                    }
                },
                // Sliding with a sense of place (off in Settings → no movement):
                // tabs slide toward the tab you tapped, deeper screens come in from the right and go back to the
                // right (also following the back gesture), opening a map screen just fades (smooth). Switching tabs
                // always moves, also to and from U blizini: its map ignores fading, so a fade looked like a jump.
                enterTransition = {
                    val from = initialState.destination.route
                    val to = targetState.destination.route
                    when {
                        !animate -> androidx.compose.animation.EnterTransition.None
                        // A live map can't move smoothly with the screen: it only fades
                        (hasMap(from) || hasMap(to)) && !tabSwitch(from, to) -> fadeIn(fade)
                        trStyle != TransitionStyle.CLASSIC -> if (tabSwitch(from, to)) trStyle.tabEnter(tabDir(from, to)) else trStyle.enter(1)
                        tabSwitch(from, to) -> slideInHorizontally(slide) { w -> if (tabIndex(to) > tabIndex(from)) w else -w } + fadeIn(fade)
                        else -> slideInHorizontally(slide) { it } + fadeIn(fade)
                    }
                },
                exitTransition = {
                    val from = initialState.destination.route
                    val to = targetState.destination.route
                    when {
                        !animate -> androidx.compose.animation.ExitTransition.None
                        (hasMap(from) || hasMap(to)) && !tabSwitch(from, to) -> fadeOut(fade)
                        trStyle != TransitionStyle.CLASSIC -> if (tabSwitch(from, to)) trStyle.tabExit(tabDir(from, to)) else trStyle.exit(1)
                        tabSwitch(from, to) -> slideOutHorizontally(slide) { w -> if (tabIndex(to) > tabIndex(from)) -w else w } + fadeOut(fade)
                        else -> slideOutHorizontally(slide) { -it / 4 } + fadeOut(slideF, targetAlpha = 0.4f)
                    }
                },
                popEnterTransition = {
                    val from = initialState.destination.route
                    val to = targetState.destination.route
                    when {
                        !animate -> androidx.compose.animation.EnterTransition.None
                        (hasMap(from) || hasMap(to)) && !tabSwitch(from, to) -> fadeIn(fade)
                        trStyle != TransitionStyle.CLASSIC -> if (tabSwitch(from, to)) trStyle.tabEnter(tabDir(from, to)) else trStyle.enter(-1)
                        tabSwitch(from, to) -> slideInHorizontally(slide) { w -> if (tabIndex(to) > tabIndex(from)) w else -w } + fadeIn(fade)
                        else -> slideInHorizontally(slide) { -it / 4 } + fadeIn(slideF, initialAlpha = 0.4f)
                    }
                },
                popExitTransition = {
                    val from = initialState.destination.route
                    val to = targetState.destination.route
                    // Back gesture preview (Settings → Look → Motion): the screen you leave also shrinks, following
                    // your finger with your own transition. Not for maps (they only fade) or tab switches.
                    val shrink = animate && backPreview && !hasMap(from) && !hasMap(to) && !tabSwitch(from, to)
                    val leave: androidx.compose.animation.ExitTransition = when {
                        !animate -> androidx.compose.animation.ExitTransition.None
                        (hasMap(from) || hasMap(to)) && !tabSwitch(from, to) -> fadeOut(fade)
                        trStyle != TransitionStyle.CLASSIC -> if (tabSwitch(from, to)) trStyle.tabExit(tabDir(from, to)) else trStyle.exit(-1)
                        tabSwitch(from, to) -> slideOutHorizontally(slide) { w -> if (tabIndex(to) > tabIndex(from)) -w else w } + fadeOut(fade)
                        else -> slideOutHorizontally(slide) { it } + fadeOut(fade)
                    }
                    if (shrink) leave + androidx.compose.animation.scaleOut(tween(300), targetScale = 0.86f) else leave
                },
            ) {
                composable(Routes.FAVORITES) {
                run {
                    LinesScreen(
                        vm,
                        onOpenLine = openLine,
                        favoritesOnly = true,
                        onOpenAlerts = { nav.navigate("alerts") { launchSingleTop = true } },
                        // Map icon on a favorite stop → the line map with that stop selected
                        onOpenStopMap = openStopMap,
                        onOpenSettings = openSettings,
                        onOpenLineAt = openLineAt,
                    )
                }
                }
                composable(Routes.LINES) {
                androidx.compose.runtime.CompositionLocalProvider(LocalNavScope provides this) {
                    LinesScreen(
                        vm,
                        onOpenLine = openLine,
                        onOpenSettings = openSettings,
                        onOpenStopMap = openStopMap,
                        onOpenLineAt = openLineAt,
                    )
                }
                }
                composable(Routes.NEARBY) {
                    NearbyScreen(
                        vm,
                        onOpenLine = openLine,
                        onOpenStopMap = openStopMap,
                        onOpenSettings = openSettings,
                        onOpenLineAt = openLineAt,
                    )
                }
                composable(
                    Routes.ALERTS,
                    arguments = listOf(
                        navArgument("lat") { type = NavType.StringType; defaultValue = "" },
                        navArgument("lon") { type = NavType.StringType; defaultValue = "" },
                        navArgument("pick") { type = NavType.StringType; defaultValue = "" },
                    ),
                ) { e ->
                    com.nisredvoznje.app.ui.screens.AlertsScreen(
                        vm,
                        newAt = e.arguments?.getString("lat")?.toDoubleOrNull()?.let { la ->
                            e.arguments?.getString("lon")?.toDoubleOrNull()?.let { lo -> la to lo }
                        },
                        onBack = { nav.popBackStack() },
                        pickFirst = e.arguments?.getString("pick") == "1",
                    )
                }
                composable(Routes.TRIP) {
                    com.nisredvoznje.app.ui.screens.TripScreen(vm, onBack = { nav.popBackStack() }, onOpenLineAt = openLineAt)
                }
                composable(Routes.NEWS) {
                    NewsScreen(vm, onOpen = { id -> nav.navigate("newsItem/${Uri.encode(id)}") }, onBack = { nav.popBackStack() })
                }
                composable(Routes.NEWS_ITEM) { e ->
                    NewsDetailScreen(vm, e.arguments?.getString("id").orEmpty(), onBack = { nav.popBackStack() })
                }
                composable(Routes.SETTINGS) {
                    SettingsScreen(
                        vm,
                        onBack = { nav.popBackStack() },
                        onOpenPage = { nav.navigate("settings/$it") { launchSingleTop = true } },
                        // "Start tour again": the first-start steps, for people who skipped them or had the app before
                        onOpenWelcome = { nav.navigate(Routes.WELCOME) { launchSingleTop = true } },
                        // The "How to use the app" row on the main Settings list
                        onOpenGuide = { openFeature(Routes.GUIDE) },
                    )
                }
                composable(
                    Routes.SETTINGS_PAGE,
                    // focus = one setting to scroll to and flash (from What's new)
                    arguments = listOf(navArgument("focus") { type = NavType.StringType; defaultValue = "" }),
                ) { e ->
                    SettingsScreen(
                        vm,
                        page = e.arguments?.getString("page").orEmpty(),
                        focus = e.arguments?.getString("focus").orEmpty(),
                        onBack = { nav.popBackStack() },
                        // Help and about opens What's new and Data sources as pages on top. No launchSingleTop:
                        // it's the same route, so it would swap the page in place (no slide, Back skips Help)
                        onOpenPage = { nav.navigate("settings/$it") },
                        onOpenWelcome = { nav.navigate(Routes.WELCOME) { launchSingleTop = true } },
                        onOpenGuide = { openFeature(Routes.GUIDE) },
                        // What's new: a tapped change opens its settings page or screen
                        // (a settings page opens on top, so Back returns to What's new)
                        onOpenFeature = { r -> if (r.startsWith("settings/")) nav.navigate(r) else openFeature(r) },
                    )
                }
                composable(Routes.WELCOME) { WelcomeScreen(vm, onDone = { nav.popBackStack() }) }
                composable(Routes.GUIDE) { GuideScreen(onBack = { nav.popBackStack() }, onTry = openFeature) }
                composable(
                    Routes.LINE,
                    arguments = listOf(
                        navArgument("dir") { type = NavType.IntType; defaultValue = -1 },
                        navArgument("stop") { type = NavType.StringType; defaultValue = "" },
                        navArgument("offset") { type = NavType.IntType; defaultValue = -1 },
                    ),
                ) { e ->
                    val id = e.arguments?.getString("id").orEmpty()
                    androidx.compose.runtime.CompositionLocalProvider(LocalNavScope provides this) {
                    LineDetailScreen(
                        vm = vm,
                        lineId = id,
                        startDir = e.arguments?.getInt("dir") ?: -1,
                        atStop = e.arguments?.getString("stop").orEmpty(),
                        atOffset = e.arguments?.getInt("offset") ?: -1,
                        onBack = { nav.popBackStack() },
                        onOpenMap = { dir ->
                            // Opened from a stop (favorite, nearby, station): the map shows THAT stop, not the one nearest you
                            val stop = e.arguments?.getString("stop").orEmpty()
                            val pos = if (stop.isNotBlank() && dir == (e.arguments?.getInt("dir") ?: -1)) {
                                vm.stopPosition(id, dir, stop, e.arguments?.getInt("offset") ?: -1)
                            } else null
                            nav.navigate("map/${Uri.encode(id)}/$dir" + (pos?.let { "?lat=${it.first}&lon=${it.second}" } ?: ""))
                        },
                    )
                    }
                }
                composable(
                    Routes.STATION,
                    arguments = listOf(
                        navArgument("lat") { type = NavType.StringType; defaultValue = "" },
                        navArgument("lon") { type = NavType.StringType; defaultValue = "" },
                    ),
                ) { e ->
                    StationMapScreen(
                        vm = vm,
                        lat = e.arguments?.getString("lat")?.toDoubleOrNull() ?: 0.0,
                        lon = e.arguments?.getString("lon")?.toDoubleOrNull() ?: 0.0,
                        onClose = { nav.popBackStack() },
                        onOpenLineAt = openLineAt,
                        onNewAlert = openAlert,
                    )
                }
                composable(
                    Routes.MAP,
                    arguments = listOf(
                        navArgument("dir") { type = NavType.IntType },
                        navArgument("lat") { type = NavType.StringType; defaultValue = "" },
                        navArgument("lon") { type = NavType.StringType; defaultValue = "" },
                    ),
                ) { e ->
                    MapScreen(
                        vm = vm,
                        lineId = e.arguments?.getString("id").orEmpty(),
                        startDir = e.arguments?.getInt("dir") ?: 0,
                        focusLat = e.arguments?.getString("lat")?.toDoubleOrNull(),
                        focusLon = e.arguments?.getString("lon")?.toDoubleOrNull(),
                        onClose = { nav.popBackStack() },
                    )
                }
            }
        }
        }
        }
        // On top of the screens: the tab pill
        // Christmas look: snow over the screens (under the tab bar), the shake blizzard and the holiday bus
        ChristmasOverlay(animate, if (showTabs) bottomSpace else 0.dp)
        // Before the first location question: what location is used for (Google Play's disclosure)
        LocationNoticeHost()
        // Easter eggs: New Year fireworks, the Catppuccin cat, the secret bus (ThemeEggs.kt)
        ThemeEggsOverlay(animate, vm.settings.collectAsStateWithLifecycle().value.style, if (showTabs) bottomSpace else 0.dp)
        androidx.compose.foundation.layout.Column(
            Modifier.align(androidx.compose.ui.Alignment.BottomCenter).then(if (showTabs) Modifier else Modifier.navigationBarsPadding()),
        ) {
                AnimatedVisibility(
                    visible = showTabs,
                    enter = slideInVertically { it },
                    exit = slideOutVertically { it },
                ) {
                    // A floating pill instead of a full-width bar
                    fun isSelected(tabRoute: String) = when (tabRoute) {
                        Routes.FAVORITES, Routes.LINES, Routes.NEARBY ->
                            route == tabRoute || ((route == Routes.LINE || route == Routes.MAP || route == Routes.STATION) && lastTab == tabRoute)
                        Routes.NEWS -> route == Routes.NEWS || route == Routes.NEWS_ITEM
                        else -> route == tabRoute
                    }
                    // Settings → Look → Bottom tabs: grows / side by side / slides
                    val tabStyle = vm.settings.collectAsStateWithLifecycle().value.tabStyle
                    PillBar(
                        small = tabsSmall, animate = animate, style = tabStyle,
                        selectedIndex = tabs.indexOfFirst { isSelected(it.route) }, count = tabs.size,
                    ) {
                        tabs.forEach { tab ->
                            val selected = isSelected(tab.route)
                            PillTab(
                                selected = selected,
                                onClick = {
                                    // Tapping a tab always shows that tab's main list.
                                    val tabRoutes = tabs.map { it.route }
                                    // 1) Leave any timetable / map / news post (same as pressing back).
                                    while (nav.currentDestination?.route !in tabRoutes) {
                                        if (!nav.popBackStack()) break
                                    }
                                    // 2) Then switch to the tapped tab if it isn't the one showing.
                                    // (Only the tab itself stays under it: back on a tab goes to Lines, back on Lines exits)
                                    if (nav.currentDestination?.route != tab.route) {
                                        nav.navigate(tab.route) {
                                            popUpTo(nav.graph.id) { inclusive = true }
                                            launchSingleTop = true
                                        }
                                    }
                                },
                                icon = if (selected) tab.selectedIcon else tab.icon,
                                label = stringResource(tab.label),
                                showLabel = !tabsSmall,
                                animate = animate,
                                style = tabStyle,
                            )
                        }
                    }
                }
        }
        }
    }
    }
    }
}

/** 1 = moving to a tab on the right, -1 = to the left. */
private fun tabDir(from: String?, to: String?): Int = if (tabIndex(to) > tabIndex(from)) 1 else -1

/** Going between two bottom tabs. */
private fun tabSwitch(from: String?, to: String?): Boolean = tabIndex(from) >= 0 && tabIndex(to) >= 0

/** Place of a bottom tab from left to right (-1 = not a tab), so tabs slide the way you moved. */
private fun tabIndex(route: String?): Int = when (route) {
    Routes.LINES -> 0
    Routes.FAVORITES -> 1
    Routes.NEARBY -> 2
    else -> -1
}

/** Screens with a live map (it draws on its own surface, which lags when the screen slides or shrinks). */
private fun hasMap(route: String?): Boolean = route == Routes.MAP || route == Routes.STATION || route == Routes.NEARBY

private val slide = androidx.compose.animation.core.tween<androidx.compose.ui.unit.IntOffset>(320, easing = androidx.compose.animation.core.FastOutSlowInEasing)
private val slideF = androidx.compose.animation.core.tween<Float>(320, easing = androidx.compose.animation.core.FastOutSlowInEasing)
private val fade = androidx.compose.animation.core.tween<Float>(220)

/** The bottom tabs as a smaller floating pill with fully round ends, above the gesture bar. */
@Composable
private fun PillBar(
    small: Boolean = false,
    animate: Boolean = true,
    /** "slide": one highlight that slides to the chosen tab (drawn here, under the tabs). */
    style: String = "slide",
    selectedIndex: Int = -1,
    count: Int = 3,
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
) {
    // Small = icons only: lower and narrower
    val spec: androidx.compose.animation.core.AnimationSpec<androidx.compose.ui.unit.Dp> =
        if (animate) androidx.compose.animation.core.spring(dampingRatio = 0.85f, stiffness = 500f)
        else androidx.compose.animation.core.snap()
    val side by androidx.compose.animation.core.animateDpAsState(if (small) 56.dp else 24.dp, spec, label = "pillSide")
    val height by androidx.compose.animation.core.animateDpAsState(if (small) 52.dp else pillHeight(), spec, label = "pillHeight")
    androidx.compose.foundation.layout.Box(
        Modifier.fillMaxWidth().navigationBarsPadding().padding(start = side, end = side, bottom = 8.dp),
        contentAlignment = androidx.compose.ui.Alignment.Center,
    ) {
        androidx.compose.material3.Surface(
            shape = androidx.compose.foundation.shape.CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainer,
            tonalElevation = 3.dp,
            shadowElevation = 6.dp,
            modifier = Modifier.fillMaxWidth().height(height).snowCap(LocalChristmas.current),
        ) {
            androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
                // Slides: the highlight moves (with a bounce) to the tab you tap; the tabs stay the same width
                if (style == "slide" && selectedIndex >= 0) {
                    val slot = (maxWidth - 12.dp) / count
                    val x by androidx.compose.animation.core.animateDpAsState(
                        6.dp + slot * selectedIndex + 2.dp,
                        if (animate) androidx.compose.animation.core.spring(dampingRatio = 0.62f, stiffness = 420f)
                        else androidx.compose.animation.core.snap(),
                        label = "tabSlide",
                    )
                    androidx.compose.foundation.layout.Box(
                        Modifier.padding(vertical = 6.dp).offset(x = x).width(slot - 4.dp).fillMaxHeight()
                            .clip(androidx.compose.foundation.shape.CircleShape)
                            .background(MaterialTheme.colorScheme.secondary), // same as the pill switches
                    )
                }
                androidx.compose.foundation.layout.Row(
                    Modifier.fillMaxSize().padding(horizontal = 6.dp),
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                    content = content,
                )
            }
        }
    }
}

/**
 * One tab in the pill, in the style from Settings → Look → Bottom tabs:
 * "grow" = the chosen one widens (name under the icon), "side" = the chosen one widens with icon and name side by
 * side, "slide" = same widths, the highlight slides to it (drawn by [PillBar]). Every tab keeps its name.
 */
@Composable
private fun androidx.compose.foundation.layout.RowScope.PillTab(
    selected: Boolean,
    onClick: () -> Unit,
    icon: ImageVector,
    label: String,
    showLabel: Boolean = true,
    animate: Boolean = true,
    style: String = "slide",
) {
    val spring = if (animate) androidx.compose.animation.core.spring<Float>(dampingRatio = 0.62f, stiffness = 420f)
        else androidx.compose.animation.core.snap()
    val grow by androidx.compose.animation.core.animateFloatAsState(
        when {
            !selected || style == "slide" -> 1f
            style == "side" && showLabel -> 2.1f
            else -> 1.6f
        },
        spring, label = "tabGrow",
    )
    val bg by androidx.compose.animation.animateColorAsState(
        if (selected && style != "slide") MaterialTheme.colorScheme.secondary else androidx.compose.ui.graphics.Color.Transparent,
        label = "tabBg",
    )
    // Like the pill switches and menu icons: chosen tab solid secondary with its text colour, the others secondary icons
    val fg = if (selected) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.secondary
    val sideways = style == "side" && selected
    val iconScale by androidx.compose.animation.core.animateFloatAsState(
        if (selected && style != "side") 1.12f else 1f, spring, label = "tabIcon",
    )
    val tabModifier = Modifier.weight(grow).fillMaxHeight().padding(vertical = 6.dp, horizontal = 2.dp)
        .tabTree(LocalChristmas.current && selected) // Christmas look: a tiny tree on the selected tab
        .clip(androidx.compose.foundation.shape.CircleShape)
        .background(bg)
        .selectable(selected = selected, onClick = onClick, role = androidx.compose.ui.semantics.Role.Tab)
    val iconContent: @Composable () -> Unit = {
        PopIcon(selected) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(22.dp).graphicsLayer { scaleX = iconScale; scaleY = iconScale })
        }
    }
    val name: @Composable () -> Unit = {
        Text(
            label,
            style = if (sideways) MaterialTheme.typography.labelLarge else MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) androidx.compose.ui.text.font.FontWeight.Bold else null,
            color = fg,
            maxLines = 1,
            softWrap = false,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        )
    }
    if (sideways) {
        // Side by side: icon and name in one row
        androidx.compose.foundation.layout.Row(
            tabModifier.padding(horizontal = 10.dp),
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        ) {
            iconContent()
            AnimatedVisibility(
                visible = showLabel,
                enter = if (animate) androidx.compose.animation.expandHorizontally() + androidx.compose.animation.fadeIn() else androidx.compose.animation.EnterTransition.None,
                exit = if (animate) androidx.compose.animation.shrinkHorizontally() + androidx.compose.animation.fadeOut() else androidx.compose.animation.ExitTransition.None,
            ) { androidx.compose.foundation.layout.Row { Spacer(Modifier.width(8.dp)); name() } }
        }
    } else {
        androidx.compose.foundation.layout.Column(
            tabModifier,
            horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
        ) {
            iconContent()
            // Name under the icon, hidden while the pill is small
            AnimatedVisibility(
                visible = showLabel,
                enter = if (animate) androidx.compose.animation.expandVertically() + androidx.compose.animation.fadeIn() else androidx.compose.animation.EnterTransition.None,
                exit = if (animate) androidx.compose.animation.shrinkVertically() + androidx.compose.animation.fadeOut() else androidx.compose.animation.ExitTransition.None,
            ) { name() }
        }
    }
}

/** 64 dp, taller when the phone's text size is bigger, so the tab names are never cut. */
@Composable
private fun pillHeight(): androidx.compose.ui.unit.Dp {
    val line = with(androidx.compose.ui.platform.LocalDensity.current) { MaterialTheme.typography.labelSmall.lineHeight.toDp() }
    return 64.dp + (line - 16.dp).coerceAtLeast(0.dp)
}

/** Vibration off: haptic feedback that does nothing. */
private object NoHaptics : androidx.compose.ui.hapticfeedback.HapticFeedback {
    override fun performHapticFeedback(hapticFeedbackType: androidx.compose.ui.hapticfeedback.HapticFeedbackType) = Unit
}

/** Back on Lines: "Exit the app?", with "Don't show this again" (Settings → General → Confirm before exiting turns it back on). */
@Composable
private fun ExitDialog(onExit: (dontAsk: Boolean) -> Unit, onCancel: () -> Unit) {
    var dontAsk by remember { mutableStateOf(false) }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onCancel,
        title = { androidx.compose.material3.Text(androidx.compose.ui.res.stringResource(R.string.exit_title)) },
        text = {
            androidx.compose.foundation.layout.Row(
                Modifier.fillMaxWidth().clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                    .toggleable(value = dontAsk, role = androidx.compose.ui.semantics.Role.Checkbox, onValueChange = { dontAsk = it })
                    .padding(vertical = 8.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            ) {
                androidx.compose.material3.Checkbox(checked = dontAsk, onCheckedChange = null)
                androidx.compose.foundation.layout.Spacer(Modifier.width(8.dp))
                androidx.compose.material3.Text(androidx.compose.ui.res.stringResource(R.string.exit_dont_ask))
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = { onExit(dontAsk) }) {
                androidx.compose.material3.Text(androidx.compose.ui.res.stringResource(R.string.exit_yes))
            }
        },
        dismissButton = {
            androidx.compose.material3.TextButton(onClick = onCancel) {
                androidx.compose.material3.Text(androidx.compose.ui.res.stringResource(R.string.exit_cancel))
            }
        },
    )
}


/**
 * The app stutters on this phone (more than 5% of frames late after a few hundred frames):
 * once, offer Light mode. Not when it's already on, or was asked before.
 */
@Composable
private fun LightModeOffer(vm: MainViewModel) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val light = vm.settings.collectAsStateWithLifecycle().value.lightMode
    var show by remember { mutableStateOf(false) }
    LaunchedEffect(light) {
        if (light || com.nisredvoznje.app.data.LightMode.asked(ctx)) return@LaunchedEffect
        while (true) {
            kotlinx.coroutines.delay(30_000)
            val all = com.nisredvoznje.app.data.FrameMeter.byScreen.values
            val frames = all.sumOf { it.frames.get() }
            if (frames >= 600 && all.sumOf { it.janky.get() } * 100f / frames > 5f) { show = true; break }
        }
    }
    if (show) androidx.compose.material3.AlertDialog(
        onDismissRequest = { show = false; com.nisredvoznje.app.data.LightMode.setAsked(ctx) },
        icon = { androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Rounded.Speed, null) },
        title = { androidx.compose.material3.Text(androidx.compose.ui.res.stringResource(R.string.light_offer_title)) },
        text = { androidx.compose.material3.Text(androidx.compose.ui.res.stringResource(R.string.light_offer_text)) },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = {
                show = false
                com.nisredvoznje.app.data.LightMode.setAsked(ctx)
                vm.setLightMode(true)
            }) { androidx.compose.material3.Text(androidx.compose.ui.res.stringResource(R.string.light_offer_yes)) }
        },
        dismissButton = {
            androidx.compose.material3.TextButton(onClick = {
                show = false
                com.nisredvoznje.app.data.LightMode.setAsked(ctx)
            }) { androidx.compose.material3.Text(androidx.compose.ui.res.stringResource(R.string.light_offer_no)) }
        },
    )
}
