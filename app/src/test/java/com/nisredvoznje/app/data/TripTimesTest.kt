package com.nisredvoznje.app.data

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate

/** Each departure has its own minutes between stops in the city's schedule (checked against Google Maps). */
class TripTimesTest {
    private val gtfs = Json { ignoreUnknownKeys = true }
        .decodeFromString(GtfsRouteBundle.serializer(), File("src/main/assets/gtfs_routes.json").readText()).lines

    private val line3 = BusLine(
        "c-3", "3", "BRZI BROD - NAS. R. JOVIĆ", group = LineGroup.CITY,
        directions = listOf(Direction("A", "BRZI BROD - NAS. R. JOVIĆ"), Direction("B", "NAS. R. JOVIĆ - BRZI BROD")),
    )

    /** Minutes from Naselje Ratko Jović to Trg kralja Milana for the line 3 bus leaving at [time] on [date]. */
    private fun ride(date: LocalDate, time: Int): List<Int> {
        val route = pickRoute(cityRoutes(gtfs, line3), line3.directions[1], 1)!!
        return route.ways.mapNotNull { w ->
            val p = TripTimes.profile(w, time, TripTimes.services(date)) ?: return@mapNotNull null
            val a = w.stops.indexOfFirst { it.name.startsWith("NASELJE Ratko") }
            val b = w.stops.indexOfFirst { it.name == "Trg kralja Milana" }
            if (a < 0 || b < 0) null else p[b]!! - p[a]!!
        }
    }

    @Test fun sundayEveningBusIsSlower() {
        // Sunday 6 Dec 2026, 22:10 from Naselje Ratko Jović: 14 min to Trg kralja Milana (as on Google Maps)
        assertTrue(ride(LocalDate.of(2026, 12, 6), 22 * 60 + 10).contains(14))
    }

    @Test fun servicesOfADay() {
        assertEquals(listOf("sun", "ss"), TripTimes.services(LocalDate.of(2026, 12, 6)))
        assertEquals(listOf("sat", "ss", "fs"), TripTimes.services(LocalDate.of(2026, 12, 5)))
        assertTrue(TripTimes.services(LocalDate.of(2026, 12, 4)).first().startsWith("f"))
    }

    @Test fun unknownTimeKeepsTheUsualMinutes() {
        val route = pickRoute(cityRoutes(gtfs, line3), line3.directions[1], 1)!!
        assertNull(TripTimes.profile(route, 3 * 60 + 33, listOf("sun")))
    }
}
