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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.ExpandLess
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
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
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
    fun locate(isFrom: Boolean, quiet: Boolean = false, fresh: Boolean = false) {
        scope.launch {
            locating = true
            val here = Locator.current(ctx, fresh = fresh)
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
        // "My location" is only right for the moment it was found (it stays in memory while the app lives):
        // every time the planner opens, find it again with a new position
        val oldFrom = vm.tripFrom.value
        if ((oldFrom == null || oldFrom.isMe) && allowed) locate(true, quiet = true, fresh = oldFrom != null)
        if (vm.tripTo.value?.isMe == true && allowed) locate(false, quiet = true, fresh = true)
    }
    val fromHere by vm.tripFromHere.collectAsStateWithLifecycle()
    LaunchedEffect(fromHere) {
        if (fromHere) {
            vm.tripFromHere.value = false
            useLocation(true)
        }
    }

    // Saved places (Kuća, Posao, Škola, one more of your own) and the setup that saves them
    val placesVersion by SavedPlaces.version.collectAsStateWithLifecycle()
    val saved = remember(placesVersion) { SavedPlaces.all(ctx) }
    val setupPrefs = remember { ctx.getSharedPreferences("trip_setup", android.content.Context.MODE_PRIVATE) }
    var setupHidden by rememberSaveable { mutableStateOf(setupPrefs.getBoolean("hidden", false)) }
    var setupStep by rememberSaveable { mutableStateOf<Int?>(null) } // 1 Kuća, 2 Posao / škola, 3 one more place
    var savingKind by rememberSaveable { mutableStateOf<String?>(null) } // choosing a place to save (list / map)
    var otherName by rememberSaveable { mutableStateOf("") }
    // Od / Do with the list (P2); with saved places it opens from "Negde drugo" or a place card
    var fields by rememberSaveable { mutableStateOf(vm.tripTo.value != null || saved.isEmpty()) }
    LaunchedEffect(saved.isEmpty()) { if (saved.isEmpty()) fields = true }
    androidx.activity.compose.BackHandler(enabled = setupStep != null) { setupStep = setupStep!!.let { if (it > 1) it - 1 else null } }
    androidx.activity.compose.BackHandler(enabled = setupStep == null && fields && saved.isNotEmpty()) {
        fields = false
        vm.tripTo.value = null
    }
    fun save(kind: String, p: TripPlace) {
        val name = if (kind == "other") otherName.trim().ifEmpty { p.name } else p.name
        SavedPlaces.set(ctx, kind, SavedPlace(name, p.lat, p.lon))
    }
    fun go(p: SavedPlace) {
        vm.tripTo.value = TripPlace(p.name, p.lat, p.lon)
        if (vm.tripFrom.value == null) useLocation(true)
        fields = true
    }
    // Adaptive order: mornings (until 11) work / school first, later home first
    val order = remember(saved, now / 60) {
        val morning = now % 1440 in 5 * 60 until 11 * 60
        val first = if (morning) listOf("work", "school", "home", "other") else listOf("home", "work", "school", "other")
        first.mapNotNull { k -> saved[k]?.let { k to it } }
    }
    // The next bus to each saved place, from where you are (worked out again every few minutes)
    var nextTo by remember { mutableStateOf<Map<String, Trip?>>(emptyMap()) }
    LaunchedEffect(order, from, lines, now / 3, chosen, fields, setupStep) {
        val a = from
        if (a == null || lines == null || fields || setupStep != null) return@LaunchedEffect
        nextTo = order.associate { (k, p) -> k to vm.planTrip(a, TripPlace(p.name, p.lat, p.lon), start, lines).firstOrNull() }
    }

    Scaffold(topBar = {
        AppTopBar(
            title = stringResource(if (setupStep != null) R.string.trip_setup_title else R.string.trip_title),
            onBack = {
                when {
                    setupStep != null -> setupStep = setupStep!!.let { if (it > 1) it - 1 else null }
                    fields && saved.isNotEmpty() -> { fields = false; vm.tripTo.value = null }
                    else -> onBack()
                }
            },
        )
    }) { inner ->
        LazyColumn(
            Modifier.fillMaxSize().padding(inner),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val step = setupStep
            when {
                // ② Setup: three short steps, each can be skipped
                step != null -> {
                    item(key = "setup-bar") {
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            (1..3).forEach { i ->
                                Box(Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(50)).background(
                                    if (i <= step) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
                                ))
                            }
                        }
                    }
                    val kind = when (step) { 1 -> "home"; 2 -> "work"; else -> "other" }
                    item(key = "setup-q$step") {
                        StepQuestion(stringResource(when (step) { 1 -> R.string.setup_q_home; 2 -> R.string.setup_q_work; else -> R.string.setup_q_other }))
                    }
                    if (step == 3) item(key = "setup-name") {
                        OutlinedTextField(
                            value = otherName,
                            onValueChange = { otherName = it.take(30) },
                            label = { Text(stringResource(R.string.setup_other_name)) },
                            placeholder = { Text(stringResource(R.string.setup_other_hint)) },
                            singleLine = true,
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    item(key = "setup-place-$kind") {
                        val p = saved[kind]
                        BigChoice(
                            icon = placeKindIcon(kind),
                            title = if (kind == "other") (p?.name ?: stringResource(R.string.place_other)) else com.nisredvoznje.app.ui.placeKindName(kind),
                            sub = p?.let { stringResource(R.string.setup_saved) } ?: stringResource(R.string.setup_choose),
                            main = p == null,
                        ) { savingKind = kind }
                    }
                    item(key = "setup-next") {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { setupStep = if (step < 3) step + 1 else null }, modifier = Modifier.weight(1f).heightIn(min = 52.dp)) {
                                Text(stringResource(R.string.setup_skip))
                            }
                            Button(
                                onClick = {
                                    if (step < 3) setupStep = step + 1
                                    else { setupStep = null; fields = saved.isEmpty() }
                                },
                                modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                            ) { Text(stringResource(if (step < 3) R.string.setup_next else R.string.setup_done)) }
                        }
                    }
                }
                // ③ Set up: From + when on top, "Where to?", your places (the likeliest one big), then recent places
                !fields && order.isNotEmpty() -> {
                    item(key = "from-when") {
                        FromWhenCard(
                            from = from?.name ?: stringResource(R.string.my_location),
                            time = chosen?.let { TimeUtils.format(it) },
                            onChange = { picking = true },
                            onNow = { vm.tripTime.value = null },
                            onPickTime = { pickTime = true },
                        )
                    }
                    item(key = "where-to") {
                        Surface(
                            onClick = { picking = false },
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(Modifier.heightIn(min = 56.dp).padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Search, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.width(14.dp))
                                Text(stringResource(R.string.trip_where_to), style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    item(key = "saved-head") {
                        SectionHead(stringResource(R.string.trip_saved_places)) {
                            TextButton(onClick = { setupStep = 1 }) {
                                Icon(Icons.Rounded.Edit, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.edit))
                            }
                        }
                    }
                    order.forEachIndexed { i, (k, p) ->
                        val t = nextTo[k]
                        if (i == 0) item(key = "hero-$k") {
                            val name = if (k == "other") p.name else com.nisredvoznje.app.ui.placeKindName(k)
                            Surface(onClick = { go(p) }, shape = RoundedCornerShape(26.dp), color = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(horizontal = 20.dp, vertical = 18.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(placeKindIcon(k), null, Modifier.size(24.dp))
                                        Spacer(Modifier.width(12.dp))
                                        Text(name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f),
                                            maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                        Icon(Icons.Rounded.ChevronRight, null)
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    // Worked out but no bus worth taking: you're there, or walking wins
                                    val here = from?.let { f -> TripPlace(p.name, p.lat, p.lon).let { TripPlanner.samePlace(f, it) } } == true
                                    val walkWins = t == null && nextTo.containsKey(k)
                                    Text(
                                        t?.let { stringResource(R.string.trip_hero_leave, TimeUtils.format(it.leave), it.rides.first().pattern.badge, TimeUtils.format(it.rides.first().board)) }
                                            ?: if (here) stringResource(R.string.trip_here)
                                            else if (walkWins) from?.let { f -> stringResource(R.string.trip_walk_only, TripPlanner.walkAll(f, TripPlace(p.name, p.lat, p.lon))) }
                                                ?: stringResource(R.string.trip_hero_working)
                                            else stringResource(R.string.trip_hero_working),
                                        style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold,
                                    )
                                    t?.let {
                                        Text(
                                            stringResource(R.string.trip_hero_arrive_in, TimeUtils.format(it.arrive), com.nisredvoznje.app.ui.durationText(it.arrive - it.leave)),
                                            style = MaterialTheme.typography.bodyMedium,
                                        )
                                    }
                                }
                            }
                        } else item(key = "place-$k") {
                            val name = if (k == "other") p.name else com.nisredvoznje.app.ui.placeKindName(k)
                            PlaceCard(placeKindIcon(k), name,
                                t?.let { stringResource(R.string.trip_card_bus, it.rides.first().pattern.badge, TimeUtils.format(it.rides.first().board)) }) { go(p) }
                        }
                    }
                    // Places you looked up before (not your saved ones), with how far they are from you
                    val savedNames = order.map { it.second.name }.toSet()
                    val recentPlaces = recent.map { it.to }.filter { !it.isMe && it.name !in savedNames }.distinctBy { it.name }.take(3)
                    if (recentPlaces.isNotEmpty()) {
                        item(key = "recent-head") { SectionHead(stringResource(R.string.trip_recent_places)) {} }
                        item(key = "recent") {
                            Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
                                Column {
                                    recentPlaces.forEachIndexed { i, rp ->
                                        if (i > 0) HorizontalDivider(Modifier.padding(start = 58.dp), color = MaterialTheme.colorScheme.outlineVariant)
                                        val far = from?.let { f -> distanceText(TripPlanner.metres(f.lat, f.lon, rp.lat, rp.lon)) }
                                        Row(
                                            Modifier.fillMaxWidth().clickable {
                                                vm.tripTo.value = TripPlace(rp.name, rp.lat, rp.lon)
                                                if (vm.tripFrom.value == null) useLocation(true)
                                                fields = true
                                            }.padding(horizontal = 18.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Icon(Icons.Rounded.History, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Spacer(Modifier.width(16.dp))
                                            Column {
                                                Text(rp.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1,
                                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                                far?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                // ① / Negde drugo: Od and Do (tap one: a big list), when, then the buses
                else -> {
                    if (saved.isEmpty() && !setupHidden) item(key = "setup-card") {
                        Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(18.dp)) {
                                Text(stringResource(R.string.setup_card_title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                Text(stringResource(R.string.setup_card_text), style = MaterialTheme.typography.bodyMedium)
                                Button(onClick = { setupStep = 1 }, modifier = Modifier.fillMaxWidth().padding(top = 12.dp).heightIn(min = 52.dp)) {
                                    Text(stringResource(R.string.setup_card_go))
                                }
                                TextButton(onClick = { setupHidden = true; setupPrefs.edit().putBoolean("hidden", true).apply() },
                                    modifier = Modifier.align(Alignment.CenterHorizontally)) { Text(stringResource(R.string.setup_card_later)) }
                            }
                        }
                    }
                    item(key = "od-do") {
                        Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                            modifier = Modifier.fillMaxWidth()) {
                            Row(Modifier.padding(start = 6.dp, end = 4.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    BigField(MaterialTheme.colorScheme.tertiary, stringResource(R.string.trip_from_label), from?.name,
                                        stringResource(R.string.trip_pick_hint)) { picking = true }
                                    BigField(MaterialTheme.colorScheme.error, stringResource(R.string.trip_to_label), to?.name,
                                        stringResource(R.string.trip_pick_hint)) { picking = false }
                                }
                                FilledIconButton(
                                    onClick = {
                                        val x = vm.tripFrom.value
                                        vm.tripFrom.value = vm.tripTo.value
                                        vm.tripTo.value = x
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.padding(end = 6.dp).size(48.dp),
                                ) { Icon(Icons.Rounded.SwapVert, stringResource(R.string.trip_swap)) }
                            }
                        }
                    }
                    item(key = "when-pill") {
                        PillToggle(
                            options = listOf(stringResource(R.string.trip_leave_now), chosen?.let { TimeUtils.format(it) } ?: stringResource(R.string.trip_schedule)),
                            selected = if (chosen == null) 0 else 1,
                            onSelect = { if (it == 0) vm.tripTime.value = null else pickTime = true },
                        )
                    }
                    val a = from
                    val b = to
                    val list = trips
                    when {
                        locating -> item { Text(stringResource(R.string.trip_locating), Modifier.padding(8.dp)) }
                        a == null || b == null -> {
                            if (recent.isEmpty()) item { EmptyState(Icons.Rounded.Route, stringResource(R.string.trip_start)) }
                        }
                        lines == null || list == null -> item { LinearProgressIndicator(Modifier.fillMaxWidth().padding(16.dp)) }
                        // Start and destination are the same place: no buses, no walk
                        TripPlanner.samePlace(a, b) -> item(key = "here") {
                            Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                                modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(stringResource(R.string.trip_here), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                    Text(stringResource(R.string.trip_here_text), style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                        else -> {
                            val metres = TripPlanner.metres(a.lat, a.lon, b.lat, b.lon)
                            val walk = TripPlanner.walkAll(a, b)
                            // Buses are hidden when walking is about as fast, so say how long the walk is
                            if (metres <= 1200 || (list.isEmpty() && hasTimes)) item {
                                Text(
                                    stringResource(R.string.trip_walk_only, walk),
                                    style = MaterialTheme.typography.titleMedium,
                                    modifier = Modifier.padding(8.dp),
                                )
                            }
                            if (list.isEmpty()) item {
                                EmptyState(Icons.Rounded.Route, stringResource(when {
                                    !hasTimes -> R.string.trip_no_data
                                    walk <= 45 -> R.string.trip_walk_better
                                    else -> R.string.trip_none
                                }))
                            }
                            if (list.isNotEmpty()) item(key = "buses-head") { SectionHead(stringResource(R.string.trip_buses)) {} }
                            itemsIndexed(list, contentType = { _, _ -> "trip" }) { i, t -> TripCard(t, a.name, b.name, onOpenLineAt, best = i == 0) }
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
                if (isFrom) vm.tripFrom.value = p else vm.tripTo.value = p
            },
            onDismiss = { spotFor = null },
        )
    }
    // Saving a place in the setup: the same list (search, my location, map)
    var savingOnMap by rememberSaveable { mutableStateOf<String?>(null) }
    savingKind?.let { kind ->
        PlacePicker(
            places = vm.tripPlaces,
            title = if (kind == "other") otherName.ifBlank { stringResource(R.string.place_other) } else placeKindName(kind),
            saved = emptyList(),
            onMe = {
                savingKind = null
                scope.launch {
                    val here = Locator.current(ctx)
                    if (here == null) Toast.makeText(ctx, R.string.trip_no_location, Toast.LENGTH_SHORT).show()
                    else save(kind, TripPlace(locatingText, here.latitude, here.longitude))
                }
            },
            onMap = { savingKind = null; savingOnMap = kind },
            onPick = { p -> savingKind = null; save(kind, p) },
            onDismiss = { savingKind = null },
        )
    }
    savingOnMap?.let { kind ->
        SpotPicker(
            title = if (kind == "other") otherName.ifBlank { stringResource(R.string.place_other) } else placeKindName(kind),
            start = saved[kind]?.let { it.lat to it.lon },
            onPick = { lat, lon ->
                savingOnMap = null
                save(kind, TripPlace(if (kind == "other") otherName.ifBlank { "•" } else ctx.getString(R.string.spot_name), lat, lon))
            },
            onDismiss = { savingOnMap = null },
        )
    }
    picking?.let { isFrom ->
        PlacePicker(
            places = vm.tripPlaces,
            title = stringResource(if (isFrom) R.string.trip_from else R.string.trip_to),
            // Your saved places and recent ones first, before searching
            saved = order.map { (k, p) -> placeKindIcon(k) to TripPlace(if (k == "other") p.name else placeKindName(k), p.lat, p.lon) } +
                recent.map { it.to }.filter { !it.isMe }.distinctBy { it.name }.take(3)
                    .map { Icons.Rounded.History to TripPlace(it.name, it.lat, it.lon) },
            onMe = { picking = null; useLocation(isFrom) },
            onMap = { picking = null; spotFor = isFrom },
            onPick = { p ->
                picking = null
                if (isFrom) vm.tripFrom.value = p else vm.tripTo.value = p
                // Changing only From on the start view keeps you there; a destination shows the buses
                if (!isFrom) {
                    fields = true
                    if (vm.tripFrom.value == null) useLocation(true)
                }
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TripCard(trip: Trip, fromName: String, toName: String, onOpenLineAt: (String, Int, String, Int) -> Unit, best: Boolean = false) {
    // Tap the trip: every step (stops with times, walks, waiting). Tap again to close.
    val first = trip.rides.first()
    var open by rememberSaveable(trip.leave, first.pattern.lineId, first.board) { mutableStateOf(false) }
    Card(
        onClick = { open = !open },
        shape = RoundedCornerShape(24.dp),
        // The first (soonest) trip stands out: a lighter card with a colored edge
        colors = CardDefaults.cardColors(containerColor = if (best) MaterialTheme.colorScheme.surfaceContainerLowest else MaterialTheme.colorScheme.surfaceContainerHigh),
        border = if (best) androidx.compose.foundation.BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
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
                Icon(
                    if (open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp),
                )
            }
            val changes = trip.rides.size - 1
            val info = if (changes == 0) stringResource(R.string.trip_direct) else stringResource(R.string.trip_changes, changes)
            Text(
                if (trip.leave >= 1440) stringResource(R.string.trip_tomorrow) + " · " + info else info,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (open) TripTimeline(trip, fromName, toName, onOpenLineAt) else {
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
}

@Composable
private fun WalkText(minutes: Int) = Text(
    stringResource(R.string.trip_walk, minutes),
    style = MaterialTheme.typography.bodyMedium,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
)

private val TL_TIME = 48.dp
private val TL_RAIL = 28.dp

private enum class LegKind { WALK, BUS, GAP }

/** The steps of a trip: a time, a dot and the stop; between stops the walk, the bus, or a gap on the line. */
@Composable
private fun TripTimeline(trip: Trip, fromName: String, toName: String, onOpenLineAt: (String, Int, String, Int) -> Unit) {
    val cs = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        TimelineStop(trip.leave, fromName, cs.tertiary)
        trip.rides.forEachIndexed { i, r ->
            if (r.walkBefore > 0) TimelineLeg(LegKind.WALK) { TimelineWalk(r.walkBefore) }
            else TimelineLeg(LegKind.GAP) { Spacer(Modifier.height(14.dp)) }
            // Waiting at a change: from arriving at the stop until the next bus leaves
            val wait = if (i == 0) 0 else r.board - (trip.rides[i - 1].alight + r.walkBefore)
            TimelineStop(r.board, r.from, cs.primary, wait)
            TimelineLeg(LegKind.BUS) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onOpenLineAt(r.pattern.lineId, r.pattern.dirIndex, r.from, r.fromOffset + r.pattern.base) }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LineNumberBadge(r.pattern.badge, height = 36.dp, corner = 12.dp)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(r.pattern.towards, fontWeight = FontWeight.Bold)
                        Text(
                            com.nisredvoznje.app.ui.durationText(r.alight - r.board) + " · " + stringResource(R.string.trip_stops, r.stopCount),
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                        )
                    }
                }
            }
            TimelineStop(r.alight, r.to, cs.primary)
        }
        if (trip.walkAfter > 0) TimelineLeg(LegKind.WALK) { TimelineWalk(trip.walkAfter) }
        else TimelineLeg(LegKind.GAP) { Spacer(Modifier.height(14.dp)) }
        TimelineStop(trip.arrive, toName, cs.error)
    }
}

@Composable
private fun TimelineWalk(minutes: Int) {
    Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(
            Icons.AutoMirrored.Rounded.DirectionsWalk,
            null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(6.dp))
        WalkText(minutes)
    }
}

/** A stop: its time on the left, a dot on the line, its name (and how long you wait there, if you do). */
@Composable
private fun TimelineStop(time: Int, name: String, dot: androidx.compose.ui.graphics.Color, wait: Int = 0) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Text(
            TimeUtils.format(time),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.End,
            modifier = Modifier.width(TL_TIME).padding(top = 2.dp),
        )
        Box(Modifier.width(TL_RAIL).height(24.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.size(12.dp).clip(androidx.compose.foundation.shape.CircleShape).background(dot))
        }
        Column(Modifier.weight(1f).padding(start = 8.dp)) {
            Text(name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
            if (wait > 0) {
                Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                    Text(
                        stringResource(R.string.trip_wait, wait),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }
        }
    }
}

/** Between two stops: the line on the left (solid for a bus, dotted for a walk, dashed for a gap) and what happens there. */
@Composable
private fun TimelineLeg(kind: LegKind, content: @Composable RowScope.() -> Unit) {
    val line = if (kind == LegKind.BUS) MaterialTheme.colorScheme.primary.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outline
    Row(Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min)) {
        Spacer(Modifier.width(TL_TIME))
        Box(
            Modifier
                .width(TL_RAIL)
                .fillMaxHeight()
                .timelineLine(line, kind),
        )
        Row(Modifier.weight(1f).padding(start = 8.dp), verticalAlignment = Alignment.CenterVertically, content = content)
    }
}

private fun Modifier.timelineLine(color: androidx.compose.ui.graphics.Color, kind: LegKind): Modifier =
    this.then(
        Modifier.drawBehind {
            val x = size.width / 2
            val width = (if (kind == LegKind.BUS) 4.dp else 3.dp).toPx()
            val dashes = when (kind) {
                LegKind.BUS -> null
                LegKind.WALK -> androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(1.dp.toPx(), 7.dp.toPx()))
                LegKind.GAP -> androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 5.dp.toPx()))
            }
            drawLine(
                color = color,
                start = androidx.compose.ui.geometry.Offset(x, 0f),
                end = androidx.compose.ui.geometry.Offset(x, size.height),
                strokeWidth = width,
                cap = androidx.compose.ui.graphics.StrokeCap.Round,
                pathEffect = dashes,
            )
        },
    )

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlacePicker(
    places: List<TripPlace>,
    title: String,
    /** Shown before searching: your saved places and recent ones. */
    saved: List<Pair<androidx.compose.ui.graphics.vector.ImageVector, TripPlace>> = emptyList(),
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
            if (key.isBlank() && saved.isNotEmpty()) {
                item { PickerHeader(stringResource(R.string.trip_your_places)) }
                items(saved, contentType = { "pick" }) { (icon, p) -> PickRow(icon, p.name, "") { onPick(p) } }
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

@Composable
private fun placeKindIcon(kind: String) = when (kind) {
    "home" -> Icons.Rounded.Home
    "work" -> Icons.Rounded.Work
    "school" -> Icons.Rounded.School
    else -> Icons.Rounded.Star
}

/** One of the big Od / Do lines: dot, small label, the place in big letters (or a hint). Tap: the list. */
@Composable
private fun BigField(dot: androidx.compose.ui.graphics.Color, label: String, name: String?, hint: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).clickable(onClick = onClick).heightIn(min = 64.dp).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(12.dp).clip(androidx.compose.foundation.shape.CircleShape).background(dot))
        Spacer(Modifier.width(14.dp))
        Column {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                name ?: hint,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = if (name != null) FontWeight.Bold else null,
                color = if (name != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
        }
    }
}

/** A saved place under the top card: icon, name, its next bus. */
@Composable
private fun PlaceCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    name: String,
    next: String?,
    tinted: Boolean = false,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Surface(onClick = onClick, shape = RoundedCornerShape(22.dp), color = if (tinted) cs.secondaryContainer else cs.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(horizontal = 18.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, Modifier.size(28.dp), tint = cs.primary)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                next?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant) }
            }
            Icon(Icons.Rounded.ChevronRight, null, tint = cs.onSurfaceVariant)
        }
    }
}

/** Top of the set-up planner: "From: My location · Change", and a chip for when you leave (now / a time). */
@Composable
private fun FromWhenCard(from: String, time: String?, onChange: () -> Unit, onNow: () -> Unit, onPickTime: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(22.dp), color = cs.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Place, null, Modifier.size(20.dp), tint = cs.onSurfaceVariant)
                Spacer(Modifier.width(10.dp))
                Text(
                    androidx.compose.ui.text.buildAnnotatedString {
                        append(stringResource(R.string.trip_from_short) + " ")
                        pushStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.Bold)); append(from); pop()
                    },
                    style = MaterialTheme.typography.bodyLarge, maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onChange) { Text(stringResource(R.string.trip_change), fontWeight = FontWeight.Bold) }
            }
            var menu by remember { mutableStateOf(false) }
            Box {
                Surface(onClick = { menu = true }, shape = RoundedCornerShape(50), color = cs.secondaryContainer, contentColor = cs.onSecondaryContainer) {
                    Row(Modifier.padding(start = 14.dp, end = 10.dp, top = 7.dp, bottom = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(if (time == null) stringResource(R.string.trip_leave_now) else stringResource(R.string.trip_leave_at, time),
                            style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Icon(Icons.Rounded.ExpandMore, null, Modifier.size(20.dp))
                    }
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text(stringResource(R.string.trip_leave_now)) }, onClick = { menu = false; onNow() })
                    DropdownMenuItem(text = { Text(stringResource(R.string.trip_pick_time)) }, onClick = { menu = false; onPickTime() })
                }
            }
        }
    }
}

/** A section title with something on the right (like Edit). */
@Composable
private fun SectionHead(title: String, end: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 4.dp, top = 12.dp).heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        end()
    }
}

/** "650 m" / "1,2 km" (the phone's own decimal sign). */
private fun distanceText(metres: Double): String =
    if (metres < 1000) "${(metres / 50).toInt().coerceAtLeast(1) * 50} m"
    else String.format(java.util.Locale.getDefault(), "%.1f km", metres / 1000)
