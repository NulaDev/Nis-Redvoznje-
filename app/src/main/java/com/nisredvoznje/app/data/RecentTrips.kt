package com.nisredvoznje.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/** The last trips you planned (newest first), shown in the trip planner. Kept with the favorites in backups. */
object RecentTrips {
    @Serializable
    data class Place(val name: String, val lat: Double, val lon: Double, val isMe: Boolean = false)

    @Serializable
    data class Trip(val from: Place, val to: Place)

    private const val KEY = "recent_trips"
    private const val MAX = 5
    private val json = Json { ignoreUnknownKeys = true }
    private val serializer = ListSerializer(Trip.serializer())

    /** Counts up on every change, so screens read the list again. */
    val version = MutableStateFlow(0)

    private fun prefs(context: Context) = context.getSharedPreferences(PinStore.PREFS, Context.MODE_PRIVATE)

    fun all(context: Context): List<Trip> =
        prefs(context).getString(KEY, null)?.let { runCatching { json.decodeFromString(serializer, it) }.getOrNull() }.orEmpty()

    fun add(context: Context, from: TripPlace, to: TripPlace) {
        val trip = Trip(from.toPlace(), to.toPlace())
        // Same places again (your location counts as one place wherever you are): move it to the top
        val rest = all(context).filterNot { same(it.from, trip.from) && same(it.to, trip.to) }
        prefs(context).edit().putString(KEY, json.encodeToString(serializer, (listOf(trip) + rest).take(MAX))).apply()
        version.value++
    }

    private fun same(a: Place, b: Place) = if (a.isMe || b.isMe) a.isMe == b.isMe else a.name == b.name

    private fun TripPlace.toPlace() = Place(name, lat, lon, isMe)
}
