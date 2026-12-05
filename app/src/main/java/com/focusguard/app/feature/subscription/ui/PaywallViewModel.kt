package com.focusguard.app.feature.subscription.ui

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.focusguard.app.feature.subscription.data.BillingError
import com.focusguard.app.feature.subscription.data.BillingRepository
import com.focusguard.app.feature.subscription.data.PlansStatus
import com.focusguard.app.feature.subscription.data.SubscriptionState
import com.focusguard.app.feature.subscription.domain.PlanOption
import com.focusguard.app.feature.subscription.domain.PurchaseStatus
import com.focusguard.app.feature.subscription.domain.SubscriptionPlan
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** Single immutable UI state for the Pro checkout ([PaywallScreen]). */
data class PaywallUiState(
    val isPro: Boolean = false,
    val plans: List<PlanOption> = emptyList(),
    val plansStatus: PlansStatus = PlansStatus.IDLE,
    val selectedPlan: SubscriptionPlan? = null,
    val purchaseStatus: PurchaseStatus = PurchaseStatus.IDLE,
    val error: BillingError? = null
) {
    val selectedOption: PlanOption?
        get() = plans.firstOrNull { it.plan == selectedPlan }

    /** A purchase may only start from a live Play offer with a non-blank offerToken. */
    val canPurchase: Boolean
        get() = !isPro && purchaseStatus == PurchaseStatus.IDLE && selectedOption?.offerToken?.isNotBlank() == true

    val isLoadingPlans: Boolean
        get() = plans.isEmpty() && (plansStatus == PlansStatus.LOADING || plansStatus == PlansStatus.IDLE)

    val showPlansError: Boolean
        get() = plans.isEmpty() && plansStatus == PlansStatus.ERROR
}

@HiltViewModel
class PaywallViewModel @Inject constructor(
    private val billingRepository: BillingRepository
) : ViewModel() {

    private val userSelection = MutableStateFlow<SubscriptionPlan?>(null)

    val uiState: StateFlow<PaywallUiState> = combine(billingRepository.state, userSelection) { sub, selection ->
        toUiState(sub, selection)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = toUiState(billingRepository.state.value, null)
    )

    /** Called when the checkout becomes visible: loads live Play plans if needed and re-checks purchases. */
    fun onCheckoutShown() {
        if (billingRepository.state.value.plansStatus != PlansStatus.READY) billingRepository.refreshProducts()
        billingRepository.refreshEntitlement(force = true)
    }

    fun selectPlan(plan: SubscriptionPlan) {
        billingRepository.clearError()
        userSelection.value = plan
    }

    fun purchaseSelectedPlan(activity: Activity?) {
        val state = uiState.value
        val option = state.selectedOption
        if (option == null || !state.canPurchase) {
            if (option == null) billingRepository.refreshProducts()
            return
        }
        billingRepository.purchase(activity, option.plan)
    }

    fun retry() {
        billingRepository.clearError()
        billingRepository.refreshProducts()
    }

    fun restorePurchases() {
        billingRepository.clearError()
        billingRepository.restorePurchases()
    }

    fun dismissError() = billingRepository.clearError()

    private fun toUiState(sub: SubscriptionState, selection: SubscriptionPlan?): PaywallUiState {
        val effective = selection?.takeIf { sel -> sub.plans.any { it.plan == sel } }
            ?: sub.plans.firstOrNull { it.plan == SubscriptionPlan.YEARLY }?.plan
            ?: sub.plans.firstOrNull()?.plan
        return PaywallUiState(
            isPro = sub.isPro,
            plans = sub.plans,
            plansStatus = sub.plansStatus,
            selectedPlan = effective,
            purchaseStatus = sub.purchaseStatus,
            error = sub.error
        )
    }
}
