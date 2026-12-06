package com.nisredvoznje.app.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

/** One OpenStreetMap bus route relation (usually one per direction). */
/** assets/gtfs_routes.json — official City of Niš routes (GTFS), built by tools/build_routes.py */
@Serializable
data class GtfsRouteBundle(
    val source: String = "",
    val lines: Map<String, List<OsmRoute>> = emptyMap(),
)

/** One bus route (one direction): from the city's GTFS data or OpenStreetMap. */
@Serializable
data class OsmRoute(
    val name: String,
    /** OSM ref in Latin, e.g. "34A", "32L" */
    val ref: String = "",
    val from: String = "",
    val to: String = "",
    /** Way segments, each a list of [lon, lat] points. */
    val segments: List<List<List<Double>>> = emptyList(),
    val stops: List<Stop> = emptyList(),
    /** City data: weekday departures from the first stop on school days ("HH:mm"). */
    val school: List<String> = emptyList(),
    /** City data: weekday departures when schools are closed (reduced timetable). */
    val holiday: List<String> = emptyList(),
    /** City data: other ways trips of this direction run (line 6 to Skopska instead of Duvanište). */
    val variants: List<OsmRoute> = emptyList(),
    /** First departures ("HH:mm") that run this way, when the data says so (suburban lines). */
    val byTime: Set<String> = emptySet(),
    /** City data: minutes from the first stop for trips that take other minutes than [stops] (rush hour, evenings…). */
    val profiles: List<List<Int?>> = emptyList(),
    /** City data: service ("mtwtf", "sat", "sun", …) → first-stop time "HH:mm" → which of [profiles] that trip has. */
    val timing: Map<String, Map<String, Int>> = emptyMap(),
) {
    val ways: List<OsmRoute> get() = listOf(this) + variants
}

/**
 * Gets bus routes (path + stops) from OpenStreetMap through the free Overpass API.
 * No API key needed.
 */
class OverpassSource(private val client: OkHttpClient) {

    companion object {
        private val ENDPOINTS = listOf(
            "https://overpass-api.de/api/interpreter",
            "https://overpass.kumi.systems/api/interpreter",
        )
        /** Niš with suburbs: south, west, north, east */
        private const val BBOX = "43.10,21.60,43.50,22.20"
        private val LATIN_TO_CYR = mapOf('A' to "А", 'B' to "Б", 'L' to "Л", 'K' to "К", 'M' to "М", 'N' to "Н")
    }

    fun fetchRoutes(lineNumber: String): List<OsmRoute> {
        val variants = refVariants(lineNumber).joinToString("|")
        // In OSM, line 34 is stored as "34А" / "34Б" (one relation per direction), others as "32Л" etc.
        // So also accept one trailing Latin or Cyrillic letter, then prefer exact matches.
        val query = """
            [out:json][timeout:25];
            rel["type"="route"]["route"~"^(bus|trolleybus|minibus)$"]["ref"~"^($variants)[A-Za-zА-Яа-я]?$",i]($BBOX)->.r;
            .r out geom;
            node(r.r)[name];
            out;
        """.trimIndent()

        var lastError: Exception? = null
        for (url in ENDPOINTS) {
            try {
                val all = parse(post(url, query))
                val wanted = lineNumber.uppercase()
                val exact = all.filter { it.ref == wanted }
                // Exact "15L" wins; otherwise use the lettered variants ("34A", "34B") of "34".
                return exact.ifEmpty { all.filter { it.ref.startsWith(wanted) && it.ref.length == wanted.length + 1 && !it.ref.last().isDigit() } }
            } catch (e: Exception) {
                lastError = e
            }
        }
        throw lastError ?: IOException("Overpass unavailable")
    }

    /** "15L" → 15L, 15Л ; "27A" → 27A, 27А */
    private fun refVariants(number: String): List<String> {
        val clean = number.filter { it.isLetterOrDigit() }
        val cyr = clean.map { LATIN_TO_CYR[it.uppercaseChar()] ?: it.toString() }.joinToString("")
        return listOf(clean, cyr).distinct()
    }

    private fun post(url: String, query: String): String {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "NisRedvoznje/1.2 (Android; unofficial timetable app)")
            .post(FormBody.Builder().add("data", query).build())
            .build()
        client.newCall(request).execute().use { r ->
            if (!r.isSuccessful) throw IOException("Overpass HTTP ${r.code}")
            return r.body?.string() ?: throw IOException("Empty Overpass response")
        }
    }

    private fun parse(body: String): List<OsmRoute> {
        val elements = Json.parseToJsonElement(body).jsonObject["elements"]?.jsonArray ?: return emptyList()
        val names = HashMap<Long, String>()
        elements.forEach { el ->
            val o = el.jsonObject
            if (o.str("type") == "node") {
                val id = o["id"]?.jsonPrimitive?.longOrNull ?: return@forEach
                val tags = o["tags"]?.jsonObject
                (tags?.str("name:sr-Latn") ?: tags?.str("name"))?.let { names[id] = it }
            }
        }
        return elements.mapNotNull { el ->
            val o = el.jsonObject
            if (o.str("type") != "relation") return@mapNotNull null
            val tags = o["tags"]?.jsonObject
            val members = o["members"]?.jsonArray.orEmpty().map { it.jsonObject }

            val segments = members.filter { it.str("type") == "way" }.mapNotNull { m ->
                m["geometry"]?.jsonArray?.mapNotNull { p ->
                    val po = p.jsonObject
                    val lat = po["lat"]?.jsonPrimitive?.doubleOrNull
                    val lon = po["lon"]?.jsonPrimitive?.doubleOrNull
                    if (lat != null && lon != null) listOf(lon, lat) else null
                }?.takeIf { it.size >= 2 }
            }

            val stopMembers = members.filter { it.str("type") == "node" }
            val platforms = stopMembers.filter { it.str("role").orEmpty().startsWith("platform") }
            val chosen = platforms.ifEmpty { stopMembers.filter { it.str("role").orEmpty().startsWith("stop") } }
            val stops = chosen.mapNotNull { m ->
                val lat = m["lat"]?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
                val lon = m["lon"]?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
                val id = m["ref"]?.jsonPrimitive?.longOrNull
                Stop(Translit.toLatin(id?.let { names[it] }.orEmpty()), lat, lon)
            }.distinctBy { it.name.ifBlank { "${it.lat},${it.lon}" } }

            OsmRoute(
                name = Translit.toLatin(tags?.str("name").orEmpty()),
                ref = Translit.toLatin(tags?.str("ref").orEmpty()).uppercase().filter { it.isLetterOrDigit() },
                from = Translit.toLatin(tags?.str("from").orEmpty()),
                to = Translit.toLatin(tags?.str("to").orEmpty()),
                segments = segments,
                stops = stops,
            )
        }.filter { it.segments.isNotEmpty() || it.stops.isNotEmpty() }
    }

    private fun JsonObject.str(key: String): String? = this[key]?.jsonPrimitive?.contentOrNull

    fun pick(routes: List<OsmRoute>, direction: Direction?, index: Int): OsmRoute? = pickRoute(routes, direction, index)
}

/**
 * Picks the OSM relation for our direction:
 *  1. ref letter = direction label (34A ↔ Smer A, 34B ↔ Smer B)
 *  2. relation starts where our direction starts
 *  3. otherwise by position
 */
fun pickRoute(routes: List<OsmRoute>, direction: Direction?, index: Int): OsmRoute? {
    if (routes.isEmpty()) return null
    val label = direction?.label?.uppercase().orEmpty()
    if (label.isNotEmpty()) {
        routes.firstOrNull { it.ref.isNotEmpty() && !it.ref.last().isDigit() && it.ref.last().toString() == label }
            ?.let { return it }
    }
    // The route whose start and end fit best; a tie or no match is decided below
    // The only route runs the other way (line 18 has data only toward Niš): better none than backwards
    if (routes.size == 1 && direction != null) {
        val (a, b) = PlaceNames.ends(direction)
        val r = routes[0]
        val back = PlaceNames.score(a, r.to) + PlaceNames.score(b, r.from)
        if (r.from.searchKey() != r.to.searchKey() && back > PlaceNames.fit(r, direction) + 0.5) return null
    }
    val fits = routes.map { PlaceNames.fit(it, direction) }
    val best = fits.max()
    if (best >= 0.5 && fits.count { it > best - 0.15 } == 1) return routes[fits.indexOf(best)]
    val parts = direction?.name?.split(Regex("""\s+[-–]\s+""")).orEmpty()
    val start = parts.firstOrNull()?.searchKey()?.take(6).orEmpty()
    val end = parts.lastOrNull()?.searchKey()?.take(6).orEmpty()
    fun fromOf(r: OsmRoute) = r.from.ifBlank { r.name.substringAfter(':').substringBefore("=>").substringBefore("→") }.searchKey()
    fun toOf(r: OsmRoute) = r.to.ifBlank { r.name.substringAfterLast("=>").substringAfterLast("→") }.searchKey()
    if (start.length >= 3) routes.firstOrNull { fromOf(it).contains(start) }?.let { return it }
    if (end.length >= 3) routes.firstOrNull { toOf(it).contains(end) }?.let { return it }
    return routes[index % routes.size]
}

