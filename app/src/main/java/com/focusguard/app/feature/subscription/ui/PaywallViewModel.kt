package com.focusguard.app.feature.subscription.ui

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.focusguard.app.BuildConfig
import com.focusguard.app.feature.subscription.data.BillingRepository
import com.focusguard.app.feature.subscription.data.SubscriptionState
import com.focusguard.app.feature.subscription.domain.PlanOption
import com.focusguard.app.feature.subscription.domain.SubscriptionPlan
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/**
 * Single immutable UI state for [PaywallScreen].
 */
data class PaywallUiState(
    val isPro: Boolean = false,
    val selectedPlan: SubscriptionPlan = SubscriptionPlan.YEARLY,
    val plans: List<PlanOption> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val debugProOverride: Boolean? = null,
    val isDebugBuild: Boolean = false
) {
    val selectedPlanOption: PlanOption?
        get() = plans.firstOrNull { it.plan == selectedPlan }

    val hasSelectedFreeTrial: Boolean
        get() = !selectedPlanOption?.freeTrialLabel.isNullOrBlank()
}

@HiltViewModel
class PaywallViewModel internal constructor(
    private val billingRepository: BillingRepository,
    private val apiKeyPresent: Boolean,
    private val isDebugBuild: Boolean
) : ViewModel() {

    @Inject
    constructor(billingRepository: BillingRepository) : this(
        billingRepository = billingRepository,
        apiKeyPresent = BuildConfig.REVENUECAT_API_KEY.isNotBlank(),
        isDebugBuild = BuildConfig.DEBUG
    )

    private val _selectedPlan = MutableStateFlow(SubscriptionPlan.YEARLY)
    private val _localError = MutableStateFlow<String?>(null)

    val uiState: StateFlow<PaywallUiState> = combine(
        billingRepository.state,
        _selectedPlan,
        _localError
    ) { subState: SubscriptionState, selectedPlan: SubscriptionPlan, localErr: String? ->
        PaywallUiState(
            isPro = subState.isPro,
            selectedPlan = selectedPlan,
            plans = billingRepository.buildPlanOptions(),
            isLoading = subState.isLoading,
            errorMessage = localErr ?: subState.error,
            debugProOverride = subState.debugProOverride,
            isDebugBuild = isDebugBuild
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PaywallUiState(
            isPro = billingRepository.state.value.isPro,
            selectedPlan = SubscriptionPlan.YEARLY,
            plans = billingRepository.buildPlanOptions(),
            isLoading = billingRepository.state.value.isLoading,
            errorMessage = billingRepository.state.value.error,
            debugProOverride = billingRepository.state.value.debugProOverride,
            isDebugBuild = isDebugBuild
        )
    )

    fun selectPlan(plan: SubscriptionPlan) {
        _localError.value = null
        billingRepository.clearError()
        _selectedPlan.value = plan
    }

    fun purchaseSelectedPlan(activity: Activity?) {
        _localError.value = null
        billingRepository.clearError()
        val pkg = billingRepository.packageFor(_selectedPlan.value)
        if (pkg == null) {
            if (!apiKeyPresent) {
                _localError.value =
                    "Play Billing is not configured yet (add revenuecat.api.key in local.properties)."
            } else {
                billingRepository.refreshOfferings()
                _localError.value =
                    "Loading Google Play subscription plans. Please check your connection and try again."
            }
            return
        }
        if (activity == null) {
            _localError.value = "Unable to launch Google Play Billing from this screen."
            return
        }
        billingRepository.purchase(activity, pkg)
    }

    fun restorePurchases() {
        _localError.value = null
        billingRepository.clearError()
        billingRepository.restorePurchases()
    }

    fun dismissError() {
        _localError.value = null
        billingRepository.clearError()
    }

    fun setDebugProOverride(override: Boolean?) {
        _localError.value = null
        billingRepository.setDebugProOverride(override)
    }
}
