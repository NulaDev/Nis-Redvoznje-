package com.nisredvoznje.app.data

import java.time.LocalDate
import kotlin.math.abs

/**
 * jgpnis.rs only publishes the weekday timetable in force right now (school or school-break).
 * The City of Niš data has both. This works out which one jgpnis.rs shows, keeps it,
 * and adds the other one from the city data, so the app can show the right one for any date.
 */
object WeekdayModes {

    /** Worked out from the full line list; reused when a single line is loaded. */
    @Volatile
    private var lastPublishedIsBreak: Boolean? = null

    fun apply(lines: List<BusLine>, gtfs: Map<String, List<OsmRoute>>): List<BusLine> {
        if (lines.isEmpty() || gtfs.isEmpty()) return lines
        val publishedIsBreak = if (lines.size >= 10 || lastPublishedIsBreak == null) {
            publishedIsBreak(lines, gtfs).also { if (lines.size >= 10) lastPublishedIsBreak = it }
        } else lastPublishedIsBreak!!
        return lines.map { line ->
            val routes = cityRoutes(gtfs, line)
            if (line.group == LineGroup.SUBURBAN || routes.isEmpty() || line.directions.isEmpty()) return@map line
            line.copy(directions = line.directions.mapIndexed { i, dir ->
                val r = pickRoute(routes, dir, i) ?: return@mapIndexed dir
                val school = r.school
                val holiday = r.holiday
                // No holiday trips in the city data for this direction, or both the same: one timetable
                if (dir.weekday.isEmpty() || school.isEmpty() || holiday.isEmpty() || school == holiday) return@mapIndexed dir
                // The city's data has far fewer trips than the timetable (line 11): not the same service
                if (minOf(school.size, holiday.size) * 2 < dir.weekday.size) return@mapIndexed dir
                if (publishedIsBreak) {
                    dir.copy(breakWeekday = dir.weekday, schoolWeekday = school, altFromCity = true)
                } else {
                    dir.copy(schoolWeekday = dir.weekday, breakWeekday = holiday, altFromCity = true)
                }
            })
        }
    }

    /** Does jgpnis.rs show the school-break timetable right now? Compares its times with both modes. */
    private fun publishedIsBreak(lines: List<BusLine>, gtfs: Map<String, List<OsmRoute>>): Boolean {
        var school = 0.0
        var holiday = 0.0
        for (line in lines) {
            if (line.group == LineGroup.SUBURBAN) continue
            val routes = cityRoutes(gtfs, line)
            if (routes.isEmpty()) continue
            line.directions.forEachIndexed { i, dir ->
                val r = pickRoute(routes, dir, i) ?: return@forEachIndexed
                if (dir.weekday.isEmpty() || r.school.isEmpty() || r.holiday.isEmpty() || r.school == r.holiday) return@forEachIndexed
                val w = dir.weekday.mapNotNull(TimeUtils::toMinutes)
                school += overlap(w, r.school) - abs(w.size - r.school.size) * 0.5
                holiday += overlap(w, r.holiday) - abs(w.size - r.holiday.size) * 0.5
            }
        }
        // No comparison possible: assume what the calendar says for the current season
        if (school == 0.0 && holiday == 0.0) {
            val today = com.nisredvoznje.app.data.AppClock.today()
            return today.monthValue in 7..8
        }
        return holiday > school
    }

    /** How many of [mine] are within 1 minute of a time in [other]. */
    private fun overlap(mine: List<Int>, other: List<String>): Double {
        val o = other.mapNotNull(TimeUtils::toMinutes).sorted()
        return mine.count { t -> o.any { abs(it - t) <= 1 } }.toDouble()
    }
}
