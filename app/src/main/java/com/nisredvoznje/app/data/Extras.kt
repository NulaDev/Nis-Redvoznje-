package com.nisredvoznje.app.data

import androidx.compose.ui.graphics.Color
import kotlinx.serialization.Serializable

/** Colors you can give a pinned line's badge (white text on all of them). */
object LineColors {
    val palette: List<Color> = listOf(
        Color(0xFF415F91), // blue
        Color(0xFF00696E), // teal
        Color(0xFF3B6939), // green
        Color(0xFF8B5000), // orange
        Color(0xFFA33E3E), // red
        Color(0xFF6E4E8E), // purple
        Color(0xFF8E4466), // pink
        Color(0xFF5D5E61), // grey
    )

    fun of(index: Int?): Color? = index?.let { palette.getOrNull(it) }
}

/** Next times (minutes since midnight) a direction's buses pass a stop [offset] minutes after the terminus. */
fun nextAtStop(departures: List<String>, offset: Int, now: Int, count: Int): List<Int> =
    departures.mapNotNull(TimeUtils::toMinutes)
        .map { it + offset }
        .filter { it >= now && it < now + 20 * 60 }
        .distinct()
        .sorted()
        .take(count)

/**
 * Next times this direction's buses pass a stop [offset] minutes after the terminus,
 * as minutes from today's midnight (so "now + wait"). Just after midnight, last night's
 * "24:15" departures come from YESTERDAY's timetable (Friday night bus on Saturday 00:10)
 * and count as 00:15, not as tonight's bus 24 hours away.
 */
fun Direction.upcomingAt(
    offset: Int,
    now: Int,
    count: Int,
    date: java.time.LocalDate = com.nisredvoznje.app.data.AppClock.today(),
): List<Int> {
    val today = nextAtStop(departures(DayType.today(date), SchoolCalendar.isSchoolFree(date)), offset, now, Int.MAX_VALUE)
    val lastNight = if (now < 5 * 60) {
        val y = date.minusDays(1)
        departures(DayType.today(y), SchoolCalendar.isSchoolFree(y)).mapNotNull(TimeUtils::toMinutes)
            .map { it + offset - 1440 }
            .filter { it >= now }
    } else emptyList()
    return (today + lastNight).distinct().sorted().take(count)
}

/** "2 h ago" style age text pieces: minutes since [millis]. */
fun minutesSince(millis: Long): Long = ((System.currentTimeMillis() - millis) / 60_000).coerceAtLeast(0)
