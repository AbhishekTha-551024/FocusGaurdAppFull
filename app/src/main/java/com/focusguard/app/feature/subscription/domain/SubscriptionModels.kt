package com.focusguard.app.feature.subscription.domain

/**
 * Billing cadence selectable on the Paywall.
 * Pure Kotlin — zero Android or RevenueCat SDK dependencies.
 */
enum class SubscriptionPlan {
    YEARLY,
    MONTHLY
}

/**
 * UI-ready plan details derived from RevenueCat [com.revenuecat.purchases.Offerings]
 * (or offline fallback copy when offerings are unavailable).
 */
data class PlanOption(
    val plan: SubscriptionPlan,
    val title: String,
    val priceLabel: String,
    val periodLabel: String,
    val badgeLabel: String? = null,
    val freeTrialLabel: String? = null,
    val packageIdentifier: String? = null
)
