package com.nisredvoznje.app.ui

import android.app.Activity
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** The store side of the Supporter pack. Only the Play app has one (src/play: PlayBilling, Google Play Billing). */
interface StoreBilling {
    fun start(activity: ComponentActivity)
    fun buy(activity: Activity, productId: String)
    fun refresh()
}

/**
 * Buying the Supporter pack. Two one-time products in Play Console: "supporter" (250 RSD) and
 * "supporter_big" (500 RSD); either one unlocks everything. Promo codes (free for friends) arrive the same way.
 * The GitHub and Beta apps have no store: everything is free there (BuildConfig.PREMIUM_FREE).
 */
object Billing {
    const val SMALL = "supporter"
    const val BIG = "supporter_big"

    /** Bought (or redeemed with a promo code). Remembered, so it works offline too; checked again with Play. */
    var owned by mutableStateOf(false)
        private set
    /** Prices as Play shows them in the person's currency, e.g. "250,00 RSD" (empty until Play answers). */
    var prices by mutableStateOf<Map<String, String>>(emptyMap())
    private var store: StoreBilling? = null
    private var prefs: android.content.SharedPreferences? = null

    /** There's a store to buy from (the Play app). */
    val available: Boolean get() = store != null

    fun start(activity: ComponentActivity) {
        if (prefs == null) {
            prefs = activity.applicationContext.getSharedPreferences("premium", Context.MODE_PRIVATE)
            owned = prefs?.getBoolean("owned", false) == true
        }
        if (store == null) store = runCatching {
            Class.forName("com.nisredvoznje.app.billing.PlayBilling").getDeclaredConstructor().newInstance() as StoreBilling
        }.getOrNull()
        store?.start(activity)
    }

    fun markOwned(value: Boolean) {
        owned = value
        prefs?.edit()?.putBoolean("owned", value)?.apply()
    }

    fun buy(activity: Activity, productId: String) { store?.buy(activity, productId) }
    fun refresh() { store?.refresh() }
}
