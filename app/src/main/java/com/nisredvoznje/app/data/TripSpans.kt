package com.nisredvoznje.app.data

/** Names on jgpnis.rs ("GAB. REKA (PASI POLJANA)") against the city's route names ("Gabrovačka reka"). */
object PlaceNames {
    fun words(name: String): List<String> = name.searchKey().replace("-", "")
        .split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }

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
    if (line.group == LineGroup.SUBURBAN) return if (GtfsData.mapped(line)) gtfs[GtfsData.key(line.number)].orEmpty() else emptyList()
    val own = gtfs[line.number].orEmpty()
    val alt = gtfs[line.number + "A"].orEmpty()
    if (own.isEmpty() || alt.isEmpty() || line.directions.isEmpty()) return own
    fun total(routes: List<OsmRoute>) = line.directions.sumOf { d -> routes.maxOf { PlaceNames.fit(it, d) } }
    return if (total(alt) > total(own) + 0.5) alt else own
}

/** Which way a trip runs ([route], one of the direction's ways) and its first and last stop there. */
class TripSpan(val route: OsmRoute, val first: Int, val last: Int)

/**
 * Footnotes of the timetable: "** saobraća od Šivare do MIN-ovog naselja" = runs only that part,
 * and its time is the time at Šivara.
 */
object TripSpans {
    private val RUNS = Regex("""(?:saobrac\w*|krec\w*|\bidu)\s*(.*)$""")
    private val FROM = Regex("""^(?:od|iz|sa)\s+(.+?)(?:\s+do\s+.+)?$""")
    private val TO = Regex("""(?:^|\s)do\s+(.+)$""")
    private val VISITS = Regex("""svrac\w*\s+u\s+(.+)$""")

    /** Names in footnotes for places the city's data calls differently (checked by comparing departure times). */
    private val ALIASES = listOf(Regex("""(?:ulice\s+)?marina drzica""") to "delisjki vis")

    private fun whole(r: OsmRoute) = TripSpan(r, 0, r.stops.lastIndex)

    /** Which way the trip leaving at [time] runs: by its exact time when the data has it, otherwise by its footnote. */
    fun ofTime(route: OsmRoute, dir: Direction, time: String): TripSpan? {
        if (route.byTime.isNotEmpty()) {
            val t = TimeUtils.toMinutes(time)?.let { TimeUtils.format(it) }
            route.ways.filter { t in it.byTime }.let { hits -> if (hits.size == 1) return whole(hits[0]) }
        }
        return of(route, dir, TimeUtils.marker(time))
    }

    /** Trips with the same key run the same way. */
    fun key(route: OsmRoute, time: String) = if (route.byTime.isEmpty()) TimeUtils.marker(time) else time

    /** null = can't tell which way it runs. */
    fun of(route: OsmRoute, dir: Direction, marker: String): TripSpan? {
        if (marker.isEmpty()) return whole(route)
        val note = dir.notes.firstOrNull { n -> n.trimStart().takeWhile { it == '*' } == marker } ?: return null
        var text = note.trimStart('*', ' ', '-', '–', '\u00a0').replace('\u00a0', ' ').searchKey().replace(Regex("\\s+"), " ").trim()
        ALIASES.forEach { (a, b) -> text = text.replace(a, b) }
        // Only on some days: the app doesn't know which ones
        if ("petk" in text || "radnim dan" in text) return null
        VISITS.find(text)?.let { m ->
            // A detour: the way with that stop, if the city's data has it; otherwise the usual one
            val place = m.groupValues[1]
            val detour = route.variants.firstOrNull { v ->
                v.from == route.from && v.to == route.to && v.stops.any { PlaceNames.covers(place, it.name) }
            }
            return whole(detour ?: route)
        }
        if ("svrac" in text) return whole(route)
        val part = RUNS.find(text)?.groupValues?.get(1)?.trim() ?: return if (text.startsWith("nocni")) whole(route) else null
        val from = FROM.find(part)?.groupValues?.get(1)
        val to = TO.find(part)?.groupValues?.get(1)
        if (from == null && to == null) return null
        // The way that really starts / ends there is best, then one that has the stop on the way
        val spans = route.ways.mapNotNull { r ->
            val a = if (from == null) 0 else stop(r, from, 0) ?: return@mapNotNull null
            val b = if (to == null) r.stops.lastIndex else stop(r, to, r.stops.lastIndex) ?: return@mapNotNull null
            if (a >= b) return@mapNotNull null
            var rank = 0
            if (from != null) rank += quality(r, from, a, 0)
            if (to != null) rank += quality(r, to, b, r.stops.lastIndex)
            // The other end is the usual one
            if (from == null && r.from == route.from) rank += 1
            if (to == null && r.to == route.to) rank += 1
            TripSpan(r, a, b) to rank
        }
        val top = spans.maxOfOrNull { it.second } ?: return null
        return spans.first { it.second == top }.first
    }

    private fun quality(r: OsmRoute, name: String, at: Int, end: Int): Int =
        (if (at == end) 4 else 0) + (if (PlaceNames.words(r.stops[at].name).size == PlaceNames.words(name).size) 2 else 0)

    /** The stop with that name: [end] if it fits, otherwise the only one; null when there is none, or more than one. */
    private fun stop(r: OsmRoute, name: String, end: Int): Int? {
        if (PlaceNames.covers(name, r.stops[end].name)) return end
        val hits = r.stops.indices.filter { PlaceNames.covers(name, r.stops[it].name) }
        return hits.singleOrNull()
            ?: hits.filter { PlaceNames.words(r.stops[it].name).size == PlaceNames.words(name).size }.singleOrNull()
    }

    /**
     * When a trip leaving at [t] with [span] is at stop [index] of its way; null = doesn't come there.
     * Uses that trip's own minutes from the city's schedule when known ([TripTimes]), else the usual ones.
     */
    private fun timeAt(span: TripSpan, t: Int, index: Int?, services: List<String>? = null): Int? {
        if (index == null || index !in span.first..span.last) return null
        val own = if (span.first == 0) TripTimes.profile(span.route, t, services) else null
        val here = own?.getOrNull(index) ?: span.route.stops[index].offset ?: return null
        val start = own?.getOrNull(span.first) ?: span.route.stops[span.first].offset ?: return null
        return t + here - start
    }

    /** When the trip leaving at [time] ("05:30**") is at a stop; [index] = where that stop is on each way. */
    fun at(route: OsmRoute, dir: Direction, time: String, index: (OsmRoute) -> Int?): Int? {
        val t = TimeUtils.toMinutes(time) ?: return null
        val span = ofTime(route, dir, time) ?: return null
        return timeAt(span, t, index(span.route))
    }

    /** All times at a stop on [date] (minutes since its midnight), with the way each trip runs. */
    fun timesOn(
        route: OsmRoute, dir: Direction, index: (OsmRoute) -> Int?, date: java.time.LocalDate,
        /** Footnote → way, kept by the caller so it's worked out once. */
        known: MutableMap<String, TripSpan?> = HashMap(),
    ): List<Pair<Int, TripSpan>> {
        val services = TripTimes.services(date)
        return dir.departures(DayType.today(date), SchoolCalendar.isSchoolFree(date)).mapNotNull { time ->
            val t = TimeUtils.toMinutes(time) ?: return@mapNotNull null
            val mark = key(route, time)
            val span = (if (mark in known) known[mark] else ofTime(route, dir, time).also { known[mark] = it }) ?: return@mapNotNull null
            timeAt(span, t, index(span.route), services)?.let { it to span }
        }
    }

    /** Times at a stop from [now] on, soonest first (also last night's buses just after midnight). */
    fun upcoming(route: OsmRoute, dir: Direction, index: (OsmRoute) -> Int?, now: Int, date: java.time.LocalDate, known: MutableMap<String, TripSpan?> = HashMap()): List<Pair<Int, TripSpan>> {
        val today = timesOn(route, dir, index, date, known).filter { it.first >= now && it.first < now + 20 * 60 }
        val night = if (now < 5 * 60) {
            timesOn(route, dir, index, date.minusDays(1), known).map { (t, s) -> t - 1440 to s }.filter { it.first >= now }
        } else emptyList()
        return (today + night).distinctBy { (t, s) -> t to System.identityHashCode(s) }.sortedBy { it.first }
    }
}

/**
 * The city's schedule gives every departure its own minutes between stops: slower at rush hour,
 * different late in the evening or on Sundays. Without them a line 3 bus at 22:10 on Sunday was
 * 4 minutes "faster" than it really is (one sample trip's minutes were used for every bus).
 */
object TripTimes {
    /** The city's service names for [date], best first (Friday and school breaks have their own). */
    fun services(date: java.time.LocalDate): List<String> = when (DayType.today(date)) {
        DayType.SUNDAY -> listOf("sun", "ss")
        DayType.SATURDAY -> listOf("sat", "ss", "fs")
        DayType.WEEKDAY -> buildList {
            val free = SchoolCalendar.isSchoolFree(date)
            if (date.dayOfWeek == java.time.DayOfWeek.FRIDAY) addAll(if (free) listOf("f_summer", "f", "fs") else listOf("f", "fs"))
            addAll(if (free) listOf("mtwtf_summer", "mtwtf") else listOf("mtwtf"))
        }
    }

    /**
     * Minutes from [way]'s first stop for the trip leaving it at [t] (its exact time, else a minute either side);
     * null = use the usual minutes. [services] null = any day.
     */
    fun profile(way: OsmRoute, t: Int, services: List<String>?): List<Int?>? {
        if (way.profiles.isEmpty()) return null
        val order = services.orEmpty().filter { it in way.timing } + way.timing.keys.filter { it !in services.orEmpty() }
        for (shift in intArrayOf(0, -1, 1)) {
            val key = TimeUtils.format(((t + shift) % 1440 + 1440) % 1440)
            val i = order.firstNotNullOfOrNull { way.timing[it]?.get(key) } ?: continue
            return way.profiles.getOrNull(i)?.takeIf { it.size == way.stops.size }
        }
        return null
    }
}
