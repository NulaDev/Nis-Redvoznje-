package com.nisredvoznje.app.billing

import android.app.Activity
import androidx.activity.ComponentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.nisredvoznje.app.ui.Billing
import com.nisredvoznje.app.ui.StoreBilling

/**
 * Google Play Billing for the Supporter pack (Play app only). Checks what you own when the app opens and every
 * time you come back to it (so a promo code redeemed in the Play Store shows up right away), and acknowledges
 * new purchases (Play refunds ones that aren't acknowledged within 3 days).
 */
class PlayBilling : StoreBilling {
    private var client: BillingClient? = null
    private val details = mutableMapOf<String, ProductDetails>()

    override fun start(activity: ComponentActivity) {
        if (client != null) return
        val c = BillingClient.newBuilder(activity.applicationContext)
            .setListener { result, purchases ->
                if (result.responseCode == BillingClient.BillingResponseCode.OK) handle(purchases.orEmpty(), fullList = false)
                else if (result.responseCode == BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED) refresh()
            }
            .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
            .enableAutoServiceReconnection()
            .build()
        client = c
        c.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    loadProducts()
                    refresh()
                }
            }
            override fun onBillingServiceDisconnected() {}
        })
        activity.lifecycle.addObserver(LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) refresh() })
    }

    private fun loadProducts() {
        val c = client ?: return
        val params = QueryProductDetailsParams.newBuilder().setProductList(
            listOf(Billing.SMALL, Billing.BIG).map {
                QueryProductDetailsParams.Product.newBuilder().setProductId(it).setProductType(BillingClient.ProductType.INAPP).build()
            },
        ).build()
        c.queryProductDetailsAsync(params) { result, list ->
            if (result.responseCode != BillingClient.BillingResponseCode.OK) return@queryProductDetailsAsync
            val found = list.productDetailsList
            found.forEach { details[it.productId] = it }
            Billing.prices = found.associate { it.productId to (it.oneTimePurchaseOfferDetails?.formattedPrice ?: "") }
                .filterValues { it.isNotEmpty() }
        }
    }

    override fun refresh() {
        val c = client ?: return
        if (!c.isReady) return
        c.queryPurchasesAsync(
            QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.INAPP).build(),
        ) { result, purchases ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) handle(purchases, fullList = true)
        }
    }

    /** [fullList]: everything you own (from refresh), so "nothing" means not a supporter (e.g. after a refund). */
    private fun handle(purchases: List<Purchase>, fullList: Boolean) {
        val mine = purchases.filter { p -> p.products.any { it == Billing.SMALL || it == Billing.BIG } }
        val bought = mine.filter { it.purchaseState == Purchase.PurchaseState.PURCHASED }
        bought.filter { !it.isAcknowledged }.forEach { p ->
            client?.acknowledgePurchase(AcknowledgePurchaseParams.newBuilder().setPurchaseToken(p.purchaseToken).build()) {}
        }
        if (bought.isNotEmpty()) Billing.markOwned(true)
        else if (fullList) Billing.markOwned(false)
    }

    override fun buy(activity: Activity, productId: String) {
        val c = client ?: return
        val pd = details[productId]
        if (pd == null) { loadProducts(); return }
        val params = BillingFlowParams.newBuilder().setProductDetailsParamsList(
            listOf(BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(pd).build()),
        ).build()
        c.launchBillingFlow(activity, params)
    }
}
