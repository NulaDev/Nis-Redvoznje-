package com.nisredvoznje.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.nisredvoznje.app.data.Arrival
import com.nisredvoznje.app.data.FavoriteStop
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Bus times for [stop], kept smooth: the first time they are worked out right away (no empty flash),
 * every later refresh (each minute, new timetable) runs off the main thread while the old times stay on screen.
 */
@Composable
fun rememberArrivals(vm: MainViewModel, stop: FavoriteStop, now: Int, data: Any?): List<Arrival> {
    var shown by remember(stop.key) { mutableStateOf(vm.lastArrivals(stop, now) ?: vm.scheduledArrivals(stop, now)) }
    LaunchedEffect(stop.key, now, data) { shown = vm.arrivalsInBackground(stop, now) }
    return shown
}

/** The same idea for any list: [compute] runs on the main thread only the very first time. */
@Composable
fun <T> rememberArrivals(key: Any?, refresh: Any?, compute: () -> T): T {
    var shown by remember(key) { mutableStateOf(compute()) }
    val first = remember(key) { booleanArrayOf(true) }
    LaunchedEffect(key, refresh) {
        if (first[0]) { first[0] = false; return@LaunchedEffect } // just worked out above
        shown = withContext(Dispatchers.Default) { compute() }
    }
    return shown
}

/**
 * Like [rememberArrivals] for any value, but it is NEVER worked out on the main thread: [cached] (times worked out
 * earlier, or null) shows at once, [compute] runs in the background and replaces it. Null = nothing yet.
 * For things that change when you tap (a new stop picked), so the tap itself never stutters.
 */
@Composable
fun <T> rememberArrivalsAsync(key: Any?, refresh: Any?, cached: () -> T?, compute: () -> T): T? {
    var shown by remember(key) { mutableStateOf(cached()) }
    LaunchedEffect(key, refresh) { shown = withContext(Dispatchers.Default) { compute() } }
    return shown
}
