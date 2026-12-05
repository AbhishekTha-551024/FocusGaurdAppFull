package com.focusguard.app.feature.subscription.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlanPricingPolicyTest {

    private fun phase(micros: Long, period: String, currency: String = "INR") =
        PricingPhaseInfo(micros, "p$micros", currency, period)

    private fun product(plan: SubscriptionPlan, vararg offers: OfferInfo) = PlayProduct(plan.productId, offers.toList())

    @Test
    fun `parses ISO billing periods`() {
        assertEquals(IsoPeriod(1, PeriodUnit.MONTH), PlanPricingPolicy.parsePeriod("P1M"))
        assertEquals(IsoPeriod(3, PeriodUnit.MONTH), PlanPricingPolicy.parsePeriod("P3M"))
        assertEquals(IsoPeriod(1, PeriodUnit.YEAR), PlanPricingPolicy.parsePeriod("P1Y"))
        assertEquals(IsoPeriod(3, PeriodUnit.DAY), PlanPricingPolicy.parsePeriod("P3D"))
        assertNull(PlanPricingPolicy.parsePeriod("1M"))
        assertNull(PlanPricingPolicy.parsePeriod("P0M"))
    }

    @Test
    fun `months per recurring period`() {
        assertEquals(1, PlanPricingPolicy.monthsIn(IsoPeriod(1, PeriodUnit.MONTH)))
        assertEquals(3, PlanPricingPolicy.monthsIn(IsoPeriod(3, PeriodUnit.MONTH)))
        assertEquals(12, PlanPricingPolicy.monthsIn(IsoPeriod(1, PeriodUnit.YEAR)))
        assertNull(PlanPricingPolicy.monthsIn(IsoPeriod(1, PeriodUnit.WEEK)))
    }

    @Test
    fun `free trial offer is preferred and its zero-price phase is detected`() {
        val base = OfferInfo("base", null, listOf(phase(1_360_000_000, "P1Y")))
        val trial = OfferInfo("trial", "t3", listOf(phase(0, "P3D"), phase(1_360_000_000, "P1Y")))
        val selected = PlanPricingPolicy.selectOffer(product(SubscriptionPlan.YEARLY, base, trial))!!

        assertEquals("trial", selected.offerToken)
        assertEquals(IsoPeriod(3, PeriodUnit.DAY), PlanPricingPolicy.freeTrialOf(selected))
    }

    @Test
    fun `base plan is chosen when no trial exists and blank tokens are rejected`() {
        val blank = OfferInfo("", "promo", listOf(phase(1_000_000_000, "P1Y")))
        val base = OfferInfo("base", null, listOf(phase(1_360_000_000, "P1Y")))

        assertEquals("base", PlanPricingPolicy.selectOffer(product(SubscriptionPlan.YEARLY, blank, base))!!.offerToken)
        assertNull(PlanPricingPolicy.selectOffer(product(SubscriptionPlan.YEARLY, blank)))
    }

    @Test
    fun `builds plans with per-month prices and save percent versus monthly`() {
        val plans = PlanPricingPolicy.buildPlans(
            listOf(
                product(SubscriptionPlan.MONTHLY, OfferInfo("m", null, listOf(phase(160_000_000, "P1M")))),
                product(SubscriptionPlan.QUARTERLY, OfferInfo("q", null, listOf(phase(370_000_000, "P3M")))),
                product(SubscriptionPlan.YEARLY, OfferInfo("y", null, listOf(phase(1_360_000_000, "P1Y"))))
            )
        )
        val byPlan = plans.associateBy { it.plan }

        assertEquals(listOf(SubscriptionPlan.YEARLY, SubscriptionPlan.QUARTERLY, SubscriptionPlan.MONTHLY), plans.map { it.plan })
        assertEquals(113_333_333L, byPlan.getValue(SubscriptionPlan.YEARLY).perMonthMicros)
        assertEquals(29, byPlan.getValue(SubscriptionPlan.YEARLY).savePercent)
        assertEquals(22, byPlan.getValue(SubscriptionPlan.QUARTERLY).savePercent)
        assertNull(byPlan.getValue(SubscriptionPlan.MONTHLY).savePercent)
        assertNull(byPlan.getValue(SubscriptionPlan.MONTHLY).freeTrial)
    }

    @Test
    fun `missing products or offers produce no plan instead of a fake one`() {
        val plans = PlanPricingPolicy.buildPlans(
            listOf(product(SubscriptionPlan.YEARLY, OfferInfo("", null, listOf(phase(1_360_000_000, "P1Y")))))
        )
        assertTrue(plans.isEmpty())
    }

    @Test
    fun `no save percent across different currencies`() {
        val plans = PlanPricingPolicy.buildPlans(
            listOf(
                product(SubscriptionPlan.MONTHLY, OfferInfo("m", null, listOf(phase(5_000_000, "P1M", "USD")))),
                product(SubscriptionPlan.YEARLY, OfferInfo("y", null, listOf(phase(1_360_000_000, "P1Y", "INR"))))
            )
        )
        assertNull(plans.first { it.plan == SubscriptionPlan.YEARLY }.savePercent)
    }
}
