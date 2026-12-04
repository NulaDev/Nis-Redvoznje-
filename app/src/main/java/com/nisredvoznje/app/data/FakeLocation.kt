package com.nisredvoznje.app.data

import android.content.Context
import android.location.Location

/** Master testing: pretend to stand at a chosen spot (walk alerts, walking path, Nearby) without going there. */
object FakeLocation {
    private const val FILE = "debug"
    private const val KEY = "fake_location"

    @Volatile var point: Pair<Double, Double>? = null
        private set

    fun load(context: Context) {
        point = context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY, null)?.let(::parse)
    }

    fun set(context: Context, p: Pair<Double, Double>?) {
        point = p
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .putString(KEY, p?.let { "${it.first},${it.second}" }).apply()
    }

    /** "43.3209, 21.8958" → the pair, or null if it isn't a position. */
    fun parse(text: String): Pair<Double, Double>? {
        val parts = text.split(',', ' ', ';').filter { it.isNotBlank() }.mapNotNull { it.trim().toDoubleOrNull() }
        if (parts.size != 2) return null
        val (lat, lon) = parts
        return if (lat in -90.0..90.0 && lon in -180.0..180.0) lat to lon else null
    }

    fun location(): Location? = point?.let { (lat, lon) ->
        Location("fake").apply {
            latitude = lat
            longitude = lon
            accuracy = 5f
            time = System.currentTimeMillis()
            elapsedRealtimeNanos = android.os.SystemClock.elapsedRealtimeNanos()
        }
    }
}
