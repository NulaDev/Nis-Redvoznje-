package com.nisredvoznje.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Night buses ("24:15") and the day rules, so a change never hides buses after midnight. */
class NightBusTest {
    private val dir = Direction(
        label = "",
        name = "TRG - BUBANJ",
        weekday = listOf("05:30", "12:00", "23:50", "24:15"),
        saturday = listOf("06:00", "24:40"),
        sunday = listOf("07:00", "13:00"),
    )
    private val tuesday = LocalDate.of(2026, 12, 8)
    private val wednesday = LocalDate.of(2026, 12, 9)

    @Test fun timeHelpers() {
        assertEquals(1455, TimeUtils.toMinutes("24:15"))
        assertEquals(425, TimeUtils.toMinutes("07:05*"))
        assertEquals("*", TimeUtils.marker("07:05*"))
        assertEquals("00:15", TimeUtils.format(1455))
        assertEquals("24:15", TimeUtils.store(1455))
        // 00:10 now, the 24:15 bus comes in 5 minutes
        assertEquals(5, TimeUtils.waitMinutes(1455, 10))
    }

    @Test fun lateEveningShowsTheBusAfterMidnight() {
        val next = dir.upcomingAt(offset = 0, now = 23 * 60 + 55, count = 3, date = tuesday)
        assertTrue("24:15 should be next at 23:55, got $next", 1455 in next)
    }

    @Test fun justAfterMidnightYesterdaysNightBusStillComes() {
        // 00:10 on Wednesday: Tuesday's 24:15 bus (00:15) is still to come
        val next = dir.upcomingAt(offset = 0, now = 10, count = 3, date = wednesday)
        assertTrue("00:15 should still come at 00:10, got $next", 15 in next)
    }

    @Test fun offsetMovesTheNightBusToo() {
        // A stop 7 minutes from the start: the 24:15 bus passes at 00:22
        val next = dir.upcomingAt(offset = 7, now = 10, count = 3, date = wednesday)
        assertTrue("00:22 expected, got $next", 22 in next)
    }

    @Test fun publicHolidayUsesSundayTimetable() {
        // 1 January: Sunday buses, even on a weekday
        val newYear = LocalDate.of(2027, 1, 1)
        val next = dir.upcomingAt(offset = 0, now = 6 * 60, count = 2, date = newYear)
        assertEquals(listOf(7 * 60, 13 * 60), next)
    }
}
