package com.nisredvoznje.app.data

import android.app.ActivityManager
import android.content.Context
import android.os.Build

/**
 * Light mode for older phones (Settings → General): no animations, no color fading, a plain walk alert card
 * instead of the swipe cards, maps drawn at 30 frames a second, widgets every 30 min, less background work.
 * Turned on by itself on the first start when the phone is weak; offered once if the app stutters.
 */
object LightMode {
    const val KEY = "light_mode"
    /** The "this phone is slow, turn it on?" question was shown once. */
    const val ASKED = "light_mode_asked"

    /** "Turn on with battery saver" (on by default): light mode is on while the phone's battery saver is on. */
    const val AUTO_SAVER = "light_mode_saver"

    /** Your own switch (on for good). */
    fun manual(context: Context): Boolean = PinStore.prefs(context).getBoolean(KEY, false)
    fun autoSaver(context: Context): Boolean = PinStore.prefs(context).getBoolean(AUTO_SAVER, true)
    fun saverOn(context: Context): Boolean =
        runCatching { context.getSystemService(android.os.PowerManager::class.java)?.isPowerSaveMode == true }.getOrDefault(false)

    /** Light mode right now: your switch, or battery saver while "Turn on with battery saver" is on. */
    fun isOn(context: Context): Boolean = manual(context) || (autoSaver(context) && saverOn(context))

    /** A weak phone: Android says low memory, under 3 GB of RAM, or Android 9 or older. */
    fun weakPhone(context: Context): Boolean = runCatching {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mem = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
        am.isLowRamDevice || mem.totalMem < 3L * 1024 * 1024 * 1024 || Build.VERSION.SDK_INT <= Build.VERSION_CODES.P
    }.getOrDefault(false)

    fun asked(context: Context) = PinStore.prefs(context).getBoolean(ASKED, false)
    fun setAsked(context: Context) = PinStore.prefs(context).edit().putBoolean(ASKED, true).apply()
}
