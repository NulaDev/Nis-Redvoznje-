package com.nisredvoznje.app.reminder

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class WalkAlertTest {
    private val thu = LocalDate.of(2026, 12, 3)

    private fun alert(days: Set<Int>, arrive: Int = 795, walk: Int = 15, last: LocalDate? = null, on: Boolean = true) =
        WalkAlert(1, "X", 0.0, 0.0, days, arrive, walk, lastDay = last?.toEpochDay(), on = on)

    @Test fun sameDay() = assertEquals(thu.atTime(13, 0) to thu, alert(setOf(4)).next(thu.atTime(9, 0)))
    @Test fun nextWeekAfterItRang() = assertEquals(thu.plusDays(7).atTime(13, 0), alert(setOf(4)).next(thu.atTime(13, 0))!!.first)
    @Test fun skipsWeekend() = assertEquals(thu.plusDays(4), alert(setOf(1, 2, 3)).next(thu.atTime(14, 0))!!.second)
    @Test fun walkStartsBeforeMidnight() =
        assertEquals(thu.atTime(23, 55) to thu.plusDays(1), alert(setOf(5), 10, 15).next(thu.atTime(20, 0)))
    @Test fun sevenDaysOnly() {
        val a = alert((1..7).toSet(), last = thu.plusDays(6))
        var now = thu.atTime(9, 0)
        var n = 0
        while (true) { now = a.next(now)?.first ?: break; n++ }
        assertEquals(7, n)
    }
    @Test fun offOrNoDays() {
        assertNull(alert(setOf(4), on = false).next(thu.atTime(9, 0)))
        assertNull(alert(emptySet()).next(thu.atTime(9, 0)))
    }

    @Test fun waitsUntilTime() = assertEquals(WalkAlert.Due.WAIT, alert(setOf(4)).due(thu, thu.atTime(12, 59)))
    @Test fun ringsOnTime() = assertEquals(WalkAlert.Due.NOW, alert(setOf(4)).due(thu, thu.atTime(13, 0)))
    @Test fun lateStillRings() = assertEquals(WalkAlert.Due.NOW, alert(setOf(4)).due(thu, thu.atTime(13, 20)))
    @Test fun muchTooLate() = assertEquals(WalkAlert.Due.MISSED, alert(setOf(4)).due(thu, thu.atTime(13, 31)))
    @Test fun dueBeforeMidnight() =
        assertEquals(WalkAlert.Due.NOW, alert(setOf(5), 10, 15).due(thu.plusDays(1), thu.atTime(23, 56)))

    @Test fun switchingKeepsSevenDays() {
        val a = alert(setOf(4), last = thu.plusDays(3))
        assertEquals(a.lastDay, a.switched(false, thu).switched(true, thu.plusDays(1)).lastDay)
    }
    @Test fun finishedStartsSevenNewDays() =
        assertEquals(thu.plusDays(6).toEpochDay(), alert(setOf(4), last = thu.minusDays(1)).switched(true, thu).lastDay)
    @Test fun everyWeekStaysEveryWeek() = assertNull(alert(setOf(4)).switched(true, thu).lastDay)

    // ---- adapting to where you are: be there at 13:15, usual walk 15 min ----
    private val smart = alert(setOf(4)).copy(adaptive = true)

    @Test fun looksAheadOfTime() = assertEquals(thu.atTime(12, 0) to thu, smart.nextWake(thu.atTime(9, 0)))
    @Test fun savedLateLooksRightAway() = assertEquals(thu, smart.nextWake(thu.atTime(12, 40))!!.second)
    @Test fun rungDayIsNotRepeated() = assertEquals(thu.plusDays(7), smart.nextWake(thu.atTime(12, 30), thu)!!.second)
    @Test fun normalAlertWakesToWalk() = assertEquals(thu.atTime(13, 0), alert(setOf(4)).nextWake(thu.atTime(9, 0))!!.first)
    @Test fun farAwayRingsNow() = assertNull(smart.lookAgain(thu, thu.atTime(12, 15), 60))
    @Test fun nearbyLooksAgain() = assertEquals(thu.atTime(12, 15), smart.lookAgain(thu, thu.atTime(12, 0), 5))
    @Test fun closeToTimeWakesExactly() = assertEquals(thu.atTime(13, 10), smart.lookAgain(thu, thu.atTime(13, 0), 5))
    @Test fun closerRingsLater() = assertNull(smart.lookAgain(thu, thu.atTime(13, 10), 5))
    @Test fun smartIsDueFromFirstLook() = assertEquals(WalkAlert.Due.NOW, smart.due(thu, thu.atTime(12, 0)))

    // A picked bus per timetable: weekday 13:24, Saturday 14:10, Sunday none (falls back to arriveBy)
    private val picked = alert((1..7).toSet()).copy(
        buses = mapOf(
            com.nisredvoznje.app.data.DayType.WEEKDAY to PickedBus(13 * 60 + 24, "34|1"),
            com.nisredvoznje.app.data.DayType.SATURDAY to PickedBus(14 * 60 + 10, "34|1"),
        ),
    )
    @Test fun weekdayBus() = assertEquals(thu.atTime(13, 7), picked.leaveOn(thu))
    @Test fun saturdayBus() = assertEquals(thu.plusDays(2).atTime(13, 53), picked.leaveOn(thu.plusDays(2)))
    @Test fun sundayFallsBack() = assertEquals(thu.plusDays(3).atTime(13, 0), picked.leaveOn(thu.plusDays(3)))
}
