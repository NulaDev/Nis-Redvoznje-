package com.nisredvoznje.app.data

/** One way a line runs, for the pills on its map: direction [dirIndex] along [way], named by its ends. */
class WayChoice(val dirIndex: Int, val way: OsmRoute, val from: String, val to: String) {
    /** Another choice ends at the same place: the start tells them apart. */
    var showFrom: Boolean = false
        internal set
}

/** Names for where trips really start and end ("Skopska", not just the line's usual end). */
object WayNames {
    private val EXTRA = Regex("""\s+-\s+(od centra|ka centru|parking)$|\s+(okretnica|trafo)$|\s*\(raskrsnica\)$""", RegexOption.IGNORE_CASE)

    fun clean(stop: String): String = StopArrivals.nice(stop.replace(EXTRA, "").replace("DELISJKI", "DELIJSKI"))

    private fun equal(a: String, b: String) =
        PlaceNames.words(a).size == PlaceNames.words(clean(b)).size && PlaceNames.covers(a, clean(b))

    private val DASH = Regex("""\s+[-–]\s+""")
    private fun parts(d: Direction) = d.name.split(DASH).map { it.trim() }.filter { it.isNotEmpty() }

    private fun name(d: Direction, main: OsmRoute, way: OsmRoute, end: (OsmRoute) -> String, usual: String): String {
        // The name on jgpnis.rs, unless it's really another way's end (line 6 "… - SKOPSKA" also runs to Duvanište)
        val taken = main.variants.any { end(it) != end(main) && equal(usual, end(it)) }
        if (end(way) == end(main) && !taken && usual.isNotBlank()) return StopArrivals.nice(usual)
        return parts(d).firstOrNull { equal(it, end(way)) }?.let { StopArrivals.nice(it) } ?: clean(end(way))
    }

    fun end(d: Direction, main: OsmRoute, way: OsmRoute) = name(d, main, way, { it.to }, PlaceNames.ends(d).second)
    fun start(d: Direction, main: OsmRoute, way: OsmRoute) = name(d, main, way, { it.from }, PlaceNames.ends(d).first)

    fun isLoop(r: OsmRoute) = r.from.isNotBlank() && r.from.searchKey() == r.to.searchKey()

    /** Where a trip ends. */
    fun destination(d: Direction, main: OsmRoute, span: TripSpan): String =
        if (span.last < span.route.stops.lastIndex) clean(span.route.stops[span.last].name) else end(d, main, span.route)

    /** The ways that some trip in the timetable runs, the usual one first; one per start and end. */
    fun used(d: Direction, main: OsmRoute): List<OsmRoute> {
        val markers = (d.weekday + d.saturday + d.sunday + d.schoolWeekday + d.breakWeekday).map { TimeUtils.marker(it) }.distinct()
        val ways = markers.sortedBy { it.length }.mapNotNull { TripSpans.of(main, d, it)?.route }
        // The usual one first, then by how many buses run that way
        val count = java.util.IdentityHashMap<OsmRoute, Int>()
        (d.weekday + d.saturday + d.sunday).groupBy { TimeUtils.marker(it) }
            .forEach { (m, t) -> TripSpans.of(main, d, m)?.route?.let { count[it] = (count[it] ?: 0) + t.size } }
        return ways.ifEmpty { listOf(main) }.sortedWith(compareBy({ if (it === main) 0 else 1 }, { -(count[it] ?: 0) })).distinctBy { it.from to it.to }
    }

    fun choices(line: BusLine, routeOf: (Int) -> OsmRoute?): List<WayChoice> {
        val all = line.directions.flatMapIndexed { i, d ->
            val main = routeOf(i) ?: return@flatMapIndexed emptyList()
            used(d, main).map { WayChoice(i, it, start(d, main, it), end(d, main, it)) }
        }
        all.forEach { c -> c.showFrom = all.any { it !== c && it.dirIndex == c.dirIndex && it.to == c.to } }
        return all
    }
}
