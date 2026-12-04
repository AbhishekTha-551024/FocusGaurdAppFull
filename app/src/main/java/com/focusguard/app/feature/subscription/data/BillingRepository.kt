package com.focusguard.app.feature.subscription.data

import android.app.Activity
import android.content.Context
import android.util.Log
import com.focusguard.app.BuildConfig
import com.focusguard.app.core.datastore.DirectBootStorage
import com.focusguard.app.core.datastore.SubscriptionStore
import com.focusguard.app.core.di.IoDispatcher
import com.focusguard.app.feature.subscription.domain.PlanOption
import com.focusguard.app.feature.subscription.domain.SubscriptionPlan
import com.revenuecat.purchases.Offerings
import com.revenuecat.purchases.Package
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "FG:BillingRepo"

/**
 * Reactive billing & entitlement snapshot exposed to ViewModels and UI.
 */
data class SubscriptionState(
    val isPro: Boolean = false,
    val offerings: Offerings? = null,
    val isLoading: Boolean = false,
    val error: String? = null,
    val debugProOverride: Boolean? = null
)

/**
 * Single source of truth for FocusGuard Pro entitlements.
 *
 * - Initializes RevenueCat ONLY after [CeStorageGate] confirms CE storage is unlocked.
 * - Mirrors `isProActive` to DataStore + `focusguard_de_cache` so active Pro protections
 *   and overlays remain enabled offline and immediately after reboot.
 * - Provides a [BuildConfig.DEBUG]-only [setDebugProOverride] toggle persisted for local QA.
 */
@Singleton
class BillingRepository internal constructor(
    private val sdkClient: BillingSdkClient,
    private val store: SubscriptionStore,
    private val isUserUnlockedProbe: () -> Boolean,
    private val apiKeyProvider: () -> String,
    private val isDebugBuild: Boolean,
    ioDispatcher: CoroutineDispatcher,
    private val logInfo: (String) -> Unit = { Log.i(TAG, it) }
) {
    @Inject
    constructor(
        @ApplicationContext context: Context,
        sdkClient: BillingSdkClient,
        store: SubscriptionStore,
        @IoDispatcher ioDispatcher: CoroutineDispatcher
    ) : this(
        sdkClient = sdkClient,
        store = store,
        isUserUnlockedProbe = { DirectBootStorage.isUserUnlocked(context) },
        apiKeyProvider = { BuildConfig.REVENUECAT_API_KEY },
        isDebugBuild = BuildConfig.DEBUG,
        ioDispatcher = ioDispatcher
    )

    private val repoScope = CoroutineScope(SupervisorJob() + ioDispatcher)

    @Volatile
    private var sdkProActive: Boolean = store.syncIsProActive

    @Volatile
    private var debugOverride: Boolean? = if (isDebugBuild) store.syncDebugOverride else null

    private val _state = MutableStateFlow(
        SubscriptionState(
            isPro = resolveEffectivePro(sdkProActive, debugOverride),
            debugProOverride = debugOverride
        )
    )
    val state: StateFlow<SubscriptionState> = _state.asStateFlow()

    init {
        repoScope.launch {
            store.isProActiveFlow.collect { persistedPro ->
                sdkProActive = persistedPro
                publishEntitlement()
            }
        }
    }

    /**
     * Configures RevenueCat safely once CE storage is unlocked.
     * Skips silently if Direct Boot is still locked or `REVENUECAT_API_KEY` is blank.
     */
    fun configureIfReady() {
        if (!isUserUnlockedProbe()) {
            logInfo("Direct Boot locked: deferring RevenueCat initialization until unlock.")
            return
        }
        val apiKey = apiKeyProvider().trim()
        if (apiKey.isEmpty()) {
            logInfo("REVENUECAT_API_KEY is empty: running in offline/preview billing mode.")
            return
        }
        val configured = sdkClient.configure(apiKey) { isActive ->
            onSdkEntitlementChanged(isActive)
        }
        if (configured) {
            refreshOfferings()
            refreshEntitlement()
        }
    }

    fun refreshOfferings() {
        _state.update { it.copy(isLoading = true, error = null) }
        sdkClient.fetchOfferings { result ->
            when (result) {
                is SdkResult.Success -> _state.update {
                    it.copy(offerings = result.value, isLoading = false, error = null)
                }
                is SdkResult.Error -> _state.update {
                    it.copy(isLoading = false, error = result.message)
                }
            }
        }
    }

    fun refreshEntitlement() {
        sdkClient.refreshCustomerInfo { result ->
            if (result is SdkResult.Success) {
                onSdkEntitlementChanged(result.value)
            }
        }
    }

    fun purchase(activity: Activity, packageToPurchase: Package) {
        _state.update { it.copy(isLoading = true, error = null) }
        sdkClient.purchase(activity, packageToPurchase) { outcome ->
            when (outcome) {
                is SdkPurchaseOutcome.Success -> {
                    onSdkEntitlementChanged(outcome.isProActive)
                    _state.update {
                        it.copy(
                            isLoading = false,
                            error = if (outcome.isProActive) null else "Purchase completed, but Pro entitlement was not activated yet."
                        )
                    }
                }
                SdkPurchaseOutcome.Cancelled -> _state.update {
                    it.copy(isLoading = false, error = null)
                }
                is SdkPurchaseOutcome.Error -> _state.update {
                    it.copy(isLoading = false, error = outcome.message)
                }
            }
        }
    }

    fun restorePurchases() {
        _state.update { it.copy(isLoading = true, error = null) }
        sdkClient.restorePurchases { result ->
            when (result) {
                is SdkResult.Success -> {
                    onSdkEntitlementChanged(result.value)
                    _state.update {
                        it.copy(
                            isLoading = false,
                            error = if (result.value) null else "No active FocusGuard Pro subscription found on this account."
                        )
                    }
                }
                is SdkResult.Error -> _state.update {
                    it.copy(isLoading = false, error = result.message)
                }
            }
        }
    }

    fun clearError() {
        _state.update { it.copy(error = null) }
    }

    /**
     * Debug-only override so QA can toggle Free <-> Pro on device and verify persistence across restart.
     * Ignored in release builds.
     */
    fun setDebugProOverride(override: Boolean?) {
        if (!isDebugBuild) return
        debugOverride = override
        publishEntitlement()
        repoScope.launch {
            store.setDebugOverride(override)
        }
    }

    fun packageFor(plan: SubscriptionPlan): Package? {
        val current = _state.value.offerings?.current ?: return null
        return when (plan) {
            SubscriptionPlan.YEARLY -> current.annual ?: current.availablePackages.firstOrNull()
            SubscriptionPlan.MONTHLY -> current.monthly ?: current.availablePackages.lastOrNull()
        }
    }

    fun buildPlanOptions(): List<PlanOption> {
        val current = _state.value.offerings?.current
        val annualPkg = current?.annual
        val monthlyPkg = current?.monthly

        val yearlyFreeTrial = annualPkg?.product?.defaultOption?.freePhase?.let { phase ->
            val unitCount = phase.billingPeriod.value
            val unitName = phase.billingPeriod.unit.name.lowercase()
            "$unitCount-$unitName free trial"
        } ?: "7-day free trial"

        val yearlyOption = PlanOption(
            plan = SubscriptionPlan.YEARLY,
            title = "Yearly Pro",
            priceLabel = annualPkg?.product?.price?.formatted ?: "$29.99",
            periodLabel = "per year",
            badgeLabel = "Best Value · Save 50%",
            freeTrialLabel = yearlyFreeTrial,
            packageIdentifier = annualPkg?.identifier
        )

        val monthlyOption = PlanOption(
            plan = SubscriptionPlan.MONTHLY,
            title = "Monthly Pro",
            priceLabel = monthlyPkg?.product?.price?.formatted ?: "$4.99",
            periodLabel = "per month",
            badgeLabel = null,
            freeTrialLabel = monthlyPkg?.product?.defaultOption?.freePhase?.let { "Includes free trial" },
            packageIdentifier = monthlyPkg?.identifier
        )

        return listOf(yearlyOption, monthlyOption)
    }

    private fun onSdkEntitlementChanged(isActive: Boolean) {
        sdkProActive = isActive
        publishEntitlement()
        repoScope.launch {
            store.setProActive(isActive)
        }
    }

    private fun publishEntitlement() {
        val effectivePro = resolveEffectivePro(sdkProActive, debugOverride)
        _state.update {
            it.copy(
                isPro = effectivePro,
                debugProOverride = debugOverride
            )
        }
    }

    companion object {
        internal fun resolveEffectivePro(sdkProActive: Boolean, debugOverride: Boolean?): Boolean =
            debugOverride ?: sdkProActive
    }
}
