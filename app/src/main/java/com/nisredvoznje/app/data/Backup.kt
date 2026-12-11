package com.nisredvoznje.app.data

import android.content.Context
import android.net.Uri
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

/**
 * Backup and restore of everything you set up: My stops, pinned lines, walk alerts, Home/Work/School,
 * reminders, theme and other settings. Saved as one JSON file you choose where to keep.
 */
object Backup {
    /** Preference files that hold your own choices (not caches, update state or the Master token). */
    private val FILES = listOf(
        PinStore.PREFS, "reminders", "walk_alarms", "guide", "battery",
        "sounds", "bell", "christmas", "offline_map", "trip_setup", "welcome", "start",
    )
    private const val FORMAT = "nis-redvoznje-backup"

    /** All your settings as one JSON text (also used by the automatic copies before updates, [AutoBackup]). */
    fun toJson(context: Context): String = buildJsonObject {
        put("format", FORMAT)
        put("version", 1)
        put("files", JsonObject(FILES.associateWith { name -> filePrefs(context, name) }))
    }.toString()

    fun write(context: Context, uri: Uri) {
        context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(toJson(context).toByteArray()) }
    }

    private fun filePrefs(context: Context, name: String): JsonObject {
        val all = context.getSharedPreferences(name, Context.MODE_PRIVATE).all
        return JsonObject(all.mapNotNull { (k, v) ->
            val typed: JsonObject = when (v) {
                is Boolean -> JsonObject(mapOf("t" to JsonPrimitive("b"), "v" to JsonPrimitive(v)))
                is Int -> JsonObject(mapOf("t" to JsonPrimitive("i"), "v" to JsonPrimitive(v)))
                is Long -> JsonObject(mapOf("t" to JsonPrimitive("l"), "v" to JsonPrimitive(v)))
                is Float -> JsonObject(mapOf("t" to JsonPrimitive("f"), "v" to JsonPrimitive(v)))
                is String -> JsonObject(mapOf("t" to JsonPrimitive("s"), "v" to JsonPrimitive(v)))
                is Set<*> -> JsonObject(mapOf("t" to JsonPrimitive("set"), "v" to JsonArray(v.map { JsonPrimitive(it.toString()) })))
                else -> return@mapNotNull null
            }
            k to typed
        }.toMap())
    }

    /** Replaces your settings with the ones in the file. Returns false if it isn't a backup of this app. */
    fun restore(context: Context, uri: Uri): Boolean {
        val text = context.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() } ?: return false
        return restoreText(context, text)
    }

    /** Replaces your settings with the ones in [text]. Returns false if it isn't a backup of this app. */
    fun restoreText(context: Context, text: String): Boolean {
        val root = runCatching { Json.parseToJsonElement(text).jsonObject }.getOrNull() ?: return false
        if (root["format"]?.jsonPrimitive?.content != FORMAT) return false
        val files = root["files"]?.jsonObject ?: return false
        for ((name, values) in files) {
            if (name !in FILES) continue
            val editor = context.getSharedPreferences(name, Context.MODE_PRIVATE).edit().clear()
            for ((key, el) in values.jsonObject) {
                val o = el.jsonObject
                val v = o["v"] ?: continue
                when (o["t"]?.jsonPrimitive?.content) {
                    "b" -> v.jsonPrimitive.booleanOrNull?.let { editor.putBoolean(key, it) }
                    "i" -> v.jsonPrimitive.longOrNull?.let { editor.putInt(key, it.toInt()) }
                    "l" -> v.jsonPrimitive.longOrNull?.let { editor.putLong(key, it) }
                    "f" -> v.jsonPrimitive.content.toFloatOrNull()?.let { editor.putFloat(key, it) }
                    "s" -> editor.putString(key, v.jsonPrimitive.content)
                    "set" -> editor.putStringSet(key, v.jsonArray.map { it.jsonPrimitive.content }.toSet())
                }
            }
            editor.commit()
        }
        return true
    }
}
