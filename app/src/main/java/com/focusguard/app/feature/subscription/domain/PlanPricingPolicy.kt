package com.focusguard.app.feature.subscription.domain

private const val MONTHS_PER_YEAR = 12
private const val PERCENT = 100

/**
 * Pure pricing math for the paywall. Every number comes from Play `ProductDetails`;
 * this object only derives per-month equivalents, discount percentages and free-trial periods.
 */
object PlanPricingPolicy {

    private val isoPeriodRegex = Regex("^P(\\d+)([DWMY])$")

    fun parsePeriod(iso: String): IsoPeriod? {
        val match = isoPeriodRegex.matchEntire(iso.trim()) ?: return null
        val count = match.groupValues[1].toIntOrNull()?.takeIf { it > 0 } ?: return null
        val unit = when (match.groupValues[2]) {
            "D" -> PeriodUnit.DAY
            "W" -> PeriodUnit.WEEK
            "M" -> PeriodUnit.MONTH
            else -> PeriodUnit.YEAR
        }
        return IsoPeriod(count, unit)
    }

    /** Whole months covered by a recurring billing period; null for day/week periods. */
    fun monthsIn(period: IsoPeriod): Int? = when (period.unit) {
        PeriodUnit.MONTH -> period.count
        PeriodUnit.YEAR -> period.count * MONTHS_PER_YEAR
        PeriodUnit.DAY, PeriodUnit.WEEK -> null
    }

    fun isFreeTrialPhase(phase: PricingPhaseInfo): Boolean = phase.priceAmountMicros == 0L

    /** The paid recurring phase is the last phase with a non-zero price. */
    fun recurringPhase(offer: OfferInfo): PricingPhaseInfo? =
        offer.pricingPhases.lastOrNull { it.priceAmountMicros > 0L }

    /** The free-trial period, when the offer begins with a 0-price phase. */
    fun freeTrialOf(offer: OfferInfo): IsoPeriod? =
        offer.pricingPhases.firstOrNull()?.takeIf(::isFreeTrialPhase)?.let { parsePeriod(it.billingPeriod) }

    /**
     * Picks the offer to buy: a usable token is mandatory; a free-trial offer wins, then the
     * base plan (`offerId == null`), then the first remaining offer.
     */
    fun selectOffer(product: PlayProduct): OfferInfo? {
        val usable = product.offers.filter { it.offerToken.isNotBlank() && recurringPhase(it) != null }
        return usable.firstOrNull { freeTrialOf(it) != null }
            ?: usable.firstOrNull { it.offerId == null }
            ?: usable.firstOrNull()
    }

    /** Builds plan options in display order (Yearly, Quarterly, Monthly). Products without a valid offer are skipped. */
    fun buildPlans(products: List<PlayProduct>): List<PlanOption> {
        val base = SubscriptionPlan.entries.mapNotNull { plan ->
            products.firstOrNull { it.productId == plan.productId }?.let { toPlanOption(plan, it) }
        }
        val monthly = base.firstOrNull { it.plan == SubscriptionPlan.MONTHLY }
        return base.map { option ->
            if (option.plan == SubscriptionPlan.MONTHLY || monthly == null) option
            else option.copy(savePercent = savePercent(option, monthly))
        }
    }

    /** Whole-number saving versus the monthly plan, or null when not comparable or not cheaper. */
    fun savePercent(option: PlanOption, monthly: PlanOption): Int? {
        if (option.priceCurrencyCode != monthly.priceCurrencyCode || monthly.perMonthMicros <= 0L) return null
        val saved = (monthly.perMonthMicros - option.perMonthMicros) * PERCENT / monthly.perMonthMicros
        return saved.toInt().takeIf { it > 0 }
    }

    private fun toPlanOption(plan: SubscriptionPlan, product: PlayProduct): PlanOption? {
        val offer = selectOffer(product) ?: return null
        val recurring = recurringPhase(offer) ?: return null
        val months = parsePeriod(recurring.billingPeriod)?.let(::monthsIn) ?: return null
        return PlanOption(
            plan = plan,
            offerToken = offer.offerToken,
            formattedPrice = recurring.formattedPrice,
            priceAmountMicros = recurring.priceAmountMicros,
            priceCurrencyCode = recurring.priceCurrencyCode,
            billingMonths = months,
            perMonthMicros = recurring.priceAmountMicros / months,
            freeTrial = freeTrialOf(offer),
            savePercent = null
        )
    }
}
