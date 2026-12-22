package com.prayd.app

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.android.billingclient.api.*

/** One-time "remove ads" purchase through Google Play. */
object Billing {
    /** Must match the one-time product id created in Play Console. */
    private const val PRODUCT_ID = "remove_ads"

    /** Localised price from Google Play, null until loaded. */
    var price by mutableStateOf<String?>(null)
        private set

    private var client: BillingClient? = null
    private var product: ProductDetails? = null
    private lateinit var settings: Settings
    private lateinit var app: Context
    private val main = Handler(Looper.getMainLooper())

    fun start(c: Context, s: Settings) {
        settings = s
        app = c.applicationContext
        if (client == null) {
            client = BillingClient.newBuilder(app)
                .setListener { result, purchases ->
                    main.post {
                        when (result.responseCode) {
                            BillingClient.BillingResponseCode.OK -> purchases?.forEach(::handle)
                            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> refresh()
                            BillingClient.BillingResponseCode.USER_CANCELED -> Unit
                            else -> toast("Purchase didn't go through. Please try again.")
                        }
                    }
                }
                .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
                .enableAutoServiceReconnection()
                .build()
        }
        connect()
    }

    private fun connect() {
        val c = client ?: return
        if (c.isReady || c.connectionState == BillingClient.ConnectionState.CONNECTING) return
        c.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    loadProduct()
                    refresh()
                }
            }
            override fun onBillingServiceDisconnected() = Unit
        })
    }

    private fun loadProduct() {
        val params = QueryProductDetailsParams.newBuilder().setProductList(
            listOf(QueryProductDetailsParams.Product.newBuilder()
                .setProductId(PRODUCT_ID).setProductType(BillingClient.ProductType.INAPP).build())
        ).build()
        client?.queryProductDetailsAsync(params) { result, details ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) main.post {
                product = details.productDetailsList.firstOrNull()
                price = product?.oneTimePurchaseOfferDetails?.formattedPrice
            }
        }
    }

    /** Syncs "ads removed" with what Google Play says this account owns. */
    fun refresh(onDone: (Boolean) -> Unit = {}) {
        val c = client
        if (c == null || !c.isReady) return
        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.INAPP).build()
        c.queryPurchasesAsync(params) { result, purchases ->
            // on errors keep the saved value, so an offline buyer doesn't get ads back
            if (result.responseCode == BillingClient.BillingResponseCode.OK) main.post {
                val owned = purchases.filter { PRODUCT_ID in it.products &&
                    it.purchaseState == Purchase.PurchaseState.PURCHASED }
                settings.adsRemoved = owned.isNotEmpty()
                owned.forEach(::handle)
                onDone(owned.isNotEmpty())
            }
        }
    }

    fun buy(activity: Activity) {
        val c = client
        val p = product
        if (c == null || !c.isReady || p == null) {
            connect()
            if (c?.isReady == true) loadProduct()
            toast("Purchases aren't available right now. Please try again shortly.")
            return
        }
        val item = BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(p)
        p.oneTimePurchaseOfferDetails?.offerToken?.let { item.setOfferToken(it) }
        c.launchBillingFlow(activity,
            BillingFlowParams.newBuilder().setProductDetailsParamsList(listOf(item.build())).build())
    }

    fun restore(c: Context) {
        if (client?.isReady != true) {
            connect()
            Toast.makeText(c, "Couldn't reach Google Play. Try again shortly.", Toast.LENGTH_SHORT).show()
            return
        }
        refresh { found -> toast(if (found) "Purchase restored" else "No purchase found") }
    }

    private fun handle(purchase: Purchase) {
        if (PRODUCT_ID !in purchase.products) return
        if (purchase.purchaseState == Purchase.PurchaseState.PENDING) {
            toast("Payment pending. Ads are removed once it completes.")
            return
        }
        if (purchase.purchaseState != Purchase.PurchaseState.PURCHASED) return
        settings.adsRemoved = true
        // unacknowledged purchases are refunded by Google after 3 days; retried on every refresh
        if (!purchase.isAcknowledged) {
            client?.acknowledgePurchase(
                AcknowledgePurchaseParams.newBuilder().setPurchaseToken(purchase.purchaseToken).build()
            ) { }
        }
    }

    private fun toast(msg: String) = Toast.makeText(app, msg, Toast.LENGTH_LONG).show()
}
