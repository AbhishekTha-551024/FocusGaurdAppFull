package com.focusguard.app.feature.subscription.ui

import com.focusguard.app.feature.subscription.data.BillingError
import com.focusguard.app.feature.subscription.data.FakeBillingSdkClient
import com.focusguard.app.feature.subscription.data.FakeSubscriptionStore
import com.focusguard.app.feature.subscription.data.PurchaseRecordState
import com.focusguard.app.feature.subscription.data.PurchaseUpdate
import com.focusguard.app.feature.subscription.data.SdkResult
import com.focusguard.app.feature.subscription.data.liveCatalog
import com.focusguard.app.feature.subscription.data.newRepository
import com.focusguard.app.feature.subscription.data.purchase
import com.focusguard.app.feature.subscription.domain.PurchaseStatus
import com.focusguard.app.feature.subscription.domain.SubscriptionPlan
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PaywallViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.createViewModel(sdk: FakeBillingSdkClient): PaywallViewModel {
        val vm = PaywallViewModel(newRepository(sdk, FakeSubscriptionStore(), dispatcher))
        backgroundScope.launch { vm.uiState.collect {} }
        return vm
    }

    @Test
    fun `defaults to Yearly once live plans load`() = runTest(dispatcher) {
        val sdk = FakeBillingSdkClient().apply { productsResult = SdkResult.Success(liveCatalog()) }
        val vm = createViewModel(sdk)

        vm.onCheckoutShown()

        assertEquals(SubscriptionPlan.YEARLY, vm.uiState.value.selectedPlan)
        assertTrue(vm.uiState.value.canPurchase)
    }

    @Test
    fun `selecting a plan updates the selection`() = runTest(dispatcher) {
        val sdk = FakeBillingSdkClient().apply { productsResult = SdkResult.Success(liveCatalog()) }
        val vm = createViewModel(sdk)
        vm.onCheckoutShown()

        vm.selectPlan(SubscriptionPlan.MONTHLY)

        assertEquals(SubscriptionPlan.MONTHLY, vm.uiState.value.selectedPlan)
        assertEquals("tok-monthly", vm.uiState.value.selectedOption?.offerToken)
    }

    @Test
    fun `without Play offers purchase is blocked and an error with retry is shown`() = runTest(dispatcher) {
        val sdk = FakeBillingSdkClient().apply { productsResult = SdkResult.Error(BillingError.NETWORK) }
        val vm = createViewModel(sdk)
        vm.onCheckoutShown()

        vm.purchaseSelectedPlan(activity = null)

        assertFalse(vm.uiState.value.canPurchase)
        assertTrue(vm.uiState.value.showPlansError)
        assertTrue(vm.uiState.value.plans.isEmpty())
        assertEquals(0, sdk.launchCalls)
    }

    @Test
    fun `retry reloads plans after a failure`() = runTest(dispatcher) {
        val sdk = FakeBillingSdkClient().apply { productsResult = SdkResult.Error(BillingError.NETWORK) }
        val vm = createViewModel(sdk)
        vm.onCheckoutShown()

        sdk.productsResult = SdkResult.Success(liveCatalog())
        vm.retry()

        assertEquals(3, vm.uiState.value.plans.size)
        assertFalse(vm.uiState.value.showPlansError)
    }

    @Test
    fun `pending purchase is surfaced and blocks another purchase`() = runTest(dispatcher) {
        val sdk = FakeBillingSdkClient().apply { productsResult = SdkResult.Success(liveCatalog()) }
        val vm = createViewModel(sdk)
        vm.onCheckoutShown()

        sdk.listener!!.onPurchaseUpdate(
            PurchaseUpdate.Purchases(listOf(purchase("t1", PurchaseRecordState.PENDING, acknowledged = false)))
        )

        assertEquals(PurchaseStatus.PENDING, vm.uiState.value.purchaseStatus)
        assertFalse(vm.uiState.value.isPro)
        assertFalse(vm.uiState.value.canPurchase)
    }
}
