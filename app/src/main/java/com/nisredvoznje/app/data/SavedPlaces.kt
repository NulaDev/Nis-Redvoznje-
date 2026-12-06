package com.nisredvoznje.app.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

@Serializable
data class SavedPlace(val name: String, val lat: Double, val lon: Double)

/** Home, Work, School and one place of your own ("other", with its own name) for the trip planner (kept in the backup). */
object SavedPlaces {
    val KINDS = listOf("home", "work", "school", "other")
    private const val KEY = "saved_places"
    private val json = Json { ignoreUnknownKeys = true }
    private val serializer = MapSerializer(String.serializer(), SavedPlace.serializer())

    /** Changes when a place is set or removed. */
    val version = MutableStateFlow(0)

    fun all(context: Context): Map<String, SavedPlace> = runCatching {
        json.decodeFromString(serializer, PinStore.prefs(context).getString(KEY, null) ?: return emptyMap())
    }.getOrDefault(emptyMap())

    fun set(context: Context, kind: String, place: SavedPlace?) {
        val now = if (place == null) all(context) - kind else all(context) + (kind to place)
        PinStore.prefs(context).edit { putString(KEY, json.encodeToString(serializer, now)) }
        version.value++
    }
}
