package com.nisredvoznje.app.reminder

import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.LocalDateTime

/** "On these days, tell me when to start walking so I'm at the stop at this time." */
@Serializable
data class WalkAlert(
    val id: Int,
    val stop: String,
    val lat: Double,
    val lon: Double,
    /** 1 = Monday … 7 = Sunday. */
    val days: Set<Int>,
    /** Be at the stop at this time (minutes since midnight). */
    val arriveBy: Int,
    val walkMinutes: Int,
    /** Lines to watch as "lineId|direction"; empty = any bus at the stop. */
    val lines: Set<String> = emptySet(),
    /** Also notify shortly before the bus is due. */
    val busAlert: Boolean = true,
    /** Last day (epoch day) for "this week only"; null = every week. */
    val lastDay: Long? = null,
    val on: Boolean = true,
) {
    /** The next time to start walking after [after], with the day you need to be at the stop; null = none. */
    fun next(after: LocalDateTime): Pair<LocalDateTime, LocalDate>? {
        if (!on || days.isEmpty()) return null
        // Up to 8 days: the walk may start before midnight of the day itself
        for (i in 0..8L) {
            val day = after.toLocalDate().plusDays(i)
            if (lastDay != null && day.toEpochDay() > lastDay) return null
            if (day.dayOfWeek.value !in days) continue
            val leave = day.atStartOfDay().plusMinutes((arriveBy - walkMinutes).toLong())
            if (leave.isAfter(after)) return leave to day
        }
        return null
    }
}
