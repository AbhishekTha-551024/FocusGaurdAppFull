package com.focusguard.app.feature.subscription.data

import android.app.Activity
import com.focusguard.app.feature.subscription.domain.PlayProduct

/** Billing failures mapped to user-facing string resources by the UI (no raw SDK text is shown). */
enum class BillingError {
    NOT_READY,
    NETWORK,
    BILLING_UNAVAILABLE,
    PRODUCTS_UNAVAILABLE,
    NO_ACTIVE_SUBSCRIPTION,
    ACKNOWLEDGE_FAILED,
    UNKNOWN
}

sealed interface SdkResult<out T> {
    data class Success<T>(val value: T) : SdkResult<T>
    data class Error(val error: BillingError) : SdkResult<Nothing>
}

enum class PurchaseRecordState { PURCHASED, PENDING, UNSPECIFIED }

/** Plain snapshot of a Play `Purchase` (no SDK types leak past the client). */
data class PurchaseRecord(
    val productIds: List<String>,
    val purchaseToken: String,
    val state: PurchaseRecordState,
    val isAcknowledged: Boolean
)

sealed interface PurchaseUpdate {
    data class Purchases(val purchases: List<PurchaseRecord>) : PurchaseUpdate
    data object Cancelled : PurchaseUpdate
    data object AlreadyOwned : PurchaseUpdate
    data class Failed(val error: BillingError) : PurchaseUpdate
}

interface BillingEventListener {
    fun onConnected()
    fun onConnectionFailed(error: BillingError)
    fun onPurchaseUpdate(update: PurchaseUpdate)
}

/**
 * Thin, fakeable wrapper over Google Play Billing Library 8.3.0.
 * Implementations must not create a `BillingClient` before [connect] is called.
 */
interface BillingSdkClient {
    val isReady: Boolean
    fun connect(listener: BillingEventListener)
    suspend fun queryProducts(productIds: List<String>): SdkResult<List<PlayProduct>>
    suspend fun queryActivePurchases(): SdkResult<List<PurchaseRecord>>
    suspend fun acknowledge(purchaseToken: String): SdkResult<Unit>
    fun launchPurchase(activity: Activity, productId: String, offerToken: String): SdkResult<Unit>
}
