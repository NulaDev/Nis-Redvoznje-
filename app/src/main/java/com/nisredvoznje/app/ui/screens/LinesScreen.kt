package com.nisredvoznje.app.ui.screens

import androidx.compose.material.icons.rounded.History
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import com.nisredvoznje.app.ui.rememberArrivals
import com.nisredvoznje.app.ui.rememberArrivalsAsync
import com.nisredvoznje.app.data.upcomingAt
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import com.nisredvoznje.app.data.Locator
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.AddLocationAlt
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Button
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.foundation.layout.height
import com.nisredvoznje.app.data.StopChoice
import com.nisredvoznje.app.data.Arrival
import com.nisredvoznje.app.data.FavoriteStop
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.TextButton
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import com.nisredvoznje.app.data.BusLine
import com.nisredvoznje.app.data.LineColors
import com.nisredvoznje.app.data.TimeUtils
import com.nisredvoznje.app.data.minutesSince
import com.nisredvoznje.app.ui.LineNumberBadge
import com.nisredvoznje.app.ui.AppTopBar
import com.nisredvoznje.app.ui.rememberNowMinutes
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.Surface
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.material3.pulltorefresh.pullToRefresh
import androidx.compose.runtime.Composable
import androidx.compose.ui.zIndex
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nisredvoznje.app.R
import com.nisredvoznje.app.ui.AddTile
import com.nisredvoznje.app.data.LineGroup
import com.nisredvoznje.app.data.searchKey
import com.nisredvoznje.app.ui.EmptyState
import com.nisredvoznje.app.ui.LineCard
import com.nisredvoznje.app.ui.LoadingBox
import com.nisredvoznje.app.ui.MainViewModel
import com.nisredvoznje.app.ui.OriginBanner
import com.nisredvoznje.app.ui.UiState
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

private const val FILTER_ALL = "ALL"

/**
 * Two tabs share this screen:
 *  - Favorites (favoritesOnly = true): favorite stops and Home/Work (drag to reorder)
 *  - Lines: every line, filtered by City (default) / Suburban / All; long-press pins, and on a pinned line
 *    opens color / unpin; ✎ → drag pinned lines into order
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LinesScreen(
    vm: MainViewModel,
    onOpenLine: (String) -> Unit,
    favoritesOnly: Boolean = false,
    onOpenAlerts: () -> Unit = {},
    /** Opens line [lineId] direction [dir] on the map with the stop at lat/lon selected. */
    onOpenStopMap: (lineId: String, dir: Int, lat: Double, lon: Double) -> Unit = { _, _, _, _ -> },
    onOpenSettings: () -> Unit = {},
    /** Line [lineId] in direction [dir], showing times at [stop] (+[offset] min from the first station). */
    onOpenLineAt: (lineId: String, dir: Int, stop: String, offset: Int) -> Unit = { id, _, _, _ -> onOpenLine(id) },
) {
    val state by vm.lines.collectAsStateWithLifecycle()
    val refreshing by vm.linesRefreshing.collectAsStateWithLifecycle()
    val haptics = LocalHapticFeedback.current
    val pinned by vm.favorites.collectAsStateWithLifecycle()
    // Kuća / Posao (saved places), to show them on the stops they belong to
    val placesVersion by com.nisredvoznje.app.data.SavedPlaces.version.collectAsStateWithLifecycle()
    val ctxPlaces = androidx.compose.ui.platform.LocalContext.current
    val savedPlaces = remember(placesVersion) { com.nisredvoznje.app.data.SavedPlaces.all(ctxPlaces) }
    val pinOrder by vm.pinOrder.collectAsStateWithLifecycle()
    val lineColors by vm.lineColors.collectAsStateWithLifecycle()
    val favoriteStops by vm.favoriteStops.collectAsStateWithLifecycle()
    val updatedAt by vm.linesUpdatedAt.collectAsStateWithLifecycle()
    val now by rememberNowMinutes()
    val ctx = LocalContext.current
    val countdown = lineCountdown(now)
    var menuFor by rememberSaveable { mutableStateOf<String?>(null) }
    // Order while a drag is in progress; saved when the finger lifts.
    var dragOrder by remember { mutableStateOf<List<String>?>(null) }
    val listState = rememberLazyListState()
    // Favorites tab: Edit (top right) shows drag handles, remove buttons and "Add favorite stop".
    var editMode by rememberSaveable { mutableStateOf(false) }
    var showPicker by rememberSaveable { mutableStateOf(false) }
    var dragStops by remember { mutableStateOf<List<String>?>(null) }
    // A stop just removed (with the order before), for "Undo"; gone after a few seconds
    var removedStop by remember { mutableStateOf<Pair<FavoriteStop, List<String>>?>(null) }
    LaunchedEffect(removedStop) { if (removedStop != null) { kotlinx.coroutines.delay(5000); removedStop = null } }
    val stopOrder = favoriteStops.map { it.key }
    val reorderState = rememberReorderableLazyListState(listState) { from, to ->
        val fromKey = from.key as? String ?: return@rememberReorderableLazyListState
        val toKey = to.key as? String ?: return@rememberReorderableLazyListState
        if (fromKey.startsWith("fav-") && toKey.startsWith("fav-")) {
            val list = (dragStops ?: stopOrder).toMutableList()
            val fi = list.indexOf(fromKey.removePrefix("fav-"))
            val ti = list.indexOf(toKey.removePrefix("fav-"))
            if (fi >= 0 && ti >= 0) {
                list.add(ti, list.removeAt(fi))
                dragStops = list
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            return@rememberReorderableLazyListState
        }
        // Lines keep the same key pinned or not (their id), so pinning slides the row up instead of a jump
        if (fromKey !in pinned || toKey !in pinned) return@rememberReorderableLazyListState
        val fromId = fromKey
        val toId = toKey
        val list = (dragOrder ?: pinOrder).toMutableList()
        val fi = list.indexOf(fromId)
        val ti = list.indexOf(toId)
        if (fi >= 0 && ti >= 0) {
            list.add(ti, list.removeAt(fi))
            dragOrder = list
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }
    var query by rememberSaveable { mutableStateOf("") }
    // Easter eggs: the late-night moon card (tap to hide), and a wobble when you shake the phone on My stops
    var nightOwlHidden by rememberSaveable { mutableStateOf(false) }
    var holidayHidden by rememberSaveable { mutableStateOf(false) }
    var shakes by remember { androidx.compose.runtime.mutableLongStateOf(0L) }
    val eggCtx = LocalContext.current
    com.nisredvoznje.app.ui.ShakeListener(favoritesOnly) {
        shakes = System.currentTimeMillis()
        com.nisredvoznje.app.ui.Hunt.found("shake")
        com.nisredvoznje.app.ui.eggToast(eggCtx, eggCtx.getString(R.string.egg_shake))
    }
    val wobble = com.nisredvoznje.app.ui.rememberWobble(shakes)
    val ctxRecent = LocalContext.current
    var groupFilter by rememberSaveable { mutableStateOf(LineGroup.CITY.name) }
    // Back: first leave edit mode / clear the search, only then the app's own back (to Lines, or exit)
    androidx.activity.compose.BackHandler(enabled = editMode || query.isNotEmpty()) {
        if (editMode) editMode = false else query = ""
    }

    Scaffold(
        topBar = {
            AppTopBar(
                title = stringResource(if (favoritesOnly) R.string.tab_favorites else R.string.lines_title),
                onOpenSettings = onOpenSettings,
                // No ✎ any more: hold a pinned line / a stop and drag it; hold and let go for its menu
            )
        },
    ) { inner ->
        when (val s = state) {
            UiState.Loading -> LoadingBox(Modifier.padding(inner))
            is UiState.Ready -> {
                // My stops has no search bar (stops are added with the Stop button), so no search there
                val key = if (favoritesOnly) "" else query.searchKey()
                val simpleView = com.nisredvoznje.app.ui.theme.LocalA11y.current.simpleView // Settings → Accessibility
                // Typing in the search bar also finds stations (☆ to add to favorites)
                val stopHits = remember(key) {
                    if (key.length < 2) emptyList()
                    else vm.allStops.filter { key in it.name.searchKey() }.take(8)
                }
                val favKeys = favoriteStops.map { it.key }.toSet()
                fun matches(line: com.nisredvoznje.app.data.BusLine) =
                    key.isBlank() || line.number.searchKey().startsWith(key) || key in line.name.searchKey()

                // Settings → General: city lines only (then the City / Suburban / All switch goes away)
                val hideSuburban = vm.settings.collectAsStateWithLifecycle().value.hideSuburban
                val lineData = if (hideSuburban) s.data.filter { it.group != LineGroup.SUBURBAN } else s.data
                val groups = lineData.map { it.group }.distinct().sortedBy { it.ordinal }
                val activeGroup = LineGroup.entries.firstOrNull { it.name == groupFilter }?.takeIf { it in groups }
                val byId = s.data.associateBy { it.id }
                val others = if (favoritesOnly) emptyList() else lineData
                    .filter { activeGroup == null || it.group == activeGroup }
                    .filter(::matches)
                    // Pinned lines on top, in your order (✎ → drag); the sort keeps the rest as it is
                    .sortedBy { line -> (dragOrder ?: pinOrder).indexOf(line.id).let { if (it < 0) Int.MAX_VALUE else it } }
                val togglePin: (String) -> Unit = { id ->
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    vm.toggleFavorite(id)
                }

                Column(Modifier.fillMaxSize().padding(inner)) {
                // A new version: a bar above the search (pushes the screen down, covers nothing)
                com.nisredvoznje.app.ui.UpdateBar()
                // Search stays at the top while the list scrolls under it (Lines only).
                if (!favoritesOnly) {
                    var focused by remember { mutableStateOf(false) }
                    SearchBarField(
                        query = query,
                        onQueryChange = { query = it },
                        onPlan = com.nisredvoznje.app.ui.LocalOpenPlanner.current,
                        modifier = Modifier
                            .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 8.dp)
                            .onFocusChanged { focused = it.isFocused },
                    )
                    // Easter egg: search "Nišava" → little waves under the search bar
                    com.nisredvoznje.app.ui.NisavaWaves(query.searchKey().trim() == "nisava")
                    // Recent searches: while the box is empty and you are about to type
                    var recent by remember { mutableStateOf(com.nisredvoznje.app.data.RecentSearches.all(ctxRecent)) }
                    LaunchedEffect(focused) { if (focused) recent = com.nisredvoznje.app.data.RecentSearches.all(ctxRecent) }
                    androidx.compose.animation.AnimatedVisibility(focused && query.isEmpty() && recent.isNotEmpty()) {
                        RecentSearchChips(
                            recent,
                            onPick = { query = it },
                            onRemove = { r ->
                                com.nisredvoznje.app.data.RecentSearches.remove(ctxRecent, r)
                                recent = recent - r
                            },
                        )
                    }
                }
                // Lines: pull the list down to update the timetable (the ⟳ button is gone; 🔔 took its place).
                // My stops: no pull, scrolling up only scrolls.
                val pull = androidx.compose.material3.pulltorefresh.rememberPullToRefreshState()
                Box(
                    modifier = Modifier.fillMaxWidth().weight(1f).pullToRefresh(
                        isRefreshing = refreshing,
                        state = pull,
                        enabled = !favoritesOnly,
                        onRefresh = {
                            vm.refreshLines(force = true)
                            // Easter egg: the 10th pull in a minute
                            if (com.nisredvoznje.app.ui.Eggs.pulled()) {
                                com.nisredvoznje.app.ui.eggToast(eggCtx, eggCtx.getString(R.string.egg_refresh))
                            }
                        },
                    ),
                ) {
                    if (!favoritesOnly) androidx.compose.material3.pulltorefresh.PullToRefreshDefaults.Indicator(
                        state = pull,
                        isRefreshing = refreshing,
                        modifier = Modifier.align(Alignment.TopCenter).zIndex(1f),
                    )
                    if (refreshing && favoritesOnly) {
                        androidx.compose.material3.LinearProgressIndicator(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp).align(Alignment.TopCenter),
                        )
                    }
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize().graphicsLayer { rotationZ = wobble },
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp + com.nisredvoznje.app.ui.LocalBottomBarSpace.current),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        // Offline / built-in timetable: on Lines and My stops, with the date of the saved data
                        val showBanner = s.origin == com.nisredvoznje.app.data.DataOrigin.BUNDLED ||
                            (s.origin == com.nisredvoznje.app.data.DataOrigin.CACHE && s.error != null)
                        if (showBanner) item(key = "banner") { OriginBanner(s.origin, s.error, savedAt = updatedAt) }
                        // Easter eggs (never instead of real times): late night, and two search words
                        if (!nightOwlHidden && com.nisredvoznje.app.ui.Eggs.isNightOwl()) item(key = "egg-night") {
                            com.nisredvoznje.app.ui.FoundEgg("night"); com.nisredvoznje.app.ui.EggCard("🌙", stringResource(R.string.egg_night)) { nightOwlHidden = true }
                        }
                        // Holidays: a greeting card (tap to hide)
                        val holiday = com.nisredvoznje.app.ui.HolidayEggs.card()
                        if (holiday != null && !holidayHidden) item(key = "egg-hol-" + holiday.id) {
                            com.nisredvoznje.app.ui.FoundEgg(holiday.id)
                            com.nisredvoznje.app.ui.EggCard(holiday.emoji, stringResource(holiday.text)) { holidayHidden = true }
                        }
                        if (com.nisredvoznje.app.ui.Eggs.show100) item(key = "egg-100") {
                            com.nisredvoznje.app.ui.EggCard("🏅", stringResource(R.string.egg_100)) { com.nisredvoznje.app.ui.Eggs.show100 = false }
                        }
                        if (com.nisredvoznje.app.ui.Eggs.showWinter) item(key = "egg-winter") {
                            com.nisredvoznje.app.ui.EggCard("❄️", stringResource(R.string.egg_winter)) { com.nisredvoznje.app.ui.Eggs.showWinter = false }
                        }
                        when (key.trim()) {
                            "burek" -> item(key = "egg-burek") { com.nisredvoznje.app.ui.FoundEgg("burek"); com.nisredvoznje.app.ui.EggCard("🥐", stringResource(R.string.egg_burek)) }
                            "stefan" -> item(key = "egg-stefan") { com.nisredvoznje.app.ui.FoundEgg("stefan"); com.nisredvoznje.app.ui.EggCard("🚌", stringResource(R.string.egg_credits)) }
                            "tvrdava" -> item(key = "egg-fortress") { com.nisredvoznje.app.ui.FoundEgg("fortress"); com.nisredvoznje.app.ui.EggCard("🏰", stringResource(R.string.egg_fortress)) }
                            // Only while there really is no line 42
                            "42" -> if (s.data.none { it.number.searchKey() == "42" }) item(key = "egg-42") {
                                com.nisredvoznje.app.ui.FoundEgg("42"); com.nisredvoznje.app.ui.EggCard("🌌", stringResource(R.string.egg_42))
                            }
                        }
                        if (stopHits.isNotEmpty()) {
                            item(key = "stop-hits-header") {
                                SectionHeader(stringResource(R.string.stations_found), pin = false)
                            }
                            items(stopHits, key = { "hit-" + it.key }) { c ->
                                Card(
                                    shape = RoundedCornerShape(20.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                                ) {
                                    // Tap the station → its map with every bus; ☆ → favorite
                                    StopChoiceRow(
                                        c,
                                        isFav = c.key in favKeys,
                                        onOpen = {
                                            com.nisredvoznje.app.data.RecentSearches.add(ctxRecent, query)
                                            onOpenStopMap("", 0, c.lat, c.lon)
                                        },
                                    ) {
                                        vm.toggleFavoriteStop(FavoriteStop(c.name, c.lat, c.lon))
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    }
                                }
                            }
                        }
                        if (!favoritesOnly) updatedAt?.let { t ->
                            item(key = "updated") {
                                val mins = minutesSince(t)
                                Text(
                                    when {
                                        mins < 2 -> stringResource(R.string.updated_now)
                                        mins < 60 -> stringResource(R.string.updated_minutes, mins.toInt())
                                        mins < 48 * 60 -> stringResource(R.string.updated_hours, (mins / 60).toInt())
                                        else -> stringResource(R.string.updated_days, (mins / 1440).toInt())
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp),
                                )
                            }
                        }
                        // First thing on My stops
                        if (favoritesOnly && !editMode && key.isBlank()) {
                            // One clear place to add a stop (big, filled), then Plan a trip and Reminders side by side
                            item(key = "top-actions") {
                                val openTrip = com.nisredvoznje.app.ui.LocalOpenPlanner.current
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    androidx.compose.material3.Button(
                                        onClick = { showPicker = true },
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                                    ) {
                                        Icon(Icons.Rounded.AddLocationAlt, null, Modifier.size(24.dp))
                                        Spacer(Modifier.width(10.dp))
                                        Text(stringResource(R.string.add_stop_short), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        FilledTonalButton(
                                            onClick = { openTrip?.invoke() },
                                            modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                                        ) {
                                            Icon(Icons.Rounded.Route, null, Modifier.size(22.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text(stringResource(R.string.plan_trip_short), style = MaterialTheme.typography.titleSmall, maxLines = 1)
                                        }
                                        FilledTonalButton(
                                            onClick = onOpenAlerts,
                                            modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                                        ) {
                                            Icon(Icons.AutoMirrored.Rounded.DirectionsWalk, null, Modifier.size(22.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text(stringResource(R.string.reminders_short), style = MaterialTheme.typography.titleSmall, maxLines = 1)
                                        }
                                    }
                                }
                            }
                            // Saved places: one tap to plan the trip from here
                            if (false) item(key = "saved-places") { // P2 (3.99.0): Kuća / Posao are labels on stops now
                                val openTrip = com.nisredvoznje.app.ui.LocalOpenPlanner.current
                                com.nisredvoznje.app.ui.SavedPlacesRow(
                                    onGo = { p ->
                                        vm.tripTo.value = com.nisredvoznje.app.data.TripPlace(p.name, p.lat, p.lon)
                                        vm.tripFromHere.value = true
                                        openTrip?.invoke()
                                    },
                                    onSet = { openTrip?.invoke() },
                                    onlySaved = true,
                                    // Home and Work always (tap to set them up); School only once it's saved
                                    always = setOf("home", "work"),
                                    showName = false,
                                    // (Add stop and Plan a trip are the buttons above)
                                    extra = {},
                                )
                            }
                        }
                        if (favoritesOnly && editMode) {
                            item(key = "fav-stops-header") {
                                Column {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(Modifier.weight(1f)) { SectionHeader(stringResource(R.string.favorite_stops), pin = false) }
                                        // Quick add: search all stations and star them
                                        if (!editMode) FilledTonalButton(onClick = { showPicker = true }) {
                                            Icon(Icons.Rounded.AddLocationAlt, null, Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(stringResource(R.string.add_stop_short))
                                        }
                                    }
                                    // Said once here instead of "≈" on every row
                                    if (!editMode) {
                                        Text(
                                            stringResource(R.string.times_estimated),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(start = 6.dp, bottom = 2.dp),
                                        )
                                    }
                                }
                            }
                        }
                        // Just removed a stop: "Undo" for a few seconds
                        val gone = removedStop
                        if (favoritesOnly && gone != null) item(key = "stop-undo") {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.inverseSurface,
                                contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                                modifier = Modifier.fillMaxWidth().animateItem(),
                            ) {
                                Row(Modifier.padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(stringResource(R.string.stop_removed, gone.first.name), style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.weight(1f), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                    TextButton(onClick = {
                                        vm.toggleFavoriteStop(gone.first)
                                        vm.setFavoriteStopOrder(gone.second)
                                        removedStop = null
                                    }) { Text(stringResource(R.string.undo), color = MaterialTheme.colorScheme.inversePrimary, fontWeight = FontWeight.Bold) }
                                }
                            }
                        }
                        if (favoritesOnly && favoriteStops.isNotEmpty()) {
                            val byKey = favoriteStops.associateBy { it.key }
                            val shown = (dragStops ?: stopOrder).mapNotNull { byKey[it] }
                            items(shown, key = { "fav-" + it.key }) { stop ->
                                ReorderableItem(reorderState, key = "fav-" + stop.key, enabled = shown.size > 1) { isDragging ->
                                    val lift = animateDpAsState(if (isDragging) 10.dp else 0.dp, label = "stopLift") // read only while drawing: the card itself doesn't redraw
                                    val grow = animateFloatAsState(if (isDragging) 1.02f else 1f, label = "stopGrow")
                                    var stopMenu by remember { mutableStateOf(false) }
                                    // Hold: the menu (Remove); hold and move: drag the stop up or down
                                    Box(
                                        Modifier.graphicsLayer {
                                            shadowElevation = lift.value.toPx(); shape = RoundedCornerShape(24.dp)
                                            scaleX = grow.value; scaleY = grow.value
                                        }
                                            .pointerInput(stop.key) {
                                                detectTapGestures(onLongPress = {
                                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    stopMenu = true
                                                })
                                            }
                                            .then(
                                                if (shown.size > 1) Modifier.longPressDraggableHandle(
                                                    onDragStarted = { stopMenu = false },
                                                    onDragStopped = {
                                                        dragStops?.let { vm.setFavoriteStopOrder(it) }
                                                        dragStops = null
                                                    },
                                                ) else Modifier,
                                            ),
                                    ) {
                                        DropdownMenu(expanded = stopMenu, onDismissRequest = { stopMenu = false }, shape = RoundedCornerShape(20.dp)) {
                                            // Kuća / Posao: this stop is home or work (Plan a trip shows the next bus there)
                                            val label = placeOfStop(stop, savedPlaces)
                                            listOf("home", "work").forEach { kind ->
                                                val isIt = label == kind
                                                DropdownMenuItem(
                                                    text = { Text(stringResource(if (isIt) R.string.place_unmark else if (kind == "home") R.string.place_mark_home else R.string.place_mark_work)) },
                                                    leadingIcon = { Icon(if (kind == "home") Icons.Rounded.Home else Icons.Rounded.Work, null) },
                                                    onClick = {
                                                        stopMenu = false
                                                        com.nisredvoznje.app.data.SavedPlaces.set(
                                                            ctxRecent, kind,
                                                            if (isIt) null else com.nisredvoznje.app.data.SavedPlace(stop.name, stop.lat, stop.lon),
                                                        )
                                                    },
                                                )
                                            }
                                            DropdownMenuItem(
                                                text = { Text(stringResource(R.string.remove_favorite_stop), color = MaterialTheme.colorScheme.error) },
                                                leadingIcon = { Icon(Icons.Rounded.Delete, null, tint = MaterialTheme.colorScheme.error) },
                                                onClick = {
                                                    stopMenu = false
                                                    removedStop = stop to (dragStops ?: stopOrder)
                                                    vm.toggleFavoriteStop(stop)
                                                },
                                            )
                                        }
                                        FavoriteStopCard(
                                            stop = stop,
                                            place = placeOfStop(stop, savedPlaces),
                                            towards = sideSubtitle(com.nisredvoznje.app.ui.rememberArrivalsAsync(stop.key, Unit, cached = { vm.cachedChoice(stop) }) { vm.choiceOf(stop) }),
                                            arrivals = rememberArrivals(vm, stop, now, s.data),
                                            now = now,
                                            lineColors = lineColors,
                                            onOpenArrival = { a -> onOpenLineAt(a.lineId, a.dirIndex, stop.name, a.offset) },
                                            editMode = editMode,
                                            onRemove = { vm.toggleFavoriteStop(stop) },
                                            onOpenMap = { onOpenStopMap("", 0, stop.lat, stop.lon) },
                                            dragHandle = {
                                                IconButton(
                                                    onClick = {},
                                                    modifier = Modifier.draggableHandle(
                                                        onDragStarted = {
                                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                        },
                                                        onDragStopped = {
                                                            dragStops?.let { vm.setFavoriteStopOrder(it) }
                                                            dragStops = null
                                                        },
                                                    ),
                                                ) {
                                                    Icon(
                                                        Icons.Rounded.DragHandle,
                                                        contentDescription = stringResource(R.string.drag_to_reorder),
                                                        tint = MaterialTheme.colorScheme.onSecondary, // sits on the solid name button
                                                    )
                                                }
                                            },
                                        )
                                    }
                                }
                            }
                        }

                        // No stops yet: a big add card (with stops, the button at the top is the one place)
                        if (favoritesOnly && key.isBlank() && favoriteStops.isEmpty()) {
                            item(key = "fav-add") {
                                AddStopCard(onClick = { showPicker = true })
                            }
                        }
                        // Under the stops, in both views: the times are estimates, not live buses
                        if (favoritesOnly && !editMode && favoriteStops.isNotEmpty()) {
                            item(key = "times-hint") { EstimateNote() }
                        }
                        if (favoritesOnly) {
                            val nothing = favoriteStops.isEmpty()
                            if (nothing) {
                                item(key = "fav-empty") {
                                    EmptyState(Icons.Rounded.Star, stringResource(R.string.favorites_empty))
                                }
                            }
                        }
                        if (!favoritesOnly && groups.size > 1) {
                            item(key = "groups") {
                                GroupSelector(groups, activeGroup) { groupFilter = it?.name ?: FILTER_ALL }
                            }
                        }
                        if (!favoritesOnly) {
                            item(key = "pin-hint") {
                                Text(
                                    stringResource(
                                        when {
                                            pinned.isEmpty() -> R.string.pin_hint
                                            editMode -> R.string.pinned_drag_hint
                                            else -> R.string.lines_pin_hint
                                        },
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp),
                                )
                            }
                        }
                        if (!favoritesOnly && others.isEmpty() && stopHits.isEmpty()) {
                            item(key = "empty") {
                                EmptyState(Icons.Rounded.DirectionsBus, stringResource(R.string.lines_empty))
                            }
                        }
                        items(others, key = { it.id }) { line ->
                            val isPinned = line.id in pinned
                            ReorderableItem(reorderState, key = line.id, enabled = isPinned && pinned.size > 1) { isDragging ->
                            val lift = animateDpAsState(if (isDragging) 10.dp else 0.dp, label = "lineLift") // read only while drawing: the card itself doesn't redraw
                            val grow = animateFloatAsState(if (isDragging) 1.02f else 1f, label = "lineGrow")
                            // Pinned: hold and let go = its menu (color, unpin); hold and move = drag it into place
                            Box(
                                Modifier.graphicsLayer {
                                    shadowElevation = lift.value.toPx(); shape = RoundedCornerShape(24.dp)
                                    scaleX = grow.value; scaleY = grow.value
                                }.then(
                                    // The menu on hold is caught here, outside the drag (the card's own long-press would
                                    // eat the finger's movement and the drag would never start)
                                    if (isPinned) Modifier.pointerInput(line.id) {
                                        detectTapGestures(onLongPress = {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            menuFor = line.id
                                        })
                                    } else Modifier,
                                ).then(
                                    if (isPinned && pinned.size > 1) Modifier.longPressDraggableHandle(
                                        onDragStarted = { menuFor = null },
                                        onDragStopped = {
                                            dragOrder?.let { vm.setPinOrder(it) }
                                            dragOrder = null
                                        },
                                    ) else Modifier,
                                ),
                            ) {
                            LineCard(
                                line = line,
                                isFavorite = isPinned,
                                badgeColor = LineColors.of(lineColors[line.id]),
                                subtitle = countdown(line),
                                onClick = {
                                    if (query.isNotBlank()) com.nisredvoznje.app.data.RecentSearches.add(ctxRecent, query)
                                    onOpenLine(line.id)
                                },
                                // Not pinned: pin it. Pinned: color, unpin (the same as it was in My stops)
                                // Not pinned: hold to pin. Pinned: the hold is handled around the card (menu / drag)
                                onLongClick = if (isPinned) null else ({ togglePin(line.id) }),
                            )
                            DropdownMenu(
                                expanded = menuFor == line.id,
                                onDismissRequest = { menuFor = null },
                                shape = RoundedCornerShape(20.dp),
                            ) {
                                Text(
                                    stringResource(R.string.line_color),
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                                )
                                ColorSwatches(
                                    selected = lineColors[line.id],
                                    onPick = { vm.setLineColor(line.id, it); menuFor = null },
                                )
                                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.remove_favorite)) },
                                    leadingIcon = { Icon(Icons.Rounded.PushPin, null) },
                                    onClick = { vm.toggleFavorite(line.id); menuFor = null },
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
    }
    if (showPicker) {
        StopPickerSheet(
            stops = vm.allStops,
            favorites = favoriteStops.map { it.key }.toSet(),
            onPick = { c ->
                vm.toggleFavoriteStop(FavoriteStop(c.name, c.lat, c.lon))
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            },
            onDismiss = { showPicker = false },
        )
    }
}

@Composable
private fun SectionHeader(text: String, pin: Boolean) {
    Row(Modifier.padding(start = 8.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        if (pin) {
            Icon(Icons.Rounded.PushPin, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun GroupSelector(groups: List<LineGroup>, selected: LineGroup?, onSelect: (LineGroup?) -> Unit) {
    val options = groups + listOf<LineGroup?>(null) // Gradske, Prigradske, Sve
    // A pill you can tap or drag, like in the walk alert editor
    com.nisredvoznje.app.ui.PillToggle(
        pill = MaterialTheme.colorScheme.secondary, onPill = MaterialTheme.colorScheme.onSecondary, // same as the app's other choice pills
        options = options.map { g ->
            stringResource(
                when (g) {
                    null -> R.string.group_all
                    LineGroup.CITY -> R.string.group_city
                    LineGroup.SUBURBAN -> R.string.group_suburban
                    LineGroup.OTHER -> R.string.group_other
                },
            )
        },
        selected = options.indexOf(selected).coerceAtLeast(0),
        onSelect = { onSelect(options[it]) },
        icons = options.map { com.nisredvoznje.app.ui.PillIcons.group(it) },
    )
}

@Composable
private fun ColorSwatches(selected: Int?, onPick: (Int?) -> Unit) {
    Column(Modifier.padding(horizontal = 12.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        LineColors.palette.chunked(4).forEachIndexed { row, colors ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                colors.forEachIndexed { i, c ->
                    val index = row * 4 + i
                    Box(
                        Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(c)
                            .border(
                                width = if (selected == index) 3.dp else 0.dp,
                                color = MaterialTheme.colorScheme.onSurface,
                                shape = CircleShape,
                            )
                            .clickable { onPick(index) },
                    )
                }
            }
        }
        TextButton(onClick = { onPick(null) }) { Text(stringResource(R.string.default_color)) }
    }
}

/** Bold, filled search field that stays visible above the list. */
/** Recent searches as chips you can tap (search again) or close (forget). */
@Composable
private fun RecentSearchChips(recent: List<String>, onPick: (String) -> Unit, onRemove: (String) -> Unit) {
    Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp)) {
        Text(
            stringResource(R.string.recent_searches),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp, bottom = 4.dp),
        )
        androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(recent, key = { it }) { r ->
                androidx.compose.material3.InputChip(
                    selected = false,
                    onClick = { onPick(r) },
                    label = { Text(r) },
                    leadingIcon = { Icon(Icons.Rounded.History, null, Modifier.size(18.dp)) },
                    trailingIcon = {
                        Icon(
                            Icons.Rounded.Close,
                            stringResource(R.string.recent_remove, r),
                            Modifier.size(18.dp).clickable { onRemove(r) },
                        )
                    },
                )
            }
        }
    }
}

/**
 * Next bus for a line, as shown under each line on Lines (also the Accessibility preview).
 * One direction: "Next in 6 min". Two or more: one row per direction, named by where the bus starts.
 */
@Composable
internal fun lineCountdown(now: Int): (BusLine) -> androidx.compose.ui.text.AnnotatedString? {
    val ctx = LocalContext.current
    // Each direction gets its own color, so "Skopska 14 min" and "Žel. Stanica 38 min" don't run together
    val dirColors = listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary)
    /**
     * Next bus for a line. One direction: "Next in 6 min". Two or more: one row per direction, named by where
     * the bus starts ("Brzi Brod · 15 min" over "Nas. R. Jović · 19 min"), each in its own color.
     */
    return countdown@{ line: BusLine ->
        if (line.directions.isEmpty()) return@countdown null
        val waits = line.directions.mapNotNull { d -> d.upcomingAt(0, now, 1).minOrNull()?.let { d to it - now } }
        if (waits.isEmpty()) return@countdown androidx.compose.ui.text.AnnotatedString(ctx.getString(R.string.no_more_today))
        if (line.directions.size == 1) {
            val wait = waits.first().second
            return@countdown androidx.compose.ui.text.AnnotatedString(
                if (wait <= 0) ctx.getString(R.string.departing_now)
                else ctx.getString(R.string.next_in, com.nisredvoznje.app.ui.durationText(ctx, wait)),
            )
        }
        // Each row by where the bus starts (the same as the big green dot on the line's page).
        // Loop lines like 34 start and end at the same place ("Aerodrom" both ways): name them 34A / 34B instead
        val starts = line.directions.map { directionStart(it.name) }
        val byLetter = starts.distinct().size < starts.size || line.directions.any { isLoop(it.name) }
        fun label(d: com.nisredvoznje.app.data.Direction) =
            if (byLetter && d.label.isNotBlank()) line.number + d.label else directionStart(d.name)
        return@countdown androidx.compose.ui.text.buildAnnotatedString {
            waits.forEachIndexed { i, (d, wait) ->
                if (i > 0) append("\n") // one direction under the other
                val c = dirColors[line.directions.indexOf(d) % dirColors.size]
                withStyle(androidx.compose.ui.text.SpanStyle(color = c)) {
                    append("● ")
                    append(label(d) + " · " + (if (wait <= 0) ctx.getString(R.string.due_now) else com.nisredvoznje.app.ui.durationText(ctx, wait)))
                }
            }
        }
    }
}

@Composable
internal fun SearchBarField(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    /** Lines: a "Put" button at the end that opens Plan a trip (hidden while you type). */
    onPlan: (() -> Unit)? = null,
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier.fillMaxWidth().heightIn(min = 58.dp),
        singleLine = true,
        shape = RoundedCornerShape(30.dp),
        textStyle = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
        placeholder = {
            Text(
                placeholder ?: stringResource(R.string.search_lines),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
        },
        leadingIcon = { Icon(Icons.Rounded.Search, null, tint = MaterialTheme.colorScheme.primary) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) { Icon(Icons.Rounded.Clear, stringResource(R.string.clear)) }
            } else if (onPlan != null) {
                Button(
                    onClick = onPlan,
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    modifier = Modifier.padding(end = 6.dp).heightIn(min = 42.dp),
                ) {
                    Icon(Icons.Rounded.Route, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.plan_put), fontWeight = FontWeight.Bold)
                }
            }
        },
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
        ),
    )
}

/**
 * A favorite stop (N1): the name (tap: the stop on the map), which way buses go, then the next buses as clean rows:
 * a grey line badge, where it goes, the minutes (the first bus in the main colour) with the clock time under it.
 */
@Composable
private fun FavoriteStopCard(
    stop: FavoriteStop,
    arrivals: List<Arrival>,
    now: Int,
    lineColors: Map<String, Int>,
    /** Tap a bus: its line, in that direction, with times at this stop. */
    onOpenArrival: (Arrival) -> Unit,
    onRemove: () -> Unit,
    editMode: Boolean = false,
    dragHandle: @Composable () -> Unit = {},
    onOpenMap: () -> Unit = {},
    towards: String? = null,
    /** "home" / "work" when this stop is marked as Kuća / Posao. */
    place: String? = null,
) {
    val cs = MaterialTheme.colorScheme
    // Outlined card; the stop's name on top is a solid button in the app's accent (opens the stop on the map)
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = cs.surfaceContainerLow),
        border = androidx.compose.foundation.BorderStroke(1.dp, cs.outlineVariant),
    ) {
        Column(Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(cs.secondary)
                    .then(if (editMode) Modifier else Modifier.clickable(onClick = onOpenMap))
                    .heightIn(min = 52.dp)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            ) {
                Icon(
                    when (place) { "home" -> Icons.Rounded.Home; "work" -> Icons.Rounded.Work; else -> Icons.Rounded.Star },
                    null,
                    tint = cs.onSecondary,
                    modifier = Modifier.size(26.dp),
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stop.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, color = cs.onSecondary,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                        if (place != null) Text(
                            com.nisredvoznje.app.ui.placeKindName(place),
                            style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold,
                            color = cs.onSecondary,
                            modifier = Modifier.padding(start = 8.dp).clip(RoundedCornerShape(50)).background(cs.onSecondary.copy(alpha = 0.18f))
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                    if (towards != null) Text(
                        towards, style = MaterialTheme.typography.labelMedium, color = cs.onSecondary.copy(alpha = 0.85f), maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    )
                }
                if (!editMode) com.nisredvoznje.app.ui.AlertBell(stop.lat, stop.lon, cs.onSecondary)
                if (editMode) {
                    IconButton(onClick = onRemove) {
                        Icon(Icons.Rounded.Delete, stringResource(R.string.remove_favorite_stop), tint = cs.onSecondary)
                    }
                    dragHandle()
                }
            }
            CalmArrivalRows(arrivals, now, onOpenArrival, maxRows = 3)
        }
    }
}

/** The next buses at a stop, one row per line and way (its soonest bus), soonest first. */
@Composable
private fun CalmArrivalRows(arrivals: List<Arrival>, now: Int, onOpen: (Arrival) -> Unit, maxRows: Int) {
    val cs = MaterialTheme.colorScheme
    val rows = remember(arrivals, now) {
        arrivals.filter { it.minutes >= now }.groupBy { it.rowKey }.values
            .mapNotNull { g -> g.minByOrNull { it.minutes } }.sortedBy { it.minutes }
    }.take(maxRows)
    if (rows.isEmpty()) {
        Text(
            stringResource(R.string.no_more_today),
            style = MaterialTheme.typography.bodyMedium,
            color = cs.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
        )
        return
    }
    rows.forEachIndexed { i, a ->
        if (i > 0) androidx.compose.material3.HorizontalDivider(
            Modifier.padding(horizontal = 12.dp), color = cs.outlineVariant.copy(alpha = 0.5f),
        )
        val wait = a.minutes - now
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable { onOpen(a) }
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.widthIn(min = 48.dp).heightIn(min = 40.dp).clip(RoundedCornerShape(12.dp))
                    .background(cs.surfaceContainerHighest).padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(a.badge, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black, color = cs.onSurface, maxLines = 1)
            }
            Spacer(Modifier.width(14.dp))
            com.nisredvoznje.app.ui.BusTowards(
                a.towards, style = MaterialTheme.typography.bodyLarge, color = cs.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                com.nisredvoznje.app.ui.RollingText(
                    if (wait <= 0) stringResource(R.string.due_now) else com.nisredvoznje.app.ui.durationText(wait),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = when { a.live -> cs.tertiary; i == 0 -> cs.primary; else -> cs.onSurface },
                )
                Text(TimeUtils.format(a.minutes), style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
            }
        }
    }
}

/** Dashed-looking "+ Add favorite stop" card shown in edit mode. */
@Composable
private fun AddStopCard(onClick: () -> Unit) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        border = androidx.compose.foundation.BorderStroke(2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(Icons.Rounded.AddLocationAlt, null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(10.dp))
            Text(
                stringResource(R.string.add_favorite_stop_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

/** Bottom sheet: search all city stops and tap one (☆/★) to add or remove it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StopPickerSheet(
    stops: List<StopChoice>,
    favorites: Set<String>,
    onPick: (StopChoice) -> Unit,
    onDismiss: () -> Unit,
) {
    var q by rememberSaveable { mutableStateOf("") }
    val key = q.searchKey()
    val shown = remember(key, stops) {
        if (key.isBlank()) stops else stops.filter { key in it.name.searchKey() || key in it.lines.searchKey() }
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Text(
            stringResource(R.string.add_favorite_stop_title),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 20.dp),
        )
        Text(
            stringResource(R.string.add_stop_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
        )
        SearchBarField(
            query = q,
            onQueryChange = { q = it },
            placeholder = stringResource(R.string.search_stops),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        LazyColumn(
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 32.dp),
            modifier = Modifier.fillMaxWidth().heightIn(max = 560.dp),
        ) {
            items(shown, key = { it.key }) { c ->
                StopChoiceRow(c, isFav = c.key in favorites) { onPick(c) }
            }
        }
    }
}

/** One station: ☆/★, name, and the lines (with direction) that stop on this side of the street. */
@Composable
private fun StopChoiceRow(
    c: StopChoice,
    isFav: Boolean,
    /** When set: tapping the row opens the station map and only ☆ toggles the favorite. */
    onOpen: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onOpen ?: onClick)
            .padding(start = if (onOpen != null) 2.dp else 12.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onOpen != null) {
            IconButton(onClick = onClick) {
                Icon(
                    if (isFav) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                    contentDescription = stringResource(if (isFav) R.string.remove_favorite_stop else R.string.add_favorite_stop),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp),
                )
            }
        } else {
            Icon(
                if (isFav) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                contentDescription = stringResource(if (isFav) R.string.remove_favorite_stop else R.string.add_favorite_stop),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp),
            )
        }
        Spacer(Modifier.width(if (onOpen != null) 4.dp else 12.dp))
        Column(Modifier.weight(1f)) {
            Text(c.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            if (c.towards != null) {
                Text(
                    sideSubtitle(c) ?: "",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Text(
                c.lines,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
            )
        }
        if (onOpen != null) {
            Icon(Icons.Rounded.Map, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 8.dp))
        }
    }
}

/** "U blizini" tab: your location → the closest stops with the next buses there. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NearbyScreen(
    vm: MainViewModel,
    onOpenLine: (String) -> Unit,
    onOpenStopMap: (lineId: String, dir: Int, lat: Double, lon: Double) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenLineAt: (lineId: String, dir: Int, stop: String, offset: Int) -> Unit = { id, _, _, _ -> onOpenLine(id) },
) {
    val ctx = LocalContext.current
    val state by vm.lines.collectAsStateWithLifecycle()
    val lineColors by vm.lineColors.collectAsStateWithLifecycle()
    val favoriteStops by vm.favoriteStops.collectAsStateWithLifecycle()
    val favKeys = favoriteStops.map { it.key }.toSet()
    val now by rememberNowMinutes()

    fun hasLocation() = listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        .any { ContextCompat.checkSelfPermission(ctx, it) == PackageManager.PERMISSION_GRANTED }
    var locationGranted by remember { mutableStateOf(hasLocation()) }
    var nearby by remember { mutableStateOf<List<Pair<StopChoice, Int>>?>(null) }
    var loading by remember { mutableStateOf(false) }
    var tick by remember { mutableStateOf(0) }
    var herePos by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    // Stop picked on the map or in the list (map glows it, list scrolls to it)
    var selectedKey by remember { mutableStateOf<String?>(null) }
    val nearbyListState = rememberLazyListState()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        locationGranted = r.values.any { it }
    }
    LaunchedEffect(locationGranted, tick, state is UiState.Ready) {
        if (!locationGranted || state !is UiState.Ready) return@LaunchedEffect
        loading = true
        val here = Locator.current(ctx, fresh = tick > 0)
        herePos = here?.let { it.latitude to it.longitude }
        nearby = here?.let { h ->
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { vm.nearbyStops(h.latitude, h.longitude, count = 12) }
        } ?: emptyList()
        loading = false
    }
    // Both sides of the street under one stop name
    val groups = remember(nearby) {
        nearby.orEmpty()
            .groupBy { it.first.name.searchKey() }
            .values
            .map { g -> g.sortedBy { it.second }.take(2) }
            .sortedBy { g -> g.first().second }
            .take(6)
    }
    val scope = rememberCoroutineScope()

    // No title bar: the map goes up to the top edge, the clock and battery sit on it
    val statusTop = androidx.compose.foundation.layout.WindowInsets.statusBars
        .asPaddingValues().calculateTopPadding()
    // ⌖ : find where you are now, refresh the stops and centre the map on you
    val locateIcon: @Composable () -> Unit = {
        if (loading) {
            androidx.compose.material3.CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                strokeWidth = 2.5.dp,
            )
        } else {
            Icon(Icons.Rounded.MyLocation, stringResource(R.string.my_location))
        }
    }
    Scaffold(contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0)) { inner ->
        val list = nearby
        val hasMap = !list.isNullOrEmpty()
        Column(Modifier.fillMaxSize().padding(inner)) {
        com.nisredvoznje.app.ui.UpdateBar(Modifier.statusBarsPadding())
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
        // Big map; the stops are a sheet: 2 small pills at the bottom, pull it up for the full cards
        val bottomSpace = com.nisredvoznje.app.ui.LocalBottomBarSpace.current
        // Closed sheet: a big card for the main stop + one small pill; its real height is measured
        // Starts from the height measured last time (kept while the app is open), so the card doesn't jump
        var closedHeight by remember { mutableStateOf(NearbySheetMemory.closed ?: 266.dp) }
        var measured by remember { mutableStateOf(false) }
        val density = androidx.compose.ui.platform.LocalDensity.current
        val peek = 22.dp + closedHeight + 12.dp + bottomSpace // handle + content + gap
        var sheetUp by rememberSaveable { mutableStateOf(false) }
        LaunchedEffect(hasMap) { if (!hasMap) sheetUp = false }
        val upTop = statusTop + 64.dp
        // The sheet only glides when it moves after it has settled (you pull it, or a new stop changes its size).
        // Getting into place (the stops arrive, the card is measured) is a snap: that glide was the jump down.
        var settled by remember { mutableStateOf(false) }
        LaunchedEffect(hasMap, measured) {
            settled = false
            if (hasMap && measured) { androidx.compose.runtime.withFrameNanos { }; settled = true }
        }
        val sheetTop by animateDpAsState(
            when {
                !hasMap -> 0.dp
                sheetUp -> upTop
                else -> (maxHeight - peek).coerceAtLeast(upTop)
            },
            animationSpec = if (settled) androidx.compose.animation.core.spring<androidx.compose.ui.unit.Dp>()
                else androidx.compose.animation.core.snap<androidx.compose.ui.unit.Dp>(),
            label = "sheet",
        )
        // Drag the handle (or the pills) up to open, down to close; a tap switches
        var dragged by remember { mutableStateOf(0f) }
        val sheetDrag = Modifier.pointerInput(hasMap) {
            if (!hasMap) return@pointerInput
            detectVerticalDragGestures(
                onDragStart = { dragged = 0f },
                onDragEnd = {
                    if (dragged < -40f) sheetUp = true else if (dragged > 40f) sheetUp = false
                },
            ) { change, amount -> change.consume(); dragged += amount }
        }
        // In the open list: pulling down at its top closes the sheet again
        val closeOnPull = remember {
            object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
                override fun onPostScroll(
                    consumed: androidx.compose.ui.geometry.Offset,
                    available: androidx.compose.ui.geometry.Offset,
                    source: androidx.compose.ui.input.nestedscroll.NestedScrollSource,
                ): androidx.compose.ui.geometry.Offset {
                    if (available.y > 30f && source == androidx.compose.ui.input.nestedscroll.NestedScrollSource.UserInput) sheetUp = false
                    return androidx.compose.ui.geometry.Offset.Zero
                }
            }
        }
        // Picked stop: only the line of the next bus there (plain, whole route, green/red ends), like the stop screen
        val nearOnly = remember { mutableStateOf<String?>(null) }
        val pickedChoice = (groups.flatten().map { it.first } + vm.allStops).firstOrNull { it.key == selectedKey }
        // The line we picked by ourselves last time: if the map still shows it, the next bus may replace it.
        // A line you picked on the chips stays while that line still has a bus coming.
        val autoPick = remember { mutableStateOf<String?>(null) }
        LaunchedEffect(pickedChoice?.key) { autoPick.value = null; nearOnly.value = null } // new stop: start fresh
        LaunchedEffect(pickedChoice?.key, now, state) {
            val c = pickedChoice ?: run { nearOnly.value = null; return@LaunchedEffect }
            val coming = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                runCatching { vm.scheduledArrivals(FavoriteStop(c.name, c.lat, c.lon), now) }.getOrDefault(emptyList())
                    .filter { it.minutes >= now }.sortedBy { it.minutes }.map { it.badge }.distinct()
            }
            val mine = nearOnly.value
            val chosenByYou = mine != null && mine != autoPick.value
            // No bus coming any more (late night): no line, not an old one from before
            val next = if (chosenByYou && mine in coming) mine else coming.firstOrNull()
            if (!chosenByYou || mine !in coming) autoPick.value = next
            nearOnly.value = next
        }
        if (hasMap) {
            NearbyMap(
                fadeInWhenDrawn = true, // fades in once fully drawn, instead of streets popping in
                onlyRouteState = nearOnly,
                splitAtStop = true,
                stops = groups.flatten().map { it.first },
                here = herePos,
                selectedKey = selectedKey,
                // Tap a stop: show the walking path and the bus routes through it
                onSelect = { key -> selectedKey = key },
                onClear = { selectedKey = null },
                selectedLabel = (groups.flatten().map { it.first } + vm.allStops).firstOrNull { it.key == selectedKey }?.let { c ->
                    c.name + when (c.toCenter) {
                        true -> " · " + stringResource(R.string.to_center)
                        false -> " · " + stringResource(R.string.from_center)
                        null -> ""
                    }
                },
                routesFor = { c -> vm.routesAt(FavoriteStop(c.name, c.lat, c.lon)) },
                recenterTick = tick,
                allStops = vm.allStops,
                // Legend of the picked stop's lines goes under the bell / settings buttons
                fullScreen = true,
                legendTop = 52.dp,
                // The small sheet lies over the bottom of the map: the camera keeps things above it
                bottomInset = peek,
                endInset = 56.dp, // room for ⌖
                modifier = Modifier.fillMaxSize(),
            )
            // A faint shade behind the clock and battery, so they stay readable on a bright map
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(statusTop + 12.dp)
                    .background(
                        androidx.compose.ui.graphics.Brush.verticalGradient(
                            listOf(MaterialTheme.colorScheme.background.copy(alpha = 0.6f), androidx.compose.ui.graphics.Color.Transparent),
                        ),
                    ),
            )
            // 🔔 and ⚙ (were in the title bar) float at the top right of the map
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.95f),
                shadowElevation = 4.dp,
                modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(top = 6.dp, end = 10.dp),
            ) {
                Row {
                    com.nisredvoznje.app.ui.BellButton()
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Rounded.Settings, stringResource(R.string.tab_settings))
                    }
                }
            }
            // ⌖ just above the sheet: your position now, refresh the stops (hidden while the sheet is open)
            if (!sheetUp) androidx.compose.material3.SmallFloatingActionButton(
                onClick = { if (!loading) tick++ },
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 10.dp)
                    .offset(y = sheetTop - 58.dp), // 48 dp button + 10 dp gap above the sheet
            ) { locateIcon() }
        }
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = sheetTop),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = MaterialTheme.colorScheme.background,
        ) {
          Column(Modifier.fillMaxSize()) {
            if (hasMap) {
                // Handle: drag or tap to open / close
                Box(
                    Modifier
                        .fillMaxWidth()
                        .then(sheetDrag)
                        .clickable { sheetUp = !sheetUp }
                        .padding(top = 10.dp, bottom = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier
                            .size(width = 36.dp, height = 4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)),
                    )
                }
            }
            if (hasMap && !sheetUp) {
                // Closed: the main stop as a bigger card — the one you tapped (map or pill),
                // the closest one until you pick — and the next closest stop as a small pill under it
                val near = groups.flatten()
                val main: Pair<StopChoice, Int>? = near.firstOrNull { it.first.key == selectedKey }
                    ?: vm.allStops.firstOrNull { it.key == selectedKey }?.let { c ->
                        c to (herePos?.let { metersBetween(it.first, it.second, c.lat, c.lon) } ?: 0)
                    }
                    ?: groups.firstOrNull()?.first()
                val mainName = main?.first?.name?.searchKey()
                val other = groups.firstOrNull { it.first().first.name.searchKey() != mainName }
                Column(
                    Modifier
                        .fillMaxWidth()
                        .wrapContentHeight(align = Alignment.Top, unbounded = true)
                        .onSizeChanged {
                            closedHeight = with(density) { it.height.toDp() }
                            NearbySheetMemory.closed = closedHeight
                            measured = true
                        }
                        .then(sheetDrag)
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (main != null) {
                        NearbyMainCard(
                            choice = main.first,
                            meters = main.second,
                            picked = selectedKey != null,
                            isFav = main.first.key in favKeys,
                            arrivals = main.first.let { m ->
                                val stop = FavoriteStop(m.name, m.lat, m.lon)
                                rememberArrivalsAsync(stop.key, now to state, { vm.lastArrivals(stop, now) }) { vm.scheduledArrivals(stop, now) }
                            },
                            now = now,
                            lineColors = lineColors,
                            onOpenArrival = { a -> onOpenLineAt(a.lineId, a.dirIndex, main.first.name, a.offset) },
                            onToggleFav = { vm.toggleFavoriteStop(FavoriteStop(main.first.name, main.first.lat, main.first.lon)) },
                        )
                    }
                    if (other != null) {
                        NearbyPill(
                            sides = other,
                            selected = false,
                            arrivalsFor = { c -> vm.scheduledArrivals(FavoriteStop(c.name, c.lat, c.lon), now) },
                            stateKey = now to state,
                            now = now,
                            lineColors = lineColors,
                            onClick = { selectedKey = other.first().first.key },
                        )
                    }
                }
            } else
            LazyColumn(
                state = nearbyListState,
                modifier = Modifier.fillMaxSize().then(if (hasMap) Modifier.nestedScroll(closeOnPull) else Modifier),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = if (hasMap) 0.dp else statusTop + 8.dp, bottom = 24.dp + com.nisredvoznje.app.ui.LocalBottomBarSpace.current),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // The title now sits at the top of the list (no title bar); without the map, the buttons come with it
                item(key = "title") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            stringResource(R.string.nearby_stops),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.weight(1f),
                        )
                        if (!hasMap) {
                            if (locationGranted && list?.isEmpty() == true) IconButton(onClick = { if (!loading) tick++ }) { locateIcon() }
                            com.nisredvoznje.app.ui.BellButton()
                            IconButton(onClick = onOpenSettings) {
                                Icon(Icons.Rounded.Settings, stringResource(R.string.tab_settings))
                            }
                        }
                    }
                }
                when {
                    !locationGranted -> item(key = "ask") {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            EmptyState(Icons.Rounded.MyLocation, stringResource(R.string.nearby_explain))
                            FilledTonalButton(
                                onClick = {
                                    com.nisredvoznje.app.ui.LocationNotice.ask(ctx) {
                                        launcher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                            ) {
                                Icon(Icons.Rounded.MyLocation, null)
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.nearby_show), style = MaterialTheme.typography.titleMedium)
                            }
                        }
                    }
                    list == null || (loading && list.isEmpty()) -> item(key = "loading") {
                        Box(Modifier.fillMaxWidth().padding(top = 48.dp), contentAlignment = Alignment.Center) {
                            Text(
                                stringResource(R.string.nearby_finding),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    list.isNullOrEmpty() -> item(key = "none") {
                        EmptyState(Icons.Rounded.MyLocation, stringResource(R.string.nearby_none))
                    }
                    else -> {
                        items(groups, key = { g -> g.first().first.key }) { g ->
                            NearbyGroupCard(
                                sides = g,
                                selectedKey = selectedKey,
                                onSelect = { key -> selectedKey = key },
                                favKeys = favKeys,
                                arrivalsFor = { c -> vm.scheduledArrivals(FavoriteStop(c.name, c.lat, c.lon), now) },
                                stateKey = now to state,
                                now = now,
                                lineColors = lineColors,
                                onOpenArrival = { a, c -> onOpenLineAt(a.lineId, a.dirIndex, c.name, a.offset) },
                                onToggleFav = { c -> vm.toggleFavoriteStop(FavoriteStop(c.name, c.lat, c.lon)) },
                            )
                        }
                        item(key = "times-hint") { EstimateNote() }
                    }
                }
            }
          }
        }
        }
        }
    }
}

/**
 * Next buses at a stop, one row per line and direction (no repeated rows):
 * "9  Mokranjčeva   21:32 · 23 min" with "then 21:57" under it.
 */
@Composable
internal fun ArrivalRows(
    arrivals: List<Arrival>,
    now: Int,
    lineColors: Map<String, Int>,
    onOpen: (Arrival) -> Unit,
    textColor: androidx.compose.ui.graphics.Color,
    maxRows: Int,
    /** Simple view normally shows at least 6 rows; with [strict] exactly [maxRows] (for the small closed sheet). */
    strict: Boolean = false,
) {
    val a11y = com.nisredvoznje.app.ui.theme.LocalA11y.current
    // Simple view: one row per line (its next bus), big; nothing else
    val simple = a11y.simpleView
    val faint = if (a11y.highContrast) 1f else 0.7f
    val groups = arrivals
        .groupBy { if (simple) it.lineId else it.rowKey }
        .values
        .sortedBy { g -> g.minOf { it.minutes } }
        .take(if (simple && !strict) maxOf(maxRows, 6) else maxRows)
    if (groups.isEmpty()) {
        Text(
            stringResource(R.string.bus_at_stop_none),
            style = MaterialTheme.typography.bodySmall,
            color = textColor,
        )
    }
    groups.forEach { g ->
        val first = g.minBy { it.minutes }
        val later = g.map { it.minutes }.filter { it != first.minutes }.sorted().firstOrNull()
        // Outlined pill so each bus row reads as a button you can tap.
        Row(
            Modifier
                .fillMaxWidth()
                .padding(vertical = 3.dp)
                .clip(RoundedCornerShape(16.dp))
                .border(
                    androidx.compose.foundation.BorderStroke(if (a11y.highContrast) 2.dp else 1.dp, textColor.copy(alpha = if (a11y.highContrast) 0.7f else 0.28f)),
                    RoundedCornerShape(16.dp),
                )
                .background(textColor.copy(alpha = 0.04f))
                .clickable { onOpen(first) }
                .padding(vertical = if (simple) 10.dp else 6.dp, horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // The line as riders know it ("34B" for the loop lines), no A/B chip; the destination says the way
            LineNumberBadge(
                if (first.badge != first.lineNumber) first.badge else first.lineNumber,
                height = if (simple) 44.dp else 32.dp,
                corner = if (simple) 13.dp else 10.dp,
                customColor = LineColors.of(lineColors[first.lineId]),
            )
            Spacer(Modifier.width(10.dp))
            com.nisredvoznje.app.ui.BusTowards(
                first.towards,
                style = MaterialTheme.typography.bodyLarge,
                color = textColor,
                modifier = Modifier.weight(1f),
            )
            // One big number ("14 min"), the clock time and the next bus small under it
            Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(end = 4.dp)) {
                val wait = first.minutes - now
                com.nisredvoznje.app.ui.RollingText(
                    if (wait <= 0) stringResource(R.string.due_now) else com.nisredvoznje.app.ui.durationText(wait),
                    style = if (simple) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (first.live) MaterialTheme.colorScheme.tertiary else textColor,
                )
                Text(
                    // Simple view: just the clock time, no "then …"
                    TimeUtils.format(first.minutes) +
                        (later?.takeIf { !simple }?.let { " · " + stringResource(R.string.then_at, TimeUtils.format(it)) } ?: ""),
                    style = if (simple) MaterialTheme.typography.labelLarge else MaterialTheme.typography.labelSmall,
                    color = textColor.copy(alpha = faint),
                )
            }
        }
    }
}

/**
 * "Times are estimates": the minutes come from the timetable (jgpnis.rs), not from where the buses really are,
 * so a bus can be early or late. Shown under the stops on My stops and Nearby.
 */
@Composable
internal fun EstimateNote(modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier.fillMaxWidth().padding(top = 4.dp).clip(RoundedCornerShape(20.dp))
            .background(cs.surfaceContainer).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Info, null, Modifier.size(20.dp), tint = cs.secondary)
        Spacer(Modifier.width(12.dp))
        Text(stringResource(R.string.times_estimated_long), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
    }
}

/** "Ka centru · sledeća: Marger" — which way buses go from this side of the street. */
@Composable
internal fun sideSubtitle(c: StopChoice?): String? {
    if (c == null) return null
    val side = when (c.toCenter) {
        true -> stringResource(R.string.to_center)
        false -> stringResource(R.string.from_center)
        null -> null
    }
    val next = c.towards?.let { stringResource(R.string.next_stop_is, it) }
    return listOfNotNull(side, next).joinToString(" · ").ifEmpty { null }
}

/**
 * One stop name near you with its sides of the street: "Ka centru" / "Od centra",
 * each with distance, ☆, map and its own buses.
 */
/** Closed Nearby sheet, main stop: name, distance + side of the street, ☆ and its next 2 buses. */
@Composable
private fun NearbyMainCard(
    choice: StopChoice,
    meters: Int,
    /** You tapped this stop (green border); otherwise it is just the closest one. */
    picked: Boolean,
    isFav: Boolean,
    /** Null while the times are still being worked out (in the background). */
    arrivals: List<Arrival>?,
    now: Int,
    lineColors: Map<String, Int>,
    onOpenArrival: (Arrival) -> Unit,
    onToggleFav: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        border = if (picked) androidx.compose.foundation.BorderStroke(2.dp, MaterialTheme.colorScheme.tertiary) else null,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        choice.name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    )
                    Text(
                        listOfNotNull(
                            if (meters < 1000) "$meters m" else String.format(java.util.Locale.getDefault(), "%.1f km", meters / 1000.0),
                            sideSubtitle(choice),
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.tertiary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onToggleFav) {
                    Icon(
                        if (isFav) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        stringResource(if (isFav) R.string.remove_favorite_stop else R.string.add_favorite_stop),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            // Always room for 2 rows, so the card (and the sheet) keeps its height when you tap another stop
            val simple = com.nisredvoznje.app.ui.theme.LocalA11y.current.simpleView
            Column(Modifier.padding(end = 8.dp).heightIn(min = if (simple) 164.dp else 124.dp)) {
                if (arrivals != null) {
                    ArrivalRows(arrivals, now, lineColors, onOpenArrival, MaterialTheme.colorScheme.onSurface, maxRows = 2, strict = true)
                }
            }
        }
    }
}

/** Straight-line distance in metres (for a stop tapped on the map that is not in the nearby list). */
private fun metersBetween(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Int {
    val r = 6_371_000.0
    val dLat = Math.toRadians(lat2 - lat1)
    val dLon = Math.toRadians(lon2 - lon1)
    val a = kotlin.math.sin(dLat / 2).let { it * it } +
        kotlin.math.cos(Math.toRadians(lat1)) * kotlin.math.cos(Math.toRadians(lat2)) * kotlin.math.sin(dLon / 2).let { it * it }
    return (2 * r * kotlin.math.asin(kotlin.math.sqrt(a))).toInt()
}

/** Closed Nearby sheet: one stop as a small pill — name, distance, and its next bus. */
@Composable
private fun NearbyPill(
    sides: List<Pair<StopChoice, Int>>,
    selected: Boolean,
    arrivalsFor: (StopChoice) -> List<Arrival>,
    stateKey: Any,
    now: Int,
    lineColors: Map<String, Int>,
    onClick: () -> Unit,
) {
    val keys = sides.joinToString { it.first.key }
    val next = rememberArrivalsAsync(keys, stateKey, { null }) { sides.flatMap { arrivalsFor(it.first) } }
        ?.filter { it.minutes >= now }
        ?.minByOrNull { it.minutes }
    val meters = sides.minOf { it.second }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = if (selected) androidx.compose.foundation.BorderStroke(2.dp, MaterialTheme.colorScheme.tertiary) else null,
        modifier = Modifier.fillMaxWidth().height(62.dp),
    ) {
        Row(Modifier.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    sides.first().first.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
                Text(
                    if (meters < 1000) "$meters m" else String.format(java.util.Locale.getDefault(), "%.1f km", meters / 1000.0),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.tertiary,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            if (next != null) {
                LineNumberBadge(
                    next.badge,
                    height = 30.dp,
                    corner = 9.dp,
                    customColor = LineColors.of(lineColors[next.lineId]),
                    textStyle = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.width(10.dp))
                val wait = next.minutes - now
                com.nisredvoznje.app.ui.RollingText(
                    if (wait <= 0) stringResource(R.string.due_now) else com.nisredvoznje.app.ui.durationText(wait),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
        }
    }
}

@Composable
private fun NearbyGroupCard(
    sides: List<Pair<StopChoice, Int>>,
    selectedKey: String?,
    /** Tap a side's header: show that stop on the map above. */
    onSelect: (String) -> Unit,
    favKeys: Set<String>,
    arrivalsFor: (StopChoice) -> List<Arrival>,
    stateKey: Any,
    now: Int,
    lineColors: Map<String, Int>,
    onOpenArrival: (Arrival, StopChoice) -> Unit,
    onToggleFav: (StopChoice) -> Unit,
) {
    val isSelected = sides.any { it.first.key == selectedKey }
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        border = if (isSelected) androidx.compose.foundation.BorderStroke(2.dp, MaterialTheme.colorScheme.tertiary) else null,
    ) {
        Column(Modifier.padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 10.dp)) {
            Text(
                sides.first().first.name,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
            sides.forEachIndexed { i, (c, meters) ->
                if (i > 0) HorizontalDivider(Modifier.padding(top = 6.dp, end = 12.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelect(c.key) },
                ) {
                    Column(Modifier.weight(1f)) {
                        val side = when (c.toCenter) {
                            true -> stringResource(R.string.to_center)
                            false -> stringResource(R.string.from_center)
                            null -> c.towards?.let { stringResource(R.string.toward_stop, it) }
                        }
                        if (side != null) {
                            Text(
                                side,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Text(
                            (if (meters < 1000) "$meters m" else String.format(java.util.Locale.getDefault(), "%.1f km", meters / 1000.0)) +
                                (if (c.toCenter != null) c.towards?.let { " · " + stringResource(R.string.next_stop_is, it) } ?: "" else ""),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.tertiary,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    com.nisredvoznje.app.ui.AlertBell(c.lat, c.lon)
                    val isFav = c.key in favKeys
                    IconButton(onClick = { onToggleFav(c) }) {
                        Icon(
                            if (isFav) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                            stringResource(if (isFav) R.string.remove_favorite_stop else R.string.add_favorite_stop),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                val arrivals = rememberArrivals(c.key, stateKey) { arrivalsFor(c) }
                ArrivalRows(arrivals, now, lineColors, { a -> onOpenArrival(a, c) }, MaterialTheme.colorScheme.onSurface, maxRows = 3)
            }
        }
    }
}

/**
 * Map of one station (from "Moje stanice"): every bus route through it in its own colour,
 * the walk from you, and all the next buses there. Not tied to one line.
 */
@Composable
fun StationMapScreen(
    vm: MainViewModel,
    lat: Double,
    lon: Double,
    onClose: () -> Unit,
    onOpenLineAt: (lineId: String, dir: Int, stop: String, offset: Int) -> Unit,
    onNewAlert: (lat: Double, lon: Double) -> Unit = { _, _ -> },
) {
    val ctx = LocalContext.current
    val state by vm.lines.collectAsStateWithLifecycle()
    val lineColors by vm.lineColors.collectAsStateWithLifecycle()
    val now by rememberNowMinutes()
    var expanded by rememberSaveable { mutableStateOf(false) }
    var recenter by remember { mutableStateOf(0) }
    // The station shown; searching picks another one
    var at by rememberSaveable { mutableStateOf(lat to lon) }
    val key = "%.5f,%.5f".format(java.util.Locale.ROOT, at.first, at.second)
    val choice = remember(key) {
        vm.allStops.firstOrNull { it.key == key } ?: StopChoice("", at.first, at.second, "")
    }
    // Where you are → the walking path to the station is drawn right away
    var here by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var walk by remember { mutableStateOf<com.nisredvoznje.app.data.WalkRoute?>(null) }
    var walkLoading by remember { mutableStateOf(false) }
    var riding by remember { mutableStateOf(false) }
    fun granted() = listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        .any { ContextCompat.checkSelfPermission(ctx, it) == PackageManager.PERMISSION_GRANTED }
    var hasLocation by remember { mutableStateOf(granted()) }
    val askLocation = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        hasLocation = r.values.any { it }
    }
    LaunchedEffect(hasLocation) {
        if (!hasLocation) {
            com.nisredvoznje.app.ui.LocationNotice.ask(ctx) { askLocation.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)) }
            return@LaunchedEffect
        }
        walkLoading = true
        here = Locator.current(ctx)?.let { it.latitude to it.longitude }
        if (here == null) walkLoading = false
    }
    val asFav = FavoriteStop(choice.name, choice.lat, choice.lon)
    val arrivals = rememberArrivals(vm, asFav, now, state)
    // Lines in the order their buses come (the chips follow it)
    val busOrder = remember(arrivals) { arrivals.sortedBy { it.minutes }.map { it.badge }.distinct() }

    // The picked line: its route is the only one on the map. At first the next bus; a tap on a row picks another
    val onlyLine = remember { mutableStateOf<String?>(null) }
    var stopLines by remember { mutableStateOf(emptyList<Pair<String, Int>>()) }
    // Follows the next bus by itself: when it leaves, the map moves on to the one after it.
    // A row you tapped stays picked while its line still comes (then it follows the next bus again)
    var tapped by remember(key) { mutableStateOf<String?>(null) }
    val picked = tapped?.takeIf { it in busOrder } ?: busOrder.firstOrNull()
    LaunchedEffect(picked) { onlyLine.value = picked }
    Box(Modifier.fillMaxSize()) {
        NearbyMap(
            chipsOnMap = false,
            onRoutes = { stopLines = it },
            onlyRouteState = onlyLine,
            // Only the picked bus's line: faded, green first / red last station. No moving bus dot
            // (it's only a guess from the timetable and looked like a live bus).
            splitAtStop = true,
            endWord = stringResource(R.string.route_end_word),
            stops = listOf(choice),
            here = here,
            selectedKey = key, // always picked: routes + walk show right away
            onSelect = {},
            routesFor = { c -> vm.routesAt(FavoriteStop(c.name, c.lat, c.lon)) },
            fullScreen = true,
            legendTop = 64.dp,
            bottomInset = 440.dp,
            onWalk = { w -> walk = w; walkLoading = false }, // also when it failed (no internet): no endless spinner
            onRiding = { riding = it },
            recenterTick = recenter,
            modifier = Modifier.fillMaxSize(),
        )
        // Same as the line map: ✕ on the right, 🔍 on the left that stretches into a pill
        androidx.compose.material3.FilledIconButton(
            onClick = onClose,
            modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(16.dp),
            colors = androidx.compose.material3.IconButtonDefaults.filledIconButtonColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ),
        ) {
            Icon(Icons.Rounded.Close, stringResource(R.string.close))
        }
        StopSearchPill(vm, Modifier.align(Alignment.TopStart).statusBarsPadding()) { c ->
            at = c.lat to c.lon
            expanded = false
            walk = null
            walkLoading = here != null
            recenter++ // move the map to the new station
        }
        // Station card: edge to edge (side to side, down behind the navigation bar), like the line map;
        // map credit just above it
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
        MapCredit(Modifier.padding(start = 20.dp, bottom = 6.dp))
        Card(
            shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = if (expanded) 600.dp else 500.dp), // room for the timeline
        ) {
            Column(
                Modifier
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(start = 20.dp, end = 8.dp, top = 20.dp, bottom = 12.dp),
            ) {
                // Name, and the walk from you top right (same as the line map)
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(end = 12.dp)) {
                    Text(
                        choice.name,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    val w = walk
                    if (w != null) {
                        Icon(
                            Icons.AutoMirrored.Rounded.DirectionsWalk,
                            null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            "${kotlin.math.ceil(w.seconds / 60.0).toInt().coerceAtLeast(1)} min · ${formatDistance(w.meters)}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                    } else if (riding) {
                        Icon(
                            Icons.Rounded.DirectionsBus,
                            null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            stringResource(R.string.riding),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                    } else if (walkLoading) {
                        androidx.compose.material3.CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    }
                }
                sideSubtitle(choice)?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                // The buses as a timeline: clock time, dot, badge, where it goes, minutes; long waits between rows.
                // Tap a row: its route on the map; tap the lit row again: open the line
                val timeColors = remember(stopLines) { stopLines.associate { (l, c) -> l to androidx.compose.ui.graphics.Color(c) } }
                StopTimeline(
                    arrivals, now, { timeColors[it] }, onlyLine.value,
                    onPick = { tapped = it },
                    onOpen = { a -> onOpenLineAt(a.lineId, a.dirIndex, choice.name, a.offset) },
                    maxRows = if (expanded) 30 else 7,
                    modifier = Modifier.padding(top = 10.dp, end = 12.dp),
                )
                // Walk alert and more departures, side by side
                val total = remember(arrivals, now) { arrivals.filter { it.minutes >= now }.distinctBy { it.badge to it.minutes }.size }
                Row(
                    Modifier.fillMaxWidth().padding(top = 10.dp, end = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    androidx.compose.material3.FilledTonalButton(
                        onClick = { onNewAlert(choice.lat, choice.lon) },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.DirectionsWalk, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.alert_add), maxLines = 1)
                    }
                    if (total > 7) androidx.compose.material3.FilledTonalButton(
                        onClick = { expanded = !expanded },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            if (expanded) stringResource(R.string.show_less) else stringResource(R.string.more_departures, (total - 7).coerceAtMost(23)),
                            maxLines = 1,
                        )
                    }
                }
            }
        }
        }
    }
}

/** A loop: starts and ends at the same place ("AERODROM - … - AERODROM"). */
private fun isLoop(name: String): Boolean {
    val parts = name.split(" - ", " – ").map { it.trim().lowercase() }
    return parts.size > 2 && parts.first() == parts.last()
}

/** Where a direction starts: the first part of "ŽEL. STANICA - DUVANIŠTE - SKOPSKA" → "Žel. Stanica". */
private fun directionStart(name: String): String = niceCase(name.split(" - ", " – ").first().trim())

private fun niceCase(part: String): String =
    if (part != part.uppercase()) part
    else part.lowercase().split(" ").joinToString(" ") { w -> w.replaceFirstChar { it.titlecase() } }

/** "Put" next to Kuća / Posao on My stops: opens Plan a trip (filled, so it reads as the main way there). */
@Composable
private fun RowScope.PlanTile(onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        modifier = Modifier.weight(1f).fillMaxHeight(),
    ) {
        Column(Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Icon(Icons.Rounded.Route, null)
            Text(stringResource(R.string.plan_put), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

/** "home" / "work" if a saved place is this stop (within 40 m), else null. */
private fun placeOfStop(stop: FavoriteStop, places: Map<String, com.nisredvoznje.app.data.SavedPlace>): String? =
    listOf("home", "work").firstOrNull { k ->
        places[k]?.let { p -> com.nisredvoznje.app.data.TripPlanner.metres(p.lat, p.lon, stop.lat, stop.lon) <= 40.0 } == true
    }

/** U blizini: the closed sheet's measured height, kept while the app is open (no guess, no jump next time). */
private object NearbySheetMemory { var closed: androidx.compose.ui.unit.Dp? = null }
