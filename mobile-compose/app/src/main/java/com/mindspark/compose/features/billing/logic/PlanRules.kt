package com.mindspark.compose.features.billing.logic

import com.mindspark.compose.features.billing.model.Plan
import com.mindspark.compose.features.billing.model.SubscriptionMeResponse

enum class PlanAction {
    Current,
    Included,
    Subscribe,
    Upgrade
}

object PlanRules {

    val FREE_FALLBACK = SubscriptionMeResponse(
        planCode = "FREE",
        status = "ACTIVE",
        maxRooms = 3,
        maxParticipants = 5,
        maxAiCallsPerDay = 10
    )

    fun isCurrentPlan(sub: SubscriptionMeResponse, plan: Plan): Boolean {
        return sub.planCode == plan.code && sub.status == "ACTIVE"
    }

    fun canTakeAction(sub: SubscriptionMeResponse, plan: Plan): Boolean {
        if (isCurrentPlan(sub, plan)) return false
        return when (sub.planCode) {
            "FREE" -> plan.code != "FREE"
            "PREMIUM" -> plan.code == "TEAM"
            "TEAM" -> false
            else -> false
        }
    }

    fun buttonText(sub: SubscriptionMeResponse, plan: Plan): String {
        if (isCurrentPlan(sub, plan)) return "Current Plan"
        return when (sub.planCode) {
            "FREE" -> if (plan.code != "FREE") "Subscribe" else "Unavailable"
            "PREMIUM" -> if (plan.code == "TEAM") "Upgrade to Team" else "Unavailable"
            else -> "Unavailable"
        }
    }

    fun buttonFor(planCode: String, sub: SubscriptionMeResponse): PlanAction {
        if (sub.planCode == planCode && sub.status == "ACTIVE") return PlanAction.Current
        return when (sub.planCode) {
            "FREE" -> if (planCode != "FREE") PlanAction.Subscribe else PlanAction.Included
            "PREMIUM" -> if (planCode == "TEAM") PlanAction.Upgrade else PlanAction.Included
            else -> PlanAction.Subscribe
        }
    }

    fun priceLabel(plan: Plan): String {
        return "$${plan.priceCents / 100} / month"
    }
}
