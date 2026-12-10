package com.nisredvoznje.app.data

import java.time.DayOfWeek
import java.time.LocalDate

/**
 * Serbian public (non-working) holidays. On these days the app shows the Sunday timetable.
 * Orthodox Easter is calculated for each year (Good Friday – Easter Monday).
 * If a civil holiday falls on a Sunday, the next working day is also off.
 */
object Holidays {

    private val cache = java.util.concurrent.ConcurrentHashMap<Int, Set<LocalDate>>() // app + widgets at once

    fun isHoliday(date: LocalDate): Boolean = date in holidaysOf(date.year)

    private fun holidaysOf(year: Int): Set<LocalDate> = cache.getOrPut(year) {
        val set = HashSet<LocalDate>()
        fun group(vararg days: LocalDate) {
            set += days
            // A day of the holiday on Sunday → the next working day is off too.
            var extra = days.last().plusDays(1)
            repeat(days.count { it.dayOfWeek == DayOfWeek.SUNDAY }) {
                while (extra.dayOfWeek == DayOfWeek.SUNDAY || extra in set) extra = extra.plusDays(1)
                set += extra
                extra = extra.plusDays(1)
            }
        }
        // Easter first: when a holiday's day falls on Sunday, the day off after it skips Easter Monday
        // (2027: 1–2 May + Easter on 2 May → Tuesday 4 May is off, not just Monday 3 May)
        val easter = orthodoxEaster(year)
        set += listOf(easter.minusDays(2), easter.minusDays(1), easter, easter.plusDays(1))
        group(LocalDate.of(year, 1, 1), LocalDate.of(year, 1, 2))      // New Year
        group(LocalDate.of(year, 2, 15), LocalDate.of(year, 2, 16))    // Statehood Day
        group(LocalDate.of(year, 5, 1), LocalDate.of(year, 5, 2))      // Labour Day
        group(LocalDate.of(year, 11, 11))                              // Armistice Day
        set += LocalDate.of(year, 1, 7)                                // Orthodox Christmas
        set
    }

    /** Orthodox Easter (Julian computus, converted to the Gregorian calendar; valid 1900–2099). */
    fun orthodoxEaster(year: Int): LocalDate {
        val a = year % 4
        val b = year % 7
        val c = year % 19
        val d = (19 * c + 15) % 30
        val e = (2 * a + 4 * b - d + 34) % 7
        val month = (d + e + 114) / 31
        val day = ((d + e + 114) % 31) + 1
        return LocalDate.of(year, month, day).plusDays(13)
    }
}
