package com.nisredvoznje.app.data

import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sqrt

/** A place to travel from / to: a station name (both sides of the street) or your position. */
data class TripPlace(val name: String, val lat: Double, val lon: Double, val isMe: Boolean = false)

/** One line direction the planner can ride. [departures] = minutes from the first stop, from today's midnight. */
class TripPattern(
    val lineId: String,
    val lineNumber: String,
    val dirIndex: Int,
    val badge: String,
    val towards: String,
    val stops: List<Stop>,
    val departures: List<Int>,
    /** Minutes from the route's first stop to this trip's first stop. */
    val base: Int = 0,
)

data class TripRide(
    val pattern: TripPattern,
    val from: String,
    val to: String,
    val fromOffset: Int,
    val board: Int,
    val alight: Int,
    val stopCount: Int,
    /** Minutes on foot to the boarding stop (from the start, or from the previous bus). */
    val walkBefore: Int,
)

data class Trip(val rides: List<TripRide>, val walkAfter: Int) {
    val leave: Int get() = rides.first().let { it.board - it.walkBefore }
    val arrive: Int get() = rides.last().alight + walkAfter
}

/**
 * Finds trips from place to place with city buses (up to [MAX_RIDES] buses), from the timetable and
 * the city's minutes between stops. Round by round: places reachable with 1 bus, then 2, then 3.
 * Times are minutes from today's midnight and may be past 24:00 (tomorrow). Plain Kotlin, no Android.
 */
object TripPlanner {
    const val MAX_RIDES = 3
    private const val ACCESS_M = 600.0
    private const val FAR_ACCESS_M = 2000.0
    private const val TRANSFER_M = 300.0
    /** Times are estimates: spare minutes to catch the next bus. */
    private const val TRANSFER_SPARE = 4
    private const val WALK_M_PER_MIN = 75.0
    /** Streets aren't straight lines. */
    private const val DETOUR = 1.3
    private const val HORIZON = 24 * 60
    private const val MAX_TRIPS = 6
    /** Closer than this, start and destination count as the same place: no buses. */
    const val SAME_PLACE_M = 300.0
    /** A bus has to save at least this many minutes over walking the whole way. */
    private const val MIN_SAVING = 5

    private class Node(val lat: Double, val lon: Double, val name: String)

    private class Label(
        val time: Int,
        val ride: TripRide?, // null = walked from the start
        val prev: Label?,
        /** Minutes walked since the last bus (or from the start). */
        val walked: Int,
    )

    fun metres(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = (lat2 - lat1) * 111_320.0
        val dLon = (lon2 - lon1) * 111_320.0 * cos(Math.toRadians(lat1))
        return sqrt(dLat * dLat + dLon * dLon)
    }

    /** Minutes on foot; a place's own stops (both sides of the street) count as being there. */
    fun walkMinutes(m: Double): Int = if (m <= 60) 0 else ceil(m * DETOUR / WALK_M_PER_MIN).toInt()

    fun samePlace(from: TripPlace, to: TripPlace): Boolean =
        metres(from.lat, from.lon, to.lat, to.lon) <= SAME_PLACE_M

    /** Minutes to walk the whole way (at least 1). */
    fun walkAll(from: TripPlace, to: TripPlace): Int =
        walkMinutes(metres(from.lat, from.lon, to.lat, to.lon)).coerceAtLeast(1)

    /**
     * A trip worth showing: clearly faster than walking the whole way, neither walk is as long as
     * just walking there, and no bus is boarded and left at the same station.
     */
    private fun useful(trip: Trip, walk: Int): Boolean =
        trip.arrive - trip.leave <= walk - MIN_SAVING &&
            trip.rides.first().walkBefore < walk &&
            trip.walkAfter < walk &&
            trip.rides.none { it.from == it.to }

    fun plan(from: TripPlace, to: TripPlace, patterns: List<TripPattern>, start: Int): List<Trip> {
        // Already there: nothing to ride
        if (samePlace(from, to)) return emptyList()
        val walk = walkAll(from, to)
        // Every stop position is one node
        val ids = HashMap<String, Int>()
        val nodes = ArrayList<Node>()
        val routes = patterns.map { p ->
            p.stops.map { s ->
                if (s.lat == null || s.lon == null || s.offset == null) -1
                else ids.getOrPut("%.5f,%.5f".format(java.util.Locale.ROOT, s.lat, s.lon)) {
                    nodes += Node(s.lat, s.lon, s.name)
                    nodes.size - 1
                }
            }
        }
        fun reach(lat: Double, lon: Double, max: Double): Map<Int, Int> = buildMap {
            nodes.forEachIndexed { i, n ->
                val m = metres(lat, lon, n.lat, n.lon)
                if (m <= max) put(i, walkMinutes(m))
            }
        }
        // Any spot on the map: with no stop close by, walk farther
        val access = reach(from.lat, from.lon, ACCESS_M).ifEmpty { reach(from.lat, from.lon, FAR_ACCESS_M) }
        val egress = reach(to.lat, to.lon, ACCESS_M).ifEmpty { reach(to.lat, to.lon, FAR_ACCESS_M) }
        if (access.isEmpty() || egress.isEmpty()) return emptyList()
        val footpaths = nodes.map { n ->
            nodes.indices.mapNotNull { j ->
                val m = metres(n.lat, n.lon, nodes[j].lat, nodes[j].lon)
                // Crossing the street takes a minute, even though it's close
                if (nodes[j] !== n && m <= TRANSFER_M) j to walkMinutes(m).coerceAtLeast(1) else null
            }
        }

        val found = ArrayList<Trip>()
        var t = start
        // Earliest trips first, then again for those who leave later
        for (attempt in 0 until 12) {
            val trips = search(patterns, routes, nodes, access, egress, footpaths, t)
                .filter { it.leave - start <= HORIZON }
            if (trips.isEmpty()) break
            found += trips.filter { useful(it, walk) }
            t = trips.minOf { it.leave } + 1
            if (best(found).size >= MAX_TRIPS) break
        }
        return best(found).take(MAX_TRIPS)
    }

    /** Drops trips that leave earlier, arrive later and need as many buses as another one. */
    private fun best(all: List<Trip>): List<Trip> {
        val list = all.distinctBy { tr -> tr.rides.map { listOf(it.pattern.lineId, it.pattern.dirIndex, it.board, it.alight) } }
        return list.filter { a ->
            list.none { b ->
                b !== a && b.leave >= a.leave && b.arrive <= a.arrive && b.rides.size <= a.rides.size &&
                    (b.leave > a.leave || b.arrive < a.arrive || b.rides.size < a.rides.size ||
                        list.indexOf(b) < list.indexOf(a))
            }
        }.sortedWith(compareBy({ it.arrive }, { it.rides.size }))
    }

    private fun search(
        patterns: List<TripPattern>,
        routes: List<List<Int>>,
        nodes: List<Node>,
        access: Map<Int, Int>,
        egress: Map<Int, Int>,
        footpaths: List<List<Pair<Int, Int>>>,
        start: Int,
    ): List<Trip> {
        var current = arrayOfNulls<Label>(nodes.size)
        val bestTime = IntArray(nodes.size) { Int.MAX_VALUE }
        access.forEach { (n, w) ->
            current[n] = Label(start + w, null, null, w)
            bestTime[n] = start + w
        }
        val out = ArrayList<Trip>()
        var bestArrival = Int.MAX_VALUE
        for (round in 1..MAX_RIDES) {
            val arrived = arrayOfNulls<Label>(nodes.size)
            patterns.forEachIndexed { pi, p ->
                val route = routes[pi]
                var dep: Int? = null
                var boardAt = -1
                var boardLabel: Label? = null
                for (i in route.indices) {
                    val n = route[i]
                    if (n < 0) continue
                    val offset = p.stops[i].offset!!
                    val trip = dep
                    if (trip != null && boardLabel != null) {
                        val time = trip + offset
                        if (time < bestTime[n] && time < bestArrival) {
                            bestTime[n] = time
                            val ride = TripRide(
                                p, p.stops[boardAt].name, p.stops[i].name, p.stops[boardAt].offset!!,
                                trip + p.stops[boardAt].offset!!, time, i - boardAt, boardLabel!!.walked,
                            )
                            arrived[n] = Label(time, ride, boardLabel, 0)
                        }
                    }
                    val here = current[n] ?: continue
                    val ready = here.time + if (here.ride == null && here.prev == null) 0 else TRANSFER_SPARE
                    val next = p.departures.firstOrNull { it + offset >= ready } ?: continue
                    if (trip == null || next < trip) {
                        dep = next
                        boardAt = i
                        boardLabel = here
                    }
                }
            }
            // At the destination?
            egress.entries
                .mapNotNull { (n, w) -> arrived[n]?.let { it to w } }
                .minByOrNull { (l, w) -> l.time + w }
                ?.let { (l, w) ->
                    if (l.time + w < bestArrival) {
                        bestArrival = l.time + w
                        val rides = generateSequence(l) { it.prev }.mapNotNull { it.ride }.toList().asReversed()
                        out += Trip(rides, w)
                    }
                }
            // Walk to other stops to change buses
            val walked = arrived.copyOf()
            arrived.forEachIndexed { n, l ->
                if (l != null) footpaths[n].forEach { (j, w) ->
                    val time = l.time + w
                    if (time < bestTime[j]) {
                        bestTime[j] = time
                        walked[j] = Label(time, null, l, w)
                    }
                }
            }
            current = walked
        }
        return out
    }
}
