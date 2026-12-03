package com.nisredvoznje.app.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

/**
 * Pinned lines and their order.
 * Plain SharedPreferences so both the app and the home screen widget can read and change it.
 */
object PinStore {
    const val PREFS = "nisredvoznje"
    const val KEY_PINS = "favorites"          // Set<String> (kept from earlier versions)
    const val KEY_ORDER = "pin_order"         // "c-34,c-7,p-32L"

    fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun pins(sp: SharedPreferences): Set<String> = sp.getStringSet(KEY_PINS, emptySet()).orEmpty().toSet()

    /** Pinned ids in the user's order (pins without an order position go last). */
    fun ordered(sp: SharedPreferences): List<String> {
        val pins = pins(sp)
        val order = sp.getString(KEY_ORDER, "").orEmpty().split(',').filter { it.isNotBlank() && it in pins }
        return order + pins.filter { it !in order }.sorted()
    }

    fun toggle(sp: SharedPreferences, id: String) {
        val pins = pins(sp)
        val order = ordered(sp)
        if (id in pins) {
            sp.edit {
                putStringSet(KEY_PINS, pins - id)
                putString(KEY_ORDER, (order - id).joinToString(","))
            }
        } else {
            sp.edit {
                putStringSet(KEY_PINS, pins + id)
                putString(KEY_ORDER, (order + id).joinToString(","))
            }
        }
    }

    /** Saves a new order (from drag and drop). */
    fun setOrder(sp: SharedPreferences, order: List<String>) {
        val pins = pins(sp)
        val list = order.filter { it in pins } + ordered(sp).filter { it !in order }
        sp.edit { putString(KEY_ORDER, list.joinToString(",")) }
    }
}
