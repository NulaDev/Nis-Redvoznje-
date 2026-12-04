package com.nisredvoznje.app.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Draws a bus route along the real streets (curves, roundabouts) instead of straight lines:
 * a road route through its stops in order, from the free FOSSGIS OSRM server (OpenStreetMap data).
 * This is only for the line on the map, never for walking. Saved on the phone, so it's asked once per route.
 * Any part that makes a strange detour keeps the straight line; offline, the route stays as it was.
 */
object RouteSnapper {
    private const val BASE = "https://routing.openstreetmap.de/routed-car/route/v1/driving"
    private const val VERSION = "v1"
    private val json = Json { ignoreUnknownKeys = true }
    private val shape = ListSerializer(ListSerializer(ListSerializer(Double.serializer())))

    /** [route] with its line following the streets, or null when it can't be done. */
    suspend fun snap(context: Context, route: OsmRoute): OsmRoute? = withContext(Dispatchers.IO) {
        val stops = route.stops.mapNotNull { s -> if (s.lat != null && s.lon != null) s.lat to s.lon else null }
            .fold(mutableListOf<Pair<Double, Double>>()) { acc, p -> if (acc.lastOrNull() != p) acc.add(p); acc }
        if (stops.size < 2 || stops.size > 90) return@withContext null
        val file = File(context.filesDir, "route_shapes/${key(stops)}.json")
        val cached = runCatching { json.decodeFromString(shape, file.readText()) }.getOrNull()
        val segs = cached ?: runCatching { ask(stops) }.getOrNull()?.also { s ->
            runCatching { file.parentFile?.mkdirs(); file.writeText(json.encodeToString(shape, s)) }
        }
        segs?.let { route.copy(segments = it) }
    }

    private fun key(stops: List<Pair<Double, Double>>): String {
        val text = VERSION + stops.joinToString(";") { "%.6f,%.6f".format(java.util.Locale.ROOT, it.first, it.second) }
        return MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).take(12).joinToString("") { "%02x".format(it) }
    }

    /** One street path per stop-to-stop leg, joined into one line. */
    private fun ask(stops: List<Pair<Double, Double>>): List<List<List<Double>>> {
        val coords = stops.joinToString(";") { "${it.second},${it.first}" }
        // curb: reach each stop on its own side of the street; no U-turns at stops
        val url = "$BASE/$coords?overview=false&steps=true&geometries=geojson&continue_straight=true" +
            "&approaches=" + stops.joinToString(";") { "curb" }
        val request = Request.Builder().url(url)
            .header("User-Agent", "NisRedvoznje (Android; unofficial timetable app)").build()
        val body = Http.client.newCall(request).execute().use { r ->
            if (!r.isSuccessful) throw IOException("Routing HTTP ${r.code}")
            r.body?.string() ?: throw IOException("Empty routing response")
        }
        val legs = json.parseToJsonElement(body).jsonObject["routes"]?.jsonArray?.firstOrNull()?.jsonObject
            ?.get("legs")?.jsonArray ?: throw IOException("No route")
        if (legs.size != stops.size - 1) throw IOException("Wrong number of legs")
        val line = mutableListOf<List<Double>>()
        legs.forEachIndexed { i, el ->
            val leg = el.jsonObject
            val a = stops[i]
            val b = stops[i + 1]
            val straight = metres(a.first, a.second, b.first, b.second)
            val distance = leg["distance"]?.jsonPrimitive?.doubleOrNull ?: Double.MAX_VALUE
            val pts = stepsOf(leg)
            // A loop around the block or a long detour means the street data got it wrong: keep it straight
            val part = if (pts.size >= 2 && distance <= straight * 2.5 + 300) pts
                else listOf(listOf(a.second, a.first), listOf(b.second, b.first))
            part.forEach { p -> if (line.lastOrNull() != p) line.add(p) }
        }
        if (line.size < 2) throw IOException("Empty route")
        return listOf(line)
    }

    private fun stepsOf(leg: JsonObject): List<List<Double>> =
        leg["steps"]?.jsonArray.orEmpty().flatMap { st ->
            st.jsonObject["geometry"]?.jsonObject?.get("coordinates")?.jsonArray.orEmpty().mapNotNull { p ->
                val c = p.jsonArray
                val lon = c.getOrNull(0)?.jsonPrimitive?.doubleOrNull
                val lat = c.getOrNull(1)?.jsonPrimitive?.doubleOrNull
                if (lon != null && lat != null) listOf(lon, lat) else null
            }
        }

    private fun metres(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6_371_000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val h = sin(dLat / 2).pow(2) + cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
        return 2 * r * asin(sqrt(h))
    }
}
