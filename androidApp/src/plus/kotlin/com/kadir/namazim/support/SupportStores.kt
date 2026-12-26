package com.kadir.namazim.support

import android.content.Intent
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.core.net.toUri
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.android.billingclient.api.acknowledgePurchase
import com.android.billingclient.api.queryProductDetails
import com.android.billingclient.api.queryPurchasesAsync
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/** Namazım+ açık (G-228; yalnızca geliştirici onayıyla): Play Faturalandırma. */
internal fun createSupportStore(activity: ComponentActivity): SupportStore = PlayBillingSupportStore(activity)

/**
 * Play Faturalandırma ile Namazım+ (G-137..G-141). Sunucu yok: satın alma durumu her açılışta Play'den okunur,
 * satın almalar uygulamada onaylanır (acknowledge; onaylanmayan 3 gün sonra iade edilir). Fiyat Play'den gelir.
 * Bağlantı etkinlikle yaşar, etkinlik kapanınca kapanır.
 */
private class PlayBillingSupportStore(
    private val activity: ComponentActivity,
) : SupportStore,
    PurchasesUpdatedListener {
    private val flow = MutableStateFlow<SupportState>(SupportState.Loading)
    override val state: StateFlow<SupportState> = flow.asStateFlow()
    private var details: ProductDetails? = null

    private val client =
        BillingClient
            .newBuilder(activity)
            .setListener(this)
            .enablePendingPurchases(
                PendingPurchasesParams
                    .newBuilder()
                    .enableOneTimeProducts()
                    .enablePrepaidPlans()
                    .build(),
            ).enableAutoServiceReconnection()
            .build()

    init {
        activity.lifecycle.addObserver(
            object : DefaultLifecycleObserver {
                override fun onDestroy(owner: LifecycleOwner) = client.endConnection()
            },
        )
    }

    override suspend fun refresh() {
        if (!connect()) {
            flow.value = SupportState.Unavailable
            return
        }
        val product =
            QueryProductDetailsParams.Product
                .newBuilder()
                .setProductId(SupportPlan.PRODUCT_ID)
                .setProductType(BillingClient.ProductType.SUBS)
                .build()
        val productResult =
            client.queryProductDetails(QueryProductDetailsParams.newBuilder().setProductList(listOf(product)).build())
        details = productResult.productDetailsList?.firstOrNull()
        // Yalnızca temel planlar (indirim teklifi yok); ön ödemeli planda tek aşama vardır.
        val prices =
            details
                ?.subscriptionOfferDetails
                .orEmpty()
                .filter { it.offerId == null }
                .associate { it.basePlanId to it.pricingPhases.pricingPhaseList.last().formattedPrice }
        val purchases =
            client
                .queryPurchasesAsync(
                    QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.SUBS).build(),
                ).purchasesList
        val active = purchases.filter { it.isActiveSupport() }
        active.filterNot { it.isAcknowledged }.forEach { acknowledge(it) }
        val offers = offersFrom(prices)
        flow.value =
            if (offers.isEmpty() && active.isEmpty()) {
                SupportState.Unavailable
            } else {
                SupportState.Ready(offers, supporter = active.isNotEmpty())
            }
    }

    override fun purchase(plan: SupportPlan) {
        val product = details ?: return
        val offer =
            product.subscriptionOfferDetails
                ?.firstOrNull { it.basePlanId == plan.basePlanId && it.offerId == null }
                ?: return
        val params =
            BillingFlowParams
                .newBuilder()
                .setProductDetailsParamsList(
                    listOf(
                        BillingFlowParams.ProductDetailsParams
                            .newBuilder()
                            .setProductDetails(product)
                            .setOfferToken(offer.offerToken)
                            .build(),
                    ),
                ).build()
        client.launchBillingFlow(activity, params)
    }

    override fun manage() {
        val uri =
            "https://play.google.com/store/account/subscriptions?sku=${SupportPlan.PRODUCT_ID}" +
                "&package=${activity.packageName}"
        runCatching { activity.startActivity(Intent(Intent.ACTION_VIEW, uri.toUri())) }
            .onFailure { Log.w(TAG, "Abonelik sayfası açılamadı", it) }
    }

    /** Satın alma akışı bitti (ya da arka planda değişti): durum Play'den yeniden okunur. */
    override fun onPurchasesUpdated(
        result: BillingResult,
        purchases: MutableList<Purchase>?,
    ) {
        if (result.responseCode != BillingClient.BillingResponseCode.USER_CANCELED) {
            activity.lifecycleScope.launch { refresh() }
        }
    }

    private suspend fun connect(): Boolean {
        if (client.isReady) return true
        return suspendCancellableCoroutine { cont ->
            client.startConnection(
                object : BillingClientStateListener {
                    override fun onBillingSetupFinished(result: BillingResult) {
                        if (cont.isActive) cont.resume(result.responseCode == BillingClient.BillingResponseCode.OK)
                    }

                    override fun onBillingServiceDisconnected() {
                        if (cont.isActive) cont.resume(false)
                    }
                },
            )
        }
    }

    private suspend fun acknowledge(purchase: Purchase) {
        val result =
            client.acknowledgePurchase(
                AcknowledgePurchaseParams.newBuilder().setPurchaseToken(purchase.purchaseToken).build(),
            )
        if (result.responseCode != BillingClient.BillingResponseCode.OK) {
            Log.w(TAG, "Satın alma onaylanamadı: ${result.debugMessage}")
        }
    }

    private fun Purchase.isActiveSupport(): Boolean =
        purchaseState == Purchase.PurchaseState.PURCHASED && SupportPlan.PRODUCT_ID in products

    private companion object {
        const val TAG = "NamazimPlus"
    }
}
