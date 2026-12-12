package com.nisredvoznje.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nisredvoznje.app.data.BusLine
import com.nisredvoznje.app.data.DataOrigin
import com.nisredvoznje.app.data.Http
import com.nisredvoznje.app.data.JgpNisSource
import com.nisredvoznje.app.data.NewsItem
import com.nisredvoznje.app.data.OsmRoute
import com.nisredvoznje.app.data.Prefs
import com.nisredvoznje.app.data.ThemeMode
import com.nisredvoznje.app.data.PinStore
import com.nisredvoznje.app.data.Arrival
import com.nisredvoznje.app.data.FavoriteStop
import com.nisredvoznje.app.data.StopArrivals
import com.nisredvoznje.app.Shortcuts
import com.nisredvoznje.app.data.TransitRepository
import com.nisredvoznje.app.widget.WalkAlertWidget
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Ready<T>(val data: T, val origin: DataOrigin, val error: String? = null) : UiState<T>
}

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val prefs = Prefs(app)
    private val repo = TransitRepository(app, JgpNisSource(Http.client), prefs)

    val settings = prefs.settings
    val favorites = prefs.favorites

    private val _lines = MutableStateFlow<UiState<List<BusLine>>>(UiState.Loading)
    val lines = _lines.asStateFlow()
    private val _linesUpdatedAt = MutableStateFlow<Long?>(null)
    val linesUpdatedAt = _linesUpdatedAt.asStateFlow()
    // (declared before init: the first load sets it, possibly right away from the cache)
    private val _linesRefreshing = MutableStateFlow(false)
    val linesRefreshing = _linesRefreshing.asStateFlow()

    private val _news = MutableStateFlow<UiState<List<NewsItem>>>(UiState.Loading)
    val news = _news.asStateFlow()
    private val _newsRefreshing = MutableStateFlow(false)
    val newsRefreshing = _newsRefreshing.asStateFlow()

    private val _line = MutableStateFlow<UiState<BusLine>>(UiState.Loading)
    val line = _line.asStateFlow()

    /** Route for the map screen; null while loading. */
    data class RouteState(
        val lineId: String,
        val dir: Int,
        val route: OsmRoute?,
        val error: String?,
        /** true = official City of Niš data, false = OpenStreetMap */
        val official: Boolean = false,
    )

    private val _route = MutableStateFlow<RouteState?>(null)
    val route = _route.asStateFlow()

    fun loadRoute(lineId: String, dirIndex: Int) {
        val current = _route.value
        if (current != null && current.lineId == lineId && current.dir == dirIndex && current.route != null) return
        viewModelScope.launch {
            _route.value = null
            val all = (lines.first { it is UiState.Ready } as UiState.Ready).data
            val line = (_line.value as? UiState.Ready)?.data?.takeIf { it.id == lineId }
                ?: all.firstOrNull { it.id == lineId }
            if (line == null) {
                _route.value = RouteState(lineId, dirIndex, null, "Line not found")
                return@launch
            }
            val r = repo.loadRoute(line, dirIndex)
            _route.value = RouteState(lineId, dirIndex, r.data, r.error, official = r.origin == DataOrigin.BUNDLED)
        }
    }

    init {
        refreshLines(force = false)
        refreshNews(force = false)
    }

    fun refreshLines(force: Boolean) {
        viewModelScope.launch {
            // The spinner at the top only when you pulled to refresh: at app start the saved lines are already
            // on screen and the download happens quietly behind them
            _linesRefreshing.value = force
            // App start: show the saved timetable right away (or the built-in one on a first launch),
            // then the downloaded one. Before, an old saved timetable (over 12 h) waited for the download.
            if (_lines.value is UiState.Loading) repo.firstLines()?.let { first ->
                _lines.value = UiState.Ready(first, DataOrigin.CACHE)
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { warmArrivals(first) }
            }
            val r = repo.loadLines(force)
            // My stops' bus times worked out now, in the background, before the screen draws them
            // (the first time is the slow one: it matches every line's route to your stops; ~250 ms on the main thread)
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                warmArrivals(r.data)
            }
            _lines.value = UiState.Ready(r.data, r.origin, r.error)
            _linesRefreshing.value = false
            _linesUpdatedAt.value = repo.linesUpdatedAt()
            WalkAlertWidget.refreshAll(getApplication())
            updateShortcuts()
            // Walk alerts: each day type's bus moves with the timetable (Zimski / Letnji, Sat / Sun).
            // After the list is on screen, in the background (before 3.66.0 it ran first and held Lines back).
            viewModelScope.launch(kotlinx.coroutines.Dispatchers.Default) {
                runCatching { com.nisredvoznje.app.reminder.WalkAlerts.realign(getApplication(), stopArrivals) }
            }
        }
    }

    fun refreshNews(force: Boolean) {
        viewModelScope.launch {
            _newsRefreshing.value = true
            val r = repo.loadNews(force)
            _news.value = UiState.Ready(r.data, r.origin, r.error)
            _newsRefreshing.value = false
        }
    }

    fun openLine(id: String, force: Boolean = false) {
        if (!force && id in favorites.value) refreshWidget()
        val current = (_line.value as? UiState.Ready)?.data
        if (!force && current?.id == id && current.directions.isNotEmpty()) return
        viewModelScope.launch {
            _line.value = UiState.Loading
            val all = (lines.first { it is UiState.Ready } as UiState.Ready).data
            val base = all.firstOrNull { it.id == id }
            if (base == null) {
                _line.value = UiState.Ready(BusLine(id, id, ""), DataOrigin.BUNDLED, "Line not found")
                return@launch
            }
            val r = repo.loadLineDetail(base, force)
            _line.value = UiState.Ready(r.data, r.origin, r.error)
        }
    }

    val pinOrder = prefs.pinOrder
    val lineColors = prefs.lineColors
    val favoriteStops = prefs.favoriteStops
    private val stopArrivals = StopArrivals(app)

    init {
        // The list of every city stop takes a moment to build: do it now, off the main thread
        // (here, after stopArrivals exists)
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.Default) { stopArrivals.allStops }
    }

    /** The closest stops to a position (max [count], within [maxMeters]) with their distance in metres. */
    fun nearbyStops(lat: Double, lon: Double, count: Int = 3, maxMeters: Double = 1000.0): List<Pair<com.nisredvoznje.app.data.StopChoice, Int>> =
        stopArrivals.allStops
            .map { c ->
                val dLat = (c.lat - lat) * 111_320.0
                val dLon = (c.lon - lon) * 111_320.0 * kotlin.math.cos(Math.toRadians(lat))
                c to kotlin.math.sqrt(dLat * dLat + dLon * dLon)
            }
            .filter { it.second <= maxMeters }
            .sortedBy { it.second }
            .take(count)
            .map { it.first to it.second.toInt() }

    /** Next stop from a saved stop ("smer …"), so both sides of the street are easy to tell apart. */
    /** Position of the stop [name] on [lineId]'s route (for opening the map right at a favorite stop). */
    fun stopPosition(lineId: String, dir: Int, name: String, offset: Int): Pair<Double, Double>? {
        val line = (_lines.value as? UiState.Ready)?.data?.firstOrNull { it.id == lineId } ?: return null
        return stopArrivals.stopPosition(line, dir, name, offset)
    }

    /** Full info for a saved stop (direction toward/away from the centre, next stop). */
    fun choiceOf(stop: FavoriteStop): com.nisredvoznje.app.data.StopChoice? =
        (stopArrivals.allStops.firstOrNull { it.key == stop.key }
            // Saved from a slightly different spot (older versions, map taps): the same stop within ~8 m
            ?: stopArrivals.allStops.minByOrNull { metres(it.lat, it.lon, stop.lat, stop.lon) }
                ?.takeIf { metres(it.lat, it.lon, stop.lat, stop.lon) <= 8.0 })
            ?.also { choices[stop.key] = it }

    /** [choiceOf] results already found (so My stops never searches every stop on the main thread). */
    private val choices = java.util.concurrent.ConcurrentHashMap<String, com.nisredvoznje.app.data.StopChoice>()
    fun cachedChoice(stop: FavoriteStop): com.nisredvoznje.app.data.StopChoice? = choices[stop.key]

    private fun metres(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = (lat2 - lat1) * 111_320.0
        val dLon = (lon2 - lon1) * 111_320.0 * kotlin.math.cos(Math.toRadians(lat1))
        return kotlin.math.sqrt(dLat * dLat + dLon * dLon)
    }

    /** Route shapes of the buses that stop at [stop] (for the Nearby map). */
    fun routesAt(stop: FavoriteStop): List<com.nisredvoznje.app.data.StopRoute> {
        val lines = (_lines.value as? UiState.Ready)?.data ?: return emptyList()
        return stopArrivals.routesAt(stop, lines)
    }

    /** All city stops for the "Add favorite stop" picker. */
    val allStops: List<com.nisredvoznje.app.data.StopChoice> get() = stopArrivals.allStops

    /** New order of favorite stops (drag and drop in edit mode). */
    fun setFavoriteStopOrder(keys: List<String>) {
        val list = StopArrivals.favorites(getApplication())
        val byKey = list.associateBy { it.key }
        StopArrivals.setFavorites(getApplication(), keys.mapNotNull { byKey[it] } + list.filter { it.key !in keys })
        refreshWidget()
    }

    /** Adds/removes a favorite stop; returns true if it is now a favorite. */
    fun toggleFavoriteStop(stop: FavoriteStop): Boolean {
        val now = StopArrivals.toggle(getApplication(), stop)
        refreshWidget()
        return now
    }

    /** Scheduled arrivals at a stop for every city line (timetable + city stop timing). */
    /** "34A via …" / "→ Bubanj" for direction [index] of [line]. */
    fun describeDirection(line: com.nisredvoznje.app.data.BusLine, index: Int) = stopArrivals.describe(line, index)

    fun scheduledArrivals(stop: FavoriteStop, now: Int): List<Arrival> {
        val lines = (_lines.value as? UiState.Ready)?.data ?: return emptyList()
        return stopArrivals.arrivals(stop, lines, now).also { lastArrivals[stop.key] = now to it }
    }

    /** The last bus times worked out for each stop (with the minute), shown at once while new ones are worked out. */
    private val lastArrivals = java.util.concurrent.ConcurrentHashMap<String, Pair<Int, List<Arrival>>>()

    /** Fills [lastArrivals] for every saved stop with [lines] (off the main thread), so My stops opens without a hitch. */
    private fun warmArrivals(lines: List<BusLine>) {
        val now = com.nisredvoznje.app.data.TimeUtils.nowMinutes()
        runCatching {
            prefs.favoriteStops.value.forEach { stop ->
                lastArrivals[stop.key] = now to stopArrivals.arrivals(stop, lines, now)
                choiceOf(stop) // which side of the street, ready before My stops opens
            }
        }
    }

    /** Only times worked out this same minute: older ones could show buses that already left as "Now". */
    /**
     * The last times worked out for this stop, up to 10 minutes old, without buses that already left.
     * Shown at once while the new ones are worked out in the background (before: only from the same minute,
     * so every minute My stops worked everything out again on the main thread — the stutter).
     */
    fun lastArrivals(stop: FavoriteStop, now: Int): List<Arrival>? = lastArrivals[stop.key]
        ?.takeIf { (at, _) -> ((now - at) + 1440) % 1440 <= 10 }
        ?.second?.filter { com.nisredvoznje.app.data.TimeUtils.waitMinutes(it.minutes, now) >= 0 }

    /** Same as [scheduledArrivals], but worked out off the main thread (no hitch while scrolling). */
    suspend fun arrivalsInBackground(stop: FavoriteStop, now: Int): List<Arrival> =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { scheduledArrivals(stop, now) }

    fun alertLines(stop: FavoriteStop): List<com.nisredvoznje.app.data.StopBus> =
        (_lines.value as? UiState.Ready)?.data?.let { stopArrivals.linesAt(stop, it) }.orEmpty()

    /** Every bus at the alert's stop on [day] (one whole day), for picking which one to catch. */
    fun alertDayBuses(alert: com.nisredvoznje.app.reminder.WalkAlert, day: java.time.LocalDate): List<com.nisredvoznje.app.data.StopBus> {
        val lines = (_lines.value as? UiState.Ready)?.data ?: return emptyList()
        val stop = FavoriteStop(alert.stop, alert.lat, alert.lon)
        return (0..1440 step 180).flatMap { stopArrivals.busesOn(stop, day, it, lines) }
            .filter { it.minutes in 0 until 1440 + 120 }
            .distinctBy { Triple(it.lineId, it.dirIndex, it.minutes) }
            .sortedBy { it.minutes }
    }

    fun nextOf(line: BusLine, choices: List<com.nisredvoznje.app.data.WayChoice>, now: Int) = stopArrivals.nextOf(line, choices, now)

    fun wayChoices(line: BusLine) = stopArrivals.wayChoices(line)

    fun depsAtStop(line: BusLine, dir: Int, stop: String, offset: Int, deps: List<String>): List<String> =
        stopArrivals.depsAtStop(line, dir, stop, offset, deps)

    // ---------- Trip planner (kept here so opening a line and coming back doesn't lose it) ----------
    val tripFrom = MutableStateFlow<com.nisredvoznje.app.data.TripPlace?>(null)
    /** Opened from a saved place: start from where you are. */
    val tripFromHere = MutableStateFlow(false)
    val tripTo = MutableStateFlow<com.nisredvoznje.app.data.TripPlace?>(null)
    /** Chosen departure time (minutes since midnight), null = now. */
    val tripTime = MutableStateFlow<Int?>(null)
    /** True: [tripTime] is when you want to ARRIVE, not when you leave. */
    val tripArriveBy = MutableStateFlow(false)
    val tripPlaces: List<com.nisredvoznje.app.data.TripPlace> get() = stopArrivals.tripPlaces

    suspend fun planTrip(
        from: com.nisredvoznje.app.data.TripPlace,
        to: com.nisredvoznje.app.data.TripPlace,
        start: Int,
        lines: List<BusLine>,
    ): List<com.nisredvoznje.app.data.Trip> =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            com.nisredvoznje.app.data.TripPlanner.plan(
                from, to, stopArrivals.tripPatterns(lines, com.nisredvoznje.app.data.AppClock.today()), start,
            )
        }

    /**
     * Trips that get you there by [target] (minutes from today's midnight), leaving as late as possible
     * and never before [earliest] (now). Searches back from the target in steps until it has a few.
     */
    suspend fun planArriveBy(
        from: com.nisredvoznje.app.data.TripPlace,
        to: com.nisredvoznje.app.data.TripPlace,
        target: Int,
        earliest: Int,
        lines: List<BusLine>,
    ): List<com.nisredvoznje.app.data.Trip> =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            val patterns = stopArrivals.tripPatterns(lines, com.nisredvoznje.app.data.AppClock.today())
            val found = ArrayList<com.nisredvoznje.app.data.Trip>()
            for (back in listOf(40, 70, 100, 140, 190)) {
                val start = (target - back).coerceAtLeast(earliest)
                found += com.nisredvoznje.app.data.TripPlanner.plan(from, to, patterns, start).filter { it.arrive <= target }
                if (found.size >= 3 || start == earliest) break
            }
            found.distinctBy { t -> t.rides.map { listOf(it.pattern.lineId, it.pattern.dirIndex, it.board) } }
                .sortedWith(compareByDescending<com.nisredvoznje.app.data.Trip> { it.leave }.thenBy { it.rides.size })
                .take(3)
        }

    /** Leave at [start], or (arrive-by) get there by [start]. */
    suspend fun planFor(
        from: com.nisredvoznje.app.data.TripPlace,
        to: com.nisredvoznje.app.data.TripPlace,
        start: Int,
        now: Int,
        arriveBy: Boolean,
        lines: List<BusLine>,
    ): List<com.nisredvoznje.app.data.Trip> =
        if (arriveBy) planArriveBy(from, to, start, now, lines) else planTrip(from, to, start, lines)



    fun setLineColor(lineId: String, index: Int?) {
        prefs.setLineColor(lineId, index)
        refreshWidget() // widgets show the line's color too
    }
    fun setAmoled(enabled: Boolean) = prefs.setAmoled(enabled)
    fun setAnimations(enabled: Boolean) = prefs.setAnimations(enabled)
    fun setTransitionStyle(key: String) = prefs.setTransitionStyle(key)
    fun setTabStyle(key: String) = prefs.setTabStyle(key)
    fun setTextScale(scale: Float) = prefs.setTextScale(scale)
    fun setHighContrast(on: Boolean) = prefs.setHighContrast(on)
    fun setStrongVibration(on: Boolean) = prefs.setStrongVibration(on)
    fun setDetailedView(on: Boolean) = prefs.setDetailedView(on)
    fun setConfirmExit(on: Boolean) = prefs.setConfirmExit(on)
    fun setBackPreview(on: Boolean) = prefs.setBackPreview(on)
    fun setHideNight(on: Boolean) = prefs.setHideNight(on)
    fun setShowMissed(on: Boolean) = prefs.setShowMissed(on)
    fun setQuietHours(on: Boolean) = prefs.setQuietHours(on)
    fun setQuietFrom(min: Int) = prefs.setQuietFrom(min)
    fun setQuietUntil(min: Int) = prefs.setQuietUntil(min)
    fun setLightMode(on: Boolean) {
        prefs.setLightMode(on)
        // Widgets: every 30 min in light mode
        com.nisredvoznje.app.widget.WidgetRefreshWorker.schedule(getApplication(), changed = true)
    }
    fun setLightAuto(on: Boolean) = prefs.setLightAuto(on)

    // Battery saver turned on or off: light mode follows it at once (while "Turn on with battery saver" is on).
    // Here and not in Prefs, which workers also create: one listener while the app is open, removed after.
    private val saverReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(c: android.content.Context, i: android.content.Intent) = prefs.refreshLight()
    }.also {
        runCatching {
            androidx.core.content.ContextCompat.registerReceiver(
                app, it,
                android.content.IntentFilter(android.os.PowerManager.ACTION_POWER_SAVE_MODE_CHANGED),
                androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED,
            )
        }
    }

    override fun onCleared() {
        runCatching { getApplication<Application>().unregisterReceiver(saverReceiver) }
        super.onCleared()
    }
    /** On coming back to the app: battery saver may have changed while it was closed. */
    fun refreshLight() = prefs.refreshLight()
    fun setStartScreen(v: String) = prefs.setStartScreen(v)
    fun setHideSuburban(on: Boolean) = prefs.setHideSuburban(on)
    fun setHaptics(on: Boolean) = prefs.setHaptics(on)
    fun linesAtStop(lat: Double, lon: Double): List<String> = repo.linesAtStop(lat, lon)

    fun toggleFavorite(id: String) {
        prefs.toggleFavorite(id)
        refreshWidget()
    }

    /** New order after drag and drop. */
    fun setPinOrder(order: List<String>) {
        prefs.setPinOrder(order)
        refreshWidget()
    }


    private fun refreshWidget() {
        viewModelScope.launch {
            WalkAlertWidget.refreshAll(getApplication())
        }
        updateShortcuts()
    }

    /** Long-press app icon → My stops, favorite stops, top pinned lines. */
    private fun updateShortcuts() {
        val all = (_lines.value as? UiState.Ready)?.data ?: return
        val byId = all.associateBy { it.id }
        val pinned = PinStore.ordered(PinStore.prefs(getApplication())).mapNotNull { byId[it] }
        Shortcuts.update(getApplication(), pinned, StopArrivals.favorites(getApplication())) // read fresh: just changed
    }
    fun setThemeMode(mode: ThemeMode) {
        prefs.setThemeMode(mode)
        mode.applyNightMode()
    }

    /** School days / school break / automatic (school calendar) for weekday timetables. */
    fun setWeekdayMode(context: android.content.Context, mode: com.nisredvoznje.app.data.SchoolCalendar.Mode) {
        com.nisredvoznje.app.data.SchoolCalendar.set(context, mode)
        refreshWidget() // widgets show the other weekday times now
    }

    fun setStyle(style: com.nisredvoznje.app.data.AppStyle) {
        prefs.setStyle(style)
        refreshWidget() // widgets use the same colors
    }

    fun setAutoChristmas(on: Boolean) {
        prefs.setAutoChristmas(on)
        refreshWidget()
    }

    fun setDynamicColor(enabled: Boolean) {
        prefs.setDynamicColor(enabled)
        viewModelScope.launch { WalkAlertWidget.refreshAll(getApplication()) } // widget follows this setting
    }

    fun setCustomUrl(url: String) {
        prefs.setCustomUrl(url)
        refreshLines(force = true)
    }

    fun clearCacheAndRefresh() {
        viewModelScope.launch {
            repo.clearCache()
            _line.value = UiState.Loading
            refreshLines(force = true)
            refreshNews(force = true)
        }
    }
}
