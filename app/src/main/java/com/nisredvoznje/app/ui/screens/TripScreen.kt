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

    Scaffold(topBar = { AppTopBar(title = stringResource(R.string.trip_title), onBack = onBack) }) { inner ->
        LazyColumn(
            Modifier.fillMaxSize().padding(inner),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // From and To in one card, joined by a dotted line; swap on the right
            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(Modifier.padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            PlaceLine(MaterialTheme.colorScheme.tertiary, from?.name, stringResource(R.string.trip_from_hint)) { picking = true }
                            DottedJoin()
                            PlaceLine(MaterialTheme.colorScheme.error, to?.name, stringResource(R.string.trip_to_hint)) { picking = false }
                        }
                        IconButton(onClick = {
                            val a = vm.tripFrom.value
                            vm.tripFrom.value = vm.tripTo.value
                            vm.tripTo.value = a
                        }) { Icon(Icons.Rounded.SwapVert, stringResource(R.string.trip_swap)) }
                    }
                }
            }
            item { com.nisredvoznje.app.ui.SavedPlacesChips(onGo = ::goTo, onSet = { setting = it }) }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = chosen == null,
                        onClick = { vm.tripTime.value = null },
                        label = { Text(stringResource(R.string.trip_now)) },
                    )
                    FilterChip(
                        selected = chosen != null,
                        onClick = { pickTime = true },
                        leadingIcon = { Icon(Icons.Rounded.Schedule, null, Modifier.size(18.dp)) },
                        label = { Text(stringResource(R.string.trip_leave_at, chosen?.let(TimeUtils::format) ?: "…")) },
                    )
                }
            }
            val a = from
            val b = to
            val list = trips
            when {
                locating -> item { Text(stringResource(R.string.trip_locating), Modifier.padding(8.dp)) }
                a == null || b == null -> {
                    // Recent trips fill the empty space: one tap plans it again
                    if (recent.isEmpty()) item { EmptyState(Icons.Rounded.Route, stringResource(R.string.trip_start)) }
                    else {
                        item {
                            Text(
                                stringResource(R.string.trip_recent),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 8.dp, start = 4.dp),
                            )
                        }
                        items(recent, key = { "recent:" + (if (it.from.isMe) "@me" else it.from.name) + ">" + (if (it.to.isMe) "@me" else it.to.name) }, contentType = { "recent" }) { r ->
                            val fromName = if (r.from.isMe) stringResource(R.string.my_location) else r.from.name
                            val toName = if (r.to.isMe) stringResource(R.string.my_location) else r.to.name
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable {
                                    if (r.to.isMe) useLocation(false) else vm.tripTo.value = TripPlace(r.to.name, r.to.lat, r.to.lon)
                                    if (r.from.isMe) useLocation(true) else vm.tripFrom.value = TripPlace(r.from.name, r.from.lat, r.from.lon)
                                }.padding(horizontal = 8.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Rounded.History, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.width(12.dp))
                                Text("$fromName → $toName", style = MaterialTheme.typography.bodyLarge, maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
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
                if (isFrom) vm.tripFrom.value = p else vm.tripTo.value = p
                spotFor = null
            },
            onDismiss = { spotFor = null },
        )
    }
    picking?.let { isFrom ->
        PlacePicker(
            places = vm.tripPlaces,
            title = stringResource(if (isFrom) R.string.trip_from else R.string.trip_to),
            onMe = { picking = null; useLocation(isFrom) },
            onMap = { picking = null; spotFor = isFrom },
            onPick = { p ->
                if (isFrom) vm.tripFrom.value = p else vm.tripTo.value = p
                picking = null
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
            },
            onDismiss = { pickTime = false },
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
