package com.nisredvoznje.app.data

import android.content.Context
import kotlinx.serialization.json.Json

/** The bundled routes, read once for the whole app (screens, widgets, alerts). */
object GtfsData {
    private val json = Json { ignoreUnknownKeys = true }

    @Volatile
    private var loaded: Map<String, List<OsmRoute>>? = null

    /** Suburban lines with a bundled route (built by tools/build_suburban.py). */
    @Volatile
    private var suburban: Set<String> = emptySet()

    private fun read(context: Context, file: String): Map<String, List<OsmRoute>> = runCatching {
        context.applicationContext.assets.open(file).bufferedReader().use {
            json.decodeFromString(GtfsRouteBundle.serializer(), it.readText()).lines
        }
    }.getOrDefault(emptyMap())

    fun get(context: Context): Map<String, List<OsmRoute>> = loaded ?: synchronized(this) {
        loaded ?: run {
            val city = read(context, "gtfs_routes.json")
            val more = read(context, "suburban_routes.json").filterKeys { it !in city }
            suburban = more.keys
            (city + more).also { if (city.isNotEmpty()) loaded = it }
        }
    }

    fun key(number: String) = number.replace(" ", "").uppercase()

    /** Has a bundled route: every city line, and suburban lines in the data. */
    fun mapped(line: BusLine) = line.group != LineGroup.SUBURBAN || key(line.number) in suburban
}
