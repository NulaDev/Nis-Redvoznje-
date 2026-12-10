package com.nisredvoznje.app.data

import android.content.Context
import androidx.core.app.NotificationCompat
import java.time.LocalTime

/**
 * Quiet hours (Settings → General): at night the app's notifications come without sound or vibration.
 * Walk alerts are not touched: you set those yourself for a time. Uses the real clock (not [AppClock]).
 */
object QuietHours {
    const val ON = "quiet_hours"
    const val FROM = "quiet_from"
    const val UNTIL = "quiet_until"
    const val DEFAULT_FROM = 23 * 60
    const val DEFAULT_UNTIL = 6 * 60

    /** [from]..[until] in minutes since midnight; the range may cross midnight (23:00–06:00). */
    fun inRange(now: Int, from: Int, until: Int): Boolean = when {
        from == until -> false
        from < until -> now in from until until
        else -> now >= from || now < until
    }

    /** The phone's own Do Not Disturb is on now (it already keeps the app's notifications quiet). */
    fun phoneDnd(context: Context): Boolean = runCatching {
        val nm = context.getSystemService(android.app.NotificationManager::class.java)
        nm.currentInterruptionFilter != android.app.NotificationManager.INTERRUPTION_FILTER_ALL &&
            nm.currentInterruptionFilter != android.app.NotificationManager.INTERRUPTION_FILTER_UNKNOWN
    }.getOrDefault(false)

    /** True when quiet hours are on and it is now inside them. */
    fun now(context: Context): Boolean {
        val sp = PinStore.prefs(context)
        if (!sp.getBoolean(ON, false)) return false
        val t = LocalTime.now().let { it.hour * 60 + it.minute }
        return inRange(t, sp.getInt(FROM, DEFAULT_FROM), sp.getInt(UNTIL, DEFAULT_UNTIL))
    }
}

/** No sound or vibration during quiet hours ([QuietHours]); the notification is still there to see. */
fun NotificationCompat.Builder.quietAtNight(context: Context): NotificationCompat.Builder =
    if (runCatching { QuietHours.now(context) }.getOrDefault(false)) setSilent(true) else this
