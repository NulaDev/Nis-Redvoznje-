package com.nisredvoznje.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.LocationCity
import androidx.compose.material.icons.rounded.Museum
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Train
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nisredvoznje.app.R
import com.nisredvoznje.app.data.*
import com.nisredvoznje.app.ui.*
import kotlinx.coroutines.launch

/** Trip planner: which buses to take from one station (or where you are) to another. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TripScreen(
    vm: MainViewModel,
    onBack: () -> Unit,
    onOpenLineAt: (String, Int, String, Int) -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val linesState by vm.lines.collectAsStateWithLifecycle()
    val from by vm.tripFrom.collectAsStateWithLifecycle()
    val to by vm.tripTo.collectAsStateWithLifecycle()
    val chosen by vm.tripTime.collectAsStateWithLifecycle()
    val now by rememberNowMinutes()
    var picking by rememberSaveable { mutableStateOf<Boolean?>(null) } // true = from, false = to
    var pickTime by rememberSaveable { mutableStateOf(false) }
    var locating by remember { mutableStateOf(false) }
    var trips by remember { mutableStateOf<List<Trip>?>(null) }

    val lines = (linesState as? UiState.Ready)?.data
    val hasTimes = lines?.any { l -> l.group != LineGroup.SUBURBAN && l.directions.any { it.hasAnyDepartures() } } == true
    // A chosen time that already passed means tomorrow
    val start = chosen?.let { if (it < now) it + 1440 else it } ?: now

    // Other places: don't show the old trips while working out the new ones
    LaunchedEffect(from, to, chosen) { trips = null }
    LaunchedEffect(from, to, start, lines) {
        val a = from
        val b = to
        if (a == null || b == null || lines == null) trips = null
        else {
            trips = vm.planTrip(a, b, start, lines)
            RecentTrips.add(ctx, a, b)
        }
    }
    val recentVersion by RecentTrips.version.collectAsStateWithLifecycle()
    val recent = remember(recentVersion) { RecentTrips.all(ctx) }

    val locatingText = stringResource(R.string.my_location)
    var locateFor by rememberSaveable { mutableStateOf(true) }
    fun locate(isFrom: Boolean, quiet: Boolean = false) {
        scope.launch {
            locating = true
            val here = Locator.current(ctx)
            locating = false
            if (here == null) { if (!quiet) Toast.makeText(ctx, R.string.trip_no_location, Toast.LENGTH_SHORT).show() }
            else {
                val me = TripPlace(locatingText, here.latitude, here.longitude, isMe = true)
                if (isFrom) vm.tripFrom.value = me else vm.tripTo.value = me
            }
        }
    }
    val askLocation = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        if (r.values.any { it }) locate(locateFor)
        else Toast.makeText(ctx, R.string.trip_no_location, Toast.LENGTH_SHORT).show()
    }
    fun useLocation(isFrom: Boolean) {
        val wanted = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        if (wanted.any { ContextCompat.checkSelfPermission(ctx, it) == PackageManager.PERMISSION_GRANTED }) locate(isFrom)
        else {
            locateFor = isFrom
            askLocation.launch(wanted)
        }
    }

    // Home / Work / School: from where you are to there
    var setting by rememberSaveable { mutableStateOf<String?>(null) }
    var spotFor by rememberSaveable { mutableStateOf<Boolean?>(null) } // choosing from / to on the map
    fun goTo(p: SavedPlace) {
        vm.tripTo.value = TripPlace(p.name, p.lat, p.lon)
        useLocation(true)
    }
    // From starts at your location when the app already may use it (no question on opening)
    LaunchedEffect(Unit) {
        val allowed = listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            .any { ContextCompat.checkSelfPermission(ctx, it) == PackageManager.PERMISSION_GRANTED }
        if (vm.tripFrom.value == null && allowed) locate(true, quiet = true)
    }
    val fromHere by vm.tripFromHere.collectAsStateWithLifecycle()
    LaunchedEffect(fromHere) {
        if (fromHere) {
            vm.tripFromHere.value = false
            useLocation(true)
        }
    }

    // Step by step (for anyone): 1. where to, 2. when, 3. your bus. Opened with a place already set: straight to the bus.
    var step by rememberSaveable { mutableIntStateOf(if (vm.tripTo.value != null) 3 else 1) }
    var afterTime by rememberSaveable { mutableStateOf(false) } // the time wheel was opened from step 2
    androidx.activity.compose.BackHandler(enabled = step > 1) { step-- }
    fun chooseTo(p: TripPlace) {
        vm.tripTo.value = p
        if (vm.tripFrom.value == null) useLocation(true)
        step = 2
    }
    val places by SavedPlaces.version.collectAsStateWithLifecycle()
    val saved = remember(places) { SavedPlaces.all(ctx) }

    Scaffold(topBar = {
        AppTopBar(title = stringResource(R.string.trip_title), onBack = { if (step > 1) step-- else onBack() })
    }) { inner ->
        LazyColumn(
            Modifier.fillMaxSize().padding(inner),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Which step: three short bars
            item(key = "steps") {
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (1..3).forEach { i ->
                        Box(
                            Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(50)).background(
                                if (i <= step) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
                            ),
                        )
                    }
                }
            }
            // Set up (Home or Work saved): big tiles, one tap straight to the buses; Now / Later on top
            val setUp = saved["home"] != null || saved["work"] != null
            when {
                step == 1 && setUp -> {
                    item(key = "when-pill") {
                        PillToggle(
                            options = listOf(
                                stringResource(R.string.trip_now_big),
                                chosen?.let { TimeUtils.format(it) } ?: stringResource(R.string.trip_later_short),
                            ),
                            selected = if (chosen == null) 0 else 1,
                            onSelect = { if (it == 0) vm.tripTime.value = null else pickTime = true },
                        )
                    }
                    item(key = "tiles") {
                        val again = recent.map { it.to }.filter { !it.isMe && saved.values.none { s -> s.name == it.name } }.firstOrNull()
                        val tiles = buildList<Triple<androidx.compose.ui.graphics.vector.ImageVector, String, () -> Unit>> {
                            SavedPlaces.KINDS.forEach { kind ->
                                val p = saved[kind]
                                if (p == null && kind == "school") return@forEach
                                add(Triple(
                                    when (kind) { "home" -> Icons.Rounded.Home; "work" -> Icons.Rounded.Work; else -> Icons.Rounded.School },
                                    (if (p == null) "+ " else "") + com.nisredvoznje.app.ui.placeKindName(kind),
                                ) {
                                    if (p == null) setting = kind
                                    else {
                                        vm.tripTo.value = TripPlace(p.name, p.lat, p.lon)
                                        if (vm.tripFrom.value == null) useLocation(true)
                                        step = 3
                                    }
                                })
                            }
                            again?.let { r ->
                                add(Triple(Icons.Rounded.History, stringResource(R.string.trip_again, r.name)) {
                                    vm.tripTo.value = TripPlace(r.name, r.lat, r.lon)
                                    if (vm.tripFrom.value == null) useLocation(true)
                                    step = 3
                                })
                            }
                        }
                        val other = stringResource(R.string.trip_elsewhere)
                        val all = tiles + Triple(Icons.Rounded.Search, other) { picking = false }
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            all.chunked(2).forEach { row ->
                                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    row.forEach { (icon, label, go) ->
                                        PlaceTile(icon, label, main = label == other, modifier = Modifier.weight(1f).fillMaxHeight(), onClick = go)
                                    }
                                    if (row.size == 1) Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                    item(key = "from-line") {
                        FromLine(from?.name ?: stringResource(R.string.my_location)) { picking = true }
                    }
                }
                step == 1 -> {
                    item(key = "q1") { StepQuestion(stringResource(R.string.trip_q_where)) }
                    // Home / Work / School: tap to go there; not saved yet: save it once (on the map)
                    SavedPlaces.KINDS.forEach { kind ->
                        val p = saved[kind]
                        if (p != null || kind != "school") item(key = "kind-$kind") {
                            BigChoice(
                                icon = when (kind) { "home" -> Icons.Rounded.Home; "work" -> Icons.Rounded.Work; else -> Icons.Rounded.School },
                                title = com.nisredvoznje.app.ui.placeKindName(kind),
                                sub = if (p == null) stringResource(R.string.trip_save_once) else null,
                            ) { if (p != null) chooseTo(TripPlace(p.name, p.lat, p.lon)) else setting = kind }
                        }
                    }
                    // The last two other places you went to
                    recent.map { it.to }.filter { !it.isMe && saved.values.none { s -> s.name == it.name } }
                        .distinctBy { it.name }.take(2).forEach { r ->
                            item(key = "again-" + r.name) {
                                BigChoice(Icons.Rounded.History, stringResource(R.string.trip_again, r.name), null) {
                                    chooseTo(TripPlace(r.name, r.lat, r.lon))
                                }
                            }
                        }
                    item(key = "type") {
                        BigChoice(Icons.Rounded.Search, stringResource(R.string.trip_type_place), null, main = true) { picking = false }
                    }
                    item(key = "from-line") {
                        FromLine(from?.name ?: stringResource(R.string.my_location)) { picking = true }
                    }
                }
                step == 2 -> {
                    item(key = "q2") { StepQuestion(stringResource(R.string.trip_q_when)) }
                    item(key = "now") {
                        BigChoice(Icons.AutoMirrored.Rounded.DirectionsWalk, stringResource(R.string.trip_now_big), null, main = true) {
                            vm.tripTime.value = null
                            step = 3
                        }
                    }
                    item(key = "later") {
                        BigChoice(Icons.Rounded.Schedule, stringResource(R.string.trip_later), null) {
                            afterTime = true
                            pickTime = true
                        }
                    }
                }
                else -> {
                    // Where and when in one line, "Change" goes back to the start
                    item(key = "summary") {
                        Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
                            Row(Modifier.padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(stringResource(R.string.trip_summary_to, to?.name ?: "…"), style = MaterialTheme.typography.titleMedium,
                                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, maxLines = 1,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                    Text(
                                        stringResource(R.string.trip_summary_from, from?.name ?: "…") + " · " +
                                            (chosen?.let { stringResource(R.string.trip_leave_at, TimeUtils.format(it)) } ?: stringResource(R.string.trip_now)),
                                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                    )
                                }
                                TextButton(onClick = { step = 1 }) { Text(stringResource(R.string.trip_change)) }
                            }
                        }
                    }
                    item(key = "q3") { StepQuestion(stringResource(R.string.trip_q_bus)) }
                    val a = from
                    val b = to
                    val list = trips
                    when {
                        locating -> item { Text(stringResource(R.string.trip_locating), Modifier.padding(8.dp)) }
                        a == null || b == null -> item { EmptyState(Icons.Rounded.Route, stringResource(R.string.trip_start)) }
                        lines == null || list == null -> item { LinearProgressIndicator(Modifier.fillMaxWidth().padding(16.dp)) }
                        else -> {
                            val metres = TripPlanner.metres(a.lat, a.lon, b.lat, b.lon)
                            if (metres <= 1200) item {
                                Text(
                                    stringResource(R.string.trip_walk_only, TripPlanner.walkMinutes(metres).coerceAtLeast(1)),
                                    style = MaterialTheme.typography.titleMedium,
                                    modifier = Modifier.padding(8.dp),
                                )
                            }
                            if (list.isEmpty()) item {
                                EmptyState(
                                    Icons.Rounded.Route,
                                    stringResource(if (hasTimes) R.string.trip_none else R.string.trip_no_data),
                                )
                            }
                            items(list, contentType = { "trip" }) { TripCard(it, onOpenLineAt) }
                            item {
                                Text(
                                    stringResource(R.string.trip_note),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(8.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    setting?.let { kind ->
        val name = placeKindName(kind)
        SpotPicker(
            title = name,
            start = SavedPlaces.all(ctx)[kind]?.let { it.lat to it.lon },
            onPick = { lat, lon ->
                SavedPlaces.set(ctx, kind, SavedPlace(name, lat, lon))
                setting = null
            },
            onDismiss = { setting = null },
        )
    }
    spotFor?.let { isFrom ->
        val name = stringResource(R.string.spot_name)
        SpotPicker(
            title = stringResource(if (isFrom) R.string.trip_from else R.string.trip_to),
            start = null,
            onPick = { lat, lon ->
                val p = TripPlace(name, lat, lon)
                spotFor = null
                if (isFrom) vm.tripFrom.value = p else chooseTo(p)
            },
            onDismiss = { spotFor = null },
        )
    }
    picking?.let { isFrom ->
        PlacePicker(
            places = vm.tripPlaces,
            title = stringResource(if (isFrom) R.string.trip_from else R.string.trip_to),
            onMe = { picking = null; useLocation(isFrom); if (!isFrom) step = 2 },
            onMap = { picking = null; spotFor = isFrom },
            onPick = { p ->
                picking = null
                if (isFrom) vm.tripFrom.value = p else chooseTo(p)
            },
            onDismiss = { picking = null },
        )
    }
    if (pickTime) {
        TimeWheelDialog(
            initial = chosen ?: now,
            onPick = {
                vm.tripTime.value = it
                pickTime = false
                if (afterTime) { afterTime = false; step = 3 }
            },
            onDismiss = { pickTime = false; afterTime = false },
        )
    }
}

/** One line of the From/To card: a colored dot and the place (or a grey hint). */
@Composable
private fun PlaceLine(dot: androidx.compose.ui.graphics.Color, name: String?, hint: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(vertical = 10.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(12.dp).clip(androidx.compose.foundation.shape.CircleShape).background(dot))
        Spacer(Modifier.width(14.dp))
        Text(
            name ?: hint,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = if (name != null) FontWeight.Bold else null,
            color = if (name != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        )
    }
}

/** The dotted line between From and To. */
@Composable
private fun DottedJoin() {
    val c = MaterialTheme.colorScheme.outline
    androidx.compose.foundation.Canvas(Modifier.padding(start = 9.5.dp).size(width = 2.dp, height = 10.dp)) {
        drawLine(
            c, androidx.compose.ui.geometry.Offset(size.width / 2, 0f), androidx.compose.ui.geometry.Offset(size.width / 2, size.height),
            strokeWidth = size.width, pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(3f, 4f)),
        )
    }
}

@Composable
private fun PlaceField(label: String, name: String?, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 10.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            Text(
                name ?: stringResource(R.string.trip_pick),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun TripCard(trip: Trip, onOpenLineAt: (String, Int, String, Int) -> Unit) {
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${TimeUtils.format(trip.leave)} – ${TimeUtils.format(trip.arrive)}",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    com.nisredvoznje.app.ui.durationText(trip.arrive - trip.leave),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            val changes = trip.rides.size - 1
            val info = if (changes == 0) stringResource(R.string.trip_direct) else stringResource(R.string.trip_changes, changes)
            Text(
                if (trip.leave >= 1440) stringResource(R.string.trip_tomorrow) + " · " + info else info,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            trip.rides.forEach { r ->
                if (r.walkBefore > 0) WalkText(r.walkBefore)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onOpenLineAt(r.pattern.lineId, r.pattern.dirIndex, r.from, r.fromOffset + r.pattern.base) }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LineNumberBadge(r.pattern.badge, height = 44.dp, corner = 14.dp)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(r.pattern.towards, fontWeight = FontWeight.Bold)
                        Text(stringResource(R.string.trip_ride, r.from, TimeUtils.format(r.board)))
                        Text(stringResource(R.string.trip_ride, r.to, TimeUtils.format(r.alight)))
                        Text(
                            stringResource(R.string.trip_stops, r.stopCount),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            if (trip.walkAfter > 0) WalkText(trip.walkAfter)
        }
    }
}

@Composable
private fun WalkText(minutes: Int) = Text(
    stringResource(R.string.trip_walk, minutes),
    style = MaterialTheme.typography.bodyMedium,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlacePicker(
    places: List<TripPlace>,
    title: String,
    onMe: () -> Unit,
    onMap: () -> Unit,
    onPick: (TripPlace) -> Unit,
    onDismiss: () -> Unit,
) {
    var q by rememberSaveable { mutableStateOf("") }
    val key = q.searchKey()
    // Stops only when you type: empty search shows popular places by the names people use
    val shown = remember(key, places) { if (key.isBlank()) emptyList() else places.filter { key in it.name.searchKey() } }
    val popular = remember(key) { PopularPlaces.find(key) }
    val serbian = androidx.compose.ui.platform.LocalConfiguration.current.locales[0].language == "sr"
    // Streets, addresses and places, looked up online a moment after you stop typing
    var found by remember { mutableStateOf<List<FoundPlace>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    LaunchedEffect(q) {
        found = emptyList()
        if (q.trim().length < 3) { searching = false; return@LaunchedEffect }
        searching = true
        kotlinx.coroutines.delay(400)
        found = PlaceSearch.find(q)
        searching = false
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Text(
            title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 20.dp),
        )
        SearchBarField(
            query = q,
            onQueryChange = { q = it },
            placeholder = stringResource(R.string.trip_search),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        LazyColumn(
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 32.dp),
            modifier = Modifier.fillMaxWidth().heightIn(max = 560.dp),
        ) {
            item {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = onMe).padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.MyLocation, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Text(stringResource(R.string.my_location), fontWeight = FontWeight.Bold)
                }
            }
            item {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = onMap).padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Place, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Text(stringResource(R.string.spot_on_map), fontWeight = FontWeight.Bold)
                }
            }
            if (popular.isNotEmpty()) {
                item { PickerHeader(stringResource(R.string.trip_popular)) }
                items(popular, contentType = { "pick" }) { p ->
                    PickRow(p.kind.icon(), p.name(serbian), p.detail) {
                        onPick(TripPlace(p.name(serbian), p.lat, p.lon))
                    }
                }
            }
            if (q.isNotBlank() && (found.isNotEmpty() || searching)) {
                item { PickerHeader(stringResource(R.string.trip_places)) }
                if (searching) item { LinearProgressIndicator(Modifier.fillMaxWidth().padding(12.dp)) }
                items(found, contentType = { "pick" }) { f -> PickRow(Icons.Rounded.Place, f.name, f.detail) { onPick(TripPlace(f.name, f.lat, f.lon)) } }
            }
            if (shown.isNotEmpty()) item { PickerHeader(stringResource(R.string.trip_stations)) }
            items(shown, contentType = { "pick" }) { p -> PickRow(Icons.Rounded.DirectionsBus, p.name, "") { onPick(p) } }
        }
    }
}

@Composable
private fun PickerHeader(text: String) = Text(
    text,
    style = MaterialTheme.typography.labelLarge,
    fontWeight = FontWeight.Bold,
    color = MaterialTheme.colorScheme.primary,
    modifier = Modifier.padding(start = 12.dp, top = 12.dp, bottom = 4.dp),
)

@Composable
private fun PickRow(icon: androidx.compose.ui.graphics.vector.ImageVector, name: String, detail: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(12.dp))
        Column {
            Text(name, style = MaterialTheme.typography.titleMedium)
            if (detail.isNotEmpty()) Text(
                detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun PlaceKind.icon() = when (this) {
    PlaceKind.CENTER -> Icons.Rounded.LocationCity
    PlaceKind.TRANSPORT -> Icons.Rounded.Train
    PlaceKind.HEALTH -> Icons.Rounded.LocalHospital
    PlaceKind.SHOPPING -> Icons.Rounded.ShoppingBag
    PlaceKind.STUDY -> Icons.Rounded.School
    PlaceKind.SIGHT -> Icons.Rounded.Museum
    PlaceKind.SPORT -> Icons.Rounded.SportsSoccer
    PlaceKind.MARKET -> Icons.Rounded.Storefront
}

/** The question of the step, big. */
@Composable
private fun StepQuestion(text: String) = Text(
    text,
    style = MaterialTheme.typography.headlineSmall,
    fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold,
    modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 4.dp),
)

/** One big answer button: icon, words, an optional line under them. [main]: filled (the usual choice). */
@Composable
private fun BigChoice(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    sub: String?,
    main: Boolean = false,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        color = if (main) cs.primary else cs.surfaceContainerHigh,
        contentColor = if (main) cs.onPrimary else cs.onSurface,
        modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp),
    ) {
        Row(Modifier.padding(horizontal = 20.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, Modifier.size(32.dp), tint = if (main) cs.onPrimary else cs.primary)
            Spacer(Modifier.width(16.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                    maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                sub?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = if (main) cs.onPrimary else cs.onSurfaceVariant) }
            }
        }
    }
}

/** Small line under step 1: where you start from, and a way to change it. */
@Composable
private fun FromLine(name: String, onChange: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onChange).padding(horizontal = 8.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Text(
            stringResource(R.string.trip_from_line, name),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.width(6.dp))
        Text(stringResource(R.string.trip_change), style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
    }
}

/** A big square-ish place tile (set up planner): icon on top, the name under it. */
@Composable
private fun PlaceTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    main: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        color = if (main) cs.primary else cs.surfaceContainerHigh,
        contentColor = if (main) cs.onPrimary else cs.onSurface,
        modifier = modifier.heightIn(min = 112.dp),
    ) {
        Column(
            Modifier.padding(horizontal = 12.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(icon, null, Modifier.size(36.dp), tint = if (main) cs.onPrimary else cs.primary)
            Spacer(Modifier.height(8.dp))
            Text(label, style = MaterialTheme.typography.titleMedium, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
    }
}
