package com.nisredvoznje.app.data

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Directions as named on jgpnis.rs (December 2026) against the bundled routes. */
class RoutesTest {
    private val gtfs = Json { ignoreUnknownKeys = true }
        .decodeFromString(GtfsRouteBundle.serializer(), File("src/main/assets/gtfs_routes.json").readText()).lines

    private fun line(n: String, vararg dirs: String, notes: List<String> = emptyList()) =
        BusLine("c-$n", n, dirs[0], group = LineGroup.CITY, directions = dirs.mapIndexed { i, d -> Direction("AB"[i].toString(), d, notes = notes) })

    private fun route(l: BusLine, i: Int) = pickRoute(cityRoutes(gtfs, l), l.directions[i], i)!!

    private val expected = listOf(
        Triple(line("1", "NIŠKA BANJA - MINOVO NASELJE", "MINOVO NASELJE - NIŠKA BANJA"), "NIŠKA BANJA", "MINOVO NASELJE I"),
        Triple(line("2", "BUBANJ - DONJA VREŽINA", "DONJA VREŽINA - BUBANJ"), "Bubanj", "DONJA VREŽINA"),
        Triple(line("3", "BRZI BROD - NAS. R. JOVIĆ", "NAS. R. JOVIĆ - BRZI BROD"), "BRZI BROD", "NASELJE Ratko Jović - ka centru"),
        Triple(line("4", "ČALIJE - BUBANJ", "BUBANJ - ČALIJE"), "ČALIJE", "Bubanj"),
        Triple(line("5", "ŽEL. STANICA - BULEVAR SV. PANTELEJMONA", "BULEVAR SV. PANTELEJMONA - ŽEL. STANICA"), "Železnička stanica", "SOMBORSKA - Despota Đurđa"),
        Triple(line("6", "ŽEL. STANICA - DUVANIŠTE - SKOPSKA", "DUVANIŠTE - SKOPSKA - ŽEL. STANICA"), "Železnička stanica", "DUVANIŠTE"),
        Triple(line("7", "63. Padobranske brigade - KALAČ B.", "KALAČ B. - 63. Padobranske brigade"), "Sarajevska - ložionica", "Kalač brdo"),
        Triple(line("8", "GAB. REKA (PASI POLJANA) - N.GROBLJE", "N.GROBLJE - GAB. REKA (PASI POLJANA)"), "Gabrovačka reka", "NOVO GROBLJE"),
        Triple(line("9", "MOKRANJČEVA - B. BJEGOVIĆ", "B. BJEGOVIĆ - MOKRANJČEVA"), "Mokranjčeva", "PODVINIK II"),
        Triple(line("10", "NASELJE „9. maj“ - EKONOMSKA ŠKOLA", "EKONOMSKA ŠKOLA - NASELJE „9. maj“"), "Naselje \"9. maj\" MK", "Ekonomska škola"),
        Triple(line("11", "MEDOŠEVAC - TRG PAVLA STOJKOVIĆA", "TRG PAVLA STOJKOVIĆA - MEDOŠEVAC"), "Medoševac okretnica", "Trg Pavla Stojkovića"),
        Triple(line("12", "DONJI KOMREN - NJEGOŠEVA", "NJEGOŠEVA - DONJI KOMREN"), "DONJI KOMREN", "Njegoševa"),
        Triple(line("13", "TRG K. ALEKSANDRA - BUL. NEMANJIĆA - DELIJSKI VIS", "DELIJSKI VIS - BUL. NEMANJIĆA - TRG K. ALEKSANDRA"), "Trg kralja Aleksandra", "Ćele Kula 1"),
        Triple(line("36", "TRG K. ALEKSANDRA - MRAMOR", "MRAMOR - TRG K. ALEKSANDRA"), "Trg kralja Aleksandra", "MRAMOR"),
    )

    @Test fun everyDirectionHasItsRoute() = expected.forEach { (l, a, b) ->
        assertEquals(l.number, a, route(l, 0).from)
        assertEquals(l.number, b, route(l, 1).from)
    }

    @Test fun bothLoopsOf34() {
        val l = line("34", "AERODROM - A. STANICA – Ž.STANICA - AERODROM", "AERODROM - Ž. STANICA – A.STANICA - AERODROM")
        assertTrue(route(l, 0) !== route(l, 1))
    }

    @Test fun partOfRouteAndItsTime() {
        val l = line("1", "NIŠKA BANJA - MINOVO NASELJE", "MINOVO NASELJE - NIŠKA BANJA", notes = listOf("** saobraćaju od Šivare do MIN-ovog naselja"))
        val r = route(l, 0)
        val d = l.directions[0]
        fun at(time: String, shift: Int) = TripSpans.at(r, d, time) { w -> w.stops.indexOfFirst { it.name == "Šivara" } + shift }
        assertEquals(330, at("05:30**", 0)) // the time is the one at Šivara
        assertNull(at("05:30**", -1))
        assertNull("unknown footnote", at("05:30***", 0))
    }

    private fun ends(l: BusLine, i: Int, marker: String) = TripSpans.of(route(l, i), l.directions[i], marker)?.let { it.route.stops[it.first].name to it.route.stops[it.last].name }

    @Test fun variantsFromFootnotes() {
        val two = line("2", "BUBANJ - DONJA VREŽINA", "DONJA VREŽINA - BUBANJ", notes = listOf("* saobraćaju DO DONJE VREŽINE 1", "** saobraćaju do Skopske"))
        assertEquals("Bubanj" to "DONJA VREŽINA", ends(two, 0, ""))
        assertEquals("Bubanj" to "DONJA VREŽINA 1", ends(two, 0, "*"))
        assertEquals("Bubanj" to "SKOPSKA", ends(two, 0, "**"))
        val six = line("6", "ŽEL. STANICA - DUVANIŠTE - SKOPSKA", "DUVANIŠTE - SKOPSKA - ŽEL. STANICA", notes = listOf("* saobraćaju do SKOPSKE", "** saobraćaju od SKOPSKE"))
        assertEquals("Železnička stanica" to "DUVANIŠTE", ends(six, 0, ""))
        assertEquals("Železnička stanica" to "SKOPSKA", ends(six, 0, "*"))
        assertEquals("SKOPSKA" to "Železnička stanica - parking", ends(six, 1, "**"))
        val three = line("3", "BRZI BROD - NAS. R. JOVIĆ", "NAS. R. JOVIĆ - BRZI BROD", notes = listOf("* Polasci označeni zvezdicom kreću iz Suvog Dola", "*** Polasci označeni zvezdicom saobraćaju do Velproa", "** svraćaju u Suvi Do"))
        assertEquals("SUVI DO trafo" to "NASELJE Ratko Jović - od centra", ends(three, 0, "*"))
        assertEquals("BRZI BROD" to "VELPRO (raskrsnica)", ends(three, 0, "***"))
        assertTrue(TripSpans.of(route(three, 0), three.directions[0], "**")!!.route.stops.any { it.name.startsWith("SUVI DO") })
        val thirteen = line("13", "TRG K. ALEKSANDRA - BUL. NEMANJIĆA - DELIJSKI VIS", "DELIJSKI VIS - BUL. NEMANJIĆA - TRG K. ALEKSANDRA", notes = listOf("* saobraćaju do ulice Marina Držića"))
        assertEquals("Trošarina", ends(thirteen, 0, "")!!.second)
        assertEquals("DELISJKI VIS", ends(thirteen, 0, "*")!!.second)
    }

    @Test fun pillsOfLine6() {
        val six = BusLine("c-6", "6", "6", group = LineGroup.CITY, directions = listOf(
            Direction("A", "ŽEL. STANICA - DUVANIŠTE - SKOPSKA", weekday = listOf("05:00", "05:10*"), notes = listOf("* saobraćaju do SKOPSKE")),
            Direction("B", "DUVANIŠTE - SKOPSKA - ŽEL. STANICA", weekday = listOf("05:00", "05:10*"), notes = listOf("* saobraćaju od SKOPSKE")),
        ))
        val c = WayNames.choices(six) { route(six, it) }
        assertEquals(listOf("Duvanište", "Skopska", "Žel. Stanica", "Žel. Stanica"), c.map { it.to })
        assertEquals(listOf("Duvanište", "Skopska"), c.drop(2).map { it.from })
        assertEquals(listOf(false, false, true, true), c.map { it.showFrom })
    }

    @Test fun suburbanLines() {
        val sub = Json { ignoreUnknownKeys = true }
            .decodeFromString(GtfsRouteBundle.serializer(), File("src/main/assets/suburban_routes.json").readText()).lines
        assertTrue(sub.size >= 36)
        val out = Direction("A", "NIŠ – Supovac - Sečanica")
        val back = Direction("B", "SEČANICA - SUPOVAC - Niš")
        assertEquals("Sečanica MK", pickRoute(sub.getValue("39"), out, 0)!!.to)
        assertEquals("Sečanica MK", pickRoute(sub.getValue("39"), back, 1)!!.from)
        // Only data toward Niš: no route the other way, rather than a backwards one
        assertNull(pickRoute(sub.getValue("18"), Direction("A", "NIŠ - Sićevo"), 0))
        assertEquals("PAS Niš", pickRoute(sub.getValue("18"), Direction("B", "SIĆEVO - Niš"), 1)!!.to)
        // Every stop has a place and a time
        assertTrue(sub.values.flatten().flatMap { it.ways }.all { w -> w.stops.all { it.lat != null && it.lon != null && it.offset != null } })
    }

    @Test fun pillLayout() {
        fun w(to: String, from: String = "X") = WayChoice(0, OsmRoute(to), from, to)
        val logic = com.nisredvoznje.app.ui.PillLogic
        assertEquals("Duvanište / Skopska", logic.direction(listOf(w("Duvanište"), w("Skopska"))))
        assertEquals("Žel. Stanica", logic.direction(listOf(w("Žel. Stanica", "Duvanište"), w("Žel. Stanica", "Skopska"))))
        assertEquals("Donja Vrežina +2", logic.direction(listOf(w("Donja Vrežina"), w("Donja Vrežina 1"), w("Skopska"))))
        assertEquals(1, logic.rows(listOf("Duvanište", "Skopska")).size)
        assertEquals(1, logic.rows(listOf("Velpro", "Suvi Do", "Brzi Brod")).size)
        assertEquals(2, logic.rows(listOf("Donja Vrežina", "Donja Vrežina 1", "Skopska")).size)
        assertTrue(logic.weight("Nas. R. Jović") > logic.weight("Velpro"))
    }

    @Test fun onlySomeDaysIsUnknown() {
        val l = line("4", "ČALIJE - BUBANJ", "BUBANJ - ČALIJE", notes = listOf("* noćni polazak – saobraća samo petkom"))
        assertNull(TripSpans.of(route(l, 0), l.directions[0], "*"))
    }

    @Test fun severalFootnotesInOneParagraph() {
        val html = "<div><p>*поласци означени звездицом саобраћају ДО ЛЕДЕНЕ СТЕНЕ<br>поласци означени ** саобраћају од Шиваре до МИН-овог насеља</p></div>"
        val notes = JgpNisPageParser.footnotes(org.jsoup.Jsoup.parse(html).selectFirst("div")!!)
        assertEquals(listOf("*", "**"), notes.map { it.takeWhile { c -> c == '*' } })
    }
}
