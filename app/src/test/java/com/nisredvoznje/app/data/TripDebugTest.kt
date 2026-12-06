package com.nisredvoznje.app.data

import kotlinx.serialization.json.Json
import org.junit.Test
import java.io.File

/** Throwaway: line 3 ways and their minutes. */
class TripDebugTest {
    private val json = Json { ignoreUnknownKeys = true }
    private val gtfs = json.decodeFromString(GtfsRouteBundle.serializer(), File("src/main/assets/gtfs_routes.json").readText()).lines
    private val lines = json.decodeFromString(TimetableBundle.serializer(), File("src/main/assets/fallback_timetable.json").readText()).lines

    @Test fun dump() {
        val line = lines.first { it.number == "3" && it.group == LineGroup.CITY }
        val routes = cityRoutes(gtfs, line)
        routes.forEach { r ->
            println("DBG ROUTE ${r.from} -> ${r.to}: " + r.stops.joinToString(" | ") { "${it.name}+${it.offset}" })
        }
        line.directions.forEachIndexed { i, dir ->
            val route = pickRoute(routes, dir, i) ?: return@forEachIndexed
            route.ways.forEach { w -> println("DBG WAY dir$i ${w.from} -> ${w.to}: " + w.stops.joinToString(" | ") { "${it.name}+${it.offset}" }) }
            listOf("", "*", "**", "***", "****").forEach { m ->
                val s = TripSpans.of(route, dir, m)
                println("DBG SPAN dir$i '$m' -> " + (s?.let { "${it.route.from}->${it.route.to} [${it.route.stops[it.first].name}..${it.route.stops[it.last].name}]" } ?: "null"))
            }
        }
    }
}
