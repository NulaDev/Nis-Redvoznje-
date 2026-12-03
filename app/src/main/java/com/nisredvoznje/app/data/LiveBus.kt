package com.nisredvoznje.app.data

import android.content.Context

/*
 * ─────────────────────────────────────────────────────────────────────────────
 *  LIVE BUS DATA — space reserved for when you get an API key
 * ─────────────────────────────────────────────────────────────────────────────
 *  The app shows scheduled times now (timetable + city stop timing).
 *  When you have a real-time API (bus GPS positions / predicted arrivals):
 *
 *   1. Settings → "Live bus data" → paste the API key (saved as "live_api_key").
 *   2. Implement [ApiLiveBusProvider.arrivals] (and [positions] for the map)
 *      with the provider's documentation (URL, auth header, JSON format).
 *   3. Return Arrival(..., live = true). Screens and the widget already prefer
 *      live times and show "Live" instead of "≈ Scheduled" for them.
 * ─────────────────────────────────────────────────────────────────────────────
 */

/** A bus on the map right now (for a future live map layer). */
data class BusPosition(
    val lineNumber: String,
    val lat: Double,
    val lon: Double,
    val bearing: Float? = null,
    val updatedAtMillis: Long,
)

interface LiveBusProvider {
    /** Live arrivals at a stop, or null if not available (then scheduled times are used). */
    suspend fun arrivals(stop: FavoriteStop): List<Arrival>?

    /** Live bus positions for a line, or null if not available. */
    suspend fun positions(lineNumber: String): List<BusPosition>?
}

/** Fill this in with the real API once you have the key and its documentation. */
class ApiLiveBusProvider(private val apiKey: String) : LiveBusProvider {
    override suspend fun arrivals(stop: FavoriteStop): List<Arrival>? = null // TODO: call the live API
    override suspend fun positions(lineNumber: String): List<BusPosition>? = null // TODO: call the live API
}

object LiveBus {
    const val KEY_API = "live_api_key"

    fun apiKey(context: Context): String = PinStore.prefs(context).getString(KEY_API, "").orEmpty()

    fun setApiKey(context: Context, key: String) =
        PinStore.prefs(context).edit().putString(KEY_API, key.trim()).apply()

    /** null = no key yet → scheduled times only. */
    fun provider(context: Context): LiveBusProvider? =
        apiKey(context).takeIf { it.isNotBlank() }?.let { ApiLiveBusProvider(it) }

    /** Live arrivals if a provider gives them, otherwise the scheduled ones. */
    suspend fun arrivalsOrScheduled(context: Context, stop: FavoriteStop, scheduled: List<Arrival>): List<Arrival> =
        runCatching { provider(context)?.arrivals(stop) }.getOrNull()?.takeIf { it.isNotEmpty() } ?: scheduled
}
