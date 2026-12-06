package com.nisredvoznje.app.data

import android.content.Context

/** Battery choices from Settings → Advanced. */
object BatteryPrefs {
    private const val FILE = "battery"
    private const val KEY_WIDGET_MINUTES = "widget_minutes"
    private const val KEY_PRECISE = "precise_location"

    /** How often widgets redraw: 15, 30 or 60 minutes. */
    val widgetChoices = listOf(15, 30, 60)

    private fun prefs(context: Context) = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun widgetMinutes(context: Context): Int =
        (prefs(context).getInt(KEY_WIDGET_MINUTES, 15).takeIf { it in widgetChoices } ?: 15)
            .let { if (LightMode.isOn(context)) maxOf(it, 30) else it } // light mode: at least 30 min

    fun setWidgetMinutes(context: Context, minutes: Int) =
        prefs(context).edit().putInt(KEY_WIDGET_MINUTES, minutes).apply()

    /** Precise (GPS, every 2 s) or battery-saving (Wi-Fi/cell, every 4 s) position on maps. */
    fun preciseLocation(context: Context): Boolean = prefs(context).getBoolean(KEY_PRECISE, true)

    fun setPreciseLocation(context: Context, on: Boolean) = prefs(context).edit().putBoolean(KEY_PRECISE, on).apply()
}
