package com.focusguard.app.feature.subscription.ui

import android.app.Activity
import com.focusguard.app.core.datastore.SubscriptionStore
import com.focusguard.app.feature.subscription.data.BillingRepository
import com.focusguard.app.feature.subscription.data.BillingSdkClient
import com.focusguard.app.feature.subscription.data.SdkPurchaseOutcome
import com.focusguard.app.feature.subscription.data.SdkResult
import com.focusguard.app.feature.subscription.domain.SubscriptionPlan
import com.revenuecat.purchases.Offerings
import com.revenuecat.purchases.Package
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PaywallViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(
        apiKeyPresent: Boolean = false,
        restoreResult: SdkResult<Boolean> = SdkResult.Success(false)
    ): PaywallViewModel {
        val store = object : SubscriptionStore {
            private val flow = MutableStateFlow(false)
            override val isProActiveFlow: Flow<Boolean> = flow
            override val syncIsProActive: Boolean = false
            override val syncDebugOverride: Boolean? = null
            override suspend fun setProActive(active: Boolean) { flow.value = active }
            override suspend fun setDebugOverride(override: Boolean?) = Unit
        }
        val sdk = object : BillingSdkClient {
            override val isConfigured: Boolean = apiKeyPresent
            override fun configure(apiKey: String, onCustomerInfoUpdated: (Boolean) -> Unit): Boolean = true
            override fun fetchOfferings(onComplete: (SdkResult<Offerings?>) -> Unit) = onComplete(SdkResult.Success(null))
            override fun refreshCustomerInfo(onComplete: (SdkResult<Boolean>) -> Unit) = onComplete(SdkResult.Success(false))
            override fun purchase(activity: Activity, packageToPurchase: Package, onComplete: (SdkPurchaseOutcome) -> Unit) = Unit
            override fun restorePurchases(onComplete: (SdkResult<Boolean>) -> Unit) = onComplete(restoreResult)
        }
        val repo = BillingRepository(
            sdkClient = sdk,
            store = store,
            isUserUnlockedProbe = { true },
            apiKeyProvider = { if (apiKeyPresent) "goog_test" else "" },
            isDebugBuild = true,
            ioDispatcher = testDispatcher,
            logInfo = {}
        )
        return PaywallViewModel(repo, apiKeyPresent = apiKeyPresent, isDebugBuild = true)
    }

    @Test
    fun `initial state selects Yearly plan with free trial badge and Monthly fallback`() = runTest {
        val vm = createViewModel()
        val collector = launch(testDispatcher) { vm.uiState.collect() }

        val state = vm.uiState.value
        assertEquals(SubscriptionPlan.YEARLY, state.selectedPlan)
        assertEquals(2, state.plans.size)
        assertTrue(state.hasSelectedFreeTrial)
        assertFalse(state.isPro)

        vm.selectPlan(SubscriptionPlan.MONTHLY)
        assertEquals(SubscriptionPlan.MONTHLY, vm.uiState.value.selectedPlan)
        assertFalse(vm.uiState.value.hasSelectedFreeTrial)
        collector.cancel()
    }

    @Test
    fun `purchase without configured billing key surfaces clear error and dismisses cleanly`() = runTest {
        val vm = createViewModel(apiKeyPresent = false)
        val collector = launch(testDispatcher) { vm.uiState.collect() }

        vm.purchaseSelectedPlan(null)
        assertNotNull(vm.uiState.value.errorMessage)

        vm.dismissError()
        assertNull(vm.uiState.value.errorMessage)
        collector.cancel()
    }

    @Test
    fun `restorePurchases and debug toggle update PaywallUiState isPro`() = runTest {
        val vm = createViewModel(restoreResult = SdkResult.Success(true))
        val collector = launch(testDispatcher) { vm.uiState.collect() }

        vm.restorePurchases()
        assertTrue(vm.uiState.value.isPro)

        vm.setDebugProOverride(false)
        assertFalse(vm.uiState.value.isPro)

        vm.setDebugProOverride(true)
        assertTrue(vm.uiState.value.isPro)
        collector.cancel()
    }
}
