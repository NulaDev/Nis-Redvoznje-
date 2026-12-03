package com.nisredvoznje.app.reminder

import android.content.Context
import androidx.core.content.edit
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

@Serializable
data class SavedReminder(
    val id: Int,
    val lineId: String,
    val number: String,
    val direction: String,
    val time: String,
    val before: Int,
    /** When to notify / when the bus leaves (epoch milliseconds). */
    val at: Long,
    val departAt: Long,
)

/** Reminders waiting to go off. Their own file: not part of the phone backup. */
object ReminderStore {
    private const val KEY = "list"
    private val json = Json { ignoreUnknownKeys = true }
    private val serializer = ListSerializer(SavedReminder.serializer())

    private fun prefs(context: Context) = context.getSharedPreferences("reminders", Context.MODE_PRIVATE)

    fun all(context: Context): List<SavedReminder> = runCatching {
        json.decodeFromString(serializer, prefs(context).getString(KEY, null) ?: return emptyList())
    }.getOrDefault(emptyList())

    private fun save(context: Context, list: List<SavedReminder>) =
        prefs(context).edit(commit = true) { putString(KEY, json.encodeToString(serializer, list)) }

    @Synchronized
    fun put(context: Context, r: SavedReminder) = save(context, all(context).filter { it.id != r.id } + r)

    @Synchronized
    fun remove(context: Context, id: Int) = save(context, all(context).filter { it.id != id })
}
