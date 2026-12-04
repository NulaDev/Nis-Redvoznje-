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
    private const val MATCH = "https://routing.openstreetmap.de/routed-car/match/v1/driving"
    private const val ROUTE = "https://routing.openstreetmap.de/routed-car/route/v1/driving"
    private const val VERSION = "v6"
    /** How far (degrees) the road at a stop may turn from the way between the stops around it. */
    private const val BEARING_RANGE = 70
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

    private fun get(url: String): String {
        val request = Request.Builder().url(url)
            .header("User-Agent", "NisRedvoznje (Android; unofficial timetable app)").build()
        return Http.client.newCall(request).execute().use { r ->
            if (!r.isSuccessful) throw IOException("Routing HTTP ${r.code}")
            r.body?.string() ?: throw IOException("Empty routing response")
        }
    }

    /** Street path between two points ([lon, lat]) and its length, or null. */
    private fun between(a: List<Double>, b: List<Double>): Pair<List<List<Double>>, Double>? = runCatching {
        val url = "$ROUTE/${a[0]},${a[1]};${b[0]},${b[1]}?overview=full&geometries=geojson&alternatives=false"
        val h = bearing(a[1], a[0], b[1], b[0])
        val body = runCatching { get("$url&bearings=$h,90;$h,90") }.getOrElse { get(url) }
        val r = json.parseToJsonElement(body).jsonObject["routes"]?.jsonArray?.firstOrNull()?.jsonObject ?: return null
        val pts = coordsOf(r["geometry"]?.jsonObject?.get("coordinates") as? JsonArray)
        val d = r["distance"]?.jsonPrimitive?.doubleOrNull ?: return null
        if (pts.size >= 2) pts to d else null
    }.getOrNull()

    private fun ask(route: OsmRoute, all: List<Triple<Int, Double, Double>>): Shape {
        // The same spot twice in a row (a terminus) is asked once
        val points = all.fold(mutableListOf<Triple<Int, Double, Double>>()) { acc, p ->
            if (acc.lastOrNull()?.let { it.second == p.second && it.third == p.third } != true) acc.add(p); acc
        }
        val coords = points.joinToString(";") { "${it.third},${it.second}" }
        val base = "$MATCH/$coords?overview=false&steps=true&geometries=geojson&gaps=ignore&tidy=false"
        // The way the bus is heading at each stop (from the stop before to the one after): on a boulevard with
        // two carriageways this keeps every stop on the side going that way, as the one-way arrows show
        val bearings = "&bearings=" + points.indices.joinToString(";") { i ->
            val a = points[maxOf(0, i - 1)]
            val b = points[minOf(points.lastIndex, i + 1)]
            "${bearing(a.second, a.third, b.second, b.third)},$BEARING_RANGE"
        }
        val radiuses = "&radiuses=" + points.joinToString(";") { RADIUS.toString() }
        // Some servers refuse one of these: then ask with less (stops far from a road are found below)
        val body = runCatching { get(base + bearings + radiuses) }
            .recoverCatching { get(base + bearings) }
            .getOrElse { get(base) }
        val root = json.parseToJsonElement(body).jsonObject
        val matchings = root["matchings"]?.jsonArray ?: JsonArray(emptyList())
        val traces = (root["tracepoints"] as? JsonArray)?.map { t ->
            if (t is JsonNull) null else t.jsonObject.let { o ->
                val loc = o["location"]?.jsonArray
                val m = o["matchings_index"]?.jsonPrimitive?.intOrNull
                val w = o["waypoint_index"]?.jsonPrimitive?.intOrNull
                val lon = loc?.getOrNull(0)?.jsonPrimitive?.doubleOrNull
                val lat = loc?.getOrNull(1)?.jsonPrimitive?.doubleOrNull
                if (m != null && w != null && lon != null && lat != null) Trace(m, w, lon, lat) else null
            }
        }?.takeIf { it.size == points.size } ?: List(points.size) { null }

        // Where each stop sits: on the road when the server found it close enough
        val shown = points.mapIndexed { i, p ->
            val t = traces[i]
            if (t != null && metres(p.second, p.third, t.lat, t.lon) <= RADIUS + 10) listOf(t.lon, t.lat) else listOf(p.third, p.second)
        }.toMutableList()
        val matched = BooleanArray(points.size) { traces[it] != null }
        // With no stop found on a road, the first and last are the anchors
        if (matched.none { it }) { matched[0] = true; matched[points.size - 1] = true }

        val line = mutableListOf<List<Double>>()
        fun add(pts: List<List<Double>>) = pts.forEach { p -> if (line.lastOrNull() != p) line.add(p) }
        fun dist(a: List<Double>, b: List<Double>) = metres(a[1], a[0], b[1], b[0])
        fun along(i: Int, j: Int) = (i until j).sumOf { dist(shown[it], shown[it + 1]) }

        val anchors = points.indices.filter { matched[it] }
        // Before the first stop found on a road / after the last one: straight
        add(shown.subList(0, anchors.first() + 1))
        for ((i, j) in anchors.zipWithNext()) {
            val a = traces[i]
            val b = traces[j]
            val leg = if (j == i + 1 && a != null && b != null && a.matching == b.matching && b.waypoint == a.waypoint + 1) {
                matchings.getOrNull(a.matching)?.jsonObject?.get("legs")?.jsonArray?.getOrNull(a.waypoint)?.jsonObject
            } else null
            val fromLeg = leg?.let { stepsOf(it) to (it["distance"]?.jsonPrimitive?.doubleOrNull ?: Double.MAX_VALUE) }
            fun ok(p: Pair<List<List<Double>>, Double>?) = p != null && p.first.size >= 2 && p.second <= along(i, j) * 2 + 200
            // Stops the matching skipped (too far from a road): a street path between the stops around them
            val path = fromLeg?.takeIf { ok(it) } ?: between(shown[i], shown[j])?.takeIf { ok(it) }
            if (path == null) {
                // A loop around the block or a long detour: the street data got it wrong, keep it straight
                add(shown.subList(i, j + 1))
                continue
            }
            add(path.first)
            // The skipped stops go onto the street path when they are close to it
            for (k in i + 1 until j) nearestOn(path.first, shown[k])?.let { (q, d) -> if (d <= 80) shown[k] = q }
        }
        add(shown.subList(anchors.last(), shown.size))
        val clean = smooth(despike(line))
        if (clean.size < 2) throw IOException("Empty route")
        // Stop dots onto the cleaned line (a dot at the tip of a cut spur moves to the road)
        for (k in shown.indices) nearestOn(clean, shown[k])?.let { (q, dd) -> if (dd <= 60) shown[k] = q }
        // Back to every stop of the route (also the ones asked once, and stops without a place)
        val byStop = points.mapIndexed { i, p -> p.first to shown[i] }.toMap().toMutableMap()
        all.forEach { p ->
            if (p.first !in byStop) byStop[p.first] = points.indexOfLast { it.second == p.second && it.third == p.third }
                .takeIf { it >= 0 }?.let { shown[it] } ?: listOf(p.third, p.second)
        }
        return Shape(listOf(clean), route.stops.indices.map { byStop[it] })
    }

    /**
     * Cuts out-and-back spurs and little loops (where a stop sits on a side street or the other
     * carriageway): the line comes back within 12 m of a point it passed less than 500 m before.
     */
    private fun despike(pts: List<List<Double>>): List<List<Double>> {
        fun d(a: List<Double>, b: List<Double>) = metres(a[1], a[0], b[1], b[0])
        val out = mutableListOf<List<Double>>()
        val walked = mutableListOf<Double>() // length of the line up to each point of [out]
        for (p in pts) {
            val here = (walked.lastOrNull() ?: 0.0) + (out.lastOrNull()?.let { d(it, p) } ?: 0.0)
            var back = -1
            for (k in out.indices.reversed()) {
                val away = here - walked[k]
                if (away > 500) break
                // Far along the line but close in a straight line: it went somewhere and came back
                if (away > 40 && d(out[k], p) < 12) { back = k; break }
            }
            if (back >= 0) {
                while (out.size > back + 1) { out.removeAt(out.lastIndex); walked.removeAt(walked.lastIndex) }
                continue
            }
            out.add(p)
            walked.add(here)
        }
        return out
    }

    /**
     * Smooth line: drops points closer than 3 m (tiny zig-zags where street pieces join), then rounds every
     * corner twice (cut at a quarter of each side, at most 6 m from the corner), so curves and roundabouts
     * look round and street corners stay where they are.
     */
    private fun smooth(pts: List<List<Double>>): List<List<Double>> {
        fun d(a: List<Double>, b: List<Double>) = metres(a[1], a[0], b[1], b[0])
        var line = pts.fold(mutableListOf<List<Double>>()) { acc, p ->
            if (acc.isEmpty() || d(acc.last(), p) >= 3) acc.add(p); acc
        }.also { if (it.last() != pts.last()) it.add(pts.last()) }.toList()
        fun towards(a: List<Double>, b: List<Double>, metresFromA: Double): List<Double> {
            val len = d(a, b)
            val t = if (len == 0.0) 0.0 else (metresFromA / len).coerceIn(0.0, 0.5)
            return listOf(a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t)
        }
        repeat(2) {
            if (line.size < 3) return line
            val out = mutableListOf(line.first())
            for (i in 1 until line.size - 1) {
                val prev = line[i - 1]; val c = line[i]; val next = line[i + 1]
                out.add(towards(c, prev, minOf(d(c, prev) * 0.25, 6.0)))
                out.add(towards(c, next, minOf(d(c, next) * 0.25, 6.0)))
            }
            out.add(line.last())
            line = out
        }
        return line
    }

    /** The closest point to [p] on the line [pts] ([lon, lat]), and how far it is (m). */
    private fun nearestOn(pts: List<List<Double>>, p: List<Double>): Pair<List<Double>, Double>? {
        var best: Pair<List<Double>, Double>? = null
        val k = cos(Math.toRadians(p[1]))
        for ((a, b) in pts.zipWithNext()) {
            // Flat projection: fine over a few hundred metres
            val ax = (a[0] - p[0]) * k; val ay = a[1] - p[1]
            val bx = (b[0] - p[0]) * k; val by = b[1] - p[1]
            val dx = bx - ax; val dy = by - ay
            val len = dx * dx + dy * dy
            val t = if (len == 0.0) 0.0 else (-(ax * dx + ay * dy) / len).coerceIn(0.0, 1.0)
            val q = listOf(a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t)
            val d = metres(p[1], p[0], q[1], q[0])
            if (best == null || d < best.second) best = q to d
        }
        return best
    }

    private fun coordsOf(arr: JsonArray?): List<List<Double>> = arr.orEmpty().mapNotNull { p ->
        val c = p.jsonArray
        val lon = c.getOrNull(0)?.jsonPrimitive?.doubleOrNull
        val lat = c.getOrNull(1)?.jsonPrimitive?.doubleOrNull
        if (lon != null && lat != null) listOf(lon, lat) else null
    }

    private fun stepsOf(leg: JsonObject): List<List<Double>> =
        (leg["steps"] as? JsonArray).orEmpty().flatMap { st ->
            coordsOf(st.jsonObject["geometry"]?.jsonObject?.get("coordinates") as? JsonArray)
        }

    /** Compass direction (0–359°) from one point to another. */
    private fun bearing(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Int {
        val p1 = Math.toRadians(lat1)
        val p2 = Math.toRadians(lat2)
        val dl = Math.toRadians(lon2 - lon1)
        val y = sin(dl) * cos(p2)
        val x = cos(p1) * sin(p2) - sin(p1) * cos(p2) * cos(dl)
        return ((Math.toDegrees(kotlin.math.atan2(y, x)) + 360) % 360).toInt()
    }

    private fun metres(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6_371_000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val h = sin(dLat / 2).pow(2) + cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
        return 2 * r * asin(sqrt(h))
    }
}
