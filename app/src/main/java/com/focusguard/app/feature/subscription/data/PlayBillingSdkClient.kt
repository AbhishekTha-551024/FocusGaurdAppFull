package com.focusguard.app.feature.subscription.data

import android.app.Activity
import android.content.Context
import android.util.Log
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClient.BillingResponseCode
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.focusguard.app.feature.subscription.domain.OfferInfo
import com.focusguard.app.feature.subscription.domain.PlayProduct
import com.focusguard.app.feature.subscription.domain.PricingPhaseInfo
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

private const val TAG = "FG:PlayBilling"

/**
 * Google Play Billing Library 8.3.0 implementation. The `BillingClient` is created lazily inside
 * [connect], which [BillingRepository] only calls once CE storage is unlocked (Direct Boot safe).
 */
@Singleton
class PlayBillingSdkClient @Inject constructor(
    @ApplicationContext private val context: Context
) : BillingSdkClient {

    @Volatile
    private var client: BillingClient? = null

    @Volatile
    private var listener: BillingEventListener? = null

    private val productDetailsCache = ConcurrentHashMap<String, ProductDetails>()

    override val isReady: Boolean
        get() = client?.isReady == true

    private val purchasesUpdatedListener = PurchasesUpdatedListener { result, purchases ->
        val update = when (result.responseCode) {
            BillingResponseCode.OK -> PurchaseUpdate.Purchases(purchases.orEmpty().map(::toRecord))
            BillingResponseCode.USER_CANCELED -> PurchaseUpdate.Cancelled
            BillingResponseCode.ITEM_ALREADY_OWNED -> PurchaseUpdate.AlreadyOwned
            else -> PurchaseUpdate.Failed(mapError(result))
        }
        listener?.onPurchaseUpdate(update)
    }

    @Synchronized
    override fun connect(listener: BillingEventListener) {
        this.listener = listener
        val existing = client
        if (existing != null && existing.isReady) {
            listener.onConnected()
            return
        }
        val billingClient = existing ?: BillingClient.newBuilder(context)
            .setListener(purchasesUpdatedListener)
            .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
            .enableAutoServiceReconnection()
            .build()
            .also { client = it }
        billingClient.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(billingResult: BillingResult) {
                if (billingResult.responseCode == BillingResponseCode.OK) {
                    this@PlayBillingSdkClient.listener?.onConnected()
                } else {
                    Log.w(TAG, "Billing setup failed: code=${billingResult.responseCode}")
                    this@PlayBillingSdkClient.listener?.onConnectionFailed(mapError(billingResult))
                }
            }

            override fun onBillingServiceDisconnected() {
                // enableAutoServiceReconnection() re-establishes the connection on the next call.
                Log.i(TAG, "Billing service disconnected; auto-reconnect is enabled.")
            }
        })
    }

    override suspend fun queryProducts(productIds: List<String>): SdkResult<List<PlayProduct>> {
        val billingClient = client ?: return SdkResult.Error(BillingError.NOT_READY)
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(
                productIds.map { id ->
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(id)
                        .setProductType(BillingClient.ProductType.SUBS)
                        .build()
                }
            )
            .build()
        return suspendCancellableCoroutine { cont ->
            billingClient.queryProductDetailsAsync(params) { billingResult, queryResult ->
                val outcome = if (billingResult.responseCode == BillingResponseCode.OK) {
                    val details = queryResult.productDetailsList
                    details.forEach { productDetailsCache[it.productId] = it }
                    if (details.isEmpty()) SdkResult.Error(BillingError.PRODUCTS_UNAVAILABLE)
                    else SdkResult.Success(details.map(::toPlayProduct))
                } else {
                    SdkResult.Error(mapError(billingResult))
                }
                if (cont.isActive) cont.resume(outcome)
            }
        }
    }

    override suspend fun queryActivePurchases(): SdkResult<List<PurchaseRecord>> {
        val billingClient = client ?: return SdkResult.Error(BillingError.NOT_READY)
        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.SUBS)
            .build()
        return suspendCancellableCoroutine { cont ->
            billingClient.queryPurchasesAsync(params) { billingResult, purchases ->
                val outcome = if (billingResult.responseCode == BillingResponseCode.OK) {
                    SdkResult.Success(purchases.map(::toRecord))
                } else {
                    SdkResult.Error(mapError(billingResult))
                }
                if (cont.isActive) cont.resume(outcome)
            }
        }
    }

    override suspend fun acknowledge(purchaseToken: String): SdkResult<Unit> {
        val billingClient = client ?: return SdkResult.Error(BillingError.NOT_READY)
        val params = AcknowledgePurchaseParams.newBuilder().setPurchaseToken(purchaseToken).build()
        return suspendCancellableCoroutine { cont ->
            billingClient.acknowledgePurchase(params) { billingResult ->
                val outcome = if (billingResult.responseCode == BillingResponseCode.OK) {
                    SdkResult.Success(Unit)
                } else {
                    Log.w(TAG, "Acknowledge failed: code=${billingResult.responseCode}")
                    SdkResult.Error(BillingError.ACKNOWLEDGE_FAILED)
                }
                if (cont.isActive) cont.resume(outcome)
            }
        }
    }

    override fun launchPurchase(activity: Activity, productId: String, offerToken: String): SdkResult<Unit> {
        val billingClient = client ?: return SdkResult.Error(BillingError.NOT_READY)
        val details = productDetailsCache[productId] ?: return SdkResult.Error(BillingError.PRODUCTS_UNAVAILABLE)
        if (offerToken.isBlank()) return SdkResult.Error(BillingError.PRODUCTS_UNAVAILABLE)
        val flowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(
                listOf(
                    BillingFlowParams.ProductDetailsParams.newBuilder()
                        .setProductDetails(details)
                        .setOfferToken(offerToken)
                        .build()
                )
            )
            .build()
        val result = billingClient.launchBillingFlow(activity, flowParams)
        return if (result.responseCode == BillingResponseCode.OK) SdkResult.Success(Unit)
        else SdkResult.Error(mapError(result))
    }

    private fun toPlayProduct(details: ProductDetails): PlayProduct = PlayProduct(
        productId = details.productId,
        offers = details.subscriptionOfferDetails.orEmpty().map { offer ->
            OfferInfo(
                offerToken = offer.offerToken,
                offerId = offer.offerId,
                pricingPhases = offer.pricingPhases.pricingPhaseList.map { phase ->
                    PricingPhaseInfo(
                        priceAmountMicros = phase.priceAmountMicros,
                        formattedPrice = phase.formattedPrice,
                        priceCurrencyCode = phase.priceCurrencyCode,
                        billingPeriod = phase.billingPeriod
                    )
                }
            )
        }
    )

    private fun toRecord(purchase: Purchase): PurchaseRecord = PurchaseRecord(
        productIds = purchase.products,
        purchaseToken = purchase.purchaseToken,
        state = when (purchase.purchaseState) {
            Purchase.PurchaseState.PURCHASED -> PurchaseRecordState.PURCHASED
            Purchase.PurchaseState.PENDING -> PurchaseRecordState.PENDING
            else -> PurchaseRecordState.UNSPECIFIED
        },
        isAcknowledged = purchase.isAcknowledged
    )

    private fun mapError(result: BillingResult): BillingError = when (result.responseCode) {
        BillingResponseCode.NETWORK_ERROR,
        BillingResponseCode.SERVICE_UNAVAILABLE,
        BillingResponseCode.SERVICE_DISCONNECTED -> BillingError.NETWORK
        BillingResponseCode.BILLING_UNAVAILABLE,
        BillingResponseCode.FEATURE_NOT_SUPPORTED -> BillingError.BILLING_UNAVAILABLE
        BillingResponseCode.ITEM_UNAVAILABLE,
        BillingResponseCode.DEVELOPER_ERROR -> BillingError.PRODUCTS_UNAVAILABLE
        else -> BillingError.UNKNOWN
    }
}
