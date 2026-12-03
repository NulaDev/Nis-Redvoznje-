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
    /** When to start walking to be at the stop on [day]. */
    fun leaveOn(day: LocalDate): LocalDateTime = day.atStartOfDay().plusMinutes((arriveBy - walkMinutes).toLong())

    /** For an alarm set for [day]: wait, ring now (also a late one, while it still helps), or too late. */
    fun due(day: LocalDate, now: LocalDateTime): Due = when {
        leaveOn(day).isAfter(now) -> Due.WAIT
        now.isAfter(day.atStartOfDay().plusMinutes(arriveBy + LATE_MIN)) -> Due.MISSED
        else -> Due.NOW
    }

    enum class Due { WAIT, NOW, MISSED }

    /** Turned on / off. Turning a finished "next 7 days" alert on starts 7 new days. */
    fun switched(on: Boolean, today: LocalDate): WalkAlert =
        copy(on = on, lastDay = if (on && lastDay != null && lastDay < today.toEpochDay()) today.plusDays(6).toEpochDay() else lastDay)

    companion object {
        private const val LATE_MIN = 15L
    }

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
