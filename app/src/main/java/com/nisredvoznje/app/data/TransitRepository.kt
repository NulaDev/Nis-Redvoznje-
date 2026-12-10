package com.nisredvoznje.app.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File

/** Saved line list + timetables; also read by the home screen widget. */
const val LINES_CACHE_FILE = "lines_v3.json"

/**
 * Loads data with this priority:
 *   fresh cache → network (jgpnis.rs or custom JSON) → stale cache → bundled sample.
 */
class TransitRepository(
    private val context: Context,
    private val source: JgpNisSource,
    private val prefs: Prefs,
    private val overpass: OverpassSource = OverpassSource(Http.client),
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val linesSerializer = ListSerializer(BusLine.serializer())
    private val newsSerializer = ListSerializer(NewsItem.serializer())

    private val linesFile get() = File(context.filesDir, LINES_CACHE_FILE)
    private val newsFile get() = File(context.filesDir, "news.json")
    private fun lineFile(id: String) =
        File(context.filesDir, "line_" + id.replace(Regex("[^A-Za-z0-9_-]"), "_") + ".json")

    private val bundled: List<BusLine> by lazy {
        runCatching {
            context.assets.open("fallback_timetable.json").bufferedReader().use {
                json.decodeFromString(TimetableBundle.serializer(), it.readText()).lines
            }
        }.getOrDefault(emptyList())
    }

    /** Whole or not at all: a widget reading at the same moment never sees half a file. */
    private fun File.writeSafely(text: String) {
        val tmp = File.createTempFile(name, ".tmp", parentFile)
        tmp.writeText(text)
        if (!tmp.renameTo(this)) {
            writeText(text)
            tmp.delete()
        }
    }

    private fun File.isFresh(maxAgeMs: Long) =
        exists() && System.currentTimeMillis() - lastModified() < maxAgeMs

    private fun errorText(e: Throwable) = e.message ?: e.javaClass.simpleName

    // ---------- Lines ----------

    /** Lines with both weekday timetables (school days / school breaks), see [WeekdayModes]. */
    suspend fun loadLines(force: Boolean): LoadResult<List<BusLine>> =
        // Off the main thread: the first time this reads the bundled routes (~850 KB), which held up the first screen
        withContext(Dispatchers.Default) { loadLinesRaw(force).let { r -> r.copy(data = WeekdayModes.apply(r.data, gtfsRoutes)) } }

    /**
     * Lines to show at once when the app opens: the saved timetable (even if it is old), or on a first launch the
     * one built into the app. The fresh download comes after and replaces it, so Linije never waits for the internet.
     */
    suspend fun firstLines(): List<BusLine>? = withContext(Dispatchers.Default) {
        val saved = runCatching { json.decodeFromString(linesSerializer, linesFile.readText()) }.getOrNull()
        val first = saved ?: if (prefs.settings.value.customDataUrl.isNotBlank()) null else bundled
        first?.let { WeekdayModes.apply(it, gtfsRoutes) }?.takeIf { it.isNotEmpty() }
    }

    private suspend fun loadLinesRaw(force: Boolean): LoadResult<List<BusLine>> = withContext(Dispatchers.IO) {
        val cached = runCatching { json.decodeFromString(linesSerializer, linesFile.readText()) }.getOrNull()
        // Saved by an older version: footnotes are incomplete, so download again once
        val notesRead = File(context.filesDir, "footnotes_v2")
        // Data saver on mobile data: keep the saved timetable, even if old
        if (!force && cached != null && notesRead.exists() && (linesFile.isFresh(LINES_MAX_AGE) || DataSaver.holdDownloads(context))) {
            return@withContext LoadResult(cached, DataOrigin.CACHE)
        }
        val customUrl = prefs.settings.value.customDataUrl
        try {
            val (fresh, origin) = if (customUrl.isNotBlank()) {
                source.fetchCustomBundle(customUrl).lines to DataOrigin.CUSTOM
            } else {
                source.fetchLineIndex() to DataOrigin.LIVE
            }
            require(fresh.isNotEmpty()) { "No lines found on the page" }
            linesFile.writeSafely(json.encodeToString(linesSerializer, fresh))
            notesRead.writeText("1")
            LoadResult(fresh, origin)
        } catch (e: Exception) {
            if (cached != null) LoadResult(cached, DataOrigin.CACHE, errorText(e))
            else LoadResult(bundled, DataOrigin.BUNDLED, errorText(e))
        }
    }

    suspend fun loadLineDetail(line: BusLine, force: Boolean): LoadResult<BusLine> =
        withContext(Dispatchers.Default) {
            loadLineDetailRaw(line, force).let { r ->
                r.copy(data = WeekdayModes.apply(listOf(r.data), gtfsRoutes).first())
            }
        }

    private suspend fun loadLineDetailRaw(line: BusLine, force: Boolean): LoadResult<BusLine> =
        withContext(Dispatchers.IO) {
            // Custom JSON / bundled data already contains the timetable.
            if (line.directions.isNotEmpty()) return@withContext LoadResult(line, DataOrigin.CACHE)

            val file = lineFile(line.id)
            val cached = runCatching { json.decodeFromString(BusLine.serializer(), file.readText()) }.getOrNull()
            if (!force && cached != null && (file.isFresh(DETAIL_MAX_AGE) || DataSaver.holdDownloads(context))) {
                return@withContext LoadResult(cached, DataOrigin.CACHE)
            }
            val fallback = bundled.firstOrNull { it.number.equals(line.number, ignoreCase = true) && it.group == line.group }

            if (line.url == null) {
                return@withContext LoadResult(cached ?: fallback ?: line, DataOrigin.BUNDLED, "No page URL for this line")
            }
            try {
                val detail = source.fetchLineDetail(line)
                require(detail.directions.any { it.hasAnyDepartures() }) { "No departures found on the line page" }
                file.writeSafely(json.encodeToString(BusLine.serializer(), detail))
                LoadResult(detail, DataOrigin.LIVE)
            } catch (e: Exception) {
                when {
                    cached != null -> LoadResult(cached, DataOrigin.CACHE, errorText(e))
                    fallback != null -> LoadResult(fallback.copy(id = line.id), DataOrigin.BUNDLED, errorText(e))
                    else -> LoadResult(line, DataOrigin.BUNDLED, errorText(e))
                }
            }
        }

    // ---------- Route on the map (OpenStreetMap) ----------

    private val routeSerializer = ListSerializer(OsmRoute.serializer())

    /** Official city routes bundled in the app (works offline, instant). */
    private val gtfsRoutes: Map<String, List<OsmRoute>> by lazy { GtfsData.get(context) }

    /**
     * Route for the map and stop list:
     *  1. official City of Niš data (city lines, bundled)
     *  2. OpenStreetMap via Overpass (e.g. suburban lines)
     */
    suspend fun loadRoute(line: BusLine, dirIndex: Int): LoadResult<OsmRoute?> = withContext(Dispatchers.IO) {
        val dir = line.directions.getOrNull(dirIndex)
        gtfsRoutes // loaded, so it is known which suburban lines have a route
        if (GtfsData.mapped(line)) {
            cityRoutes(gtfsRoutes, line).takeIf { it.isNotEmpty() }?.let { routes ->
                return@withContext LoadResult(overpass.pick(routes, dir, dirIndex), DataOrigin.BUNDLED)
            }
        }
        val file = File(context.filesDir, "route2_" + line.id.replace(Regex("[^A-Za-z0-9_-]"), "_") + ".json")
        val cached = runCatching { json.decodeFromString(routeSerializer, file.readText()) }.getOrNull()
        // Found routes are kept a week; "not found" is retried after a day.
        val maxAge = if (cached.isNullOrEmpty()) ROUTE_MISS_MAX_AGE else ROUTE_MAX_AGE
        if (cached != null && file.isFresh(maxAge)) {
            return@withContext LoadResult(overpass.pick(cached, dir, dirIndex), DataOrigin.CACHE)
        }
        try {
            val routes = overpass.fetchRoutes(line.number)
            file.writeSafely(json.encodeToString(routeSerializer, routes))
            LoadResult(overpass.pick(routes, dir, dirIndex), DataOrigin.LIVE)
        } catch (e: Exception) {
            LoadResult(cached?.let { overpass.pick(it, dir, dirIndex) }, DataOrigin.CACHE, errorText(e))
        }
    }

    /** When the saved line list / timetable was last downloaded (null = never). */
    fun linesUpdatedAt(): Long? = linesFile.takeIf { it.exists() }?.lastModified()

    /** All city lines that stop at (about) this spot, from the city's data. */
    private val linesByStop: Map<String, Set<String>> by lazy {
        val map = HashMap<String, MutableSet<String>>()
        gtfsRoutes.forEach { (number, routes) ->
            routes.forEach { r ->
                r.ways.flatMap { it.stops }.forEach { s ->
                    if (s.lat != null && s.lon != null) map.getOrPut(stopKey(s.lat, s.lon)) { mutableSetOf() } += number
                }
            }
        }
        map
    }

    private fun stopKey(lat: Double, lon: Double) = "%.4f,%.4f".format(java.util.Locale.ROOT, lat, lon)

    fun linesAtStop(lat: Double, lon: Double): List<String> {
        // nearby stops on the other side of the street count too (≈ 10 m grid + neighbours)
        val keys = listOf(-0.0001, 0.0, 0.0001).flatMap { dLat ->
            listOf(-0.0001, 0.0, 0.0001).map { dLon -> stopKey(lat + dLat, lon + dLon) }
        }
        return keys.flatMap { linesByStop[it].orEmpty() }.distinct()
            .sortedWith(compareBy({ it.takeWhile(Char::isDigit).toIntOrNull() ?: 999 }, { it }))
    }

    /**
     * Weekly check: downloads the timetable and returns the pinned line numbers whose times changed.
     */
    suspend fun checkPinnedChanges(pinned: Set<String>): List<String> = withContext(Dispatchers.IO) {
        if (pinned.isEmpty()) return@withContext emptyList()
        // Compared with the last CHECK, not the saved timetable: opening the app refreshes that one,
        // and the change would never be noticed.
        val baseline = File(context.filesDir, "checked_lines.json")
        val before = runCatching { json.decodeFromString(linesSerializer, baseline.readText()) }.getOrNull()
            ?: runCatching { json.decodeFromString(linesSerializer, linesFile.readText()) }.getOrNull().orEmpty()
        val after = runCatching { source.fetchLineIndex() }.getOrNull()?.takeIf { it.isNotEmpty() }
            ?: return@withContext emptyList()
        json.encodeToString(linesSerializer, after).let {
            linesFile.writeSafely(it)
            baseline.writeSafely(it)
        }
        val old = before.associateBy { it.id }
        after.filter { it.id in pinned }
            .filter { new -> old[new.id]?.let { it.directions != new.directions } ?: false }
            .map { it.number }
    }

    // ---------- News ----------

    suspend fun loadNews(force: Boolean): LoadResult<List<NewsItem>> = withContext(Dispatchers.IO) {
        val cached = runCatching { json.decodeFromString(newsSerializer, newsFile.readText()) }.getOrNull()
        if (!force && cached != null && (newsFile.isFresh(NEWS_MAX_AGE) || DataSaver.holdDownloads(context))) {
            return@withContext LoadResult(cached, DataOrigin.CACHE)
        }
        try {
            val fresh = source.fetchNews()
            newsFile.writeSafely(json.encodeToString(newsSerializer, fresh))
            LoadResult(fresh, DataOrigin.LIVE)
        } catch (e: Exception) {
            LoadResult(cached.orEmpty(), if (cached != null) DataOrigin.CACHE else DataOrigin.BUNDLED, errorText(e))
        }
    }

    suspend fun clearCache() = withContext(Dispatchers.IO) {
        context.filesDir.listFiles { f -> f.name.endsWith(".json") }?.forEach { it.delete() }
    }

    private companion object {
        const val LINES_MAX_AGE = 12L * 60 * 60 * 1000
        const val DETAIL_MAX_AGE = 12L * 60 * 60 * 1000
        const val NEWS_MAX_AGE = 30L * 60 * 1000
        const val ROUTE_MAX_AGE = 7L * 24 * 60 * 60 * 1000
        const val ROUTE_MISS_MAX_AGE = 24L * 60 * 60 * 1000
    }
}
