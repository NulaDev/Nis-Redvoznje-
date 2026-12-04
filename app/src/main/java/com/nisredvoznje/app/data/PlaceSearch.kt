package com.nisredvoznje.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request

/** A street, address or place found by name. [detail] = street / part of town, for the second line. */
data class FoundPlace(val name: String, val detail: String, val lat: Double, val lon: Double)

/**
 * Finds streets, addresses and places (shops, schools, parks…) in and around Niš by name.
 * Uses the free Photon geocoder (OpenStreetMap data, no API key). Returns an empty list when offline.
 */
object PlaceSearch {
    private const val URL = "https://photon.komoot.io/api/"
    // Niš and the suburbs the buses go to (west, south, east, north)
    private const val BOX = "21.55,43.13,22.20,43.50"

    suspend fun find(query: String): List<FoundPlace> = withContext(Dispatchers.IO) {
        val q = query.trim()
        if (q.length < 3) return@withContext emptyList()
        // OpenStreetMap names here are in Cyrillic: also ask with the typed Latin turned into Cyrillic
        val cyr = Translit.toCyrillic(q)
        coroutineScope {
            val asTyped = async { ask(q) }
            val inCyr = if (cyr != q) async { ask(cyr) } else null
            (inCyr?.await().orEmpty() + asTyped.await())
                .distinctBy { "${it.name}|${it.detail}" }
                .take(10)
        }
    }

    private fun ask(q: String): List<FoundPlace> = try {
        val url = URL.toHttpUrl().newBuilder()
            .addQueryParameter("q", q)
            .addQueryParameter("bbox", BOX)
            .addQueryParameter("lat", "43.3209")
            .addQueryParameter("lon", "21.8958")
            .addQueryParameter("limit", "10")
            .build()
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "NisRedvoznje (Android; unofficial timetable app)")
            .build()
        val body = Http.client.newCall(request).execute().use { r -> if (r.isSuccessful) r.body?.string() else null }
        if (body == null) emptyList()
        else Json.parseToJsonElement(body).jsonObject["features"]?.jsonArray.orEmpty().mapNotNull { f ->
            val o = f.jsonObject
            val c = o["geometry"]?.jsonObject?.get("coordinates")?.jsonArray ?: return@mapNotNull null
            val lon = c.getOrNull(0)?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
            val lat = c.getOrNull(1)?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
            val p = o["properties"]?.jsonObject ?: return@mapNotNull null
            val street = listOfNotNull(p.text("street"), p.text("housenumber")).joinToString(" ")
            val name = p.text("name") ?: street.ifEmpty { return@mapNotNull null }
            val area = p.text("district") ?: p.text("locality") ?: p.text("city")
            val detail = listOfNotNull(street.takeIf { it.isNotEmpty() && it != name }, area?.takeIf { it != name })
                .joinToString(", ")
            FoundPlace(Translit.toLatin(name), Translit.toLatin(detail), lat, lon)
        }
    } catch (e: Exception) {
        emptyList()
    }

    private fun JsonObject.text(key: String) = this[key]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
}
