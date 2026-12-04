package com.focusguard.app.feature.subscription.data

import android.app.Activity
import com.focusguard.app.core.datastore.SubscriptionStore
import com.revenuecat.purchases.Offerings
import com.revenuecat.purchases.Package
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BillingRepositoryTest {

    private class FakeSubscriptionStore(
        initialPro: Boolean = false,
        initialDebugOverride: Boolean? = null
    ) : SubscriptionStore {
        private val proFlow = MutableStateFlow(initialPro)
        var persistedDePro: Boolean = initialPro
        var persistedDebugOverride: Boolean? = initialDebugOverride

        override val isProActiveFlow: Flow<Boolean> = proFlow
        override val syncIsProActive: Boolean get() = persistedDePro
        override val syncDebugOverride: Boolean? get() = persistedDebugOverride

        override suspend fun setProActive(active: Boolean) {
            persistedDePro = active
            proFlow.value = active
        }

        override suspend fun setDebugOverride(override: Boolean?) {
            persistedDebugOverride = override
        }
    }

    private class FakeBillingSdkClient : BillingSdkClient {
        var configureCalls = 0
        var lastConfiguredKey: String? = null
        var customerInfoCallback: ((Boolean) -> Unit)? = null
        var offeringsResult: SdkResult<Offerings?> = SdkResult.Success(null)
        var refreshResult: SdkResult<Boolean> = SdkResult.Success(false)
        var restoreResult: SdkResult<Boolean> = SdkResult.Success(false)

        override val isConfigured: Boolean get() = configureCalls > 0

        override fun configure(apiKey: String, onCustomerInfoUpdated: (Boolean) -> Unit): Boolean {
            configureCalls++
            lastConfiguredKey = apiKey
            customerInfoCallback = onCustomerInfoUpdated
            return true
        }

        override fun fetchOfferings(onComplete: (SdkResult<Offerings?>) -> Unit) = onComplete(offeringsResult)
        override fun refreshCustomerInfo(onComplete: (SdkResult<Boolean>) -> Unit) = onComplete(refreshResult)
        override fun purchase(activity: Activity, packageToPurchase: Package, onComplete: (SdkPurchaseOutcome) -> Unit) = Unit
        override fun restorePurchases(onComplete: (SdkResult<Boolean>) -> Unit) = onComplete(restoreResult)
    }

    @Test
    fun `configureIfReady never runs before Direct Boot unlock`() {
        val sdk = FakeBillingSdkClient()
        val store = FakeSubscriptionStore()
        val repo = BillingRepository(
            sdkClient = sdk,
            store = store,
            isUserUnlockedProbe = { false },
            apiKeyProvider = { "goog_test_key" },
            isDebugBuild = true,
            ioDispatcher = UnconfinedTestDispatcher(),
            logInfo = {}
        )

        repo.configureIfReady()

        assertEquals(0, sdk.configureCalls)
    }

    @Test
    fun `configureIfReady skips safely when API key is empty`() {
        val sdk = FakeBillingSdkClient()
        val store = FakeSubscriptionStore()
        val repo = BillingRepository(
            sdkClient = sdk,
            store = store,
            isUserUnlockedProbe = { true },
            apiKeyProvider = { "   " },
            isDebugBuild = true,
            ioDispatcher = UnconfinedTestDispatcher(),
            logInfo = {}
        )

        repo.configureIfReady()

        assertEquals(0, sdk.configureCalls)
        assertNull(repo.state.value.error)
    }

    @Test
    fun `cached Pro entitlement loads offline at startup and survives restart`() = runTest {
        val store = FakeSubscriptionStore(initialPro = true)
        val sdk = FakeBillingSdkClient()
        val repo = BillingRepository(
            sdkClient = sdk,
            store = store,
            isUserUnlockedProbe = { false },
            apiKeyProvider = { "" },
            isDebugBuild = false,
            ioDispatcher = UnconfinedTestDispatcher(testScheduler),
            logInfo = {}
        )

        assertTrue(repo.state.value.isPro)
    }

    @Test
    fun `restorePurchases activates Pro and persists to DE cache store`() = runTest {
        val sdk = FakeBillingSdkClient().apply { restoreResult = SdkResult.Success(true) }
        val store = FakeSubscriptionStore(initialPro = false)
        val repo = BillingRepository(
            sdkClient = sdk,
            store = store,
            isUserUnlockedProbe = { true },
            apiKeyProvider = { "goog_test_key" },
            isDebugBuild = false,
            ioDispatcher = UnconfinedTestDispatcher(testScheduler),
            logInfo = {}
        )

        repo.restorePurchases()

        assertTrue(repo.state.value.isPro)
        assertTrue(store.persistedDePro)
        assertFalse(repo.state.value.isLoading)
        assertNull(repo.state.value.error)
    }

    @Test
    fun `restorePurchases with no active subscription reports clear message`() = runTest {
        val sdk = FakeBillingSdkClient().apply { restoreResult = SdkResult.Success(false) }
        val store = FakeSubscriptionStore(initialPro = false)
        val repo = BillingRepository(
            sdkClient = sdk,
            store = store,
            isUserUnlockedProbe = { true },
            apiKeyProvider = { "goog_test_key" },
            isDebugBuild = false,
            ioDispatcher = UnconfinedTestDispatcher(testScheduler),
            logInfo = {}
        )

        repo.restorePurchases()

        assertFalse(repo.state.value.isPro)
        assertNotNull(repo.state.value.error)
    }

    @Test
    fun `debugProOverride toggles Pro in debug builds and persists across restart, ignored in release`() = runTest {
        val sdk = FakeBillingSdkClient()
        val store = FakeSubscriptionStore(initialPro = false)
        val debugRepo = BillingRepository(
            sdkClient = sdk,
            store = store,
            isUserUnlockedProbe = { true },
            apiKeyProvider = { "" },
            isDebugBuild = true,
            ioDispatcher = UnconfinedTestDispatcher(testScheduler),
            logInfo = {}
        )

        debugRepo.setDebugProOverride(true)
        assertTrue(debugRepo.state.value.isPro)
        assertEquals(true, store.persistedDebugOverride)

        // Simulate app restart reading persisted debug override from store
        val restartedRepo = BillingRepository(
            sdkClient = sdk,
            store = store,
            isUserUnlockedProbe = { true },
            apiKeyProvider = { "" },
            isDebugBuild = true,
            ioDispatcher = UnconfinedTestDispatcher(testScheduler),
            logInfo = {}
        )
        assertTrue(restartedRepo.state.value.isPro)

        restartedRepo.setDebugProOverride(false)
        assertFalse(restartedRepo.state.value.isPro)

        // Release build ignores debug override even if store held one
        val releaseRepo = BillingRepository(
            sdkClient = sdk,
            store = FakeSubscriptionStore(initialPro = false, initialDebugOverride = true),
            isUserUnlockedProbe = { true },
            apiKeyProvider = { "" },
            isDebugBuild = false,
            ioDispatcher = UnconfinedTestDispatcher(testScheduler),
            logInfo = {}
        )
        releaseRepo.setDebugProOverride(true)
        assertFalse(releaseRepo.state.value.isPro)
    }
}
