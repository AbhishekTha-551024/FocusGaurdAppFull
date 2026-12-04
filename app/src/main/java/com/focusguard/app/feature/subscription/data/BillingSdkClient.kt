package com.focusguard.app.feature.subscription.data

import android.app.Activity
import android.content.Context
import android.util.Log
import com.focusguard.app.BuildConfig
import com.revenuecat.purchases.CustomerInfo
import com.revenuecat.purchases.LogLevel
import com.revenuecat.purchases.Offerings
import com.revenuecat.purchases.PurchaseParams
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.PurchasesConfiguration
import com.revenuecat.purchases.PurchasesError
import com.revenuecat.purchases.getCustomerInfoWith
import com.revenuecat.purchases.getOfferingsWith
import com.revenuecat.purchases.interfaces.UpdatedCustomerInfoListener
import com.revenuecat.purchases.Package
import com.revenuecat.purchases.purchaseWith
import com.revenuecat.purchases.restorePurchasesWith
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

internal const val PRO_ENTITLEMENT_ID = "pro"
private const val TAG = "FG:BillingSdk"

sealed interface SdkPurchaseOutcome {
    data class Success(val isProActive: Boolean) : SdkPurchaseOutcome
    data object Cancelled : SdkPurchaseOutcome
    data class Error(val message: String) : SdkPurchaseOutcome
}

sealed interface SdkResult<out T> {
    data class Success<T>(val value: T) : SdkResult<T>
    data class Error(val message: String) : SdkResult<Nothing>
}

interface BillingSdkClient {
    val isConfigured: Boolean
    fun configure(apiKey: String, onCustomerInfoUpdated: (Boolean) -> Unit): Boolean
    fun fetchOfferings(onComplete: (SdkResult<Offerings?>) -> Unit)
    fun refreshCustomerInfo(onComplete: (SdkResult<Boolean>) -> Unit)
    fun purchase(activity: Activity, packageToPurchase: Package, onComplete: (SdkPurchaseOutcome) -> Unit)
    fun restorePurchases(onComplete: (SdkResult<Boolean>) -> Unit)
}

@Singleton
class RevenueCatSdkClient @Inject constructor(
    @ApplicationContext private val context: Context
) : BillingSdkClient {

    override val isConfigured: Boolean
        get() = Purchases.isConfigured

    override fun configure(apiKey: String, onCustomerInfoUpdated: (Boolean) -> Unit): Boolean {
        if (apiKey.isBlank()) return false
        return try {
            if (!Purchases.isConfigured) {
                Purchases.logLevel = if (BuildConfig.DEBUG) LogLevel.DEBUG else LogLevel.WARN
                Purchases.configure(PurchasesConfiguration.Builder(context, apiKey).build())
            }
            Purchases.sharedInstance.updatedCustomerInfoListener = UpdatedCustomerInfoListener { info ->
                onCustomerInfoUpdated(hasActivePro(info))
            }
            true
        } catch (e: Exception) {
            Log.e(TAG, "RevenueCat configure failed: ${e.message}")
            false
        }
    }

    override fun fetchOfferings(onComplete: (SdkResult<Offerings?>) -> Unit) {
        if (!Purchases.isConfigured) {
            onComplete(SdkResult.Error("Billing is not configured yet."))
            return
        }
        Purchases.sharedInstance.getOfferingsWith(
            onError = { error -> onComplete(SdkResult.Error(friendlyMessage(error))) },
            onSuccess = { offerings -> onComplete(SdkResult.Success(offerings)) }
        )
    }

    override fun refreshCustomerInfo(onComplete: (SdkResult<Boolean>) -> Unit) {
        if (!Purchases.isConfigured) {
            onComplete(SdkResult.Error("Billing is not configured yet."))
            return
        }
        Purchases.sharedInstance.getCustomerInfoWith(
            onError = { error -> onComplete(SdkResult.Error(friendlyMessage(error))) },
            onSuccess = { info -> onComplete(SdkResult.Success(hasActivePro(info))) }
        )
    }

    override fun purchase(
        activity: Activity,
        packageToPurchase: Package,
        onComplete: (SdkPurchaseOutcome) -> Unit
    ) {
        if (!Purchases.isConfigured) {
            onComplete(SdkPurchaseOutcome.Error("Billing is not ready yet. Please try again."))
            return
        }
        val params = PurchaseParams.Builder(activity, packageToPurchase).build()
        Purchases.sharedInstance.purchaseWith(
            purchaseParams = params,
            onError = { error, userCancelled ->
                if (userCancelled) {
                    onComplete(SdkPurchaseOutcome.Cancelled)
                } else {
                    onComplete(SdkPurchaseOutcome.Error(friendlyMessage(error)))
                }
            },
            onSuccess = { _, customerInfo ->
                onComplete(SdkPurchaseOutcome.Success(hasActivePro(customerInfo)))
            }
        )
    }

    override fun restorePurchases(onComplete: (SdkResult<Boolean>) -> Unit) {
        if (!Purchases.isConfigured) {
            onComplete(SdkResult.Error("Billing is not ready yet. Please check your connection."))
            return
        }
        Purchases.sharedInstance.restorePurchasesWith(
            onError = { error -> onComplete(SdkResult.Error(friendlyMessage(error))) },
            onSuccess = { info -> onComplete(SdkResult.Success(hasActivePro(info))) }
        )
    }

    private fun hasActivePro(info: CustomerInfo): Boolean =
        info.entitlements[PRO_ENTITLEMENT_ID]?.isActive == true

    private fun friendlyMessage(error: PurchasesError): String = when {
        error.message.isNotBlank() -> error.message
        else -> "Could not reach Google Play Billing. Please try again."
    }
}
