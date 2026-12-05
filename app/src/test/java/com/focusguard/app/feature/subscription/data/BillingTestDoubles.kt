package com.focusguard.app.feature.subscription.data

import android.app.Activity
import com.focusguard.app.core.datastore.SubscriptionStore
import com.focusguard.app.feature.subscription.domain.OfferInfo
import com.focusguard.app.feature.subscription.domain.PlayProduct
import com.focusguard.app.feature.subscription.domain.PricingPhaseInfo
import com.focusguard.app.feature.subscription.domain.SubscriptionPlan
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

internal class FakeSubscriptionStore(initialPro: Boolean = false) : SubscriptionStore {
    private val proFlow = MutableStateFlow(initialPro)
    var persistedPro: Boolean = initialPro
    var setProCalls = 0

    override val isProActiveFlow: Flow<Boolean> = proFlow
    override val syncIsProActive: Boolean get() = persistedPro

    override suspend fun setProActive(active: Boolean) {
        setProCalls++
        persistedPro = active
        proFlow.value = active
    }
}

internal class FakeBillingSdkClient : BillingSdkClient {
    var ready = false
    var autoConnect = true
    var connectCalls = 0
    var launchCalls = 0
    var listener: BillingEventListener? = null
    var productsResult: SdkResult<List<PlayProduct>> = SdkResult.Success(emptyList())
    var purchasesResult: SdkResult<List<PurchaseRecord>> = SdkResult.Success(emptyList())
    var ackResult: SdkResult<Unit> = SdkResult.Success(Unit)
    val acknowledgedTokens = mutableListOf<String>()

    override val isReady: Boolean get() = ready

    var purchaseQueries = 0

    override fun connect(listener: BillingEventListener) {
        connectCalls++
        this.listener = listener
        if (autoConnect) {
            ready = true
            listener.onConnected()
        }
    }

    override suspend fun queryProducts(productIds: List<String>): SdkResult<List<PlayProduct>> = productsResult
    override suspend fun queryActivePurchases(): SdkResult<List<PurchaseRecord>> {
        purchaseQueries++
        return purchasesResult
    }

    override suspend fun acknowledge(purchaseToken: String): SdkResult<Unit> {
        acknowledgedTokens += purchaseToken
        return ackResult
    }

    override fun launchPurchase(activity: Activity, productId: String, offerToken: String): SdkResult<Unit> {
        launchCalls++
        return SdkResult.Success(Unit)
    }
}

internal fun newRepository(
    sdk: FakeBillingSdkClient,
    store: FakeSubscriptionStore,
    dispatcher: CoroutineDispatcher,
    unlocked: Boolean = true,
    clock: () -> Long = { 1L }
) = BillingRepository(
    sdkClient = sdk,
    store = store,
    isUserUnlockedProbe = { unlocked },
    ioDispatcher = dispatcher,
    logInfo = {},
    elapsedRealtime = clock
)

internal fun phase(micros: Long, period: String, formatted: String = "₹${micros / 1_000_000}", currency: String = "INR") =
    PricingPhaseInfo(micros, formatted, currency, period)

internal fun offer(token: String, offerId: String? = null, vararg phases: PricingPhaseInfo) =
    OfferInfo(token, offerId, phases.toList())

internal fun product(plan: SubscriptionPlan, vararg offers: OfferInfo) = PlayProduct(plan.productId, offers.toList())

/** Realistic catalog: monthly ₹160, quarterly ₹370, yearly ₹1,360 with a 7-day free-trial offer. */
internal fun liveCatalog(): List<PlayProduct> = listOf(
    product(SubscriptionPlan.MONTHLY, offer("tok-monthly", null, phase(160_000_000, "P1M"))),
    product(SubscriptionPlan.QUARTERLY, offer("tok-quarterly", null, phase(370_000_000, "P3M"))),
    product(
        SubscriptionPlan.YEARLY,
        offer("tok-yearly-base", null, phase(1_360_000_000, "P1Y")),
        offer("tok-yearly-trial", "trial7", phase(0, "P7D", "Free"), phase(1_360_000_000, "P1Y"))
    )
)

internal fun purchase(
    token: String,
    state: PurchaseRecordState,
    acknowledged: Boolean,
    productId: String = SubscriptionPlan.YEARLY.productId
) = PurchaseRecord(listOf(productId), token, state, acknowledged)
