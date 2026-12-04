package com.nisredvoznje.app.data

import kotlinx.serialization.Serializable
import java.time.DayOfWeek
import java.time.LocalDate

/** Same shape as assets/fallback_timetable.json and the optional custom JSON URL. */
@Serializable
data class TimetableBundle(
    val version: Int = 1,
    val source: String? = null,
    val lines: List<BusLine> = emptyList(),
)

@Serializable
data class BusLine(
    val id: String,
    val number: String,
    val name: String,
    val url: String? = null,
    val directions: List<Direction> = emptyList(),
    val group: LineGroup = LineGroup.OTHER,
)

/** Gradske (city) / Prigradske (suburban) lines. */
@Serializable
enum class LineGroup { CITY, SUBURBAN, OTHER }

@Serializable
data class Direction(
    val label: String,
    val name: String,
    /** Departure times as "HH:mm". */
    val weekday: List<String> = emptyList(),
    val saturday: List<String> = emptyList(),
    val sunday: List<String> = emptyList(),
    val stops: List<Stop> = emptyList(),
    /** Footnotes for times marked with *, **, … */
    val notes: List<String> = emptyList(),
    /** Weekday timetable on school days (filled in by [WeekdayModes]; empty = use [weekday]). */
    val schoolWeekday: List<String> = emptyList(),
    /** Reduced weekday timetable when schools are closed (empty = use [weekday]). */
    val breakWeekday: List<String> = emptyList(),
    /** The other weekday mode comes from the City of Niš data (jgpnis.rs only shows the current one). */
    val altFromCity: Boolean = false,
) {
    /**
     * Departures on [day]. Weekdays have two timetables: school days and school breaks
     * ([schoolFree], today's by default — see [SchoolCalendar]).
     */
    fun departures(day: DayType, schoolFree: Boolean = SchoolCalendar.isSchoolFree()): List<String> = when (day) {
        DayType.WEEKDAY -> weekdayFor(schoolFree)
        DayType.SATURDAY -> saturday
        DayType.SUNDAY -> sunday
    }

    fun weekdayFor(schoolFree: Boolean): List<String> =
        if (schoolFree) breakWeekday.ifEmpty { weekday } else schoolWeekday.ifEmpty { weekday }

    /** Both weekday modes are known and differ (show the school / break switch). */
    val hasTwoWeekdayModes: Boolean get() = weekdayFor(true) != weekdayFor(false)

    fun hasAnyDepartures() = weekday.isNotEmpty() || saturday.isNotEmpty() || sunday.isNotEmpty()
}

@Serializable
data class Stop(
    val name: String,
    val lat: Double? = null,
    val lon: Double? = null,
    /** Minutes from the first stop (terminus) to this stop, from the city's schedule. */
    val offset: Int? = null,
)

@Serializable
data class NewsItem(
    val id: String,
    val title: String,
    /** ISO date, e.g. 2024-11-13T09:00:00 */
    val date: String,
    val excerpt: String = "",
    val contentHtml: String = "",
    val link: String = "",
)

enum class DayType {
    WEEKDAY, SATURDAY, SUNDAY;

    companion object {
        /** Timetable type for a date; public holidays use the Sunday timetable. */
        fun today(date: LocalDate = com.nisredvoznje.app.data.AppClock.today()): DayType = when {
            Holidays.isHoliday(date) -> SUNDAY
            date.dayOfWeek == DayOfWeek.SATURDAY -> SATURDAY
            date.dayOfWeek == DayOfWeek.SUNDAY -> SUNDAY
            else -> WEEKDAY
        }

        fun isHolidayToday(): Boolean = Holidays.isHoliday(com.nisredvoznje.app.data.AppClock.today())
    }
}

enum class DataOrigin { LIVE, CUSTOM, CACHE, BUNDLED }

data class LoadResult<T>(
    val data: T,
    val origin: DataOrigin,
    val error: String? = null,
)
