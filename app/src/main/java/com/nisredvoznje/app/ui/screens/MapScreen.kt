package com.nisredvoznje.app.ui.screens

import com.nisredvoznje.app.ui.rememberArrivals
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import kotlinx.coroutines.launch
import android.Manifest
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import com.nisredvoznje.app.data.FavoriteStop
import com.nisredvoznje.app.data.StopArrivals
import android.widget.Toast
import androidx.compose.material.icons.rounded.NearMe
import androidx.compose.material3.FilledTonalIconButton
import kotlin.math.cos
import kotlin.math.sqrt
import com.nisredvoznje.app.data.TimeUtils
import com.nisredvoznje.app.ui.rememberNowMinutes
import android.graphics.RectF
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.TextButton
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import com.nisredvoznje.app.data.Stop
import com.nisredvoznje.app.data.WalkRoute
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.maplibre.geojson.Point
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToInt
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.background
import androidx.compose.material3.IconButton
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.focus.focusRequester
import androidx.compose.animation.animateContentSize
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.ExpandLess
import com.nisredvoznje.app.data.searchKey
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material.icons.rounded.Search
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nisredvoznje.app.R
import com.nisredvoznje.app.data.OsmRoute
import com.nisredvoznje.app.ui.LineNumberBadge
import com.nisredvoznje.app.ui.MainViewModel
import com.nisredvoznje.app.ui.UiState
import kotlinx.serialization.json.JsonPrimitive
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.location.LocationComponentActivationOptions
import org.maplibre.android.location.LocationComponentOptions
import org.maplibre.android.location.modes.RenderMode
import org.maplibre.android.location.modes.CameraMode
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource

// Free OpenFreeMap styles, no API key. Both are OpenMapTiles styles:
// Positron (light, muted) and Dark Matter (dark).
private val NIS_CENTER = LatLng(43.3209, 21.8958)

private const val SRC_ROUTE = "nisredvoznje-route"
private const val SRC_STOPS = "nisredvoznje-stops"
private const val SRC_ZONES = "nisredvoznje-zones"
private const val SRC_FIRST = "nisredvoznje-first-stop"
private const val SRC_LAST = "nisredvoznje-last-stop"
private const val LAYER_LAST_RING = "nisredvoznje-last-ring"
private const val LAYER_SELECTED_GLOW = "nisredvoznje-selected-glow"
private const val LAYER_FIRST_GLOW = "nisredvoznje-first-glow"
private const val LAYER_FIRST_RING = "nisredvoznje-first-ring"
private const val LAYER_ZONES = "nisredvoznje-zones-line"
private const val LAYER_ZONE_LABELS = "nisredvoznje-zones-label"
private const val LAYER_CASING = "nisredvoznje-route-casing"
private const val LAYER_ROUTE = "nisredvoznje-route-line"
private const val LAYER_STOPS = "nisredvoznje-stops"
private const val LAYER_LABELS = "nisredvoznje-stop-labels"
private const val SRC_WALK = "nisredvoznje-walk"
private const val LAYER_WALK = "nisredvoznje-walk-line"
private const val SRC_SELECTED = "nisredvoznje-selected-stop"
private const val LAYER_SELECTED = "nisredvoznje-selected-stop"

private data class RouteColors(
    val walk: Int,
    val selectedFill: Int,
    /** First station of the direction: its own color (green = where the bus starts). */
    val start: Int,
    /** Last station: red = where the bus ends. */
    val end: Int,
    val line: Int,
    val casing: Int,
    val stopFill: Int,
    val stopStroke: Int,
    val text: Int,
    val halo: Int,
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@SuppressLint("MissingPermission")
@Composable
fun MapScreen(
    vm: MainViewModel,
    lineId: String,
    startDir: Int,
    onClose: () -> Unit,
    /** Opened from a favorite stop's mini map: select and highlight this stop. */
    focusLat: Double? = null,
    focusLon: Double? = null,
) {
    // Direction can be switched right here on the map.
    var dirIndex by rememberSaveable(lineId) { mutableIntStateOf(startDir) }
    val lineState by vm.line.collectAsStateWithLifecycle()
    val line = (lineState as? UiState.Ready)?.data?.takeIf { it.id == lineId }
    val dir = line?.directions?.getOrNull(dirIndex)

    // Opened straight from Favorites: the line's timetable isn't loaded yet
    LaunchedEffect(lineId) { if (line == null) vm.openLine(lineId) }
    LaunchedEffect(lineId, dirIndex) { vm.loadRoute(lineId, dirIndex) }
    val routeState by vm.route.collectAsStateWithLifecycle()
    val routeReadyNow = routeState?.takeIf { it.lineId == lineId && it.dir == dirIndex }
    // While the other direction loads, keep showing the last route (no blank map / jumping card)
    var lastReady by remember { mutableStateOf(routeReadyNow) }
    if (routeReadyNow != null && routeReadyNow != lastReady) lastReady = routeReadyNow
    val routeReady = routeReadyNow ?: lastReady?.takeIf { it.lineId == lineId }
    // One pill per way the line runs (6 to Duvanište, 6 to Skopska, …); the picked one is drawn
    val choices = remember(line) { line?.let { vm.wayChoices(it) }.orEmpty() }
    var choiceIndex by rememberSaveable(lineId) { mutableIntStateOf(-1) }
    LaunchedEffect(choices) {
        if (choiceIndex >= 0 || choices.isEmpty()) return@LaunchedEffect
        val mine = choices.indices.filter { choices[it].dirIndex == startDir }
        // Opened from a stop: a way that goes there
        choiceIndex = mine.firstOrNull { i ->
            focusLat != null && focusLon != null && choices[i].way.stops.any {
                it.lat != null && it.lon != null && com.nisredvoznje.app.data.TripPlanner.metres(it.lat, it.lon, focusLat, focusLon) <= 15.0
            }
        } ?: run {
            // The usual route, unless its buses are over for today and another one still runs
            val now = TimeUtils.nowMinutes()
            val next = line?.let { vm.nextOf(it, choices, now) }.orEmpty()
            mine.firstOrNull()?.takeIf { next.getOrNull(it) != null } ?: mine.firstOrNull { next.getOrNull(it) != null } ?: mine.firstOrNull()
        } ?: 0
    }
    val choice = choices.getOrNull(choiceIndex)?.takeIf { it.dirIndex == dirIndex }
    val rawRoute = choice?.way ?: routeReady?.route

    val context = LocalContext.current
    // What is drawn: the route along the real streets, with stop dots on the road (straight lines until ready).
    // Everything else (favorites, times, walking) keeps the stops' real places from [route].
    // Keyed on the stops: the route object is rebuilt often, the street line stays
    val streetRoute by produceState<OsmRoute?>(null, rawRoute?.stops) {
        rawRoute?.let { r -> com.nisredvoznje.app.data.RouteSnapper.snap(context, r)?.let { value = it } }
    }
    val route = rawRoute
    val drawn = streetRoute?.takeIf { s -> s.stops.map { it.name } == rawRoute?.stops?.map { it.name } } ?: rawRoute
    /** Where [stop] of the route is drawn. */
    fun shownAt(stop: Stop?): Stop? {
        val i = route?.stops?.indexOfFirst { it.lat == stop?.lat && it.lon == stop?.lon && it.name == stop?.name } ?: -1
        return if (i >= 0) drawn?.stops?.getOrNull(i) ?: stop else stop
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.surface.luminance() < 0.5f
    val colors = RouteColors(
        walk = scheme.tertiary.toArgb(),
        selectedFill = scheme.primaryContainer.toArgb(),
        start = com.nisredvoznje.app.ui.routeStartArgb(dark),
        end = com.nisredvoznje.app.ui.routeEndArgb(dark),
        line = scheme.primary.toArgb(),
        casing = scheme.surface.toArgb(),
        stopFill = scheme.surface.toArgb(),
        stopStroke = scheme.primary.toArgb(),
        text = scheme.onSurface.toArgb(),
        halo = scheme.surface.toArgb(),
    )

    // Same color as the screen until the map has drawn (no white flash when it opens)
    val mapLoadColor = MaterialTheme.colorScheme.surface.toArgb()
    val mapView = remember {
        MapLibre.getInstance(context)
        newMapView(context, mapLoadColor)
    }
    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    var style by remember { mutableStateOf<Style?>(null) }

    // Tap a stop → dotted shortest walking path from your location to it.
    var selectedStop by remember { mutableStateOf<Stop?>(null) }
    // The stop you picked yourself gets the big dot; one the app picked (closest to you) doesn't
    var pickedStop by remember { mutableStateOf<Stop?>(null) }
    val dotStop = selectedStop?.takeIf { it == pickedStop }
    // After switching direction, re-select the stop with the same name (other side of the street).
    // After switching direction: jump to the closest stop of the other direction (usually across the street).
    var reselectAt by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    // Your position is used only after you tap one of the two location buttons
    var locationOn by rememberSaveable { mutableStateOf(false) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    // Which line+direction the camera was last fitted to (no zoom out/in when switching with a stop selected)
    var fittedFor by remember { mutableStateOf<String?>(null) }
    // Direction switch: keep the zoom, don't jump the camera to the walking path
    var skipWalkCamera by remember { mutableStateOf(false) }
    /** Height of the bottom sheet (px), so the walking path is framed above it. */
    var sheetPx by remember { mutableStateOf(0) }
    // Walk to the picked stop, following you live (shrinks as you walk, re-routes, gone at the stop)
    val live = rememberLiveWalk(selectedStop?.takeIf { locationOn }?.let { st -> if (st.lat != null && st.lon != null) st.lat to st.lon else null })
    val walk = live.route
    val walkLoading = live.loading
    val walkNeedsLocation = live.noLocation
    val tapListenerAdded = remember { booleanArrayOf(false) }
    val density = LocalDensity.current.density

    DisposableEffect(lifecycle) {
        var started = false
        var resumed = false
        fun start() { if (!started) { mapView.onStart(); started = true } }
        fun resume() { start(); if (!resumed) { mapView.onResume(); resumed = true } }
        fun pause() { if (resumed) { mapView.onPause(); resumed = false } }
        fun stop() { pause(); if (started) { mapView.onStop(); started = false } }

        if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) resume()
        else if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) start()

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> start()
                Lifecycle.Event.ON_RESUME -> resume()
                Lifecycle.Event.ON_PAUSE -> pause()
                Lifecycle.Event.ON_STOP -> stop()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            stop()
            mapView.onDestroy()
        }
    }

    // Load the light or dark style (follows the app theme, which follows the phone).
    LaunchedEffect(dark) {
        style = null
        mapView.getMapAsync { m ->
            if (map == null) {
                m.cameraPosition = CameraPosition.Builder().target(NIS_CENTER).zoom(12.0).build()
            }
            map = m
            if (!tapListenerAdded[0]) {
                tapListenerAdded[0] = true
                m.addOnMapClickListener { latLng ->
                    val p = m.projection.toScreenLocation(latLng)
                    val r = 24f * density
                    val feature = m.queryRenderedFeatures(RectF(p.x - r, p.y - r, p.x + r, p.y + r), LAYER_STOPS)
                        .firstOrNull()
                    val point = feature?.geometry() as? Point
                    if (feature != null && point != null) {
                        val name = runCatching { feature.getStringProperty("name") }.getOrNull().orEmpty()
                        val offset = runCatching { feature.getNumberProperty("offset")?.toInt() }.getOrNull()
                        // The stop's real place (the dot may be moved onto the road)
                        val lat = runCatching { feature.getNumberProperty("rlat")?.toDouble() }.getOrNull() ?: point.latitude()
                        val lon = runCatching { feature.getNumberProperty("rlon")?.toDouble() }.getOrNull() ?: point.longitude()
                        selectedStop = Stop(name, lat, lon, offset)
                        pickedStop = selectedStop
                        true
                    } else {
                        selectedStop = null // tap on empty map clears the path
                        false
                    }
                }
            }
            m.uiSettings.isCompassEnabled = false
            m.uiSettings.isRotateGesturesEnabled = false
            m.uiSettings.isTiltGesturesEnabled = false
            // Map credits are shown as text just above the bottom card (not a tiny (i) next to the ✕)
            m.uiSettings.isLogoEnabled = false
            m.uiSettings.isAttributionEnabled = false
            m.setStyle(com.nisredvoznje.app.data.MapStyleCache.builder(context, dark)) { s ->
                hideClutter(s)
                style = s
            }
        }
    }

    // Opened from a favorite stop: select the route stop at that spot and zoom to it
    var focusDone by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(route, style) {
        if (focusDone || focusLat == null || focusLon == null) return@LaunchedEffect
        val r = route ?: return@LaunchedEffect
        if (style == null) return@LaunchedEffect
        focusDone = true
        val target = r.stops.filter { it.lat != null && it.lon != null }.minByOrNull {
            val dLat = it.lat!! - focusLat
            val dLon = (it.lon!! - focusLon) * cos(Math.toRadians(focusLat))
            dLat * dLat + dLon * dLon
        }
        selectedStop = target
        pickedStop = target // opened from this stop
    }

    LaunchedEffect(route) {
        val (lat0, lon0) = reselectAt ?: return@LaunchedEffect
        val r = route ?: return@LaunchedEffect
        reselectAt = null
        val nearest = r.stops.filter { it.lat != null && it.lon != null }.minByOrNull {
            val dLat = it.lat!! - lat0
            val dLon = (it.lon!! - lon0) * cos(Math.toRadians(lat0))
            dLat * dLat + dLon * dLon
        } ?: return@LaunchedEffect
        skipWalkCamera = true
        selectedStop = nearest
        pickedStop = nearest
    }

    // Fare zones (Zona I / Zona II) from the city's GTFS stops, built by tools/build_zones.py
    val zonesJson = remember {
        runCatching { context.assets.open("zones.geojson").bufferedReader().use { it.readText() } }.getOrNull()
    }

    LaunchedEffect(style, drawn, colors) {
        val s = style ?: return@LaunchedEffect
        val m = map ?: return@LaunchedEffect
        drawZones(s, zonesJson, colors)   // thin dashed fare-zone outlines, under everything else
        drawRoute(m, s, drawn, route, colors)
        drawWalk(s, live.shown, shownAt(dotStop), colors) // keep the path after a light/dark switch
    }

    // Each route is shown whole, in the middle of the free part of the map (below the buttons, above the panel)
    LaunchedEffect(style, route, map) {
        val m = map ?: return@LaunchedEffect
        val r = route ?: return@LaunchedEffect
        if (style == null) return@LaunchedEffect
        val key = "$lineId/$dirIndex/$choiceIndex"
        if (fittedFor == key) return@LaunchedEffect
        // The panel has its size now (it grows smoothly with its text)
        kotlinx.coroutines.delay(if (sheetPx == 0) 500 else 320)
        fittedFor = key
        val pts = r.segments.flatten().map { LatLng(it[1], it[0]) } +
            r.stops.mapNotNull { st -> if (st.lat != null && st.lon != null) LatLng(st.lat, st.lon) else null }
        if (pts.size < 2) return@LaunchedEffect
        val fit = runCatching {
            m.getCameraForLatLngBounds(
                LatLngBounds.Builder().includes(pts).build(),
                intArrayOf((32 * density).toInt(), (112 * density).toInt(), (32 * density).toInt(), sheetPx + (48 * density).toInt()),
            )
        }.getOrNull() ?: return@LaunchedEffect
        m.easeCamera(
            CameraUpdateFactory.newCameraPosition(
                CameraPosition.Builder().target(fit.target).zoom(fit.zoom.coerceAtMost(14.0)).build(),
            ),
            700,
        )
    }

    // A new path was found: frame it (only when it's drawn, i.e. the last 500 m or less)
    LaunchedEffect(live.version) {
        if (live.version == 0) return@LaunchedEffect
        if (skipWalkCamera) {
            skipWalkCamera = false
            return@LaunchedEffect
        }
        val shown = live.shown ?: return@LaunchedEffect
        val m = map ?: return@LaunchedEffect
        val pts = shown.points.map { LatLng(it[1], it[0]) }
        if (pts.size >= 2) {
            m.easeCamera(
                CameraUpdateFactory.newLatLngBounds(
                    LatLngBounds.Builder().includes(pts).build(),
                    // bottom: above the sheet as it really is (it grows with the stop's info) + the credit row
                    (48 * density).toInt(), (110 * density).toInt(), (48 * density).toInt(),
                    (sheetPx + 64 * density).toInt().coerceAtLeast((330 * density).toInt()),
                ),
                900,
            )
        }
    }

    // Draw the path: a new one grows from you to the stop; while you walk only its line is updated
    var revealed by remember { mutableIntStateOf(-1) }
    var drawnFor by remember { mutableStateOf<Any?>(null) }
    LaunchedEffect(style, live.shown, dotStop, colors) {
        val s = style ?: return@LaunchedEffect
        val shown = live.shown
        val key = dotStop to colors
        val src = s.getSourceAs<GeoJsonSource>(SRC_WALK)
        if (shown != null && src != null && live.version == revealed && drawnFor == key) {
            src.setGeoJson(walkLineJson(shown.points))
            return@LaunchedEffect
        }
        drawWalk(s, shown, shownAt(dotStop), colors)
        drawnFor = key
        if (shown != null && live.version != revealed) {
            revealed = live.version
            animateWalkReveal(s, shown)
        }
    }

    val locationColors = LocationColors(
        dot = scheme.primary.toArgb(),
        ring = scheme.surface.toArgb(),
        pulse = scheme.primary.toArgb(),
    )
    fun hasLocationPermission() = listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        .any { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { result ->
        if (result.values.any { it }) {
            locationOn = true
            showMyLocation(context, map, style, locationColors, follow = true, ownUpdates = true)
        }
    }

    // Your dot's positions: one steady source, and on a bus it rides along the line instead of jumping around
    val lineNow by rememberUpdatedState(drawn)
    val mapLifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(locationOn, map, style) {
        val m = map ?: return@LaunchedEffect
        if (style == null || !locationOn || !hasLocationPermission()) return@LaunchedEffect
        var last: android.location.Location? = null
        val precise = com.nisredvoznje.app.data.BatteryPrefs.preciseLocation(context)
        // Only while the app is on screen: leaving the app stops GPS (it used to keep running)
        mapLifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
        com.nisredvoznje.app.data.Locator.updates(context, if (precise) 2_000 else 4_000, precise).collect { loc ->
            val prev = last
            // GPS and Wi-Fi both report: skip a much rougher fix that comes right after a good one
            if (prev != null && loc.time - prev.time < 10_000 && loc.hasAccuracy() && prev.hasAccuracy() &&
                loc.accuracy > maxOf(30f, prev.accuracy * 2)
            ) return@collect
            last = loc
            val shown = steadyOnLine(loc, prev, lineNow)
            runCatching { if (m.locationComponent.isLocationComponentActivated) m.locationComponent.forceLocationUpdate(shown) }
        }
        }
    }

    // Your position (pulsing dot), also again after a light / dark switch
    LaunchedEffect(style, locationOn) {
        if (style != null && locationOn && hasLocationPermission()) showMyLocation(context, map, style, locationColors, follow = false, ownUpdates = true)
    }

    Box(Modifier.fillMaxSize()) {
        AndroidView(factory = { mapView }, modifier = Modifier.fillMaxSize())

        // ✕ on the right
        FilledIconButton(
            onClick = onClose,
            modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(16.dp),
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = scheme.surfaceContainerHigh,
                contentColor = scheme.onSurface,
            ),
        ) {
            Icon(Icons.Rounded.Close, stringResource(R.string.close))
        }

        // 🔍 on the left: a round button that stretches into a pill-shaped search field
        StopSearchPill(vm, Modifier.align(Alignment.TopStart).statusBarsPadding()) { c ->
            // Show this station: its card lists every bus that stops there
            selectedStop = Stop(c.name, c.lat, c.lon, null)
            pickedStop = selectedStop
            map?.easeCamera(
                CameraUpdateFactory.newCameraPosition(
                    CameraPosition.Builder().target(LatLng(c.lat, c.lon)).zoom(16.0).build(),
                ),
                800,
            )
        }

        Column(
            Modifier.align(Alignment.BottomCenter),
            horizontalAlignment = Alignment.End,
        ) {
          // One row just above the sheet: map credit bottom left, the two buttons bottom right
          // (no empty space under the buttons)
          Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp),
            verticalAlignment = Alignment.Bottom,
          ) {
            // Map data credit (required by OpenStreetMap's licence); tap for details
            Box(Modifier.weight(1f)) { MapCredit() }
          Column(horizontalAlignment = Alignment.End) {
            // Nearest stop of this route to you → selects it (walking path + times)
            SmallFloatingActionButton(
                onClick = {
                    if (!hasLocationPermission()) permissionLauncher.launch(
                        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
                    ) else scope.launch {
                        locationOn = true
                        val here = com.nisredvoznje.app.data.Locator.current(context)
                        val near = here?.let { h ->
                            route?.stops.orEmpty().filter { it.lat != null && it.lon != null }.minByOrNull { st ->
                                val dLat = st.lat!! - h.latitude
                                val dLon = (st.lon!! - h.longitude) * cos(Math.toRadians(h.latitude))
                                dLat * dLat + dLon * dLon
                            }
                        }
                        if (near == null) Toast.makeText(context, R.string.walk_need_location, Toast.LENGTH_SHORT).show()
                        else {
                            selectedStop = near
                            pickedStop = near
                        }
                    }
                },
                containerColor = scheme.surfaceContainerHigh,
            ) {
                Icon(Icons.Rounded.NearMe, stringResource(R.string.nearest_stop))
            }
            Spacer(Modifier.height(8.dp))
            SmallFloatingActionButton(
                onClick = {
                    if (hasLocationPermission()) {
                        locationOn = true
                        showMyLocation(context, map, style, locationColors, follow = true, ownUpdates = true)
                    } else permissionLauncher.launch(
                        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
                    )
                },
                containerColor = scheme.surfaceContainerHigh,
            ) {
                Icon(Icons.Rounded.MyLocation, stringResource(R.string.my_location))
            }
          }
          }
            Spacer(Modifier.height(6.dp))
            // Edge to edge: sheet from side to side, down behind the navigation bar
            Card(
                modifier = Modifier.fillMaxWidth().onSizeChanged { sheetPx = it.height },
                shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
                colors = CardDefaults.cardColors(containerColor = scheme.surfaceContainerLow),
            ) {
                Column(
                    Modifier.animateContentSize().navigationBarsPadding().padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    val dirs = line?.directions.orEmpty()
                    // First and last station of a direction, plain text ("Brzi Brod", "Nas. R. Jović")
                    fun ends(i: Int): Pair<String, String> {
                        val parts = dirs.getOrNull(i)?.name.orEmpty()
                            .split(Regex("""\s+[-–]\s+""")).map { it.trim() }.filter { it.isNotEmpty() }
                        return StopArrivals.nice(parts.firstOrNull().orEmpty()) to StopArrivals.nice(parts.lastOrNull().orEmpty())
                    }
                    if (line != null && choices.size > 2) {
                        fun pick(i: Int) {
                            if (i < 0 || i == choiceIndex) return
                            reselectAt = selectedStop?.let { st ->
                                if (st.lat != null && st.lon != null) st.lat to st.lon else null
                            }
                            choiceIndex = i
                            dirIndex = choices[i].dirIndex
                        }
                        val pillNow by rememberNowMinutes()
                        val next = remember(choices, pillNow) { vm.nextOf(line, choices, pillNow) }
                        com.nisredvoznje.app.ui.RoutePills(choices, choiceIndex, next, pillNow, ::pick)
                    } else if (line != null && dirs.size > 1) {
                        // Switch direction without leaving the map: each side shows where the bus goes
                        // An exact height (its buttons fill whatever they get): 60 dp, more only for bigger text
                        val dirH = 60.dp + (with(androidx.compose.ui.platform.LocalDensity.current) {
                            MaterialTheme.typography.titleMedium.lineHeight.toDp()
                        } - 24.dp).coerceAtLeast(0.dp)
                        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().height(dirH)) {
                            dirs.forEachIndexed { i, _ ->
                                val info = remember(line, i) { vm.describeDirection(line, i) }
                                SegmentedButton(
                                    selected = i == dirIndex,
                                    onClick = {
                                        if (i != dirIndex) {
                                            // Other direction: pick ITS stop closest to you (where you'd catch it);
                                            // without your location, the one closest to the stop you had picked
                                            reselectAt = selectedStop?.let { st ->
                                                if (st.lat != null && st.lon != null) st.lat to st.lon else null
                                            }
                                            dirIndex = i
                                            choiceIndex = choices.indexOfFirst { it.dirIndex == i }
                                        }
                                    },
                                    shape = SegmentedButtonDefaults.itemShape(i, dirs.size),
                                    icon = {},
                                    modifier = Modifier.fillMaxHeight(),
                                ) {
                                    // Where the bus goes (its last station); loop lines keep 34A / 34B
                                    Text(
                                        if (info.badge != line.number) info.badge
                                        else ends(i).second.ifEmpty { ('A' + i).toString() },
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                    // Line number + first and last station, nothing else
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LineNumberBadge(
                            line?.let { l -> vm.describeDirection(l, dirIndex).badge } ?: lineId.substringAfter('-'),
                            height = 48.dp,
                            corner = 16.dp,
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            val (from, to) = choice?.let { it.from to it.to } ?: ends(dirIndex)
                            // No "Smer A" — the stations say the direction
                            AnimatedContent(
                                targetState = from.ifEmpty { line?.name.orEmpty() } to to,
                                transitionSpec = { panelChange() },
                                label = "ends",
                            ) { (a, b) -> com.nisredvoznje.app.ui.RouteEnds(a, b) }
                        }
                        // ☆ / ★ for the selected stop, top right (shows in Favorites and the stop widget)
                        val sel = selectedStop
                        if (sel?.lat != null && sel.lon != null) {
                            com.nisredvoznje.app.ui.AlertBell(sel.lat, sel.lon)
                            val favStopsTop by vm.favoriteStops.collectAsStateWithLifecycle()
                            val favTop = FavoriteStop(sel.name, sel.lat, sel.lon)
                            val isFavTop = favStopsTop.any { it.key == favTop.key }
                            FilledTonalIconButton(
                                onClick = { vm.toggleFavoriteStop(favTop) },
                                modifier = Modifier.size(56.dp),
                            ) {
                                Icon(
                                    if (isFavTop) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                    stringResource(if (isFavTop) R.string.remove_favorite_stop else R.string.add_favorite_stop),
                                    tint = scheme.primary,
                                    modifier = Modifier.size(30.dp),
                                )
                            }
                        }
                    }
                    when {
                        routeReady == null && route == null -> Row(verticalAlignment = Alignment.CenterVertically) {
                            LoadingIndicator(Modifier.size(32.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.route_loading), style = MaterialTheme.typography.bodySmall)
                        }
                        route == null -> Text(
                            stringResource(R.string.route_not_mapped),
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                    AnimatedContent(
                        targetState = selectedStop,
                        transitionSpec = { panelChange() },
                        contentKey = { it?.name },
                        label = "stop",
                    ) { stop ->
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (stop != null) {
                        HorizontalDivider()
                        Column(Modifier.fillMaxWidth()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        if (live.riding || !locationOn) Icons.Rounded.DirectionsBus else Icons.AutoMirrored.Rounded.DirectionsWalk,
                                        contentDescription = null,
                                        tint = scheme.tertiary,
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        stop.name,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f),
                                    )
                                    // Walk time, top right
                                    val wTop = walk
                                    if (wTop != null) {
                                        Text(
                                            "${ceil(wTop.seconds / 60.0).toInt().coerceAtLeast(1)} min · ${formatDistance(wTop.meters)}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = scheme.tertiary,
                                        )
                                    } else if (live.riding) {
                                        Text(
                                            stringResource(R.string.riding),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = scheme.tertiary,
                                        )
                                    } else if (live.arrived) {
                                        Text(
                                            stringResource(R.string.walk_arrived),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = scheme.tertiary,
                                        )
                                    } else if (walkLoading) {
                                        LoadingIndicator(Modifier.size(28.dp))
                                    }
                                }
                                // When the next buses of this direction pass this stop (terminus time + offset).
                                val now by rememberNowMinutes()
                                val stopArr = if (stop.lat == null || stop.lon == null) null
                                    else rememberArrivals(vm, FavoriteStop(stop.name, stop.lat, stop.lon), now, dir)
                                val atStop = remember(stopArr, choice) {
                                    stopArr?.filter { it.lineId == lineId && it.dirIndex == dirIndex && (choice == null || it.way == choice.way.from + "|" + choice.way.to) }?.map { it.minutes }
                                }
                                // (bus times for every line are in "Next here" below)
                                // "Leave now": walk time + the first bus you can still catch here
                                val w2 = walk
                                if (w2 != null && !atStop.isNullOrEmpty()) {
                                    val walkMin = ceil(w2.seconds / 60.0).toInt()
                                    val catchable = atStop.firstOrNull { it - now >= walkMin }
                                    if (catchable != null) {
                                        val leaveIn = catchable - now - walkMin
                                        Text(
                                            if (leaveIn <= 0) stringResource(R.string.leave_now, TimeUtils.format(catchable))
                                            else stringResource(R.string.leave_in, leaveIn, TimeUtils.format(catchable)),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = scheme.tertiary,
                                        )
                                    }
                                }
                                // Every city line that stops here
                                val here = remember(stop) {
                                    if (stop.lat != null && stop.lon != null) vm.linesAtStop(stop.lat, stop.lon) else emptyList()
                                }
                                // Each line + its direction at this stop (34A via … / 7 → Bubanj), next bus
                                val next = remember(stop, now) {
                                    if (stop.lat != null && stop.lon != null)
                                        vm.scheduledArrivals(FavoriteStop(stop.name, stop.lat, stop.lon), now)
                                            .distinctBy { it.rowKey }
                                    else emptyList()
                                }
                                if (next.isNotEmpty()) {
                                    Text(
                                        stringResource(R.string.next_here),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = scheme.primary,
                                        modifier = Modifier.padding(top = 4.dp),
                                    )
                                    // Compact: 3 soonest; the rest behind a "N more lines" button
                                    var showAll by remember(stop) { mutableStateOf(false) }
                                    (if (showAll) next else next.take(3)).forEach { a ->
                                        Row(
                                            Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            // "34B" for loop lines, no A/B chip
                                            LineNumberBadge(if (a.badge != a.lineNumber) a.badge else a.lineNumber, height = 28.dp, corner = 9.dp)
                                            Spacer(Modifier.width(8.dp))
                                            com.nisredvoznje.app.ui.BusTowards(
                                                a.towards,
                                                style = MaterialTheme.typography.bodyMedium,
                                                modifier = Modifier.weight(1f),
                                            )
                                            // Big "min", clock time small
                                            Column(horizontalAlignment = Alignment.End) {
                                                val wait = a.minutes - now
                                                com.nisredvoznje.app.ui.RollingText(
                                                    if (wait <= 0) stringResource(R.string.due_now) else com.nisredvoznje.app.ui.durationText(wait),
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.ExtraBold,
                                                )
                                                Text(
                                                    TimeUtils.format(a.minutes),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = scheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                    }
                                    if (next.size > 3) {
                                        TextButton(
                                            onClick = { showAll = !showAll },
                                            modifier = Modifier.align(Alignment.CenterHorizontally),
                                        ) {
                                            Icon(if (showAll) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null)
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                if (showAll) stringResource(R.string.show_less)
                                                else stringResource(R.string.more_lines, next.size - 3),
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                    }
                                }
                                // Lines the city's map data has at this stop but the timetable site doesn't list (e.g. 11A)
                                val linesNow by vm.lines.collectAsStateWithLifecycle()
                                val known = (linesNow as? com.nisredvoznje.app.ui.UiState.Ready)?.data.orEmpty().map { it.number }.toSet()
                                val missing = here.filter { n -> next.none { it.lineNumber == n } && n !in known }
                                if (missing.isNotEmpty()) {
                                    Text(
                                        stringResource(R.string.lines_here, missing.joinToString(" · ")),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = scheme.onSurfaceVariant,
                                    )
                                }
                                val w = walk
                                val note = when {
                                    walkNeedsLocation -> stringResource(R.string.walk_need_location)
                                    w != null && !w.exact -> stringResource(R.string.walk_approx)
                                    else -> null
                                }
                                if (note != null) {
                                    Text(note, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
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

/** Dotted walking path + highlighted tapped stop. */
/** A walking path as GeoJSON (points are [lon, lat]). */
internal fun walkLineJson(points: List<List<Double>>): String =
    "{\"type\":\"Feature\",\"properties\":{},\"geometry\":{\"type\":\"LineString\",\"coordinates\":[" +
        points.joinToString(",") { "[${it[0]},${it[1]}]" } + "]}}"

/** Text in the panel fades and slides a little when the route or station changes. */
private fun panelChange() = (fadeIn(tween(220, delayMillis = 60)) + slideInVertically(tween(260)) { it / 8 })
    .togetherWith(fadeOut(tween(140)))

private fun drawWalk(style: Style, walk: WalkRoute?, selected: Stop?, c: RouteColors) {
    if (!style.isFullyLoaded) return
    listOf(LAYER_WALK, LAYER_SELECTED, LAYER_SELECTED_GLOW).forEach { id -> style.getLayer(id)?.let { style.removeLayer(it) } }
    listOf(SRC_WALK, SRC_SELECTED).forEach { id -> style.getSource(id)?.let { style.removeSource(it) } }

    if (walk != null && walk.points.size >= 2) {
        val coords = walk.points.joinToString(",") { "[${it[0]},${it[1]}]" }
        style.addSource(
            GeoJsonSource(SRC_WALK, """{"type":"Feature","properties":{},"geometry":{"type":"LineString","coordinates":[$coords]}}"""),
        )
        val layer = LineLayer(LAYER_WALK, SRC_WALK).withProperties(
            PropertyFactory.lineColor(c.walk),
            PropertyFactory.lineWidth(5f),
            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
            // zero-length dashes with round caps = dots
            PropertyFactory.lineDasharray(arrayOf(0f, 2f)),
        )
        if (style.getLayer(LAYER_STOPS) != null) style.addLayerBelow(layer, LAYER_STOPS) else style.addLayer(layer)
    }
    if (selected?.lat != null && selected.lon != null) {
        style.addSource(
            GeoJsonSource(
                SRC_SELECTED,
                """{"type":"Feature","properties":{},"geometry":{"type":"Point","coordinates":[${selected.lon},${selected.lat}]}}""",
            ),
        )
        style.getLayer(LAYER_SELECTED_GLOW)?.let { style.removeLayer(it) }
        style.addLayer(
            CircleLayer(LAYER_SELECTED_GLOW, SRC_SELECTED).withProperties(
                PropertyFactory.circleRadius(24f),
                PropertyFactory.circleColor(c.walk),
                PropertyFactory.circleOpacity(0.4f),
                PropertyFactory.circleBlur(0.9f),
            ),
        )
        style.addLayer(
            CircleLayer(LAYER_SELECTED, SRC_SELECTED).withProperties(
                PropertyFactory.circleRadius(11f),
                PropertyFactory.circleColor(c.selectedFill),
                PropertyFactory.circleStrokeColor(c.line),
                PropertyFactory.circleStrokeWidth(4f),
            ),
        )
    }
}

/** Grows the dotted walking path from its start to the stop. */
private suspend fun animateWalkReveal(style: Style, walk: WalkRoute) {
    val pts = walk.points
    if (pts.size < 2) return
    val source = style.getSourceAs<GeoJsonSource>(SRC_WALK) ?: return
    val cum = DoubleArray(pts.size)
    for (i in 1 until pts.size) {
        val dx = (pts[i][0] - pts[i - 1][0]) * cos(Math.toRadians(pts[i][1]))
        val dy = pts[i][1] - pts[i - 1][1]
        cum[i] = cum[i - 1] + sqrt(dx * dx + dy * dy)
    }
    val total = cum.last().takeIf { it > 0 } ?: return
    val frames = 28
    for (f in 1..frames) {
        val t = f.toDouble() / frames
        val eased = 1 - (1 - t) * (1 - t) * (1 - t)   // ease-out
        val target = total * eased
        val part = mutableListOf<List<Double>>(pts[0])
        for (i in 1 until pts.size) {
            if (cum[i] <= target) {
                part.add(pts[i])
            } else {
                val k = (target - cum[i - 1]) / (cum[i] - cum[i - 1])
                part.add(
                    listOf(
                        pts[i - 1][0] + (pts[i][0] - pts[i - 1][0]) * k,
                        pts[i - 1][1] + (pts[i][1] - pts[i - 1][1]) * k,
                    ),
                )
                break
            }
        }
        if (part.size >= 2) {
            val coords = part.joinToString(",") { "[${it[0]},${it[1]}]" }
            source.setGeoJson("""{"type":"Feature","properties":{},"geometry":{"type":"LineString","coordinates":[$coords]}}""")
        }
        delay(16)
    }
}

internal fun formatDistance(meters: Double): String =
    if (meters < 1000) "${(meters / 10).roundToInt() * 10} m"
    else String.format(Locale.getDefault(), "%.1f km", meters / 1000)

/** Keeps streets, water, parks and place names; hides shops, POIs, buildings, house numbers. */
private fun hideClutter(style: Style) {
    style.layers.forEach { layer ->
        val id = layer.id.lowercase()
        if (id.startsWith("poi") || "building" in id || "housenum" in id || id.startsWith("aeroway")) {
            layer.setProperties(PropertyFactory.visibility(Property.NONE))
        }
    }
}

/** Fare zones: thin, faded dashed outlines with a small "Zona I / Zona II" label along them. */
private fun drawZones(style: Style, json: String?, c: RouteColors) {
    listOf(LAYER_ZONE_LABELS, LAYER_ZONES).forEach { id -> style.getLayer(id)?.let { style.removeLayer(it) } }
    style.getSource(SRC_ZONES)?.let { style.removeSource(it) }
    if (json == null) return
    style.addSource(GeoJsonSource(SRC_ZONES, json))
    val color = Expression.match(
        Expression.get("zone"),
        Expression.literal("I"), Expression.color(c.line),
        Expression.color(c.walk),
    )
    style.addLayer(
        LineLayer(LAYER_ZONES, SRC_ZONES).withProperties(
            PropertyFactory.lineColor(color),
            PropertyFactory.lineOpacity(0.45f),
            PropertyFactory.lineWidth(1.2f),
            PropertyFactory.lineDasharray(arrayOf(3f, 3f)),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
        ),
    )
    style.addLayer(
        SymbolLayer(LAYER_ZONE_LABELS, SRC_ZONES).withProperties(
            PropertyFactory.textField(Expression.get("label")),
            PropertyFactory.textFont(arrayOf("Noto Sans Regular")),
            PropertyFactory.textSize(11f),
            PropertyFactory.textColor(color),
            PropertyFactory.textOpacity(0.7f),
            PropertyFactory.textHaloColor(c.halo),
            PropertyFactory.textHaloWidth(1.5f),
            PropertyFactory.symbolPlacement(Property.SYMBOL_PLACEMENT_LINE),
            PropertyFactory.symbolSpacing(700f),
            PropertyFactory.textOffset(arrayOf(0f, -0.7f)),
        ),
    )
}

/** [real] = the same route with the stops' real places, kept on each dot for when it's tapped. */
private fun drawRoute(map: MapLibreMap, style: Style, route: OsmRoute?, real: OsmRoute?, c: RouteColors) {
    listOf(LAYER_LABELS, LAYER_LAST_RING, LAYER_FIRST_RING, LAYER_FIRST_GLOW, LAYER_STOPS, LAYER_ROUTE, LAYER_CASING).forEach { id ->
        style.getLayer(id)?.let { style.removeLayer(it) }
    }
    listOf(SRC_LAST, SRC_FIRST, SRC_STOPS, SRC_ROUTE).forEach { id ->
        style.getSource(id)?.let { style.removeSource(it) }
    }
    if (route == null) return

    style.addSource(GeoJsonSource(SRC_ROUTE, routeGeoJson(route)))
    style.addSource(GeoJsonSource(SRC_STOPS, stopsGeoJson(route, real)))

    style.addLayer(
        LineLayer(LAYER_CASING, SRC_ROUTE).withProperties(
            PropertyFactory.lineColor(c.casing),
            PropertyFactory.lineWidth(10f),
            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
        ),
    )
    style.addLayer(
        LineLayer(LAYER_ROUTE, SRC_ROUTE).withProperties(
            PropertyFactory.lineColor(c.line),
            PropertyFactory.lineWidth(6f),
            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
        ),
    )
    style.addLayer(
        CircleLayer(LAYER_STOPS, SRC_STOPS).withProperties(
            PropertyFactory.circleRadius(6f),
            PropertyFactory.circleColor(c.stopFill),
            PropertyFactory.circleStrokeColor(c.stopStroke),
            PropertyFactory.circleStrokeWidth(3f),
        ),
    )
    // First station of this direction: soft glow + bigger ring, so you see where the bus starts
    route.stops.firstOrNull { it.lat != null && it.lon != null }?.let { first ->
        style.addSource(
            GeoJsonSource(
                SRC_FIRST,
                """{"type":"Feature","properties":{},"geometry":{"type":"Point","coordinates":[${first.lon},${first.lat}]}}""",
            ),
        )
        style.addLayer(
            CircleLayer(LAYER_FIRST_GLOW, SRC_FIRST).withProperties(
                PropertyFactory.circleRadius(22f),
                PropertyFactory.circleColor(c.start),
                PropertyFactory.circleOpacity(0.35f),
                PropertyFactory.circleBlur(0.9f),
            ),
        )
        style.addLayer(
            CircleLayer(LAYER_FIRST_RING, SRC_FIRST).withProperties(
                PropertyFactory.circleRadius(10f),
                PropertyFactory.circleColor(c.start),
                PropertyFactory.circleStrokeColor(c.casing),
                PropertyFactory.circleStrokeWidth(4f),
            ),
        )
    }
    // Last station: a red ring (no glow, hollow), so both ends differ by shape too, not only color
    route.stops.lastOrNull { it.lat != null && it.lon != null }
        ?.takeIf { last -> route.stops.firstOrNull { it.lat != null }?.let { it.lat != last.lat || it.lon != last.lon } ?: true }
        ?.let { last ->
            style.addSource(
                GeoJsonSource(
                    SRC_LAST,
                    """{"type":"Feature","properties":{},"geometry":{"type":"Point","coordinates":[${last.lon},${last.lat}]}}""",
                ),
            )
            style.addLayer(
                CircleLayer(LAYER_LAST_RING, SRC_LAST).withProperties(
                    PropertyFactory.circleRadius(8f),
                    PropertyFactory.circleColor(c.casing),
                    PropertyFactory.circleStrokeColor(c.end),
                    PropertyFactory.circleStrokeWidth(5f),
                ),
            )
        }
    style.addLayer(
        SymbolLayer(LAYER_LABELS, SRC_STOPS).withProperties(
            PropertyFactory.textField(Expression.get("name")),
            PropertyFactory.textFont(arrayOf("Noto Sans Regular")),
            PropertyFactory.textSize(12f),
            PropertyFactory.textOffset(arrayOf(0f, 1.1f)),
            PropertyFactory.textAnchor(Property.TEXT_ANCHOR_TOP),
            PropertyFactory.textColor(c.text),
            PropertyFactory.textHaloColor(c.halo),
            PropertyFactory.textHaloWidth(1.5f),
            PropertyFactory.textOptional(true),
        ).also { it.minZoom = 13.5f },
    )
}

private fun routeGeoJson(route: OsmRoute): String {
    val lines = route.segments.joinToString(",") { seg ->
        seg.joinToString(",", "[", "]") { p -> "[${p[0]},${p[1]}]" }
    }
    return """{"type":"Feature","properties":{},"geometry":{"type":"MultiLineString","coordinates":[$lines]}}"""
}

private fun stopsGeoJson(route: OsmRoute, real: OsmRoute?): String {
    val features = route.stops.withIndex().filter { it.value.lat != null && it.value.lon != null }.joinToString(",") { (i, s) ->
        val name = JsonPrimitive(s.name).toString()
        val offset = s.offset?.toString() ?: "null"
        val r = real?.stops?.getOrNull(i)?.takeIf { real.stops.size == route.stops.size } ?: s
        """{"type":"Feature","properties":{"name":$name,"offset":$offset,"rlat":${r.lat},"rlon":${r.lon}},"geometry":{"type":"Point","coordinates":[${s.lon},${s.lat}]}}"""
    }
    return """{"type":"FeatureCollection","features":[$features]}"""
}

private data class LocationColors(val dot: Int, val ring: Int, val pulse: Int)

/**
 * On a bus (vehicle speed) and close to the drawn line: [loc] moved onto the line, so the dot rides along the
 * road instead of jumping around. Walking or far from the line: [loc] as it is.
 */
private fun steadyOnLine(loc: android.location.Location, prev: android.location.Location?, route: OsmRoute?): android.location.Location {
    val speed = when {
        loc.hasSpeed() -> loc.speed.toDouble()
        prev != null && loc.time > prev.time -> loc.distanceTo(prev) / ((loc.time - prev.time) / 1000.0)
        else -> 0.0
    }
    val line = route?.segments?.filter { it.size >= 2 }.orEmpty()
    if (speed < 4.0 || line.isEmpty()) return loc // under ~15 km/h: walking
    val k = kotlin.math.cos(Math.toRadians(loc.latitude))
    var best: Pair<Double, Double>? = null
    var bestD = Double.MAX_VALUE
    for (seg in line) for (i in 0 until seg.size - 1) {
        val a = seg[i]; val b = seg[i + 1]
        // Flat projection in metres around you: fine over a few hundred metres
        val ax = (a[0] - loc.longitude) * k * 111_320; val ay = (a[1] - loc.latitude) * 110_540
        val bx = (b[0] - loc.longitude) * k * 111_320; val by = (b[1] - loc.latitude) * 110_540
        val dx = bx - ax; val dy = by - ay
        val len = dx * dx + dy * dy
        val t = if (len == 0.0) 0.0 else (-(ax * dx + ay * dy) / len).coerceIn(0.0, 1.0)
        val d = kotlin.math.hypot(ax + dx * t, ay + dy * t)
        if (d < bestD) { bestD = d; best = (a[1] + (b[1] - a[1]) * t) to (a[0] + (b[0] - a[0]) * t) }
    }
    val p = best ?: return loc
    // Farther than this you're not on this bus's road
    if (bestD > maxOf(35.0, if (loc.hasAccuracy()) loc.accuracy.toDouble() else 0.0).coerceAtMost(60.0)) return loc
    return android.location.Location(loc).apply { latitude = p.first; longitude = p.second }
}

/**
 * Your position: a dot with a soft pulsing ring and a compass arrow.
 * [follow] = true flies the map to you (location button); false only shows the dot.
 */
@SuppressLint("MissingPermission")
private fun showMyLocation(
    context: Context,
    map: MapLibreMap?,
    style: Style?,
    c: LocationColors,
    follow: Boolean,
    /** The screen gives the dot its positions itself (see [steadyOnLine]); else MapLibre asks Android. */
    ownUpdates: Boolean = false,
) {
    val m = map ?: return
    val s = style ?: return
    if (!s.isFullyLoaded) return
    val lc = m.locationComponent
    runCatching {
        val options = LocationComponentOptions.builder(context)
            .pulseEnabled(true)
            .pulseFadeEnabled(true)
            .pulseColor(c.pulse)
            .pulseAlpha(0.35f)
            .pulseMaxRadius(40f)
            .pulseSingleDuration(2200f)
            .foregroundTintColor(c.dot)
            .backgroundTintColor(c.ring)
            .bearingTintColor(c.dot)
            .accuracyColor(c.pulse)
            .accuracyAlpha(0.12f)
            .accuracyAnimationEnabled(true)
            .trackingGesturesManagement(true)
            .build()
        // Re-activate for every style (light/dark switch loads a new style).
        lc.activateLocationComponent(
            LocationComponentActivationOptions.builder(context, s)
                .locationComponentOptions(options)
                .useDefaultLocationEngine(!ownUpdates)
                .build(),
        )
        lc.isLocationComponentEnabled = true
        lc.renderMode = RenderMode.COMPASS
        if (follow) {
            lc.cameraMode = CameraMode.TRACKING
            lc.zoomWhileTracking(16.0, 900)
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Small map for the "U blizini" tab: you + the stops near you, tap a stop to pick it.
// ---------------------------------------------------------------------------------------------

private const val SRC_NEAR = "nisredvoznje-near"
private const val SRC_ALL = "nisredvoznje-all-stops"
private const val LAYER_ALL = "nisredvoznje-all-stops-circle"
private const val LAYER_ALL_LABELS = "nisredvoznje-all-stops-labels"
private const val LAYER_NEAR = "nisredvoznje-near-stops"
private const val LAYER_NEAR_LABELS = "nisredvoznje-near-labels"
private const val SRC_NEAR_SEL = "nisredvoznje-near-sel"
private const val LAYER_NEAR_SEL_GLOW = "nisredvoznje-near-sel-glow"
private const val LAYER_NEAR_SEL = "nisredvoznje-near-sel"
private const val SRC_NEAR_WALK = "nisredvoznje-near-walk"
private const val SRC_NEAR_ROUTES = "nisredvoznje-near-routes"
private const val SRC_NEAR_ENDS = "nisredvoznje-near-ends"
/** Colours for the 2nd, 3rd… line through a picked stop (the 1st uses the app's stop colour). */
private val ROUTE_PALETTE = listOf(
    0xFF5CC8FF.toInt(), 0xFFFFB74D.toInt(), 0xFFCE93D8.toInt(), 0xFFF48FB1.toInt(), 0xFF80CBC4.toInt(), 0xFFFFF176.toInt(),
)
private const val SRC_ROUTE_STOPS = "nisredvoznje-route-stops"
private const val LAYER_ROUTE_STOPS = "nisredvoznje-route-stops-circle"
private const val LAYER_ROUTE_STOP_LABELS = "nisredvoznje-route-stops-labels"
private const val LAYER_NEAR_ENDS = "nisredvoznje-near-ends-circle"
private const val LAYER_NEAR_ENDS_GLOW = "nisredvoznje-near-ends-glow"
private const val LAYER_NEAR_ROUTES = "nisredvoznje-near-routes-line"
private const val LAYER_NEAR_ROUTES_CASING = "nisredvoznje-near-routes-casing"
private const val LAYER_NEAR_WALK = "nisredvoznje-near-walk-line"
/** Extra space around you + the stops when the map fits them. */
private const val NEAR_MARGIN_M = 50.0

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun NearbyMap(
    stops: List<com.nisredvoznje.app.data.StopChoice>,
    here: Pair<Double, Double>?,
    selectedKey: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    /** Shown over the map for the picked stop, e.g. "Staro groblje · Ka centru". */
    selectedLabel: String? = null,
    /** Route shapes of the buses that stop at a stop (drawn when it's picked). */
    routesFor: (com.nisredvoznje.app.data.StopChoice) -> List<com.nisredvoznje.app.data.StopRoute> = { emptyList() },
    /** Changes when ⌖ is pressed: fit you + the stops again. */
    recenterTick: Int = 0,
    /** Every city stop, drawn small and faded behind the nearby ones (also tappable). */
    allStops: List<com.nisredvoznje.app.data.StopChoice> = emptyList(),
    /** Tap on empty map: clear the picked stop. */
    onClear: () -> Unit = {},
    /** Full-screen use: keep the legend clear of the status bar. */
    fullScreen: Boolean = false,
    /** Full-screen use: ✕ inside the legend panel. */
    onClose: (() -> Unit)? = null,
    /** Push the line legend down (room for buttons above it). */
    legendTop: androidx.compose.ui.unit.Dp = 0.dp,
    /** Room taken by a card over the bottom of the map: the camera keeps things above it. */
    bottomInset: androidx.compose.ui.unit.Dp = 0.dp,
    /** Room on the right for a button over the bottom of the map. */
    endInset: androidx.compose.ui.unit.Dp = 0.dp,
    /** false = no line chips over the map: the screen shows them itself ([onRoutes], [onlyRouteState]). */
    chipsOnMap: Boolean = true,
    /** The lines drawn for the picked stop (label, colour), for chips outside the map. */
    onRoutes: ((List<Pair<String, Int>>) -> Unit)? = null,
    /** Which line is shown alone (null = all); pass one to control it from outside the map. */
    onlyRouteState: androidx.compose.runtime.MutableState<String?>? = null,
    /** While no line is picked alone: draw only these lines (the next buses), not every one. null = all. */
    focusLabels: Set<String>? = null,
    /** While no line is picked alone: draw every line only this far onward from the stop (metres), with its
     *  number at the end, so you see where each bus heads. null = the whole routes. */
    onwardMeters: Double? = null,
    /** The picked line drawn from this stop on: bold to its end (with [endWord] on a tag there), the part
     *  before the stop thin and grey, only the stops still ahead. The map moves to fit them if needed. */
    splitAtStop: Boolean = false,
    endWord: String = "",
    /** The picked bus, roughly where it is now: minutes since it left its first stop (with seconds),
     *  and minutes until it reaches this stop (for its tag). null = no bus shown. From the timetable, not live. */
    busElapsed: Double? = null,
    busWait: Int? = null,
    minWord: String = "min",
    /** Walking route from you to the picked stop, once it's known (null while there is none). */
    onWalk: ((WalkRoute?) -> Unit)? = null,
    /** You started / stopped moving at vehicle speed. */
    onRiding: ((Boolean) -> Unit)? = null,
    /** U blizini tab: keep this map alive between tab switches (see [KeptMap]), so it shows at once. */
    keep: Boolean = false,
) {
    val context = LocalContext.current
    val kept = if (keep) LocalKeptMap.current else null
    // Walk to the picked stop, following you live (shrinks as you walk, re-routes, gone at the stop)
    val liveTarget = remember(selectedKey, stops, allStops) {
        (stops + allStops).firstOrNull { it.key == selectedKey }?.let { it.lat to it.lon }
    }
    val live = rememberLiveWalk(liveTarget)
    val walk = live.route
    LaunchedEffect(live) { if (!live.loading) onWalk?.invoke(live.route) }
    LaunchedEffect(live.riding) { onRiding?.invoke(live.riding) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.surface.luminance() < 0.5f
    val density = LocalDensity.current.density
    /** Space at the top taken by the buttons + line legend. */
    val topInsetDp = if (legendTop > 0.dp) legendTop.value + 56f else 0f
    val stopColor = scheme.primary.toArgb()
    val ringColor = scheme.surface.toArgb()
    val selColor = scheme.tertiary.toArgb()
    val fadedColor = scheme.onSurfaceVariant.toArgb()
    // Picked stop: a darker shade of the stop color
    val closestColor = (if (dark) scheme.inversePrimary else scheme.onPrimaryContainer).toArgb()
    val textColor = scheme.onSurface.toArgb()
    val locColors = LocationColors(dot = scheme.primary.toArgb(), ring = scheme.surface.toArgb(), pulse = scheme.primary.toArgb())
    // Route ends: green = first station, red = last station (same as the line map)
    val startColor = com.nisredvoznje.app.ui.routeStartArgb(dark)
    val endColor = com.nisredvoznje.app.ui.routeEndArgb(dark)

    // Same color as the screen until the map has drawn (no white flash when it opens)
    val mapLoadColor = MaterialTheme.colorScheme.surface.toArgb()
    val mapView = remember {
        MapLibre.getInstance(context)
        kept?.view ?: newMapView(context, mapLoadColor).also { kept?.view = it }
    }
    // A kept map that is already drawn in this light/dark: use it as it is (no new style, no reload)
    val ready = kept?.takeIf { it.dark == dark && it.style?.isFullyLoaded == true }
    var map by remember { mutableStateOf<MapLibreMap?>(ready?.map) }
    var style by remember { mutableStateOf<Style?>(ready?.style) }
    // Taps go through this, so a kept map always calls the screen that shows it now
    val click = remember { kept?.click ?: ClickRef().also { kept?.click = it } }
    // Kept map: its last picture covers it until it has drawn again, then fades out (no black map)
    var cover by remember { mutableStateOf(kept?.takeIf { it.frameDark == dark }?.frame?.asImageBitmap()) }
    val coverAlpha by androidx.compose.animation.core.animateFloatAsState(if (cover != null) 1f else 0f, label = "cover")
    val lastCover = remember { cover } // the picture only ever goes away, so the first one is the one to fade
    if (kept != null) {
        // Ignore an idle that comes before the map could draw again (from before it was hidden)
        val shownAt = remember { android.os.SystemClock.uptimeMillis() }
        androidx.compose.runtime.SideEffect {
            kept.onIdle = { if (android.os.SystemClock.uptimeMillis() - shownAt > 250) cover = null }
        }
        // Not drawn again within a second and a half: show the live map anyway
        LaunchedEffect(Unit) { kotlinx.coroutines.delay(1500); cover = null }
    }
    val currentOnSelect by androidx.compose.runtime.rememberUpdatedState(onSelect)
    val currentOnClear by androidx.compose.runtime.rememberUpdatedState(onClear)
    // A kept map stays where you left it (⌖ fits you and the stops again)
    var fitted by remember { mutableStateOf(ready != null) }

    DisposableEffect(lifecycle) {
        var started = false
        var resumed = false
        fun start() { if (!started) { mapView.onStart(); started = true } }
        fun resume() { start(); if (!resumed) { mapView.onResume(); resumed = true } }
        fun pause() { if (resumed) { mapView.onPause(); resumed = false } }
        fun stop() { pause(); if (started) { mapView.onStop(); started = false } }
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) resume()
        else if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) start()
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> start()
                Lifecycle.Event.ON_RESUME -> resume()
                Lifecycle.Event.ON_PAUSE -> pause()
                Lifecycle.Event.ON_STOP -> stop()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            stop()
            if (kept == null) mapView.onDestroy() // a kept map lives on for the next visit (destroyed with the app)
        }
    }

    LaunchedEffect(dark) {
        // Tap a stop on the map → pick it in the list (set again each visit: the screen's callbacks are new)
        mapView.getMapAsync { m ->
            click.f = { latLng ->
                val p = m.projection.toScreenLocation(latLng)
                val r = 28f * density
                val box = RectF(p.x - r, p.y - r, p.x + r, p.y + r)
                val f = m.queryRenderedFeatures(box, LAYER_NEAR).firstOrNull()
                    ?: m.queryRenderedFeatures(box, LAYER_ROUTE_STOPS).firstOrNull()
                val key = f?.let { runCatching { it.getStringProperty("key") }.getOrNull() }
                if (key != null) { currentOnSelect(key); true } else { currentOnClear(); false }
            }
        }
        if (ready != null && ready.dark == dark && style != null) return@LaunchedEffect // kept map, already drawn
        style = null
        mapView.getMapAsync { m ->
            if (!click.listening) {
                if (map == null) m.cameraPosition = CameraPosition.Builder()
                    .target(here?.let { LatLng(it.first, it.second) } ?: NIS_CENTER).zoom(15.0).build()
                m.addOnMapClickListener { latLng -> click.f(latLng) }
                click.listening = true
            }
            map = m
            kept?.map = m
            if (kept != null && !kept.listening) {
                kept.listening = true
                mapView.addOnDidBecomeIdleListener { kept.onIdle() }
                // When the camera stops, wait for the tiles, then keep a picture of the map for next time
                m.addOnCameraIdleListener {
                    mapView.postDelayed({
                        val d = kept.dark
                        runCatching { kept.map?.snapshot { bmp -> kept.frame = bmp; kept.frameDark = d } }
                    }, 700)
                }
            }
            m.uiSettings.isCompassEnabled = false
            m.uiSettings.isRotateGesturesEnabled = false
            m.uiSettings.isTiltGesturesEnabled = false
            m.uiSettings.isLogoEnabled = false
            m.uiSettings.isAttributionEnabled = false
            m.setStyle(com.nisredvoznje.app.data.MapStyleCache.builder(context, dark)) { s ->
                hideClutter(s)
                style = s
                kept?.style = s
                kept?.dark = dark
            }
        }
    }

    // Stops (circles + names) and your position
    var fittedTick by remember { mutableStateOf(0) }
    // Routes through a stop are worked out once per stop
    val routeCache = remember { HashMap<String, List<com.nisredvoznje.app.data.StopRoute>>() }
    // Lines through the picked stop (for the colour legend) and the one shown alone, if tapped
    var shownRoutes by remember { mutableStateOf<List<Pair<String, Int>>>(emptyList()) }
    val ownOnly = remember { mutableStateOf<String?>(null) }
    var onlyRoute by (onlyRouteState ?: ownOnly)
    // A new stop: back to all lines. Not when the screen picks the line itself (onlyRouteState): clearing it here
    // undid the screen's pick of the first bus, so every route was drawn (3.96.0)
    LaunchedEffect(selectedKey) { if (onlyRouteState == null) onlyRoute = null }
    LaunchedEffect(style, stops, here, recenterTick) {
        val s = style ?: return@LaunchedEffect
        val m = map ?: return@LaunchedEffect
        if (fittedTick != recenterTick) { fitted = false; fittedTick = recenterTick }
        listOf(LAYER_NEAR_LABELS, LAYER_NEAR, LAYER_ALL_LABELS, LAYER_ALL).forEach { id -> s.getLayer(id)?.let { s.removeLayer(it) } }
        listOf(SRC_NEAR, SRC_ALL).forEach { id -> s.getSource(id)?.let { s.removeSource(it) } }
        // All other stops: small and faded; names only when zoomed in
        val nearKeys = stops.map { it.key }.toSet()
        val others = allStops.filter { it.key !in nearKeys }
        if (false && others.isNotEmpty()) { // all city stops: not shown any more (too much on the map)
            val all = others.joinToString(",") { c ->
                val name = c.name.replace("\\", "").replace("\"", "'")
                """{"type":"Feature","properties":{"key":"${c.key}","name":"$name"},"geometry":{"type":"Point","coordinates":[${c.lon},${c.lat}]}}"""
            }
            s.addSource(GeoJsonSource(SRC_ALL, """{"type":"FeatureCollection","features":[$all]}"""))
            s.addLayer(
                CircleLayer(LAYER_ALL, SRC_ALL).withProperties(
                    PropertyFactory.circleRadius(5f),
                    PropertyFactory.circleColor(fadedColor),
                    PropertyFactory.circleOpacity(0.75f),
                    PropertyFactory.circleStrokeColor(ringColor),
                    PropertyFactory.circleStrokeWidth(2f),
                ),
            )
            s.addLayer(
                SymbolLayer(LAYER_ALL_LABELS, SRC_ALL).withProperties(
                    PropertyFactory.textField(Expression.get("name")),
                    PropertyFactory.textFont(arrayOf("Noto Sans Regular")),
                    PropertyFactory.textSize(10f),
                    PropertyFactory.textColor(fadedColor),
                    PropertyFactory.textHaloColor(ringColor),
                    PropertyFactory.textHaloWidth(1.5f),
                    PropertyFactory.textOffset(arrayOf(0f, 1.2f)),
                    PropertyFactory.textAnchor(Property.TEXT_ANCHOR_TOP),
                    PropertyFactory.textOptional(true),
                ).apply { minZoom = 16f },
            )
        }
        // Nearby stops; the closest one in a slightly different color
        val closestKey = stops.firstOrNull()?.key
        val features = stops.joinToString(",") { c ->
            val name = c.name.replace("\\", "").replace("\"", "'")
            """{"type":"Feature","properties":{"key":"${c.key}","name":"$name","closest":${c.key == closestKey}},"geometry":{"type":"Point","coordinates":[${c.lon},${c.lat}]}}"""
        }
        s.addSource(GeoJsonSource(SRC_NEAR, """{"type":"FeatureCollection","features":[$features]}"""))
        s.addLayer(
            CircleLayer(LAYER_NEAR, SRC_NEAR).withProperties(
                PropertyFactory.circleRadius(8f),
                PropertyFactory.circleColor(stopColor),
                PropertyFactory.circleStrokeColor(ringColor),
                PropertyFactory.circleStrokeWidth(3f),
            ),
        )
        s.addLayer(
            SymbolLayer(LAYER_NEAR_LABELS, SRC_NEAR).withProperties(
                PropertyFactory.textField(Expression.get("name")),
                PropertyFactory.textFont(arrayOf("Noto Sans Regular")),
                PropertyFactory.textSize(11f),
                PropertyFactory.textColor(textColor),
                PropertyFactory.textHaloColor(ringColor),
                PropertyFactory.textHaloWidth(1.5f),
                PropertyFactory.textOffset(arrayOf(0f, 1.4f)),
                PropertyFactory.textAnchor(Property.TEXT_ANCHOR_TOP),
                PropertyFactory.textOptional(true),
            ),
        )
        if (here != null) showMyLocation(context, m, s, locColors, follow = false)
        // First time: fit you + the stops
        if (!fitted && stops.isNotEmpty()) {
            fitted = true
            val pts0 = stops.map { LatLng(it.lat, it.lon) } + listOfNotNull(here?.let { LatLng(it.first, it.second) })
            // ~50 m extra around everything
            val pts = pts0.flatMap { p ->
                val dLat = NEAR_MARGIN_M / 111_320.0
                val dLon = NEAR_MARGIN_M / (111_320.0 * cos(Math.toRadians(p.latitude)))
                listOf(LatLng(p.latitude + dLat, p.longitude + dLon), LatLng(p.latitude - dLat, p.longitude - dLon))
            }
            if (pts0.isNotEmpty()) {
                runCatching {
                    // Keep everything between the buttons at the top and the card at the bottom
                    val fit = m.getCameraForLatLngBounds(
                        LatLngBounds.Builder().includes(pts).build(),
                        intArrayOf(
                            (48 * density).toInt(),
                            ((48 + topInsetDp) * density).toInt(),
                            (48 * density).toInt(),
                            ((48 + bottomInset.value) * density).toInt(),
                        ),
                    )
                    if (fit != null) m.easeCamera(CameraUpdateFactory.newCameraPosition(fit), 600)
                }
            }
        }
    }

    // Selected stop: glowing ring, map glides to it
    // The camera glides to a stop once when it is picked, not again each time the drawn lines change
    var glidedTo by remember { mutableStateOf<String?>(null) }
    val fadeRoutes = com.nisredvoznje.app.ui.LocalAnimations.current
    LaunchedEffect(style, selectedKey, stops, onlyRoute, focusLabels, onwardMeters, splitAtStop) {
        val s = style ?: return@LaunchedEffect
        if (selectedKey == null) shownRoutes = emptyList()
        listOf(
            LAYER_ARM_LABELS,
            LAYER_NEAR_SEL, LAYER_NEAR_SEL_GLOW, LAYER_NEAR_ENDS, LAYER_NEAR_ENDS_GLOW,
            LAYER_ROUTE_STOP_LABELS, LAYER_ROUTE_STOPS, LAYER_NEAR_ROUTES, LAYER_NEAR_ROUTES_CASING,
        ).forEach { id -> s.getLayer(id)?.let { s.removeLayer(it) } }
        listOf(SRC_ARM_LABELS, SRC_NEAR_SEL, SRC_NEAR_ROUTES, SRC_NEAR_ENDS, SRC_ROUTE_STOPS).forEach { id -> s.getSource(id)?.let { s.removeSource(it) } }
        val sel = (stops + allStops).firstOrNull { it.key == selectedKey } ?: return@LaunchedEffect
        // Glow + glide first, right away (no waiting for the routes)
        s.addSource(
            GeoJsonSource(
                SRC_NEAR_SEL,
                """{"type":"Feature","properties":{},"geometry":{"type":"Point","coordinates":[${sel.lon},${sel.lat}]}}""",
            ),
        )
        s.addLayerBelow(
            CircleLayer(LAYER_NEAR_SEL_GLOW, SRC_NEAR_SEL).withProperties(
                PropertyFactory.circleRadius(24f),
                PropertyFactory.circleColor(stopColor),
                PropertyFactory.circleOpacity(0.35f),
                PropertyFactory.circleBlur(0.9f),
            ),
            LAYER_NEAR,
        )
        s.addLayerAbove(
            CircleLayer(LAYER_NEAR_SEL, SRC_NEAR_SEL).withProperties(
                PropertyFactory.circleRadius(11f),
                // The picked stop: darker shade of the stop color, so it stands out from the rest
                PropertyFactory.circleColor(closestColor),
                PropertyFactory.circleStrokeColor(ringColor),
                PropertyFactory.circleStrokeWidth(3f),
            ),
            LAYER_NEAR,
        )
        if (glidedTo != selectedKey) map?.let { m ->
            glidedTo = selectedKey
            val target = runCatching {
                // Middle of the free space between the top buttons and the bottom card
                val p = m.projection.toScreenLocation(LatLng(sel.lat, sel.lon))
                p.y += ((bottomInset.value - topInsetDp) / 2f) * density
                m.projection.fromScreenLocation(p)
            }.getOrNull() ?: LatLng(sel.lat, sel.lon)
            m.easeCamera(CameraUpdateFactory.newLatLng(target), 500)
        }
        // The bus routes through this stop (same look as the line map), under the stops
        routeCache.getOrPut(sel.key) {
            withContext(Dispatchers.Default) { runCatching { routesFor(sel) }.getOrDefault(emptyList()) }
        }
        if (style !== s) return@LaunchedEffect
        // Each line its own colour, so two lines through the same stop don't look like one
        val colored = routeCache[sel.key].orEmpty().mapIndexed { i, r -> r to ROUTE_PALETTE[i % ROUTE_PALETTE.size].let { c -> if (i == 0) stopColor else c } }
        shownRoutes = colored.map { (r, c) -> r.label to c }
        onRoutes?.invoke(shownRoutes)
        // One line picked: only it. Otherwise the next buses (focusLabels), or every line when none are given
        val visible = colored.filter {
            val only = onlyRoute
            if (only != null) it.first.label == only
            else focusLabels == null || focusLabels.isEmpty() || it.first.label in focusLabels
        }
        val routes = visible.map { it.first.route }
        fun hex(c: Int) = String.format("#%06X", 0xFFFFFF and c)
        // Short arms (no line picked): each route only from this stop onward, a short way, number at its end
        val onward = onwardMeters?.takeIf { onlyRoute == null }
        val arms = if (onward == null) emptyList() else visible.mapNotNull { (r, c) ->
            onwardPart(r.route.segments, sel.lat, sel.lon, onward)?.let { Triple(r.label, c, it) }
        }
        // Picked line split at this stop: ahead (bold), behind (thin grey)
        val split = if (splitAtStop && onlyRoute != null) visible.mapNotNull { (r, c) ->
            splitAt(r.route.segments, sel.lat, sel.lon)?.let { Triple(r, c, it) }
        } else emptyList()
        if (routes.isNotEmpty()) {
            // Picked line (the next bus): its whole route as one plain line, same look from start to end,
            // so nothing hints at a bus coming. Its first (green) and last (red) station are marked.
            val lineFeats = if (split.isNotEmpty()) split.joinToString(",") { (r, c, _) ->
                val segs = r.route.segments.filter { it.size >= 2 }.joinToString(",") { seg ->
                    "[" + seg.joinToString(",") { "[${it[0]},${it[1]}]" } + "]"
                }
                """{"type":"Feature","properties":{"color":"${hex(c)}","off":0,"w":4.5,"cw":8},"geometry":{"type":"MultiLineString","coordinates":[$segs]}}"""
            } else if (onward != null) arms.withIndex().joinToString(",") { (n, a) ->
                val (_, c, pts) = a
                val off = (n - (arms.size - 1) / 2f) * 5f
                val coords = pts.joinToString(",") { "[${it[0]},${it[1]}]" }
                """{"type":"Feature","properties":{"color":"${hex(c)}","off":$off,"w":4.5,"cw":8},"geometry":{"type":"LineString","coordinates":[$coords]}}"""
            } else visible.withIndex().joinToString(",") { (n, rc) ->
                val (r, c) = rc
                // Next to each other where they share a street (2 and 4)
                val off = (n - (visible.size - 1) / 2f) * 5f
                val segs = r.route.segments.filter { it.size >= 2 }.joinToString(",") { seg ->
                    "[" + seg.joinToString(",") { "[${it[0]},${it[1]}]" } + "]"
                }
                """{"type":"Feature","properties":{"color":"${hex(c)}","off":$off,"w":4.5,"cw":8},"geometry":{"type":"MultiLineString","coordinates":[$segs]}}"""
            }
            s.addSource(GeoJsonSource(SRC_NEAR_ROUTES, """{"type":"FeatureCollection","features":[$lineFeats]}"""))
            val lineAlpha = 0.95f
            s.addLayerBelow(
                LineLayer(LAYER_NEAR_ROUTES_CASING, SRC_NEAR_ROUTES).withProperties(
                    PropertyFactory.lineColor(ringColor),
                    PropertyFactory.lineOpacity(if (split.isNotEmpty() && fadeRoutes) 0f else 1f),
                    PropertyFactory.lineWidth(Expression.get("cw")),
                    PropertyFactory.lineOffset(Expression.get("off")),
                    PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                    PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
                ),
                LAYER_NEAR,
            )
            s.addLayerBelow(
                LineLayer(LAYER_NEAR_ROUTES, SRC_NEAR_ROUTES).withProperties(
                    PropertyFactory.lineColor(Expression.toColor(Expression.get("color"))),
                    PropertyFactory.lineWidth(Expression.get("w")),
                    PropertyFactory.lineOffset(Expression.get("off")),
                    PropertyFactory.lineOpacity(if (split.isNotEmpty() && fadeRoutes) 0f else lineAlpha),
                    PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                    PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
                ),
                LAYER_NEAR,
            )
            // Short arms: the line number at the end of each, on a pill in the line's colour.
            // Split: one tag at the end of the picked line ("9 · kraj")
            val tags = if (split.isNotEmpty()) emptyList() else arms.map { (label, c, pts) -> Triple(label, c, pts) }
            if ((onward != null || split.isNotEmpty()) && tags.isNotEmpty()) {
                val labelFeats = tags.joinToString(",") { (label, c, pts) ->
                    val end = pts.last()
                    """{"type":"Feature","properties":{"label":"${label.replace("\"", "")}","color":"${hex(c)}"},"geometry":{"type":"Point","coordinates":[${end[0]},${end[1]}]}}"""
                }
                s.addSource(GeoJsonSource(SRC_ARM_LABELS, """{"type":"FeatureCollection","features":[$labelFeats]}"""))
                s.addLayerAbove(
                    SymbolLayer(LAYER_ARM_LABELS, SRC_ARM_LABELS).withProperties(
                        PropertyFactory.textField(Expression.get("label")),
                        PropertyFactory.textFont(arrayOf("Noto Sans Bold")),
                        PropertyFactory.textSize(13f),
                        PropertyFactory.textColor(ringColor),
                        PropertyFactory.textHaloColor(Expression.toColor(Expression.get("color"))),
                        PropertyFactory.textHaloWidth(4f),
                        PropertyFactory.textAllowOverlap(false),
                        PropertyFactory.textPadding(2f),
                    ),
                    LAYER_NEAR,
                )
            }
            // Split: the new bus's route fades in (it changes by itself when a bus leaves, or when you tap a row)
            if (split.isNotEmpty() && fadeRoutes) {
                val lines = listOfNotNull(s.getLayer(LAYER_NEAR_ROUTES), s.getLayer(LAYER_NEAR_ROUTES_CASING))
                for (k in 1..12) {
                    val a = k / 12f * lineAlpha
                    if (!s.isFullyLoaded) break
                    runCatching { lines.forEach { it.setProperties(PropertyFactory.lineOpacity(a)) } }
                    kotlinx.coroutines.delay(28)
                }
                if (s.isFullyLoaded) runCatching { lines.forEach { it.setProperties(PropertyFactory.lineOpacity(lineAlpha)) } }
            }
            // Split: every time the line changes, keep the picked station in the middle of the free map space
            // and zoom so the line around it fits (each route point is mirrored around the station, so the
            // area to fit is centred on it). Not too far out: the station stays the focus.
            if (split.isNotEmpty()) map?.let { m ->
                val next = split.flatMap { (r, _, _) -> r.route.segments.flatten() }
                    .flatMap { listOf(LatLng(it[1], it[0]), LatLng(2 * sel.lat - it[1], 2 * sel.lon - it[0])) } +
                    LatLng(sel.lat, sel.lon)
                runCatching {
                    if (next.size >= 2) {
                        m.getCameraForLatLngBounds(
                            LatLngBounds.Builder().includes(next).build(),
                            intArrayOf(
                                (40 * density).toInt(), ((40 + topInsetDp) * density).toInt(),
                                (40 * density).toInt(), ((40 + bottomInset.value) * density).toInt(),
                            ),
                        )?.let { fit ->
                            val zoom = fit.zoom.coerceIn(13.0, 16.5)
                            // Station in the middle of the space between the top buttons and the bottom list:
                            // move the map centre down by half the difference (degrees per dp at this zoom)
                            val degPerDp = 360.0 / (512.0 * Math.pow(2.0, zoom)) * Math.cos(Math.toRadians(sel.lat))
                            val shiftDp = (bottomInset.value - topInsetDp) / 2.0
                            m.easeCamera(
                                CameraUpdateFactory.newCameraPosition(
                                    CameraPosition.Builder().target(LatLng(sel.lat - shiftDp * degPerDp, sel.lon)).zoom(zoom).build(),
                                ),
                                600,
                            )
                        }
                    }
                }
            }
            // The stops along those routes (only while a stop is picked; not with short arms)
            val nearKeys = stops.map { it.key }.toSet()
            val routeStops = when {
                split.isNotEmpty() -> emptyList()
                onward != null -> emptyList()
                else -> routes.flatMap { it.stops }
            }
                .filter { it.lat != null && it.lon != null }
                .distinctBy { "%.5f,%.5f".format(java.util.Locale.ROOT, it.lat, it.lon) }
                .filter { "%.5f,%.5f".format(java.util.Locale.ROOT, it.lat, it.lon) !in nearKeys }
            if (routeStops.isNotEmpty()) {
                val feats = routeStops.joinToString(",") { st ->
                    val name = st.name.replace("\\", "").replace("\"", "'")
                    val key = "%.5f,%.5f".format(java.util.Locale.ROOT, st.lat, st.lon)
                    """{"type":"Feature","properties":{"name":"$name","key":"$key"},"geometry":{"type":"Point","coordinates":[${st.lon},${st.lat}]}}"""
                }
                s.addSource(GeoJsonSource(SRC_ROUTE_STOPS, """{"type":"FeatureCollection","features":[$feats]}"""))
                s.addLayerBelow(
                    CircleLayer(LAYER_ROUTE_STOPS, SRC_ROUTE_STOPS).withProperties(
                        PropertyFactory.circleRadius(5f),
                        PropertyFactory.circleColor(ringColor),
                        PropertyFactory.circleStrokeColor(stopColor),
                        PropertyFactory.circleStrokeWidth(2.5f),
                    ),
                    LAYER_NEAR,
                )
                s.addLayerBelow(
                    SymbolLayer(LAYER_ROUTE_STOP_LABELS, SRC_ROUTE_STOPS).withProperties(
                        PropertyFactory.textField(Expression.get("name")),
                        PropertyFactory.textFont(arrayOf("Noto Sans Regular")),
                        PropertyFactory.textSize(10f),
                        PropertyFactory.textColor(fadedColor),
                        PropertyFactory.textHaloColor(ringColor),
                        PropertyFactory.textHaloWidth(1.5f),
                        PropertyFactory.textOffset(arrayOf(0f, 1.1f)),
                        PropertyFactory.textAnchor(Property.TEXT_ANCHOR_TOP),
                        PropertyFactory.textOptional(true),
                    ).apply { minZoom = 15f },
                    LAYER_NEAR,
                )
            }
            // First (green, glowing) and last (red) station of each route (not with short arms)
            val ends = (if (onward != null) emptyList() else routes).flatMap { r ->
                val withPos = r.stops.filter { it.lat != null && it.lon != null }
                val first = withPos.firstOrNull()
                val last = withPos.lastOrNull()
                val loop = first != null && last != null && first.lat == last.lat && first.lon == last.lon
                listOfNotNull(
                    first?.let { Triple(it, "start", 0) },
                    last?.takeIf { !loop }?.let { Triple(it, "end", 0) },
                )
            }.joinToString(",") { (st, kind, _) ->
                """{"type":"Feature","properties":{"kind":"$kind"},"geometry":{"type":"Point","coordinates":[${st.lon},${st.lat}]}}"""
            }
            if (ends.isNotEmpty()) {
                s.addSource(GeoJsonSource(SRC_NEAR_ENDS, """{"type":"FeatureCollection","features":[$ends]}"""))
                val endsColor = Expression.match(
                    Expression.get("kind"),
                    Expression.literal("start"), Expression.color(startColor),
                    Expression.color(endColor),
                )
                s.addLayerAbove(
                    CircleLayer(LAYER_NEAR_ENDS_GLOW, SRC_NEAR_ENDS).withProperties(
                        PropertyFactory.circleRadius(Expression.match(Expression.get("kind"), Expression.literal("start"), Expression.literal(20f), Expression.literal(0f))),
                        PropertyFactory.circleColor(endsColor),
                        PropertyFactory.circleOpacity(0.35f),
                        PropertyFactory.circleBlur(0.9f),
                    ),
                    LAYER_NEAR,
                )
                s.addLayerAbove(
                    CircleLayer(LAYER_NEAR_ENDS, SRC_NEAR_ENDS).withProperties(
                        // Start: filled dot; end: a ring in the end color (shape differs too, for color-blind eyes)
                        PropertyFactory.circleRadius(Expression.match(Expression.get("kind"), Expression.literal("start"), Expression.literal(10f), Expression.literal(8f))),
                        PropertyFactory.circleColor(
                            Expression.match(Expression.get("kind"), Expression.literal("start"), Expression.color(startColor), Expression.color(ringColor)),
                        ),
                        PropertyFactory.circleStrokeColor(
                            Expression.match(Expression.get("kind"), Expression.literal("start"), Expression.color(ringColor), Expression.color(endColor)),
                        ),
                        PropertyFactory.circleStrokeWidth(
                            Expression.match(Expression.get("kind"), Expression.literal("start"), Expression.literal(3f), Expression.literal(5f)),
                        ),
                    ),
                    LAYER_NEAR_ENDS_GLOW,
                )
            }
        }
    }

    // Draw the path (only the last 500 m or less): a new one grows and the camera shows it;
    // while you walk only its line is updated
    var nearRevealed by remember { mutableIntStateOf(-1) }
    LaunchedEffect(style, live.shown) {
        val s = style ?: return@LaunchedEffect
        val w = live.shown
        val src = s.getSourceAs<GeoJsonSource>(SRC_NEAR_WALK)
        if (w != null && src != null && live.version == nearRevealed) {
            src.setGeoJson(walkLineJson(w.points))
            return@LaunchedEffect
        }
        s.getLayer(LAYER_NEAR_WALK)?.let { s.removeLayer(it) }
        s.getSource(SRC_NEAR_WALK)?.let { s.removeSource(it) }
        if (w == null) return@LaunchedEffect
        val firstTime = live.version != nearRevealed
        nearRevealed = live.version
        val coords = w.points.joinToString(",") { "[${it[0]},${it[1]}]" }
        s.addSource(
            GeoJsonSource(
                SRC_NEAR_WALK,
                """{"type":"Feature","properties":{},"geometry":{"type":"LineString","coordinates":[$coords]}}""",
            ),
        )
        val line = LineLayer(LAYER_NEAR_WALK, SRC_NEAR_WALK).withProperties(
            PropertyFactory.lineColor(selColor),
            PropertyFactory.lineWidth(5f),
            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
            PropertyFactory.lineDasharray(arrayOf(0f, 2f)),
        )
        if (s.getLayer(LAYER_NEAR) != null) s.addLayerBelow(line, LAYER_NEAR) else s.addLayer(line)
        if (!firstTime) return@LaunchedEffect // e.g. light/dark switch: no animation or camera move
        animateNearWalk(s, w)
        // Show you, the path and the stop together — but zoom out only a little (easy on the eyes)
        val m = map
        val pts = w.points.map { LatLng(it[1], it[0]) }
        if (m != null && pts.size >= 2) {
            runCatching {
                val fit = m.getCameraForLatLngBounds(
                    LatLngBounds.Builder().includes(pts).build(),
                    intArrayOf(
                        (40 * density).toInt(),
                        ((40 + topInsetDp) * density).toInt(),
                        (40 * density).toInt(),
                        ((56 + bottomInset.value) * density).toInt(),
                    ),
                )
                if (fit != null) {
                    // Station screen: the whole path from you to the stop. Nearby: only small zoom changes.
                    val zoom = if (bottomInset > 0.dp) fit.zoom.coerceAtMost(17.0)
                        else fit.zoom.coerceIn(m.cameraPosition.zoom - 0.6, m.cameraPosition.zoom + 0.6)
                    m.easeCamera(
                        CameraUpdateFactory.newCameraPosition(CameraPosition.Builder().target(fit.target).zoom(zoom).build()),
                        700,
                    )
                }
            }
        }
    }

    // The picked bus, roughly where it is now (from the timetable): a dot in the line's colour on its route,
    // with "9 · 4 min" next to it. Moves a little every second toward the stop; gone once it has passed.
    val busColor = shownRoutes.firstOrNull { it.first == onlyRoute }?.second
    LaunchedEffect(style, selectedKey, onlyRoute, busElapsed, busWait, busColor) {
        val s = style ?: return@LaunchedEffect
        if (!s.isFullyLoaded) return@LaunchedEffect // cold start: the map isn't ready yet (next second it is)
        val sel = (stops + allStops).firstOrNull { it.key == selectedKey }
        val route = sel?.let { routeCache[it.key] }?.firstOrNull { it.label == onlyRoute }?.route
        val pos = if (sel != null && route != null && busElapsed != null && busColor != null) busPosition(route, busElapsed, sel.lat, sel.lon) else null
        val src = s.getSource(SRC_BUS) as? GeoJsonSource
        if (pos == null) {
            src?.setGeoJson("""{"type":"FeatureCollection","features":[]}""")
            return@LaunchedEffect
        }
        val col: Int = busColor ?: return@LaunchedEffect
        val tag = "${onlyRoute.orEmpty().replace("\"", "")} · ${busWait ?: 0} $minWord"
        val json = """{"type":"Feature","properties":{"tag":"$tag"},"geometry":{"type":"Point","coordinates":[${pos[0]},${pos[1]}]}}"""
        if (src != null) src.setGeoJson(json) else {
            s.addSource(GeoJsonSource(SRC_BUS, json))
            s.addLayer(
                CircleLayer(LAYER_BUS, SRC_BUS).withProperties(
                    PropertyFactory.circleRadius(9f),
                    PropertyFactory.circleColor(col),
                    PropertyFactory.circleStrokeColor(ringColor),
                    PropertyFactory.circleStrokeWidth(3f),
                ),
            )
            s.addLayer(
                SymbolLayer(LAYER_BUS_TAG, SRC_BUS).withProperties(
                    PropertyFactory.textField(Expression.get("tag")),
                    PropertyFactory.textFont(arrayOf("Noto Sans Bold")),
                    PropertyFactory.textSize(12f),
                    PropertyFactory.textColor(ringColor),
                    PropertyFactory.textHaloColor(col),
                    PropertyFactory.textHaloWidth(4f),
                    PropertyFactory.textOffset(arrayOf(0f, -1.8f)),
                    PropertyFactory.textAllowOverlap(true),
                ),
            )
        }
        (s.getLayer(LAYER_BUS) as? CircleLayer)?.setProperties(PropertyFactory.circleColor(col))
        (s.getLayer(LAYER_BUS_TAG) as? SymbolLayer)?.setProperties(PropertyFactory.textHaloColor(col))
    }

    Box(modifier) {
        // A kept map may still hang in the screen it was in last time: take it out first
        AndroidView(factory = { (mapView.parent as? android.view.ViewGroup)?.removeView(mapView); mapView }, modifier = Modifier.fillMaxSize())
        // The picture from last time, over the map while it draws again (kept map only)
        lastCover?.let { pic ->
            if (coverAlpha > 0f) androidx.compose.foundation.Image(
                pic, null,
                modifier = Modifier.fillMaxSize().graphicsLayer { alpha = coverAlpha },
                contentScale = androidx.compose.ui.layout.ContentScale.FillBounds,
            )
        }
        // Legend: which colour is which line. Tap one to show only that line; tap again for all.
        // One compact panel: the line chips (wrap onto more rows) and, full-screen, the ✕
        if ((chipsOnMap && shownRoutes.size > 1) || onClose != null) {
            Surface(
                shape = RoundedCornerShape(50),
                color = scheme.surfaceContainerHigh.copy(alpha = 0.95f),
                shadowElevation = 4.dp,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .then(if (fullScreen) Modifier.statusBarsPadding() else Modifier)
                    .padding(top = legendTop)
                    .padding(10.dp)
                    .then(if (onClose != null) Modifier.fillMaxWidth() else Modifier),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // One tidy row you can scroll sideways (not a block of chips over the map): sorted by line,
                    // the same label only once; "All" comes first while one line is shown alone
                    val chips = remember(shownRoutes) {
                        shownRoutes.distinctBy { it.first }.sortedWith(
                            compareBy<Pair<String, Int>>({ it.first.takeWhile { c -> c.isDigit() }.toIntOrNull() ?: Int.MAX_VALUE }, { it.first }),
                        )
                    }
                    Row(
                        Modifier
                            .then(if (onClose != null) Modifier.weight(1f) else Modifier.weight(1f, fill = false))
                            .horizontalScroll(rememberScrollState())
                            .padding(start = 8.dp, top = 6.dp, bottom = 6.dp, end = if (onClose != null) 0.dp else 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (chips.size > 1) {
                            androidx.compose.animation.AnimatedVisibility(onlyRoute != null) {
                                Text(
                                    stringResource(R.string.group_all),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = scheme.onPrimary,
                                    modifier = Modifier.clip(RoundedCornerShape(50)).background(scheme.primary)
                                        .clickable { onlyRoute = null }.padding(horizontal = 12.dp, vertical = 6.dp),
                                )
                            }
                            chips.forEach { (label, color) ->
                                val alone = onlyRoute == label
                                val on = onlyRoute == null || alone
                                val bg by androidx.compose.animation.animateColorAsState(
                                    if (alone) androidx.compose.ui.graphics.Color(color) else scheme.surfaceContainerLowest, label = "chipBg",
                                )
                                Row(
                                    Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(bg)
                                        .clickable { onlyRoute = if (alone) null else label }
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    if (!alone) Box(
                                        Modifier.size(10.dp).background(
                                            androidx.compose.ui.graphics.Color(color).copy(alpha = if (on) 1f else 0.3f),
                                            androidx.compose.foundation.shape.CircleShape,
                                        ),
                                    )
                                    if (!alone) Spacer(Modifier.width(6.dp))
                                    Text(
                                        label.replace(" ", ""),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = if (alone) androidx.compose.ui.graphics.Color.White else scheme.onSurface.copy(alpha = if (on) 1f else 0.45f),
                                    )
                                }
                            }
                        }
                    }
                    if (onClose != null) {
                        IconButton(onClick = onClose) {
                            Icon(Icons.Rounded.Close, stringResource(R.string.close))
                        }
                    }
                }
            }
        }
        // Embedded map (Nearby): credit in the bottom right corner. Full-screen maps put it above their card.
        // Bottom left: the picked stop + walking time, and under it the map credit
        // (embedded map, Nearby; full-screen maps put the credit above their card)
        Column(Modifier.align(Alignment.BottomStart).padding(start = 10.dp, end = 10.dp + endInset, top = 10.dp, bottom = 10.dp + if (fullScreen) 0.dp else bottomInset)) {
            if (selectedLabel != null) {
                val w = walk
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = scheme.surfaceContainerHigh.copy(alpha = 0.94f),
                ) {
                    Text(
                        selectedLabel + (w?.let { " · ${ceil(it.seconds / 60.0).toInt().coerceAtLeast(1)} min · ${formatDistance(it.meters)}" }
                            ?: if (live.riding) " · " + stringResource(R.string.riding) else ""),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = scheme.onSurface,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        maxLines = 1,
                    )
                }
                if (!fullScreen) Spacer(Modifier.height(6.dp))
            }
            if (!fullScreen) MapCredit()
        }
    }
}

/** Map data credit (required by OpenStreetMap's licence), the same on every map; tap for details. */
@Composable
fun MapCredit(modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
    Text(
        "© OpenStreetMap · OpenFreeMap · MapLibre",
        style = MaterialTheme.typography.labelSmall,
        fontSize = androidx.compose.ui.unit.TextUnit(9f, androidx.compose.ui.unit.TextUnitType.Sp),
        maxLines = 1,
        color = scheme.onSurface.copy(alpha = 0.75f),
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(scheme.surface.copy(alpha = 0.7f))
            .clickable { uriHandler.openUri("https://www.openstreetmap.org/copyright") }
            .padding(horizontal = 8.dp, vertical = 3.dp),
    )
}

/** 🔍 round button that stretches into a pill-shaped stop search; results drop down under it. */
@Composable
fun StopSearchPill(
    vm: MainViewModel,
    modifier: Modifier = Modifier,
    onPick: (com.nisredvoznje.app.data.StopChoice) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    Column(
        modifier.padding(start = 16.dp, top = 16.dp, end = if (searchOpen) 76.dp else 16.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(50),
            color = scheme.surfaceContainerHigh,
            shadowElevation = if (searchOpen) 6.dp else 0.dp,
            modifier = Modifier.animateContentSize(),
        ) {
            if (!searchOpen) {
                IconButton(onClick = { searchOpen = true }) {
                    Icon(Icons.Rounded.Search, stringResource(R.string.search_stops))
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 2.dp),
                ) {
                    Icon(Icons.Rounded.Search, null, tint = scheme.primary)
                    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
                    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
                    androidx.compose.foundation.text.BasicTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.titleMedium.copy(color = scheme.onSurface, fontWeight = FontWeight.SemiBold),
                        cursorBrush = androidx.compose.ui.graphics.SolidColor(scheme.primary),
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 10.dp, vertical = 12.dp)
                            .focusRequester(focus),
                        decorationBox = { inner ->
                            if (searchQuery.isEmpty()) {
                                Text(stringResource(R.string.search_stops), color = scheme.onSurfaceVariant, style = MaterialTheme.typography.titleMedium)
                            }
                            inner()
                        },
                    )
                    IconButton(onClick = { searchOpen = false; searchQuery = "" }) {
                        Icon(Icons.Rounded.Close, stringResource(R.string.close))
                    }
                }
            }
        }
        val q = searchQuery.searchKey()
        val hits = remember(q) {
            if (q.length < 2) emptyList() else vm.allStops.filter { q in it.name.searchKey() }.take(8)
        }
        if (searchOpen && hits.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = scheme.surfaceContainerHigh,
                shadowElevation = 6.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(vertical = 6.dp)) {
                    hits.forEach { c ->
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    searchOpen = false
                                    searchQuery = ""
                                    onPick(c)
                                }
                                .padding(horizontal = 18.dp, vertical = 10.dp),
                        ) {
                            Text(c.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                c.lines,
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Dots grow from you to the stop. */
private suspend fun animateNearWalk(style: Style, walk: WalkRoute) {
    val pts = walk.points
    if (pts.size < 2) return
    val source = style.getSourceAs<GeoJsonSource>(SRC_NEAR_WALK) ?: return
    for (f in 1..24) {
        val n = (pts.size * (1 - (1 - f / 24.0).let { it * it * it })).toInt().coerceIn(2, pts.size)
        val coords = pts.take(n).joinToString(",") { "[${it[0]},${it[1]}]" }
        source.setGeoJson("""{"type":"Feature","properties":{},"geometry":{"type":"LineString","coordinates":[$coords]}}""")
        delay(16)
    }
}

/** Full-screen map to choose any spot: move the map under the pin, then "Choose this spot". */
@Composable
fun SpotPicker(title: String, start: Pair<Double, Double>?, onPick: (Double, Double) -> Unit, onDismiss: () -> Unit) {
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
    ) {
        val context = LocalContext.current
        val scheme = MaterialTheme.colorScheme
        val dark = scheme.surface.luminance() < 0.5f
        val scope = androidx.compose.runtime.rememberCoroutineScope()
        val lifecycle = LocalLifecycleOwner.current.lifecycle
        // Same color as the screen until the map has drawn (no white flash when it opens)
        val mapLoadColor = MaterialTheme.colorScheme.surface.toArgb()
        val mapView = remember {
            MapLibre.getInstance(context)
            newMapView(context, mapLoadColor)
        }
        var map by remember { mutableStateOf<MapLibreMap?>(null) }
        DisposableEffect(lifecycle) {
            mapView.onStart()
            mapView.onResume()
            val observer = LifecycleEventObserver { _, e ->
                when (e) {
                    Lifecycle.Event.ON_RESUME -> { mapView.onStart(); mapView.onResume() }
                    Lifecycle.Event.ON_PAUSE -> { mapView.onPause(); mapView.onStop() }
                    else -> Unit
                }
            }
            lifecycle.addObserver(observer)
            onDispose {
                lifecycle.removeObserver(observer)
                mapView.onPause()
                mapView.onStop()
                mapView.onDestroy()
            }
        }
        LaunchedEffect(Unit) {
            mapView.getMapAsync { m ->
                m.cameraPosition = CameraPosition.Builder()
                    .target(start?.let { LatLng(it.first, it.second) } ?: NIS_CENTER).zoom(if (start != null) 16.0 else 13.5).build()
                m.uiSettings.isCompassEnabled = false
                m.uiSettings.isRotateGesturesEnabled = false
                m.uiSettings.isTiltGesturesEnabled = false
                m.uiSettings.isLogoEnabled = false
                m.uiSettings.isAttributionEnabled = false
                m.setStyle(com.nisredvoznje.app.data.MapStyleCache.builder(context, dark))
                // Tap: that spot goes under the pin
                m.addOnMapClickListener { p -> m.easeCamera(CameraUpdateFactory.newLatLng(p), 300); true }
                map = m
            }
        }
        fun goToMe() = scope.launch {
            val here = com.nisredvoznje.app.data.Locator.current(context)
            if (here == null) Toast.makeText(context, R.string.trip_no_location, Toast.LENGTH_SHORT).show()
            else map?.easeCamera(CameraUpdateFactory.newLatLngZoom(LatLng(here.latitude, here.longitude), 16.5), 600)
        }
        val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
            if (r.values.any { it }) goToMe()
        }
        Box(Modifier.fillMaxSize().background(scheme.background)) {
            AndroidView(factory = { mapView }, modifier = Modifier.fillMaxSize())
            // The pin's tip is exactly the middle of the map
            Icon(
                Icons.Rounded.Place,
                null,
                tint = scheme.primary,
                modifier = Modifier.align(Alignment.Center).padding(bottom = 52.dp).size(52.dp),
            )
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = scheme.surfaceContainerHigh,
                modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(16.dp),
            ) {
                Column(Modifier.padding(horizontal = 18.dp, vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.spot_hint), style = MaterialTheme.typography.bodySmall)
                }
            }
            Column(
                Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                    Box(Modifier.weight(1f)) { MapCredit() }
                    SmallFloatingActionButton(
                        onClick = {
                            val p = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                            if (p.any { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }) goToMe() else ask.launch(p)
                        },
                        containerColor = scheme.surfaceContainerHigh,
                    ) { Icon(Icons.Rounded.MyLocation, stringResource(R.string.my_location)) }
                }
                androidx.compose.material3.Button(
                    onClick = { map?.cameraPosition?.target?.let { onPick(it.latitude, it.longitude) } },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                ) { Text(stringResource(R.string.spot_choose)) }
                androidx.compose.material3.FilledTonalButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.cancel))
                }
            }
        }
    }
}

/** A map tap, passed on to the screen that shows the map now. */
class ClickRef {
    var f: (LatLng) -> Boolean = { false }
    var listening = false
}

/**
 * The U blizini map, kept for the whole time the app is open, so switching back to that tab shows it at once
 * instead of loading the map style and tiles again (it was black for about half a second each time).
 */
class KeptMap {
    var view: MapView? = null
    var map: MapLibreMap? = null
    var style: Style? = null
    var dark: Boolean? = null
    var click: ClickRef? = null
    /** A picture of the map as you last saw it (light/dark in [frameDark]): shown at once when you come back,
     *  because Android drops the map's own picture while it's off screen and it redraws from black. */
    var frame: android.graphics.Bitmap? = null
    var frameDark: Boolean? = null
    /** Called when the map is idle again (a new screen sets it: hides its picture). */
    var onIdle: () -> Unit = {}
    var listening = false
    fun destroy() {
        runCatching { view?.onDestroy() }
        view = null; map = null; style = null; dark = null; click = null; frame = null; onIdle = {}; listening = false
    }
}

/** The app's [KeptMap] (null = don't keep; e.g. widgets and previews). */
val LocalKeptMap = androidx.compose.runtime.staticCompositionLocalOf<KeptMap?> { null }

/** A map that shows [loadColor] (the screen's color) instead of white until its first picture is drawn. */
private fun newMapView(context: Context, loadColor: Int): MapView {
    val options = org.maplibre.android.maps.MapLibreMapOptions.createFromAttributes(context)
        .foregroundLoadColor(loadColor)
    return MapView(context, options).apply {
        setBackgroundColor(loadColor)
        onCreate(null)
        // Light mode (older phones): at most 30 pictures a second while the map moves
        if (com.nisredvoznje.app.data.LightMode.isOn(context)) setMaximumFps(30)
    }
}

/**
 * The lines through a stop as chips, in the order their buses come ([order], soonest first).
 * Folded: the first [folded] lines and "+N"; "+N" opens all of them in place, "Less" folds them back.
 * Tap a chip: only that line's route on the map; tap it again to go back to the next buses.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun LineChipsRow(
    routes: List<Pair<String, Int>>, order: List<String>, only: String?, onOnly: (String?) -> Unit,
    modifier: Modifier = Modifier, folded: Int = 4,
) {
    val scheme = MaterialTheme.colorScheme
    val chips = remember(routes, order) {
        val byNumber = routes.distinctBy { it.first }.sortedWith(
            compareBy<Pair<String, Int>>({ it.first.takeWhile { c -> c.isDigit() }.toIntOrNull() ?: Int.MAX_VALUE }, { it.first }),
        )
        // Soonest bus first; lines without a bus soon keep their number order at the end
        val rank = order.withIndex().associate { (i, l) -> l to i }
        byNumber.sortedBy { rank[it.first] ?: Int.MAX_VALUE }
    }
    if (chips.size < 2) return
    var open by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    // A picked line that is folded away still shows
    val shown = if (open || chips.size <= folded + 1) chips
        else chips.take(folded) + chips.drop(folded).filter { it.first == only }
    val hidden = chips.size - shown.size
    androidx.compose.foundation.layout.FlowRow(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        shown.forEach { (label, color) ->
            val alone = only == label
            val on = only == null || alone
            val bg by androidx.compose.animation.animateColorAsState(
                if (alone) androidx.compose.ui.graphics.Color(color) else scheme.surfaceContainerHighest, label = "chipBg",
            )
            Row(
                Modifier.clip(RoundedCornerShape(50)).background(bg)
                    .clickable { onOnly(if (alone) null else label) }
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (!alone) {
                    Box(
                        Modifier.size(10.dp).background(
                            androidx.compose.ui.graphics.Color(color).copy(alpha = if (on) 1f else 0.3f),
                            androidx.compose.foundation.shape.CircleShape,
                        ),
                    )
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    label.replace(" ", ""),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (alone) androidx.compose.ui.graphics.Color.White else scheme.onSurface.copy(alpha = if (on) 1f else 0.45f),
                )
            }
        }
        if (hidden > 0 || open) Text(
            if (open) stringResource(R.string.chips_less) else stringResource(R.string.chips_more, hidden),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = scheme.onSecondaryContainer,
            modifier = Modifier.clip(RoundedCornerShape(50)).background(scheme.secondaryContainer)
                .clickable { open = !open }.padding(horizontal = 12.dp, vertical = 7.dp),
        )
    }
}

private const val SRC_ARM_LABELS = "arm-labels"
private const val LAYER_ARM_LABELS = "arm-labels-layer"

/**
 * The part of a route from the point nearest the stop onward, [metres] long ([lon, lat] points).
 * The route's segments are joined in order; null if the stop isn't near the route.
 */
internal fun onwardPart(segments: List<List<List<Double>>>, lat: Double, lon: Double, metres: Double): List<List<Double>>? {
    val pts = segments.flatten().filter { it.size >= 2 }
    if (pts.size < 2) return null
    fun dist(aLat: Double, aLon: Double, bLat: Double, bLon: Double): Double {
        val r = 6_371_000.0
        val dLat = Math.toRadians(bLat - aLat)
        val dLon = Math.toRadians(bLon - aLon)
        val h = kotlin.math.sin(dLat / 2).let { it * it } +
            kotlin.math.cos(Math.toRadians(aLat)) * kotlin.math.cos(Math.toRadians(bLat)) * kotlin.math.sin(dLon / 2).let { it * it }
        return 2 * r * kotlin.math.asin(kotlin.math.sqrt(h.coerceIn(0.0, 1.0)))
    }
    val start = pts.indices.minByOrNull { dist(lat, lon, pts[it][1], pts[it][0]) } ?: return null
    if (dist(lat, lon, pts[start][1], pts[start][0]) > 150) return null
    val out = mutableListOf(pts[start])
    var left = metres
    var i = start
    while (i + 1 < pts.size && left > 0) {
        val a = pts[i]
        val b = pts[i + 1]
        val d = dist(a[1], a[0], b[1], b[0])
        if (d >= left && d > 0) {
            val f = left / d
            out += listOf(a[0] + (b[0] - a[0]) * f, a[1] + (b[1] - a[1]) * f)
            left = 0.0
        } else {
            out += b
            left -= d
        }
        i++
    }
    return out.takeIf { it.size >= 2 }
}

/**
 * A route split where it passes the stop: (the part before it, the part from it to the end), as [lon, lat] points.
 * null if the stop isn't on the route (more than 150 m away).
 */
internal fun splitAt(segments: List<List<List<Double>>>, lat: Double, lon: Double): Pair<List<List<Double>>, List<List<Double>>>? {
    val pts = segments.flatten().filter { it.size >= 2 }
    if (pts.size < 2) return null
    val i = nearestIndex(pts, lat, lon) ?: return null
    return pts.subList(0, i + 1) to pts.subList(i, pts.size)
}

/** The route's stops that come after the start of [ahead] (the stops still to come), in order. */
internal fun stopsAhead(route: com.nisredvoznje.app.data.OsmRoute, ahead: List<List<Double>>): List<com.nisredvoznje.app.data.Stop> {
    if (ahead.size < 2) return emptyList()
    return route.stops.filter { st ->
        val la = st.lat ?: return@filter false
        val lo = st.lon ?: return@filter false
        val i = nearestIndex(ahead, la, lo, maxMetres = 60.0) ?: return@filter false
        i > 0
    }
}

private fun nearestIndex(pts: List<List<Double>>, lat: Double, lon: Double, maxMetres: Double = 150.0): Int? {
    fun dist(aLat: Double, aLon: Double, bLat: Double, bLon: Double): Double {
        val dLat = Math.toRadians(bLat - aLat)
        val dLon = Math.toRadians(bLon - aLon) * kotlin.math.cos(Math.toRadians((aLat + bLat) / 2))
        return 6_371_000.0 * kotlin.math.sqrt(dLat * dLat + dLon * dLon)
    }
    val i = pts.indices.minByOrNull { dist(lat, lon, pts[it][1], pts[it][0]) } ?: return null
    return i.takeIf { dist(lat, lon, pts[i][1], pts[i][0]) <= maxMetres }
}

private const val SRC_BUS = "picked-bus"
private const val LAYER_BUS = "picked-bus-dot"
private const val LAYER_BUS_TAG = "picked-bus-tag"

/**
 * Where a bus about is on [route], [elapsed] minutes after it left the first stop: between the two stops whose
 * timetable minutes it is between, part way along the road. Before it leaves: at the first stop.
 * null once it is past this stop ([lat], [lon]) or when the route has no times. [lon, lat].
 */
internal fun busPosition(route: com.nisredvoznje.app.data.OsmRoute, elapsed: Double, lat: Double, lon: Double): List<Double>? {
    val pts = route.segments.flatten().filter { it.size >= 2 }
    if (pts.size < 2) return null
    val timed = route.stops.filter { it.lat != null && it.lon != null && it.offset != null }
    if (timed.size < 2) return null
    val here = nearestIndex(pts, lat, lon) ?: return null
    fun idx(st: com.nisredvoznje.app.data.Stop) = nearestIndex(pts, st.lat!!, st.lon!!, maxMetres = 200.0)
    if (elapsed <= 0) return idx(timed.first())?.let { pts[it] }
    for (k in 0 until timed.size - 1) {
        val a = timed[k]
        val b = timed[k + 1]
        val ta = a.offset!!.toDouble()
        val tb = b.offset!!.toDouble()
        if (elapsed < ta || elapsed > tb) continue
        val ia = idx(a) ?: return null
        val ib = idx(b) ?: return null
        if (ia >= here) return null // already at or past this stop
        val f = if (tb > ta) (elapsed - ta) / (tb - ta) else 0.0
        // Walk along the road between the two stops by distance
        val seg = pts.subList(ia, maxOf(ib, ia + 1) + 1)
        fun d(p: List<Double>, q: List<Double>): Double {
            val dx = (q[0] - p[0]) * kotlin.math.cos(Math.toRadians(p[1]))
            val dy = q[1] - p[1]
            return kotlin.math.sqrt(dx * dx + dy * dy)
        }
        val total = seg.zipWithNext().sumOf { (p, q) -> d(p, q) }
        var left = total * f
        for ((p, q) in seg.zipWithNext()) {
            val len = d(p, q)
            if (len >= left && len > 0) {
                val t = left / len
                return listOf(p[0] + (q[0] - p[0]) * t, p[1] + (q[1] - p[1]) * t)
            }
            left -= len
        }
        return seg.last()
    }
    return null
}
