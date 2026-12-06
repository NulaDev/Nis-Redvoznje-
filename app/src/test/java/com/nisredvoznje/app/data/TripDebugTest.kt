package com.nisredvoznje.app.data

import kotlinx.serialization.json.Json
import org.junit.Test
import java.io.File

/** Throwaway: what the planner thinks lines 3 and 6 do around 22:00 on Sunday 6 Dec 2026. */
class TripDebugTest {
    private val json = Json { ignoreUnknownKeys = true }
    private val gtfs = json.decodeFromString(GtfsRouteBundle.serializer(), File("src/main/assets/gtfs_routes.json").readText()).lines
    private val lines = json.decodeFromString(TimetableBundle.serializer(), File("src/main/assets/fallback_timetable.json").readText()).lines

    @Test fun dump() {
        val day = java.time.LocalDate.of(2026, 12, 6)
        val out = StringBuilder()
        fun t(m: Int) = "%02d:%02d".format(m / 60 % 24, m % 60)
        val pats = HashMap<String, List<TripPattern>>()
        for (n in listOf("3", "6")) {
            val line = lines.first { it.number == n && it.group == LineGroup.CITY }
            val routes = cityRoutes(gtfs, line)
            line.directions.forEachIndexed { i, dir ->
                val route = pickRoute(routes, dir, i) ?: run { out.append("$n/$i no route\n"); return@forEachIndexed }
                out.append("== $n dir $i '${dir.name}' picked route ${route.from} -> ${route.to} (${route.stops.size} stops), ways=${route.ways.size} byTime=${route.byTime.size}\n")
                val ps = StopArrivals.patternsOf(line, i, dir, route, DirectionInfo(dir.label, dir.name), day)
                pats["$n/$i"] = ps
                ps.forEach { p ->
                    val near = p.departures.filter { it in 1290..1350 }
                    if (near.isEmpty()) return@forEach
                    out.append("  pattern towards '${p.towards}' base=${p.base} first='${p.stops.first().name}' last='${p.stops.last().name}' deps(first stop)=${near.map(::t)}\n")
                    out.append("    stops: " + p.stops.joinToString(" | ") { "${it.name}+${it.offset}" } + "\n")
                    // Same trip in the line screen ("times at this stop"): TripSpans.at on the picked route
                    near.forEach { dep ->
                        val raw = dir.sunday.firstOrNull { TimeUtils.toMinutes(it) == dep } ?: return@forEach
                        p.stops.forEachIndexed { k, s ->
                            if (k % 4 != 0) return@forEachIndexed
                            val key = s.name.searchKey()
                            val screen = TripSpans.at(route, dir, raw) { w ->
                                w.stops.indices.filter { StopArrivals.nice(w.stops[it].name).searchKey() == key }
                                    .minByOrNull { kotlin.math.abs((w.stops[it].offset ?: 0) - ((s.offset ?: 0) + p.base)) }
                            }
                            val planner = dep + (s.offset ?: 0)
                            if (screen != planner) out.append("    MISMATCH $raw at ${s.name}: planner ${t(planner)} screen ${screen?.let(::t)}\n")
                        }
                    }
                }
            }
        }
        // Where a 3 and a 6 share a stop (same name), around 22:00
        for ((k3, p3s) in pats.filterKeys { it.startsWith("3/") }) for ((k6, p6s) in pats.filterKeys { it.startsWith("6/") }) {
            for (p3 in p3s) for (p6 in p6s) {
                val common = p3.stops.map { it.name }.toSet().intersect(p6.stops.map { it.name }.toSet())
                if (common.isEmpty()) continue
                common.forEach { name ->
                    val o3 = p3.stops.first { it.name == name }.offset ?: return@forEach
                    val o6 = p6.stops.first { it.name == name }.offset ?: return@forEach
                    val a3 = p3.departures.filter { it in 1300..1340 }.map { it + o3 }
                    val d6 = p6.departures.filter { it + o6 in 1300..1400 }.map { it + o6 }
                    if (a3.isNotEmpty() && d6.isNotEmpty())
                        out.append("$k3 '${p3.towards}' -> $k6 '${p6.towards}' at '$name': 3 arrives ${a3.map(::t)}, 6 leaves ${d6.map(::t)} (6 first-stop deps ${p6.departures.filter { it + o6 in 1300..1400 }.map(::t)})\n")
                }
            }
        }
        throw AssertionError("\n" + out.toString().take(60_000))
    }
}
