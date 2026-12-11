package com.nisredvoznje.app.data

import android.content.Context
import android.net.ConnectivityManager

/** Data saver (Settings → Advanced): on mobile data, use saved timetables and news instead of downloading. */
object DataSaver {
    private const val FILE = "battery"
    private const val KEY = "data_saver"

    fun enabled(context: Context): Boolean = context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getBoolean(KEY, false)

    fun setEnabled(context: Context, on: Boolean) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putBoolean(KEY, on).apply()
        OfflineMapAuto.schedule(context) // the map download follows it ("Data" waits for Wi-Fi while it's on)
    }

    /** True when the saver is on and the phone is on mobile data (a metered network). */
    fun holdDownloads(context: Context): Boolean {
        if (!enabled(context)) return false
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        return runCatching { cm.isActiveNetworkMetered }.getOrDefault(false)
    }
}
