package com.nisredvoznje.app.data

import android.content.Context
import kotlinx.serialization.json.Json

/** The bundled city routes, read once for the whole app (screens, widgets, alerts). */
object GtfsData {
    private val json = Json { ignoreUnknownKeys = true }

    @Volatile
    private var loaded: Map<String, List<OsmRoute>>? = null

    fun get(context: Context): Map<String, List<OsmRoute>> = loaded ?: synchronized(this) {
        loaded ?: runCatching {
            context.applicationContext.assets.open("gtfs_routes.json").bufferedReader().use {
                json.decodeFromString(GtfsRouteBundle.serializer(), it.readText()).lines
            }
        }.getOrDefault(emptyMap()).also { if (it.isNotEmpty()) loaded = it }
    }
}
