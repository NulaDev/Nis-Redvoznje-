package com.nisredvoznje.app.data

import org.junit.Test
import java.net.URL
import java.util.zip.ZipInputStream

/** Throwaway: do the city's trips take different minutes at different times of day? */
class TripDebugTest {
    private fun csv(text: String): List<Map<String, String>> {
        val rows = ArrayList<List<String>>()
        text.removePrefix("﻿").lineSequence().filter { it.isNotBlank() }.forEach { line ->
            val out = ArrayList<String>(); val sb = StringBuilder(); var q = false
            for (c in line) when {
                c == '"' -> q = !q
                c == ',' && !q -> { out += sb.toString(); sb.clear() }
                c != '\r' -> sb.append(c)
            }
            out += sb.toString(); rows += out
        }
        val h = rows[0].map { it.trim() }
        return rows.drop(1).map { r -> h.indices.associate { h[it] to r.getOrElse(it) { "" }.trim() } }
    }

    @Test fun dump() {
        val files = HashMap<String, String>()
        ZipInputStream(URL("https://data.gov.rs/sr/datasets/r/b8fdbafe-10af-4b1a-a647-5f50e1dd33fb").openStream()).use { z ->
            while (true) { val e = z.nextEntry ?: break; files[e.name.substringAfterLast('/')] = z.readBytes().toString(Charsets.UTF_8) }
        }
        println("DBG files ${files.keys}")
        val routes = csv(files["routes.txt"]!!).associateBy { it["route_id"]!! }
        val stops = csv(files["stops.txt"]!!).associateBy { it["stop_id"]!! }
        val trips = csv(files["trips.txt"]!!)
        val st = csv(files["stop_times.txt"]!!).groupBy { it["trip_id"]!! }
        fun min(s: String?): Int? = s?.split(":")?.takeIf { it.size == 3 }?.let { it[0].toInt() * 60 + it[1].toInt() }
        // per route+direction+stop pattern: run time of each trip, by its start hour
        val groups = trips.groupBy { t ->
            val seq = st[t["trip_id"]].orEmpty().sortedBy { it["stop_sequence"]!!.toInt() }.map { it["stop_id"] }
            Triple(routes[t["route_id"]]?.get("route_short_name") ?: "?", t["direction_id"], seq)
        }
        for ((k, ts) in groups.entries.sortedBy { it.key.first.padStart(4, '0') + it.key.second }) {
            if (ts.size < 4) continue
            val runs = ts.mapNotNull { t ->
                val s = st[t["trip_id"]].orEmpty().sortedBy { it["stop_sequence"]!!.toInt() }
                val a = min(s.first()["departure_time"].orEmpty().ifEmpty { s.first()["arrival_time"] }) ?: return@mapNotNull null
                val b = min(s.last()["arrival_time"].orEmpty().ifEmpty { s.last()["departure_time"] }) ?: return@mapNotNull null
                Triple(a, b - a, t["service_id"])
            }.sortedBy { it.first }
            val first = stops[k.third.first()]?.get("stop_name"); val last = stops[k.third.last()]?.get("stop_name")
            val first3 = trips.firstOrNull { ts.contains(it) }?.let { t -> runs.firstOrNull() }
            val distinct = runs.map { it.second }.distinct().sorted()
            println("DBG line ${k.first} dir ${k.second} $first -> $last (${k.third.size} stops, ${runs.size} trips): run minutes ${distinct}; first-in-file trip runs ${ts.first().let { t -> runs.firstOrNull { true }?.second }}")
            if (distinct.size > 1) {
                val byHour = runs.groupBy { it.first / 60 % 24 }.toSortedMap().map { (h, l) -> "$h:${l.map { it.second }.distinct().joinToString("/")}" }
                println("DBG    by hour: ${byHour.joinToString(" ")}")
            }
        }
        // Line 3 towards Brzi Brod: minutes from Nas. R. Jović (ka centru) to Trg kralja Milana for each trip
        trips.filter { routes[it["route_id"]]?.get("route_short_name") == "3" }.forEach { t ->
            val s = st[t["trip_id"]].orEmpty().sortedBy { it["stop_sequence"]!!.toInt() }
            val a = s.firstOrNull { stops[it["stop_id"]]?.get("stop_name")?.startsWith("NASELJE Ratko") == true }
            val b = s.firstOrNull { stops[it["stop_id"]]?.get("stop_name") == "Trg kralja Milana" }
            if (a != null && b != null && s.indexOf(a) < s.indexOf(b))
                println("DBG L3 ${t["service_id"]} ${a["departure_time"]} -> ${b["arrival_time"]}: ${min(b["arrival_time"])!! - min(a["departure_time"])!!} min")
        }
    }
}
