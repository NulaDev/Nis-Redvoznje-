package com.nisredvoznje.app.data

/** Names on jgpnis.rs ("GAB. REKA (PASI POLJANA)") against the city's route names ("Gabrovačka reka"). */
object PlaceNames {
    fun words(name: String): List<String> = name.searchKey().replace("-", "")
        .split(Regex("[^\\p{L}]+")).filter { it.isNotEmpty() }

    /** Same word, also shortened ("n." = novo) or in another grammatical case ("trga" = trg). */
    private fun same(a: String, b: String): Boolean {
        val n = minOf(a.length, b.length, 3)
        return a.take(n) == b.take(n)
    }

    /** Are all words of [name] found, in order, in [stop]? */
    fun covers(name: String, stop: String): Boolean {
        val left = words(stop).toMutableList()
        val w = words(name)
        if (w.isEmpty()) return false
        for (x in w) {
            val i = left.indexOfFirst { same(x, it) }
            if (i < 0) return false
            repeat(i + 1) { left.removeAt(0) }
        }
        return true
    }

    /** 0..1: how much of [name] is in [other]; short words count less. */
    fun score(name: String, other: String): Double {
        val w = words(name)
        val o = words(other)
        if (w.isEmpty() || o.isEmpty()) return 0.0
        val total = w.sumOf { it.length.coerceAtMost(4) }
        return w.filter { x -> o.any { same(x, it) } }.sumOf { it.length.coerceAtMost(4) }.toDouble() / total
    }

    private val DASH = Regex("""\s+[-–]\s+""")
    fun ends(d: Direction?): Pair<String, String> {
        val parts = d?.name?.split(DASH).orEmpty().map { it.trim() }.filter { it.isNotEmpty() }
        return parts.firstOrNull().orEmpty() to parts.lastOrNull().orEmpty()
    }

    /** How well [r] runs the way [d] does (its start and its end). */
    fun fit(r: OsmRoute, d: Direction?): Double {
        val (a, b) = ends(d)
        val from = r.from.ifBlank { r.stops.firstOrNull()?.name.orEmpty() }
        val to = r.to.ifBlank { r.stops.lastOrNull()?.name.orEmpty() }
        return score(a, from) + maxOf(score(b, to), score(b, r.name))
    }
}

/**
 * City routes for a line. When the timetable ends somewhere else than the city's route for that number
 * but the "A" variant fits (line 11 now runs only to Trg Pavla Stojkovića, as 11A does), that one is used.
 */
fun cityRoutes(gtfs: Map<String, List<OsmRoute>>, line: BusLine): List<OsmRoute> {
    val own = gtfs[line.number].orEmpty()
    val alt = gtfs[line.number + "A"].orEmpty()
    if (own.isEmpty() || alt.isEmpty() || line.directions.isEmpty()) return own
    fun total(routes: List<OsmRoute>) = line.directions.sumOf { d -> routes.maxOf { PlaceNames.fit(it, d) } }
    return if (total(alt) > total(own) + 0.5) alt else own
}

/** Which part of a route a trip runs: stop indexes of its first and last stop. */
data class TripSpan(val first: Int, val last: Int)

/**
 * Footnotes of the timetable: "** saobraća od Šivare do MIN-ovog naselja" = runs only that part,
 * and its time is the time at Šivara.
 */
object TripSpans {
    private val RUNS = Regex("""(?:saobrac\w*|krec\w*)\s*(.*)$""")
    private val FROM = Regex("""^(?:od|iz|sa)\s+(.+?)(?:\s+do\s+.+)?$""")
    private val TO = Regex("""(?:^|\s)do\s+(.+)$""")

    /** null = can't tell which part it runs. */
    fun of(route: OsmRoute, dir: Direction, marker: String): TripSpan? {
        val full = TripSpan(0, normalEnd(route, dir))
        if (marker.isEmpty()) return full
        val note = dir.notes.firstOrNull { n -> n.trimStart().takeWhile { it == '*' } == marker } ?: return null
        val text = note.trimStart('*', ' ', '-', '–', '\u00a0').replace('\u00a0', ' ').searchKey().replace(Regex("\\s+"), " ").trim()
        // Only on some days: the app doesn't know which ones
        if ("petk" in text || "radnim dan" in text) return null
        if ("svrac" in text) return full // a small detour on the way
        val part = RUNS.find(text)?.groupValues?.get(1)?.trim() ?: return if (text.startsWith("nocni")) full else null
        val from = FROM.find(part)?.groupValues?.get(1)
        val to = TO.find(part)?.groupValues?.get(1)
        if (from == null && to == null) return null
        val (startName, endName) = PlaceNames.ends(dir)
        val a = if (from == null) 0 else stop(route, from) ?: if (PlaceNames.covers(from, startName)) 0 else return null
        val b = if (to == null) full.last
            else stop(route, to) ?: if (PlaceNames.covers(to, endName)) branchEnd(route, to) ?: full.last else return null
        return if (a < b) TripSpan(a, b) else null
    }

    // The city's data has one route per line and direction, but these lines split near the end.
    // Past the split it isn't known which stops a trip serves, so it counts only up to there.

    /** Line 2: the route in the data goes to Skopska; the other trips turn off to Donja Vrežina after Durlan. */
    private fun normalEnd(route: OsmRoute, dir: Direction): Int {
        val end = PlaceNames.ends(dir).second
        if (PlaceNames.covers("Skopska", route.to) && !PlaceNames.covers("Skopska", end)) {
            route.stops.indexOfFirst { it.name.searchKey() == "durlan" }.takeIf { it > 0 }?.let { return it }
        }
        return route.stops.lastIndex
    }

    /** Line 6: the route in the data goes to Duvanište; trips to Skopska are sure only up to Krive livade. */
    private fun branchEnd(route: OsmRoute, to: String): Int? =
        if (PlaceNames.covers(to, "Skopska") && !PlaceNames.covers(to, route.to)) stop(route, "Krive livade") else null

    /** The one stop with that name; null when there is none, or more than one. */
    private fun stop(route: OsmRoute, name: String): Int? {
        val hits = route.stops.indices.filter { PlaceNames.covers(name, route.stops[it].name) }
        return hits.singleOrNull()
            ?: hits.filter { PlaceNames.words(route.stops[it].name).size == PlaceNames.words(name).size }.singleOrNull()
    }

    /** When the trip leaving at [time] ("05:30**") is at stop [index]; null = it doesn't come there (or unknown). */
    fun at(route: OsmRoute, dir: Direction, time: String, index: Int): Int? {
        val t = TimeUtils.toMinutes(time) ?: return null
        val span = of(route, dir, TimeUtils.marker(time)) ?: return null
        if (index !in span.first..span.last) return null
        val here = route.stops[index].offset ?: return null
        val start = route.stops[span.first].offset ?: return null
        return t + here - start
    }

    /** All times at stop [index] on [date] (minutes since its midnight). */
    fun timesOn(route: OsmRoute, dir: Direction, index: Int, date: java.time.LocalDate): List<Int> {
        val known = HashMap<String, TripSpan?>()
        return dir.departures(DayType.today(date), SchoolCalendar.isSchoolFree(date)).mapNotNull { time ->
            val t = TimeUtils.toMinutes(time) ?: return@mapNotNull null
            val span = known.getOrPut(TimeUtils.marker(time)) { of(route, dir, TimeUtils.marker(time)) } ?: return@mapNotNull null
            val here = route.stops[index].offset ?: return@mapNotNull null
            val start = route.stops[span.first].offset ?: return@mapNotNull null
            if (index in span.first..span.last) t + here - start else null
        }
    }

    /** Next [count] times at stop [index] from [now] on (also last night's buses just after midnight). */
    fun upcoming(route: OsmRoute, dir: Direction, index: Int, now: Int, count: Int, date: java.time.LocalDate): List<Int> {
        val today = timesOn(route, dir, index, date).filter { it >= now && it < now + 20 * 60 }
        val night = if (now < 5 * 60) timesOn(route, dir, index, date.minusDays(1)).map { it - 1440 }.filter { it >= now } else emptyList()
        return (today + night).distinct().sorted().take(count)
    }
}
