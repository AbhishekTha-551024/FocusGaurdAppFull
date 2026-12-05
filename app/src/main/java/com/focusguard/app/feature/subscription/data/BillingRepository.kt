package com.focusguard.app.feature.subscription.data

import android.app.Activity
import android.content.Context
import android.os.SystemClock
import android.util.Log
import com.focusguard.app.core.datastore.DirectBootStorage
import com.focusguard.app.core.datastore.SubscriptionStore
import com.focusguard.app.core.di.IoDispatcher
import com.focusguard.app.domain.repository.ProEntitlementProvider
import com.focusguard.app.feature.subscription.domain.PlanOption
import com.focusguard.app.feature.subscription.domain.PlanPricingPolicy
import com.focusguard.app.feature.subscription.domain.PurchaseStatus
import com.focusguard.app.feature.subscription.domain.SubscriptionPlan
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "FG:BillingRepo"
private const val ENTITLEMENT_REFRESH_MIN_MS = 5 * 60 * 1000L

enum class PlansStatus { IDLE, LOADING, READY, ERROR }

/** Reactive billing & entitlement snapshot exposed to ViewModels and UI. */
data class SubscriptionState(
    val isPro: Boolean = false,
    val plans: List<PlanOption> = emptyList(),
    val plansStatus: PlansStatus = PlansStatus.IDLE,
    val purchaseStatus: PurchaseStatus = PurchaseStatus.IDLE,
    val error: BillingError? = null
)

/**
 * Single source of truth for FocusGuard Pro entitlements, backed by Google Play Billing.
 *
 * - Connects to Play ONLY after CE storage is unlocked (Direct Boot safe).
 * - Acknowledges `PURCHASED` subscriptions and persists Pro only after acknowledgement succeeds
 *   (prevents Play's automatic refund of unacknowledged purchases).
 * - `PENDING` purchases surface a pending state and never unlock Pro.
 * - Cached Pro is revoked ONLY when a successful Play query returns no active subscription;
 *   transient network/Play errors keep the cached value (offline safety).
 */
@Singleton
class BillingRepository internal constructor(
    private val sdkClient: BillingSdkClient,
    private val store: SubscriptionStore,
    private val isUserUnlockedProbe: () -> Boolean,
    ioDispatcher: CoroutineDispatcher,
    private val logInfo: (String) -> Unit = { Log.i(TAG, it) },
    private val elapsedRealtime: () -> Long = { SystemClock.elapsedRealtime() }
) : BillingEventListener, ProEntitlementProvider {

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
        ioDispatcher = ioDispatcher
    )

    private val repoScope = CoroutineScope(SupervisorJob() + ioDispatcher)
    private val purchaseMutex = Mutex()
    private val connecting = AtomicBoolean(false)
    private val restoreRequested = AtomicBoolean(false)

    @Volatile
    private var lastEntitlementSyncAt = 0L

    private val _state = MutableStateFlow(SubscriptionState(isPro = store.syncIsProActive))
    val state: StateFlow<SubscriptionState> = _state.asStateFlow()

    override val isProActive: Boolean
        get() = _state.value.isPro

    init {
        repoScope.launch {
            store.isProActiveFlow.collect { persistedPro -> _state.update { it.copy(isPro = persistedPro) } }
        }
    }

    /** Connects to Google Play once CE storage is unlocked; a no-op while Direct Boot is locked. */
    fun connectIfReady() {
        if (!isUserUnlockedProbe()) {
            logInfo("Direct Boot locked: deferring Play Billing connection until unlock.")
            return
        }
        if (sdkClient.isReady) {
            onConnected()
            return
        }
        // A second startConnection while one is in flight makes Play return DEVELOPER_ERROR.
        if (!connecting.compareAndSet(false, true)) return
        _state.update { it.copy(plansStatus = PlansStatus.LOADING) }
        sdkClient.connect(this)
    }

    /** Retry entry point for the paywall: (re)connects if needed, otherwise re-queries products. */
    fun refreshProducts() {
        if (!sdkClient.isReady) {
            connectIfReady()
            return
        }
        repoScope.launch { loadProducts() }
    }

    /**
     * Re-checks the entitlement with Play (app foreground / paywall shown) so a lapsed, refunded or
     * declined-pending subscription is reflected without a process restart. Rate-limited.
     */
    fun refreshEntitlement(force: Boolean = false) {
        val now = elapsedRealtime()
        if (!force && lastEntitlementSyncAt != 0L && now - lastEntitlementSyncAt < ENTITLEMENT_REFRESH_MIN_MS) return
        if (!sdkClient.isReady) {
            connectIfReady()
            return
        }
        repoScope.launch { syncActivePurchases(isRestore = false) }
    }

    fun restorePurchases() {
        if (!sdkClient.isReady) {
            restoreRequested.set(true)
            connectIfReady()
            return
        }
        repoScope.launch { syncActivePurchases(isRestore = true) }
    }

    /** Launches the Play purchase sheet. Requires a live [PlanOption] with a non-blank offerToken. */
    fun purchase(activity: Activity?, plan: SubscriptionPlan) {
        val option = _state.value.plans.firstOrNull { it.plan == plan }
        if (option == null || option.offerToken.isBlank()) {
            _state.update { it.copy(error = BillingError.PRODUCTS_UNAVAILABLE) }
            refreshProducts()
            return
        }
        if (activity == null || !sdkClient.isReady) {
            _state.update { it.copy(error = BillingError.NOT_READY) }
            return
        }
        _state.update { it.copy(purchaseStatus = PurchaseStatus.PURCHASING, error = null) }
        val result = sdkClient.launchPurchase(activity, plan.productId, option.offerToken)
        if (result is SdkResult.Error) {
            _state.update { it.copy(purchaseStatus = PurchaseStatus.IDLE, error = result.error) }
        }
    }

    fun clearError() {
        _state.update { it.copy(error = null) }
    }

    override fun onConnected() {
        connecting.set(false)
        repoScope.launch {
            loadProducts()
            syncActivePurchases(isRestore = restoreRequested.getAndSet(false))
        }
    }

    override fun onConnectionFailed(error: BillingError) {
        connecting.set(false)
        restoreRequested.set(false)
        _state.update {
            it.copy(plansStatus = PlansStatus.ERROR, purchaseStatus = idleUnlessPending(it.purchaseStatus), error = error)
        }
    }

    override fun onPurchaseUpdate(update: PurchaseUpdate) {
        when (update) {
            is PurchaseUpdate.Purchases -> repoScope.launch { processPurchases(update.purchases, isFullQuery = false) }
            PurchaseUpdate.Cancelled -> _state.update { it.copy(purchaseStatus = PurchaseStatus.IDLE) }
            PurchaseUpdate.AlreadyOwned -> repoScope.launch { syncActivePurchases(isRestore = false) }
            is PurchaseUpdate.Failed -> _state.update {
                it.copy(purchaseStatus = PurchaseStatus.IDLE, error = update.error)
            }
        }
    }

    private suspend fun loadProducts() {
        _state.update { it.copy(plansStatus = PlansStatus.LOADING) }
        when (val result = sdkClient.queryProducts(SubscriptionPlan.productIds)) {
            is SdkResult.Success -> {
                val plans = PlanPricingPolicy.buildPlans(result.value)
                _state.update {
                    if (plans.isEmpty()) it.copy(plans = emptyList(), plansStatus = PlansStatus.ERROR, error = BillingError.PRODUCTS_UNAVAILABLE)
                    else it.copy(plans = plans, plansStatus = PlansStatus.READY)
                }
            }
            is SdkResult.Error -> _state.update { it.copy(plansStatus = PlansStatus.ERROR, error = result.error) }
        }
    }

    private suspend fun syncActivePurchases(isRestore: Boolean) {
        when (val result = sdkClient.queryActivePurchases()) {
            is SdkResult.Success -> {
                lastEntitlementSyncAt = elapsedRealtime()
                val active = processPurchases(result.value, isFullQuery = true)
                if (isRestore && !active) _state.update { it.copy(error = BillingError.NO_ACTIVE_SUBSCRIPTION) }
            }
            // Transient failure: keep the cached entitlement untouched, but never leave the UI stuck.
            is SdkResult.Error -> _state.update {
                val wasPurchasing = it.purchaseStatus == PurchaseStatus.PURCHASING
                it.copy(
                    purchaseStatus = idleUnlessPending(it.purchaseStatus),
                    error = if (isRestore || wasPurchasing) result.error else it.error
                )
            }
        }
    }

    /**
     * Applies Play purchases to the entitlement. Returns true when an active Pro subscription exists.
     * [isFullQuery] marks a complete `queryPurchasesAsync` snapshot — the only source allowed to revoke.
     */
    private suspend fun processPurchases(purchases: List<PurchaseRecord>, isFullQuery: Boolean): Boolean =
        purchaseMutex.withLock {
            val ours = purchases.filter { record -> record.productIds.any { it in SubscriptionPlan.productIds } }
            var active = false
            var pending = false
            var ackFailed = false
            ours.forEach { record ->
                when (record.state) {
                    PurchaseRecordState.PURCHASED -> when {
                        record.isAcknowledged -> active = true
                        sdkClient.acknowledge(record.purchaseToken) is SdkResult.Success -> active = true
                        else -> ackFailed = true
                    }
                    PurchaseRecordState.PENDING -> pending = true
                    PurchaseRecordState.UNSPECIFIED -> Unit
                }
            }
            when {
                active -> persistPro(true)
                isFullQuery && !ackFailed -> persistPro(false)
            }
            _state.update {
                it.copy(
                    purchaseStatus = if (pending && !active) PurchaseStatus.PENDING else PurchaseStatus.IDLE,
                    error = if (ackFailed && !active) BillingError.ACKNOWLEDGE_FAILED else it.error
                )
            }
            active
        }

    private fun idleUnlessPending(status: PurchaseStatus): PurchaseStatus =
        if (status == PurchaseStatus.PENDING) PurchaseStatus.PENDING else PurchaseStatus.IDLE

    private suspend fun persistPro(active: Boolean) {
        if (_state.value.isPro == active && store.syncIsProActive == active) return
        store.setProActive(active)
        _state.update { it.copy(isPro = active) }
        logInfo("Pro entitlement updated: active=$active")
    }
}
