package com.nisredvoznje.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.nisredvoznje.app.data.Http
import com.nisredvoznje.app.data.Locator
import com.nisredvoznje.app.data.RideDetector
import com.nisredvoznje.app.data.WalkGeometry
import com.nisredvoznje.app.data.WalkRoute
import com.nisredvoznje.app.data.WalkingRouter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The walk from where you are now to a stop, kept up to date as you walk. */
data class LiveWalkState(
    /** What's left of the walk, starting where you are (null: not known yet, or you've arrived). */
    val route: WalkRoute? = null,
    val loading: Boolean = false,
    /** No position yet (location off or no fix). */
    val noLocation: Boolean = false,
    /** You're at the stop. */
    val arrived: Boolean = false,
    /** You're moving at vehicle speed: no walking path or walking time. */
    val riding: Boolean = false,
    /** Changes with every newly found path (draw it with the grow animation once). */
    val version: Int = 0,
) {
    /** The path to draw on the map: only the last ≤ 500 m (further away a map line isn't much help). */
    val shown: WalkRoute? get() = route?.takeIf { !arrived && it.meters <= WalkGeometry.MAX_SHOWN_M }
}

/**
 * Follows you to the stop at [target] while the map is on screen:
 * the walked part of the path disappears, a new path is found if you take another street,
 * and the path is gone once you're at the stop. Location stops when the app is in the background.
 */
@Composable
fun rememberLiveWalk(target: Pair<Double, Double>?): LiveWalkState {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val router = remember { WalkingRouter(Http.client) }
    var state by remember { mutableStateOf(LiveWalkState()) }
    // Counts up across stops, so each new path gets its own number
    var versions by remember { mutableIntStateOf(0) }

    LaunchedEffect(target) {
        val detector = RideDetector.shared
        detector.tick(SystemClock.elapsedRealtime())
        state = LiveWalkState(loading = target != null && !detector.riding, riding = target != null && detector.riding)
        val (tLat, tLon) = target ?: return@LaunchedEffect
        val allowed = listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            .any { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }
        if (!allowed) {
            state = LiveWalkState(noLocation = true)
            return@LaunchedEffect
        }
        // No position after a while: say so (keeps listening; the path appears when one arrives)
        launch {
            delay(9_000)
            if (state.loading && state.route == null && !state.arrived && !state.riding) state = state.copy(loading = false, noLocation = true)
        }
        var full: WalkRoute? = null
        var lastFetch = 0L
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            // Standing still sends no new positions: check now and then if the ride is over
            launch {
                while (true) {
                    delay(5_000)
                    if (state.riding && !detector.tick(SystemClock.elapsedRealtime())) {
                        full = null
                        state = LiveWalkState(loading = true, version = versions)
                        // Nothing new to come while you stand: walk from the last known position
                        Locator.current(context)?.let { here ->
                            val r = withContext(Dispatchers.IO) { router.route(here.latitude, here.longitude, tLat, tLon) }
                            // Moved off again meanwhile? Then leave it
                            if (!detector.riding && state.loading) {
                                full = r
                                versions++
                                state = if (WalkGeometry.metres(here.latitude, here.longitude, tLat, tLon) <= WalkGeometry.ARRIVED_M) {
                                    LiveWalkState(arrived = true, version = versions)
                                } else LiveWalkState(route = r, version = versions)
                            }
                        } ?: run { state = LiveWalkState(noLocation = true, version = versions) }
                    }
                }
            }
            // Every position counts for the speed, also while a path is being found
            Locator.updates(context).onEach { detector.onLocation(it) }.conflate().collect { loc ->
                val lat = loc.latitude
                val lon = loc.longitude
                if (detector.riding) {
                    full = null // a new path from where you get off
                    if (!state.riding) state = LiveWalkState(riding = true, version = versions)
                    return@collect
                }
                if (WalkGeometry.metres(lat, lon, tLat, tLon) <= WalkGeometry.ARRIVED_M) {
                    state = state.copy(route = null, arrived = true, loading = false, noLocation = false, riding = false)
                    return@collect
                }
                val f = full
                val p = f?.let { WalkGeometry.progress(it.points, lat, lon) }
                val now = SystemClock.elapsedRealtime()
                // First path, or you left it (another street): find the shortest walk from here.
                // At most every 10 s, so a jumpy GPS doesn't keep asking the server.
                if (f == null || p == null || (p.offPath > WalkGeometry.OFF_PATH_M && now - lastFetch > 10_000)) {
                    lastFetch = now
                    val r = withContext(Dispatchers.IO) { router.route(lat, lon, tLat, tLon) }
                    // Found out meanwhile that you're riding
                    if (detector.riding) {
                        full = null
                        state = LiveWalkState(riding = true, version = versions)
                        return@collect
                    }
                    full = r
                    versions++
                    state = LiveWalkState(route = r, version = versions)
                } else {
                    state = state.copy(
                        route = f.copy(
                            points = p.remaining,
                            meters = p.meters,
                            seconds = p.meters / WalkingRouter.WALK_SPEED_MPS,
                        ),
                        arrived = false,
                        loading = false,
                        noLocation = false,
                        riding = false,
                    )
                }
            }
        }
    }
    return state
}
