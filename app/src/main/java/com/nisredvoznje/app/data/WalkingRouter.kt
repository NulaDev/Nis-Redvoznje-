package com.nisredvoznje.app.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** Walking path to a stop. [points] are [lon, lat]. [exact] = false means a straight-line estimate. */
data class WalkRoute(
    val points: List<List<Double>>,
    val meters: Double,
    val seconds: Double,
    val exact: Boolean,
)

/**
 * Shortest walking path using the free FOSSGIS OSRM server (OpenStreetMap data, foot profile).
 * No API key. Called when a stop is picked, and again if you walk away from the path.
 * Falls back to a straight line when offline.
 */
class WalkingRouter(private val client: OkHttpClient) {

    companion object {
        private const val BASE = "https://routing.openstreetmap.de/routed-foot/route/v1/foot"
        /** ~4.7 km/h */
        const val WALK_SPEED_MPS = 1.3
    }

    fun route(fromLat: Double, fromLon: Double, toLat: Double, toLon: Double): WalkRoute =
        try {
            // Shortest path ON FOOT (footways, crossings, pedestrian streets, stairs), never a car route
            query("$BASE/$fromLon,$fromLat;$toLon,$toLat").toWalk(fromLat, fromLon, toLat, toLon)
        } catch (e: Exception) {
            val m = distanceMeters(fromLat, fromLon, toLat, toLon)
            WalkRoute(listOf(listOf(fromLon, fromLat), listOf(toLon, toLat)), m, m / WALK_SPEED_MPS, exact = false)
        }

    private class Raw(val coords: List<List<Double>>, val meters: Double) {
        fun toWalk(fromLat: Double, fromLon: Double, toLat: Double, toLon: Double): WalkRoute {
            // Connect the exact start/end points (the router snaps to the nearest path).
            val points = listOf(listOf(fromLon, fromLat)) + coords + listOf(listOf(toLon, toLat))
            // Use our own walking speed so times are consistent with the fallback.
            return WalkRoute(points, meters, meters / WALK_SPEED_MPS, exact = true)
        }
    }

    private fun query(base: String): Raw {
        val url = "$base?overview=full&geometries=geojson&alternatives=false"
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "NisRedvoznje/1.9 (Android; unofficial timetable app)")
            .build()
        val body = client.newCall(request).execute().use { r ->
            if (!r.isSuccessful) throw IOException("Routing HTTP ${r.code}")
            r.body?.string() ?: throw IOException("Empty routing response")
        }
        val root = Json.parseToJsonElement(body).jsonObject
        val route = root["routes"]?.jsonArray?.firstOrNull()?.jsonObject ?: throw IOException("No route")
        val coords = route["geometry"]?.jsonObject?.get("coordinates")?.jsonArray
            ?.mapNotNull { p ->
                val a = p.jsonArray
                val lon = a.getOrNull(0)?.jsonPrimitive?.doubleOrNull
                val lat = a.getOrNull(1)?.jsonPrimitive?.doubleOrNull
                if (lon != null && lat != null) listOf(lon, lat) else null
            }.orEmpty()
        if (coords.size < 2) throw IOException("Empty route geometry")
        val meters = route["distance"]?.jsonPrimitive?.doubleOrNull ?: 0.0
        return Raw(coords, meters)
    }

    private fun distanceMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6_371_000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2) + cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
        return 2 * r * asin(sqrt(a))
    }
}
