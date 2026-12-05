package com.nisredvoznje.app.data

import android.content.Context
import androidx.core.content.edit

/** The last few searches on Lines that led somewhere (a line or a station was opened). Newest first. */
object RecentSearches {
    private const val KEY = "recent_searches"
    private const val MAX = 6

    fun all(context: Context): List<String> =
        PinStore.prefs(context).getString(KEY, null)?.split('\n')?.filter { it.isNotBlank() }.orEmpty()

    fun add(context: Context, query: String) {
        val q = query.trim()
        if (q.length < 2) return
        val rest = all(context).filterNot { it.searchKey() == q.searchKey() }
        PinStore.prefs(context).edit { putString(KEY, (listOf(q) + rest).take(MAX).joinToString("\n")) }
    }

    fun count(context: Context) = all(context).size

    fun clear(context: Context) = PinStore.prefs(context).edit { remove(KEY) }

    fun remove(context: Context, query: String) {
        PinStore.prefs(context).edit { putString(KEY, all(context).filterNot { it == query }.joinToString("\n")) }
    }
}
