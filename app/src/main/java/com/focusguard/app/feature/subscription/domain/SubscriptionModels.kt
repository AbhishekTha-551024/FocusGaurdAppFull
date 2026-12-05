package com.focusguard.app.feature.subscription.domain

/**
 * FocusGuard Pro subscription products as configured in the Google Play Console.
 * Pure Kotlin — zero Android or Play Billing SDK dependencies.
 */
enum class SubscriptionPlan(val productId: String) {
    YEARLY("focusguard_yearly"),
    QUARTERLY("focusguard_quarterly"),
    MONTHLY("focusguard_monthly");

    companion object {
        val productIds: List<String> = entries.map { it.productId }
        fun fromProductId(productId: String): SubscriptionPlan? = entries.firstOrNull { it.productId == productId }
    }
}

/** One pricing phase of a Play subscription offer, copied verbatim from `ProductDetails.PricingPhase`. */
data class PricingPhaseInfo(
    val priceAmountMicros: Long,
    val formattedPrice: String,
    val priceCurrencyCode: String,
    val billingPeriod: String
)

/** One Play subscription offer (base plan or promotional offer) with its `offerToken`. */
data class OfferInfo(
    val offerToken: String,
    val offerId: String?,
    val pricingPhases: List<PricingPhaseInfo>
)

/** Plain snapshot of a Play `ProductDetails` (`ProductType.SUBS`). */
data class PlayProduct(
    val productId: String,
    val offers: List<OfferInfo>
)

enum class PeriodUnit { DAY, WEEK, MONTH, YEAR }

/** Parsed ISO-8601 billing period such as `P3D`, `P1M`, `P1Y`. */
data class IsoPeriod(val count: Int, val unit: PeriodUnit)

/**
 * UI-ready live plan built ONLY from Play data. There are no fallback values: if Play did not return
 * a product with a usable `offerToken`, no [PlanOption] exists for it.
 */
data class PlanOption(
    val plan: SubscriptionPlan,
    val offerToken: String,
    val formattedPrice: String,
    val priceAmountMicros: Long,
    val priceCurrencyCode: String,
    val billingMonths: Int,
    val perMonthMicros: Long,
    val freeTrial: IsoPeriod?,
    val savePercent: Int?
)

/** Purchase lifecycle surfaced to the paywall. */
enum class PurchaseStatus { IDLE, PURCHASING, PENDING }
