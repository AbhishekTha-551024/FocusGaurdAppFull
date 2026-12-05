package com.focusguard.app.feature.subscription.data

import com.focusguard.app.feature.subscription.domain.PurchaseStatus
import com.focusguard.app.feature.subscription.domain.SubscriptionPlan
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BillingRepositoryTest {

    private val dispatcher = UnconfinedTestDispatcher()

    @Test
    fun `never connects to Play before Direct Boot unlock`() = runTest(dispatcher) {
        val sdk = FakeBillingSdkClient()
        val repo = newRepository(sdk, FakeSubscriptionStore(), dispatcher, unlocked = false)

        repo.connectIfReady()

        assertEquals(0, sdk.connectCalls)
    }

    @Test
    fun `offline start keeps cached Pro from the DE mirror`() = runTest(dispatcher) {
        val sdk = FakeBillingSdkClient().apply { autoConnect = false }
        val repo = newRepository(sdk, FakeSubscriptionStore(initialPro = true), dispatcher)

        repo.connectIfReady()

        assertTrue(repo.state.value.isPro)
        assertTrue(repo.isProActive)
    }

    @Test
    fun `connect loads only live Play plans with offer tokens`() = runTest(dispatcher) {
        val sdk = FakeBillingSdkClient().apply { productsResult = SdkResult.Success(liveCatalog()) }
        val repo = newRepository(sdk, FakeSubscriptionStore(), dispatcher)

        repo.connectIfReady()

        val state = repo.state.value
        assertEquals(PlansStatus.READY, state.plansStatus)
        assertEquals(listOf(SubscriptionPlan.YEARLY, SubscriptionPlan.QUARTERLY, SubscriptionPlan.MONTHLY), state.plans.map { it.plan })
        assertEquals("tok-yearly-trial", state.plans.first().offerToken)
    }

    @Test
    fun `product query failure shows error state and no prices`() = runTest(dispatcher) {
        val sdk = FakeBillingSdkClient().apply { productsResult = SdkResult.Error(BillingError.NETWORK) }
        val repo = newRepository(sdk, FakeSubscriptionStore(), dispatcher)

        repo.connectIfReady()

        assertEquals(PlansStatus.ERROR, repo.state.value.plansStatus)
        assertTrue(repo.state.value.plans.isEmpty())
        assertEquals(BillingError.NETWORK, repo.state.value.error)
    }

    @Test
    fun `unacknowledged purchase is acknowledged before Pro is persisted`() = runTest(dispatcher) {
        val store = FakeSubscriptionStore()
        val sdk = FakeBillingSdkClient().apply {
            purchasesResult = SdkResult.Success(listOf(purchase("t1", PurchaseRecordState.PURCHASED, acknowledged = false)))
        }
        val repo = newRepository(sdk, store, dispatcher)

        repo.connectIfReady()

        assertEquals(listOf("t1"), sdk.acknowledgedTokens)
        assertTrue(store.persistedPro)
        assertTrue(repo.state.value.isPro)
    }

    @Test
    fun `failed acknowledgement never persists Pro`() = runTest(dispatcher) {
        val store = FakeSubscriptionStore()
        val sdk = FakeBillingSdkClient().apply {
            ackResult = SdkResult.Error(BillingError.ACKNOWLEDGE_FAILED)
            purchasesResult = SdkResult.Success(listOf(purchase("t1", PurchaseRecordState.PURCHASED, acknowledged = false)))
        }
        val repo = newRepository(sdk, store, dispatcher)

        repo.connectIfReady()

        assertFalse(store.persistedPro)
        assertFalse(repo.state.value.isPro)
        assertEquals(BillingError.ACKNOWLEDGE_FAILED, repo.state.value.error)
    }

    @Test
    fun `already acknowledged purchase grants Pro without acknowledging again`() = runTest(dispatcher) {
        val sdk = FakeBillingSdkClient().apply {
            purchasesResult = SdkResult.Success(listOf(purchase("t1", PurchaseRecordState.PURCHASED, acknowledged = true)))
        }
        val repo = newRepository(sdk, FakeSubscriptionStore(), dispatcher)

        repo.connectIfReady()

        assertTrue(sdk.acknowledgedTokens.isEmpty())
        assertTrue(repo.state.value.isPro)
    }

    @Test
    fun `pending purchase shows pending state without unlocking Pro`() = runTest(dispatcher) {
        val store = FakeSubscriptionStore()
        val sdk = FakeBillingSdkClient()
        val repo = newRepository(sdk, store, dispatcher)
        repo.connectIfReady()

        sdk.listener!!.onPurchaseUpdate(
            PurchaseUpdate.Purchases(listOf(purchase("t1", PurchaseRecordState.PENDING, acknowledged = false)))
        )

        assertEquals(PurchaseStatus.PENDING, repo.state.value.purchaseStatus)
        assertFalse(repo.state.value.isPro)
        assertFalse(store.persistedPro)
        assertTrue(sdk.acknowledgedTokens.isEmpty())
    }

    @Test
    fun `transient Play error keeps cached Pro`() = runTest(dispatcher) {
        val store = FakeSubscriptionStore(initialPro = true)
        val sdk = FakeBillingSdkClient().apply { purchasesResult = SdkResult.Error(BillingError.NETWORK) }
        val repo = newRepository(sdk, store, dispatcher)

        repo.connectIfReady()

        assertTrue(repo.state.value.isPro)
        assertTrue(store.persistedPro)
    }

    @Test
    fun `successful query with zero active subscriptions revokes cached Pro`() = runTest(dispatcher) {
        val store = FakeSubscriptionStore(initialPro = true)
        val sdk = FakeBillingSdkClient().apply { purchasesResult = SdkResult.Success(emptyList()) }
        val repo = newRepository(sdk, store, dispatcher)

        repo.connectIfReady()

        assertFalse(repo.state.value.isPro)
        assertFalse(store.persistedPro)
    }

    @Test
    fun `purchase update without our products never revokes Pro`() = runTest(dispatcher) {
        val store = FakeSubscriptionStore(initialPro = true)
        val sdk = FakeBillingSdkClient().apply {
            purchasesResult = SdkResult.Success(listOf(purchase("t0", PurchaseRecordState.PURCHASED, acknowledged = true)))
        }
        val repo = newRepository(sdk, store, dispatcher)
        repo.connectIfReady()

        sdk.listener!!.onPurchaseUpdate(
            PurchaseUpdate.Purchases(listOf(purchase("x", PurchaseRecordState.PURCHASED, true, productId = "other_app_sku")))
        )

        assertTrue(repo.state.value.isPro)
    }

    @Test
    fun `purchase without a live plan never launches billing`() = runTest(dispatcher) {
        val sdk = FakeBillingSdkClient()
        val repo = newRepository(sdk, FakeSubscriptionStore(), dispatcher)
        repo.connectIfReady()

        repo.purchase(activity = null, plan = SubscriptionPlan.YEARLY)

        assertEquals(0, sdk.launchCalls)
        assertEquals(BillingError.PRODUCTS_UNAVAILABLE, repo.state.value.error)
    }

    @Test
    fun `restore with no active subscription reports it and stays free`() = runTest(dispatcher) {
        val sdk = FakeBillingSdkClient()
        val repo = newRepository(sdk, FakeSubscriptionStore(), dispatcher)
        repo.connectIfReady()

        repo.restorePurchases()

        assertEquals(BillingError.NO_ACTIVE_SUBSCRIPTION, repo.state.value.error)
        assertFalse(repo.state.value.isPro)
    }

    @Test
    fun `cancelled purchase returns to idle without error`() = runTest(dispatcher) {
        val sdk = FakeBillingSdkClient().apply { productsResult = SdkResult.Success(liveCatalog()) }
        val repo = newRepository(sdk, FakeSubscriptionStore(), dispatcher)
        repo.connectIfReady()

        sdk.listener!!.onPurchaseUpdate(PurchaseUpdate.Cancelled)

        assertEquals(PurchaseStatus.IDLE, repo.state.value.purchaseStatus)
        assertNull(repo.state.value.error)
    }

    @Test
    fun `restore requested while disconnected reports the result after connecting`() = runTest(dispatcher) {
        val sdk = FakeBillingSdkClient().apply { autoConnect = false }
        val repo = newRepository(sdk, FakeSubscriptionStore(), dispatcher)

        repo.restorePurchases()
        sdk.ready = true
        sdk.listener!!.onConnected()

        assertEquals(BillingError.NO_ACTIVE_SUBSCRIPTION, repo.state.value.error)
    }

    @Test
    fun `refresh while a connection is in flight does not start a second connection`() = runTest(dispatcher) {
        val sdk = FakeBillingSdkClient().apply { autoConnect = false }
        val repo = newRepository(sdk, FakeSubscriptionStore(), dispatcher)

        repo.connectIfReady()
        repo.refreshProducts()
        repo.refreshEntitlement(force = true)

        assertEquals(1, sdk.connectCalls)
    }

    @Test
    fun `already-owned purchase with a failing re-query never leaves the paywall stuck`() = runTest(dispatcher) {
        val sdk = FakeBillingSdkClient().apply { productsResult = SdkResult.Success(liveCatalog()) }
        val repo = newRepository(sdk, FakeSubscriptionStore(), dispatcher)
        repo.connectIfReady()

        sdk.purchasesResult = SdkResult.Error(BillingError.NETWORK)
        sdk.listener!!.onPurchaseUpdate(PurchaseUpdate.AlreadyOwned)

        assertEquals(PurchaseStatus.IDLE, repo.state.value.purchaseStatus)
    }

    @Test
    fun `foreground entitlement refresh is rate limited but checkout forces it`() = runTest(dispatcher) {
        var now = 1_000L
        val sdk = FakeBillingSdkClient()
        val repo = newRepository(sdk, FakeSubscriptionStore(), dispatcher, clock = { now })
        repo.connectIfReady()
        val afterConnect = sdk.purchaseQueries

        now += 1_000L
        repo.refreshEntitlement()
        assertEquals(afterConnect, sdk.purchaseQueries)

        repo.refreshEntitlement(force = true)
        assertEquals(afterConnect + 1, sdk.purchaseQueries)

        now += 10 * 60 * 1000L
        repo.refreshEntitlement()
        assertEquals(afterConnect + 2, sdk.purchaseQueries)
    }
}
