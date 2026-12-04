package com.nisredvoznje.app.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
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
 * Draws a bus route along the real streets (curves, roundabouts) instead of straight lines.
 * The stops are "map matched" (FOSSGIS OSRM, OpenStreetMap data): the server finds the most likely road
 * the bus drives through all stops, and each stop dot is moved onto that road. Stop places that are a bit
 * off the road no longer pull the line into side streets or around a block.
 * Only for drawing the line; walking always uses the foot profile. Saved on the phone, asked once per route.
 * Any part that still makes a strange detour keeps the straight line; offline, the route stays as it was.
 */
object RouteSnapper {
    private const val BASE = "https://routing.openstreetmap.de/routed-car/match/v1/driving"
    private const val VERSION = "v2"
    /** How far (m) a stop may be from the road the bus drives on. */
    private const val RADIUS = 50
    private val json = Json { ignoreUnknownKeys = true }

    /** What is saved: the street line, and where each stop of the route sits on it (null = not moved). */
    @Serializable
    private data class Shape(val segments: List<List<List<Double>>>, val stops: List<List<Double>?>)

    /**
     * [route] with its line along the streets and its stop dots on that line, or null when it can't be done.
     * Stops keep their order and count, so index i is the same stop as in [route].
     */
    suspend fun snap(context: Context, route: OsmRoute): OsmRoute? = withContext(Dispatchers.IO) {
        val points = route.stops.mapIndexedNotNull { i, s -> if (s.lat != null && s.lon != null) Triple(i, s.lat, s.lon) else null }
        if (points.size < 2 || points.size > 95) return@withContext null
        val file = File(context.filesDir, "route_shapes/${key(points)}.json")
        val shape = runCatching { json.decodeFromString(Shape.serializer(), file.readText()) }.getOrNull()
            ?.takeIf { it.stops.size == route.stops.size }
            ?: runCatching { ask(route, points) }.getOrNull()?.also { s ->
                runCatching { file.parentFile?.mkdirs(); file.writeText(json.encodeToString(Shape.serializer(), s)) }
            }
            ?: return@withContext null
        route.copy(
            segments = shape.segments,
            stops = route.stops.mapIndexed { i, s ->
                val p = shape.stops.getOrNull(i)
                if (p != null && p.size == 2) s.copy(lat = p[1], lon = p[0]) else s
            },
        )
    }

    private fun key(points: List<Triple<Int, Double, Double>>): String {
        val text = VERSION + points.joinToString(";") { "%.6f,%.6f".format(java.util.Locale.ROOT, it.second, it.third) }
        return MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).take(12).joinToString("") { "%02x".format(it) }
    }

    private class Trace(val matching: Int, val waypoint: Int, val lon: Double, val lat: Double)

    private fun ask(route: OsmRoute, all: List<Triple<Int, Double, Double>>): Shape {
        // The same spot twice in a row (a terminus) is asked once
        val points = all.fold(mutableListOf<Triple<Int, Double, Double>>()) { acc, p ->
            if (acc.lastOrNull()?.let { it.second == p.second && it.third == p.third } != true) acc.add(p); acc
        }
        val coords = points.joinToString(";") { "${it.third},${it.second}" }
        val url = "$BASE/$coords?overview=false&steps=true&geometries=geojson&gaps=ignore&tidy=false" +
            "&radiuses=" + points.joinToString(";") { RADIUS.toString() }
        val request = Request.Builder().url(url)
            .header("User-Agent", "NisRedvoznje (Android; unofficial timetable app)").build()
        val body = Http.client.newCall(request).execute().use { r ->
            if (!r.isSuccessful) throw IOException("Matching HTTP ${r.code}")
            r.body?.string() ?: throw IOException("Empty matching response")
        }
        val root = json.parseToJsonElement(body).jsonObject
        val matchings = root["matchings"]?.jsonArray ?: throw IOException("No matching")
        val traces = root["tracepoints"]?.jsonArray?.map { t ->
            if (t is JsonNull) null else t.jsonObject.let { o ->
                val loc = o["location"]?.jsonArray
                val m = o["matchings_index"]?.jsonPrimitive?.intOrNull
                val w = o["waypoint_index"]?.jsonPrimitive?.intOrNull
                val lon = loc?.getOrNull(0)?.jsonPrimitive?.doubleOrNull
                val lat = loc?.getOrNull(1)?.jsonPrimitive?.doubleOrNull
                if (m != null && w != null && lon != null && lat != null) Trace(m, w, lon, lat) else null
            }
        } ?: throw IOException("No tracepoints")
        if (traces.size != points.size || traces.count { it != null } < 2) throw IOException("Too few stops matched")

        // Where each stop sits: on the road when the server found it close enough
        val shown = points.mapIndexed { i, p ->
            val t = traces[i]
            if (t != null && metres(p.second, p.third, t.lat, t.lon) <= RADIUS + 10) listOf(t.lon, t.lat) else listOf(p.third, p.second)
        }
        val line = mutableListOf<List<Double>>()
        fun add(pts: List<List<Double>>) = pts.forEach { p -> if (line.lastOrNull() != p) line.add(p) }
        for (i in 0 until points.size - 1) {
            val a = traces[i]
            val b = traces[i + 1]
            val straight = listOf(shown[i], shown[i + 1])
            val leg = if (a != null && b != null && a.matching == b.matching && b.waypoint == a.waypoint + 1) {
                matchings.getOrNull(a.matching)?.jsonObject?.get("legs")?.jsonArray?.getOrNull(a.waypoint)?.jsonObject
            } else null
            val pts = leg?.let { stepsOf(it) }.orEmpty()
            val distance = leg?.get("distance")?.jsonPrimitive?.doubleOrNull ?: Double.MAX_VALUE
            val direct = metres(shown[i][1], shown[i][0], shown[i + 1][1], shown[i + 1][0])
            // A loop around the block or a long detour: the street data got it wrong, keep it straight
            add(if (pts.size >= 2 && distance <= direct * 2 + 200) pts else straight)
        }
        if (line.size < 2) throw IOException("Empty route")
        // Back to every stop of the route (also the ones asked once, and stops without a place)
        val byStop = points.mapIndexed { i, p -> p.first to shown[i] }.toMap().toMutableMap()
        all.forEach { p ->
            if (p.first !in byStop) byStop[p.first] = points.indexOfLast { it.second == p.second && it.third == p.third }
                .takeIf { it >= 0 }?.let { shown[it] } ?: listOf(p.third, p.second)
        }
        return Shape(listOf(line), route.stops.indices.map { byStop[it] })
    }

    private fun stepsOf(leg: JsonObject): List<List<Double>> =
        (leg["steps"] as? JsonArray).orEmpty().flatMap { st ->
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
