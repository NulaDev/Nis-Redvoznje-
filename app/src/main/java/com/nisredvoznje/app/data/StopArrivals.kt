package com.nisredvoznje.app.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File
import kotlin.math.cos
import kotlin.math.sqrt

/** A stop you saved with ☆. */
@Serializable
data class FavoriteStop(val name: String, val lat: Double, val lon: Double) {
    val key: String get() = "%.5f,%.5f".format(java.util.Locale.ROOT, lat, lon)
}

/** One bus coming to a stop. [minutes] = minutes since midnight. [live] = from a live API, not the timetable. */
data class Arrival(
    val lineId: String,
    val lineNumber: String,
    val suburban: Boolean,
    val dirIndex: Int,
    /** Direction text, already with its arrow: "→ Niška Banja" or "via Trg kralja Milana". */
    val towards: String,
    val minutes: Int,
    val live: Boolean = false,
    /** Line + variant to show, e.g. "34A" for the two opposite loops of line 34. */
    val badge: String = lineNumber,
    /** Minutes from the first station to this stop (to show the timetable at this stop). */
    val offset: Int = 0,
    /** Which way of the line it runs ("from|to"), to tell same-numbered buses apart. */
    val way: String = "",
) {
    /** Buses with the same key share a row at a stop. */
    val rowKey: Any get() = Triple(lineId, dirIndex, towards)
}

/** A stop you can pick in "Add favorite stop": name, place and which lines (with direction) stop there. */
data class StopChoice(
    val name: String,
    val lat: Double,
    val lon: Double,
    val lines: String,
    /** The next stop buses go to from here — tells the two sides of a street apart. */
    val towards: String? = null,
    /** true = buses here go toward the city centre, false = away from it, null = can't tell (in the centre). */
    val toCenter: Boolean? = null,
) {
    val key: String get() = "%.5f,%.5f".format(java.util.Locale.ROOT, lat, lon)
}

/** A bus (line direction) at a stop; [minutes] since the day's midnight. */
data class StopBus(val lineId: String, val dirIndex: Int, val badge: String, val towards: String, val minutes: Int)

/** One bus route through a stop, with the label to show for it ("7 A", "34B"). */
data class StopRoute(val label: String, val route: OsmRoute)

/** How one direction of a line is shown: [badge] "34A"/"7", [text] "via …" or "→ end stop". */
data class DirectionInfo(val badge: String, val text: String)

/**
 * When buses reach a stop, from data already in the app:
 * timetable departure from the terminus (jgpnis.rs) + minutes to this stop (City of Niš GTFS).
 * If a live provider is configured (see LiveBus.kt) the screen can replace these with live times.
 */
class StopArrivals(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true }

    private val gtfs: Map<String, List<OsmRoute>> by lazy { GtfsData.get(context) }

    /** Lines saved by the app (for widgets), with both weekday timetables (school days / breaks). */
    fun savedLines(): List<BusLine> = runCatching {
        json.decodeFromString(ListSerializer(BusLine.serializer()), File(context.filesDir, LINES_CACHE_FILE).readText())
    }.recoverCatching {
        // Nothing downloaded yet: the timetable built into the app
        context.assets.open("fallback_timetable.json").bufferedReader().use { r ->
            json.decodeFromString(TimetableBundle.serializer(), r.readText()).lines
        }
    }.getOrDefault(emptyList()).let { WeekdayModes.apply(it, gtfs) }

    init {
        SchoolCalendar.load(context) // widgets run without the app: read the school/break setting
    }

    /** Next arrivals at [stop] for every city line that stops there, soonest first. */
    /** (line, direction index) pairs whose bus stops exactly here (same side of the street). */
    fun servingDirections(stop: FavoriteStop, lines: List<BusLine> = savedLines()): List<Pair<BusLine, Int>> {
        val here = gtfs.values.asSequence().flatten().flatMap { it.ways.asSequence() }.flatMap { it.stops.asSequence() }
            .filter { it.lat != null && it.lon != null }
            .minOfOrNull { metres(stop.lat, stop.lon, it.lat!!, it.lon!!) } ?: return emptyList()
        val radius = (here + SAME_STOP_M).coerceAtMost(MATCH_RADIUS_M)
        val out = mutableListOf<Pair<BusLine, Int>>()
        for (line in lines) {
            if (!GtfsData.mapped(line)) continue
            val routes = cityRoutes(gtfs, line)
            if (routes.isEmpty()) continue
            line.directions.forEachIndexed { i, dir ->
                val route = pickRoute(routes, dir, i) ?: return@forEachIndexed
                val d = route.ways.flatMap { it.stops }.filter { it.lat != null && it.lon != null }
                    .minOfOrNull { metres(stop.lat, stop.lon, it.lat!!, it.lon!!) } ?: return@forEachIndexed
                if (d <= radius) out += line to i
            }
        }
        return out
    }

    /** Shapes ([lon, lat] segments) of the bus routes that stop exactly here, in the direction they go. */
    fun routesAt(stop: FavoriteStop, lines: List<BusLine> = savedLines()): List<StopRoute> =
        servingDirections(stop, lines).mapNotNull { (line, i) ->
            pickRoute(cityRoutes(gtfs, line), line.directions.getOrNull(i), i)?.let { r ->
                val info = describe(line, i, r)
                // "7 A" for normal lines, "34A" for the loops (badge already says it)
                StopRoute(if (info.badge != line.number) info.badge else "${line.number} ${'A' + i}", r)
            }
        }

    /** Where [name] is on this line's route in direction [dirIndex] (the one [offset] minutes from the start). */
    fun stopPosition(line: BusLine, dirIndex: Int, name: String, offset: Int): Pair<Double, Double>? {
        val dir = line.directions.getOrNull(dirIndex) ?: return null
        val route = pickRoute(cityRoutes(gtfs, line), dir, dirIndex) ?: return null
        val stops = route.ways.flatMap { it.stops }.filter { it.lat != null && it.lon != null }
        val key = name.searchKey()
        val named = stops.filter { nice(it.name).searchKey() == key }
        val pick = (named.ifEmpty { stops.filter { it.offset == offset } })
            .minByOrNull { kotlin.math.abs((it.offset ?: 0) - offset) } ?: return null
        return pick.lat!! to pick.lon!!
    }

    /** A line direction that stops at a stop, [offset] minutes after its first station. */
    private class Match(val run: Run, val offset: Int, val index: Map<OsmRoute, Int>) {
        val line get() = run.line
        val dirIndex get() = run.dirIndex
        val info get() = run.info
        val route get() = run.route
    }

    /** A line direction with its route; what its footnotes mean and its names are worked out once. */
    private class Run(val line: BusLine, val dirIndex: Int, val dir: Direction, val route: OsmRoute, val info: DirectionInfo) {
        val spans: MutableMap<String, TripSpan?> = java.util.Collections.synchronizedMap(HashMap())
        val names: MutableMap<TripSpan, String> = java.util.Collections.synchronizedMap(java.util.IdentityHashMap())
        val used: List<OsmRoute> by lazy { WayNames.used(dir, route) }
    }

    private var runs: List<Run> = emptyList()

    private fun runsOf(lines: List<BusLine>): List<Run> = lines.filter { GtfsData.mapped(it) }.flatMap { line ->
        val routes = cityRoutes(gtfs, line)
        line.directions.mapIndexedNotNull { i, dir -> pickRoute(routes, dir, i)?.let { Run(line, i, dir, it, describe(line, i, it)) } }
    }

    /** Positions of every stop, to find the one at a spot. */
    private val spots: List<Pair<Double, Double>> by lazy {
        gtfs.values.flatten().flatMap { it.ways }.flatMap { it.stops }
            .mapNotNull { st -> st.lat?.let { la -> st.lon?.let { lo -> la to lo } } }.distinct()
    }

    /** Which lines stop where doesn't change while the app runs: work it out once per stop. */
    private val matchCache = HashMap<String, List<Match>>()
    private var matchedLines: List<BusLine>? = null
    private var matchedLanguage = ""

    private fun matches(stop: FavoriteStop, lines: List<BusLine>): List<Match> {
        // Another timetable: nothing from the old one may be used
        synchronized(matchCache) {
            val language = androidx.core.os.ConfigurationCompat.getLocales(context.resources.configuration).toLanguageTags() +
                androidx.appcompat.app.AppCompatDelegate.getApplicationLocales().toLanguageTags()
            if (matchedLines !== lines || matchedLanguage != language || matchCache.size > 300) {
                matchCache.clear()
                matchedLanguage = language
                matchedLines = lines
                runs = emptyList()
            }
            matchCache[stop.key]?.let { return it }
        }
        val found = run {
            // Where exactly is this stop? Its distance to the closest GTFS stop of any line.
            // Only lines that stop at that same spot count — not the stop across the street
            // (e.g. Staro groblje: 34B on one side, 34A on the other).
            val here = spots.minOfOrNull { metres(stop.lat, stop.lon, it.first, it.second) } ?: return@run emptyList()
            val radius = (here + SAME_STOP_M).coerceAtMost(MATCH_RADIUS_M)
            val all = synchronized(matchCache) { runs.takeIf { it.isNotEmpty() && matchedLines === lines } }
                ?: runsOf(lines).also { r -> synchronized(matchCache) { if (matchedLines === lines) runs = r } }
            val out = mutableListOf<Match>()
            for (r in all) {
                // Where this stop is on each way the direction runs (compared by identity)
                val index = java.util.IdentityHashMap<OsmRoute, Int>()
                r.route.ways.forEach { w ->
                    w.stops.indices.filter { w.stops[it].lat != null && w.stops[it].lon != null && w.stops[it].offset != null }
                        .minByOrNull { metres(stop.lat, stop.lon, w.stops[it].lat!!, w.stops[it].lon!!) }
                        ?.takeIf { metres(stop.lat, stop.lon, w.stops[it].lat!!, w.stops[it].lon!!) <= radius }
                        ?.let { index[w] = it }
                }
                val way = r.route.ways.firstOrNull { it in index } ?: continue
                out += Match(r, way.stops[index.getValue(way)].offset!!, index)
            }
            out
        }
        synchronized(matchCache) { if (matchedLines === lines) matchCache[stop.key] = found }
        return found
    }

    fun wayKey(r: OsmRoute) = r.from + "|" + r.to

    /** The trip ends at this stop: nobody can board it. */
    private fun endsHere(m: Match, span: TripSpan) = m.index[span.route] == span.last && span.last < span.route.stops.lastIndex

    private fun text(m: Match, span: TripSpan): String = m.run.names.getOrPut(span) {
        val r = m.run
        if (WayNames.isLoop(r.route)) return@getOrPut r.info.text
        val end = WayNames.destination(r.dir, r.route, span)
        // Same end, different starts (line 6 from Skopska / from Duvanište): say where it comes from
        val same = r.used.filter { it.to == span.route.to }
        if (same.size < 2 || span.last < span.route.stops.lastIndex || span.first > 0) end
        else end + FROM_MARK + context.getString(com.nisredvoznje.app.R.string.from_start, WayNames.start(r.dir, r.route, span.route))
    }

    /** Next departure of each way from its own first stop (null = none any more today). */
    fun nextOf(line: BusLine, choices: List<WayChoice>, now: Int): List<Int?> {
        val routes = cityRoutes(gtfs, line)
        val known = HashMap<Int, MutableMap<String, TripSpan?>>()
        return choices.map { c ->
            val dir = line.directions.getOrNull(c.dirIndex) ?: return@map null
            val main = pickRoute(routes, dir, c.dirIndex) ?: return@map null
            TripSpans.upcoming(
                main, dir, { w -> if (w.from == c.way.from && w.to == c.way.to) 0 else null },
                now, com.nisredvoznje.app.data.AppClock.today(), known.getOrPut(c.dirIndex) { HashMap() },
            ).firstOrNull()?.first
        }
    }

    /** The ways [line] runs, for the pills on its map (none for suburban lines). */
    fun wayChoices(line: BusLine): List<WayChoice> =
        if (!GtfsData.mapped(line)) emptyList()
        else cityRoutes(gtfs, line).let { routes -> WayNames.choices(line) { i -> pickRoute(routes, line.directions[i], i) } }

    fun arrivals(
        stop: FavoriteStop,
        lines: List<BusLine> = savedLines(),
        now: Int = TimeUtils.nowMinutes(),
        perDirection: Int = 2,
    ): List<Arrival> {
        val out = mutableListOf<Arrival>()
        for (m in matches(stop, lines)) {
            val dir = m.line.directions.getOrNull(m.dirIndex) ?: continue
            // A few of each destination, so a rare one isn't hidden behind the usual one
            TripSpans.upcoming(m.route, dir, { m.index[it] }, now, com.nisredvoznje.app.data.AppClock.today(), m.run.spans)
                .map { (t, span) -> Triple(t, span, text(m, span)) }
                .filter { (_, span, _) -> !endsHere(m, span) }
                .groupBy { it.third }.values.flatMap { it.take(perDirection) }
                .forEach { (t, span, name) ->
                    out += Arrival(
                        badge = m.info.badge,
                        lineId = m.line.id,
                        lineNumber = m.line.number,
                        suburban = m.line.group == LineGroup.SUBURBAN,
                        dirIndex = m.dirIndex,
                        towards = name,
                        minutes = t,
                        offset = m.offset,
                        way = wayKey(span.route),
                    )
                }
        }
        return out.sortedBy { it.minutes }
    }

    /**
     * Every city bus stop (from the city's GTFS data), one entry per side of the street,
     * with the lines that stop there: "1 → Niška Banja · 34A".
     */
    val allStops: List<StopChoice> get() = sharedStops ?: buildStops().also { if (it.isNotEmpty()) sharedStops = it }

    private fun buildStops(): List<StopChoice> {
        data class Acc(
            val name: String, val lat: Double, val lon: Double, val lines: LinkedHashSet<String>,
            val next: HashMap<String, Int> = HashMap(),
            var toward: Int = 0,
            var away: Int = 0,
            var neither: Int = 0,
        )
        val byKey = LinkedHashMap<String, Acc>()
        gtfs.toSortedMap(compareBy<String>({ it.takeWhile(Char::isDigit).toIntOrNull() ?: 999 }, { it }))
            .forEach { (number, routes) ->
                routes.flatMap { main -> main.ways.map { w -> if (w === main) w else w.copy(ref = main.ref) } }.forEach { r ->
                    // Stops of this route that are in the centre (near Trg kralja Milana)
                    val inCentre = r.stops.indices.filter { i ->
                        val st = r.stops[i]
                        st.lat != null && st.lon != null && metres(st.lat, st.lon, CENTER_LAT, CENTER_LON) <= CENTER_PASS_M
                    }
                    val label = r.ref.ifBlank { number } + " " +
                        if (r.from.isNotBlank() && r.from.searchKey() == r.to.searchKey()) "" else nice(r.to)
                    r.stops.forEachIndexed { idx, st ->
                        val lat = st.lat ?: return@forEachIndexed
                        val lon = st.lon ?: return@forEachIndexed
                        if (st.name.isBlank()) return@forEachIndexed
                        // exact spot: the two sides of a street are separate entries
                        val k = "%.5f,%.5f".format(java.util.Locale.ROOT, lat, lon)
                        val acc = byKey.getOrPut(k) { Acc(nice(st.name), lat, lon, LinkedHashSet()) }
                        acc.lines += label.trim()
                        // next stop on this route = which way buses leave from here
                        r.stops.getOrNull(idx + 1)?.let { nx ->
                            nx.name.takeIf { it.isNotBlank() }?.let { n ->
                                val nn = nice(n)
                                if (nn.searchKey() != acc.name.searchKey()) acc.next[nn] = (acc.next[nn] ?: 0) + 1
                            }
                        }
                        // Does this bus still go through the centre after this stop (→ "Ka centru"),
                        // or did it already come from there (→ "Od centra")? Lines that go around
                        // without passing the centre count as neither.
                        when {
                            inCentre.any { it > idx } -> acc.toward++
                            inCentre.any { it < idx } -> acc.away++
                            else -> acc.neither++
                        }
                    }
                }
            }
        return byKey.values
            .map { a ->
                val inCenter = metres(a.lat, a.lon, CENTER_LAT, CENTER_LON) < CENTER_RADIUS_M
                StopChoice(
                    a.name, a.lat, a.lon, a.lines.joinToString(", "),
                    // Next stop: the one most buses go to; when lines split up (Staro groblje:
                    // 7 → FZNR, 34B → Čarnojevića) the two most common, "FZNR / Čarnojevića"
                    a.next.entries.sortedByDescending { it.value }.let { e ->
                        when {
                            e.isEmpty() -> null
                            e[0].value * 10 >= a.next.values.sum() * 6 -> e[0].key
                            else -> e.take(2).joinToString(" / ") { it.key }
                        }
                    },
                    // Only when every line at this stop agrees; otherwise show the next stop instead
                    toCenter = when {
                        inCenter -> null
                        a.toward > 0 && a.away == 0 && a.neither == 0 -> true
                        a.away > 0 && a.toward == 0 && a.neither == 0 -> false
                        else -> null
                    },
                )
            }
            .sortedWith(compareBy({ it.name.searchKey() }, { it.lines }))
    }

    /**
     * Name for direction [index] of [line]. Normal lines: "→ end stop".
     * Loops that start and end at the same place (34A / 34B both go Aerodrom → Aerodrom, in
     * opposite directions): badge "34A"/"34B" and "via <a stop a third of the way round>".
     */
    fun describe(line: BusLine, index: Int, known: OsmRoute? = null): DirectionInfo {
        val dir = line.directions.getOrNull(index)
        val route = known ?: if (!GtfsData.mapped(line)) null
            else pickRoute(cityRoutes(gtfs, line), dir, index)
        val parts = dir?.name?.split(DASH).orEmpty().map { it.trim() }.filter { it.isNotEmpty() }
        val start = parts.firstOrNull() ?: route?.from.orEmpty()
        val end = parts.lastOrNull()?.takeIf { parts.size > 1 } ?: route?.to?.takeIf { it.isNotBlank() } ?: dir?.name.orEmpty()
        val loop = (route != null && route.from.isNotBlank() && route.from.searchKey() == route.to.searchKey()) ||
            (parts.size > 1 && start.searchKey() == end.searchKey())
        val variant = route?.ref?.lastOrNull()?.takeIf { it.isLetter() && line.number.lastOrNull()?.isDigit() == true }
            ?: if (loop && line.directions.size > 1) dir?.label?.takeIf { it.length == 1 }?.firstOrNull() else null
        val badge = line.number + (variant?.toString() ?: "")
        if (!loop) return DirectionInfo(badge, nice(end))
        // A stop about a third of the way round tells the two loops apart.
        val named = route?.stops.orEmpty().map { it.name }.filter { it.isNotBlank() && it.searchKey() != start.searchKey() }
        val via = named.getOrNull(named.size / 3) ?: parts.getOrNull(1)
        return DirectionInfo(
            badge,
            if (via != null) context.getString(com.nisredvoznje.app.R.string.via_stop, nice(via)) else nice(end),
        )
    }

    /**
     * Buses at [stop] on [day] from [from] (minutes since that day's midnight) for the next 3 hours.
     * Trips marked * only where they really run, see [TripSpans].
     */
    fun busesOn(stop: FavoriteStop, day: java.time.LocalDate, from: Int, lines: List<BusLine> = savedLines()): List<StopBus> =
        matches(stop, lines).flatMap { m ->
            val dir = m.line.directions.getOrNull(m.dirIndex) ?: return@flatMap emptyList()
            // Also yesterday's night buses ("24:15")
            (-1..1).flatMap { d -> TripSpans.timesOn(m.route, dir, { m.index[it] }, day.plusDays(d.toLong()), m.run.spans).map { (t, span) -> t + d * 1440 to span } }
                .filter { (t, span) -> t in from..from + 180 && !endsHere(m, span) }
                .map { (t, span) -> StopBus(m.line.id, m.dirIndex, m.info.badge, text(m, span), t) }
        }.sortedBy { it.minutes }

    /** Every city line direction at [stop], for choosing which ones to watch. */
    fun linesAt(stop: FavoriteStop, lines: List<BusLine> = savedLines()): List<StopBus> =
        matches(stop, lines).map { m ->
            val dir = m.line.directions.getOrNull(m.dirIndex)
            val ends = if (dir == null || WayNames.isLoop(m.route)) emptyList()
                else m.run.used.filter { it in m.index }.map { WayNames.end(dir, m.route, it) }.distinct()
            StopBus(m.line.id, m.dirIndex, m.info.badge, ends.joinToString(" / ").ifEmpty { m.info.text }, 0)
        }

    /** City line directions for the trip planner, with departures around [today]; trips running only a part are their own entry. */
    fun tripPatterns(lines: List<BusLine>, today: java.time.LocalDate): List<TripPattern> = lines
        .filter { GtfsData.mapped(it) }
        .flatMap { line ->
            val routes = cityRoutes(gtfs, line)
            line.directions.flatMapIndexed { i, dir ->
                val route = pickRoute(routes, dir, i) ?: return@flatMapIndexed emptyList()
                patternsOf(line, i, dir, route, describe(line, i, route), today)
            }
        }

    /** [deps] of a direction as times at the stop [offset] minutes after its first one; trips that don't come there are left out. */
    fun depsAtStop(line: BusLine, dirIndex: Int, name: String, offset: Int, deps: List<String>): List<String> {
        val dir = line.directions.getOrNull(dirIndex) ?: return emptyList()
        val route = pickRoute(cityRoutes(gtfs, line), dir, dirIndex) ?: return emptyList()
        val key = name.searchKey()
        fun index(w: OsmRoute): Int? = w.stops.indices.filter { nice(w.stops[it].name).searchKey() == key }
            .minByOrNull { kotlin.math.abs((w.stops[it].offset ?: 0) - offset) }
        return deps.mapNotNull { t -> TripSpans.at(route, dir, t, ::index)?.let { TimeUtils.store(it) + TimeUtils.marker(t) } }
    }

    /** One entry per station for the trip planner: both sides of the street together. */
    val tripPlaces: List<TripPlace> by lazy {
        allStops.groupBy { it.name.searchKey() }.values.flatMap { same ->
            // The same name in two parts of the city stays two entries
            val clusters = mutableListOf<MutableList<StopChoice>>()
            same.forEach { s ->
                (clusters.firstOrNull { metres(it[0].lat, it[0].lon, s.lat, s.lon) <= 250.0 }
                    ?: mutableListOf<StopChoice>().also { clusters += it }) += s
            }
            clusters.map { c -> TripPlace(c[0].name, c.map { it.lat }.average(), c.map { it.lon }.average()) }
        }
    }

    companion object {
        /** Worked out once for the whole app, also for widgets. */
        @Volatile
        private var sharedStops: List<StopChoice>? = null

        private val DASH = Regex("""\s+[-–]\s+""")

        internal fun patternsOf(
            line: BusLine, i: Int, dir: Direction, route: OsmRoute, info: DirectionInfo, today: java.time.LocalDate,
        ): List<TripPattern> {
            class Dep(val time: String, val day: Int, val services: List<String>)
            fun own(span: TripSpan, d: Dep): List<Int?>? =
                if (span.first != 0) null else TimeUtils.toMinutes(d.time)?.let { TripTimes.profile(span.route, it, d.services) }
            return (-1..1).flatMap { d ->
                val date = today.plusDays(d.toLong())
                val services = TripTimes.services(date)
                dir.departures(DayType.today(date), SchoolCalendar.isSchoolFree(date)).map { Dep(it, d, services) }
            }.groupBy { TripSpans.key(route, it.time) }.values
                .flatMap { same -> TripSpans.ofTime(route, dir, same[0].time)?.let { span -> same.map { span to it } }.orEmpty() }
                // The same way, and the same minutes between stops (the city's schedule differs bus to bus)
                .groupBy { (span, d) ->
                    listOf(System.identityHashCode(span.route), span.first, span.last, own(span, d)?.let { System.identityHashCode(it) } ?: 0)
                }.values
                .mapNotNull { same ->
                    val span = same[0].first
                    val minutes = own(span, same[0].second)
                    val offs = span.route.stops.indices.map { k -> minutes?.getOrNull(k) ?: span.route.stops[k].offset }
                    val start = offs[span.first] ?: return@mapNotNull null
                    val base = span.route.stops[span.first].offset ?: return@mapNotNull null
                    TripPattern(
                        line.id, line.number, i, info.badge, if (WayNames.isLoop(route)) info.text else WayNames.destination(dir, route, span),
                        span.route.stops.subList(span.first, span.last + 1)
                            .mapIndexed { k, s -> s.copy(name = nice(s.name), offset = offs[span.first + k]?.minus(start)) },
                        same.mapNotNull { (_, d) -> TimeUtils.toMinutes(d.time)?.plus(d.day * 1440) }.distinct().sorted(),
                        base,
                    )
                }
        }

        /** Between the destination and "from …" in a bus's text. */
        const val FROM_MARK = " · "

        /** "AERODROM" → "Aerodrom" (GTFS names are all capitals). */
        fun nice(name: String): String {
            val t = name.trim()
            if (t.any { it.isLowerCase() }) return t
            return t.lowercase().split(" ").joinToString(" ") { w -> w.replaceFirstChar { it.titlecase() } }
        }

        private const val MATCH_RADIUS_M = 40.0
        /** City centre: Trg kralja Milana. */
        private const val CENTER_LAT = 43.32130
        private const val CENTER_LON = 21.89570
        /** Inside this, "toward / away from the centre" doesn't mean much. */
        private const val CENTER_RADIUS_M = 400.0
        /** A bus "goes through the centre" if its route has a stop this close to Trg kralja Milana. */
        private const val CENTER_PASS_M = 600.0
        /** Stops closer than this to the exact spot are the same stop (same side of the street). */
        private const val SAME_STOP_M = 8.0
        private const val KEY = "favorite_stops"

        private fun metres(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
            val dLat = (lat2 - lat1) * 111_320.0
            val dLon = (lon2 - lon1) * 111_320.0 * cos(Math.toRadians(lat1))
            return sqrt(dLat * dLat + dLon * dLon)
        }

        private val listJson = Json { ignoreUnknownKeys = true }

        /** Favorite stops (shared with the widget). */
        fun favorites(context: Context): List<FavoriteStop> = runCatching {
            val raw = PinStore.prefs(context).getString(KEY, null) ?: return emptyList()
            listJson.decodeFromString(ListSerializer(FavoriteStop.serializer()), raw)
        }.getOrDefault(emptyList())

        fun setFavorites(context: Context, stops: List<FavoriteStop>) {
            PinStore.prefs(context).edit {
                putString(KEY, listJson.encodeToString(ListSerializer(FavoriteStop.serializer()), stops))
            }
        }

        /** Adds or removes; returns true if the stop is now a favorite. */
        fun toggle(context: Context, stop: FavoriteStop): Boolean {
            val list = favorites(context)
            val exists = list.any { it.key == stop.key }
            setFavorites(context, if (exists) list.filterNot { it.key == stop.key } else list + stop)
            return !exists
        }
    }
}
