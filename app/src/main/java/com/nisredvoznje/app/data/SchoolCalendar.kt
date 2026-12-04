package com.nisredvoznje.app.data

import android.content.Context
import java.time.LocalDate

/**
 * Niš buses run two weekday timetables: a full one on school days and a reduced one
 * ("letnji red vožnje") whenever schools are closed — summer, winter, Sretenje and Easter breaks.
 * Saturdays, Sundays and public holidays are the same all year.
 *
 * Dates: official school calendar of the Ministry of Education (central Serbia, primary schools).
 * Update once a year; for years not listed, typical dates are used.
 */
object SchoolCalendar {

    /** Settings choice: follow the calendar, or force one mode (if the city changes a date). */
    enum class Mode { AUTO, SCHOOL, BREAK }

    const val KEY = "weekday_mode"

    @Volatile
    var mode: Mode = Mode.AUTO
        private set

    /** Reads the saved choice (call once per process: app, widgets). */
    fun load(context: Context) {
        mode = runCatching {
            Mode.valueOf(PinStore.prefs(context).getString(KEY, null) ?: "AUTO")
        }.getOrDefault(Mode.AUTO)
    }

    fun set(context: Context, m: Mode) {
        mode = m
        PinStore.prefs(context).edit().putString(KEY, m.name).apply()
    }

    private fun d(y: Int, m: Int, day: Int) = LocalDate.of(y, m, day)

    /** School breaks (first and last day without classes). */
    private val breaks: List<ClosedRange<LocalDate>> = listOf(
        // 2025/2026
        d(2025, 11, 10)..d(2025, 11, 11), // autumn
        d(2025, 12, 31)..d(2026, 1, 18),  // winter (buses: reduced 1–18 Jan)
        d(2026, 2, 16)..d(2026, 2, 20),   // Sretenje
        d(2026, 4, 10)..d(2026, 4, 14),   // spring / Easter
        d(2026, 5, 1)..d(2026, 5, 1),
        d(2026, 6, 15)..d(2026, 8, 31),   // summer (classes end 12 June)
        // 2026/2027
        d(2026, 11, 11)..d(2026, 11, 13), // autumn
        d(2026, 12, 31)..d(2027, 1, 17),  // winter (back to school 18 Jan)
        d(2027, 2, 15)..d(2027, 2, 19),   // Sretenje
        d(2027, 4, 30)..d(2027, 5, 4),    // spring / Easter + 1 May
        d(2027, 6, 14)..d(2027, 8, 31),   // summer (classes end 11 June)
    )
    private val knownUntil = d(2027, 8, 31)

    /** Is this a day without school (reduced weekday timetable)? Weekends don't matter here. */
    fun isSchoolFree(date: LocalDate = com.nisredvoznje.app.data.AppClock.today()): Boolean = when (mode) {
        Mode.SCHOOL -> false
        Mode.BREAK -> true
        Mode.AUTO -> calendarSchoolFree(date)
    }

    /** By the calendar only (ignores the Settings choice). */
    private fun calendarSchoolFree(date: LocalDate): Boolean =
        if (date <= knownUntil) breaks.any { date in it } else typical(date)

    /** A working day for buses: Monday–Friday and not a public holiday (those use Sunday's timetable). */
    private fun busWeekday(date: LocalDate) =
        date.dayOfWeek.value <= 5 && !Holidays.isHoliday(date)

    /**
     * The next weekday when the weekday timetable switches (school → holiday or back), by the calendar.
     * Returns that date and whether it switches TO the holiday timetable.
     */
    fun nextChange(from: LocalDate = com.nisredvoznje.app.data.AppClock.today()): Pair<LocalDate, Boolean>? {
        // Mode in force now = the mode of the last bus weekday up to today
        var d = from
        repeat(10) { if (!busWeekday(d)) d = d.minusDays(1) }
        val current = calendarSchoolFree(d)
        var day = from.plusDays(1)
        repeat(400) {
            if (busWeekday(day) && calendarSchoolFree(day) != current) return day to !current
            day = day.plusDays(1)
        }
        return null
    }

    /** School breaks from [from] on (ongoing first), for the list in Settings. */
    fun upcomingBreaks(from: LocalDate = com.nisredvoznje.app.data.AppClock.today(), count: Int = 5): List<ClosedRange<LocalDate>> {
        val known = breaks.filter { it.endInclusive >= from }
        val later = (knownUntil.year..knownUntil.year + 2).flatMap { y ->
            listOf(d(y, 6, 15)..d(y, 8, 31), d(y, 12, 31)..d(y + 1, 1, 16))
        }.filter { it.start > knownUntil && it.endInclusive >= from }
        return (known + later).sortedBy { it.start }.take(count)
    }

    /** One stretch of the weekday timetable: winter (school) or summer (break), first and last day. */
    data class Period(val start: LocalDate, val end: LocalDate, val summer: Boolean)

    /**
     * The winter and summer periods from [from] on, the one in force today first (it starts at [from]),
     * for the timeline in Settings. By the calendar only (ignores the Settings choice).
     */
    fun periods(from: LocalDate = com.nisredvoznje.app.data.AppClock.today(), count: Int = 10): List<Period> {
        val out = mutableListOf<Period>()
        var cursor = from
        for (b in upcomingBreaks(from, count)) {
            val start = maxOf(b.start, from)
            if (start > cursor) out += Period(cursor, start.minusDays(1), summer = false)
            out += Period(start, b.endInclusive, summer = true)
            cursor = b.endInclusive.plusDays(1)
        }
        return out.take(count)
    }

    /** Dates for later years are a guess (the ministry publishes each school year's calendar in summer). */
    fun isEstimated(date: LocalDate) = date > knownUntil

    /** Usual pattern for later years: summer 15 June – 31 August, winter 31 Dec – 16 Jan. */
    private fun typical(date: LocalDate): Boolean {
        val y = date.year
        return date in d(y, 6, 15)..d(y, 8, 31) ||
            date >= d(y, 12, 31) ||
            date <= d(y, 1, 16)
    }
}
