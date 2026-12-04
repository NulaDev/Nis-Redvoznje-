package com.nisredvoznje.app.data

import android.content.Context
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * "Today" for timetables, the winter/summer switch and holidays. Master can pretend it is another date
 * (Settings → Advanced → Testing); the public app always uses the real date. Reminders and alarms keep the real clock.
 */
object AppClock {
    private const val FILE = "debug"
    private const val KEY = "pretend_days"

    /** Days added to the real date (0 = real date). */
    @Volatile var offsetDays: Long = 0
        private set

    fun load(context: Context) {
        offsetDays = context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getLong(KEY, 0)
    }

    fun pretend(context: Context, date: LocalDate?) {
        offsetDays = if (date == null) 0 else java.time.temporal.ChronoUnit.DAYS.between(LocalDate.now(), date)
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putLong(KEY, offsetDays).apply()
    }

    fun today(): LocalDate = LocalDate.now().plusDays(offsetDays)
    fun now(): LocalDateTime = LocalDateTime.now().plusDays(offsetDays)
}
