package com.mindspark.compose.features.billing

import com.mindspark.compose.features.billing.logic.PlanAction
import com.mindspark.compose.features.billing.logic.PlanRules
import com.mindspark.compose.features.billing.model.Plan
import com.mindspark.compose.features.billing.model.SubscriptionMeResponse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlanRulesTest {

    private val freePlan = Plan(code = "FREE", name = "Free", priceCents = 0)
    private val proPlan = Plan(code = "PREMIUM", name = "Premium", priceCents = 1900)
    private val teamPlan = Plan(code = "TEAM", name = "Team", priceCents = 4900)

    @Test
    fun `FREE user sees Current Plan on FREE and Subscribe on PREMIUM and TEAM`() {
        val sub = SubscriptionMeResponse(planCode = "FREE", status = "ACTIVE")
        assertTrue(PlanRules.isCurrentPlan(sub, freePlan))
        assertFalse(PlanRules.canTakeAction(sub, freePlan))
        assertEquals("Current Plan", PlanRules.buttonText(sub, freePlan))

        assertTrue(PlanRules.canTakeAction(sub, proPlan))
        assertEquals("Subscribe", PlanRules.buttonText(sub, proPlan))

        assertTrue(PlanRules.canTakeAction(sub, teamPlan))
        assertEquals("Subscribe", PlanRules.buttonText(sub, teamPlan))
    }

    @Test
    fun `PREMIUM user sees Upgrade to Team on TEAM and Unavailable on FREE`() {
        val sub = SubscriptionMeResponse(planCode = "PREMIUM", status = "ACTIVE")
        assertFalse(PlanRules.canTakeAction(sub, freePlan))
        assertEquals("Unavailable", PlanRules.buttonText(sub, freePlan))

        assertTrue(PlanRules.isCurrentPlan(sub, proPlan))
        assertEquals("Current Plan", PlanRules.buttonText(sub, proPlan))

        assertTrue(PlanRules.canTakeAction(sub, teamPlan))
        assertEquals("Upgrade to Team", PlanRules.buttonText(sub, teamPlan))
    }

    @Test
    fun `TEAM user cannot take action on any plan`() {
        val sub = SubscriptionMeResponse(planCode = "TEAM", status = "ACTIVE")
        assertFalse(PlanRules.canTakeAction(sub, freePlan))
        assertFalse(PlanRules.canTakeAction(sub, proPlan))
        assertFalse(PlanRules.canTakeAction(sub, teamPlan))
        assertEquals("Current Plan", PlanRules.buttonText(sub, teamPlan))
        assertEquals("Unavailable", PlanRules.buttonText(sub, proPlan))
        assertEquals(PlanAction.Included, PlanRules.buttonFor("FREE", sub))
        assertEquals(PlanAction.Included, PlanRules.buttonFor("PREMIUM", sub))
        assertEquals(PlanAction.Current, PlanRules.buttonFor("TEAM", sub))
    }

    @Test
    fun `priceLabel formats dollars per month`() {
        assertEquals("$0 / month", PlanRules.priceLabel(freePlan))
        assertEquals("$19 / month", PlanRules.priceLabel(proPlan))
    }
}
