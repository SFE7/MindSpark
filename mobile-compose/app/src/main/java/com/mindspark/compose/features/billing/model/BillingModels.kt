package com.mindspark.compose.features.billing.model

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNames

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class Plan(
    val code: String = "FREE",
    val name: String = "Free",
    val priceCents: Int = 0,
    @SerialName("maxActiveRooms")
    @JsonNames("maxRooms")
    val maxRooms: Int = 3,
    @SerialName("maxParticipantsPerRoom")
    @JsonNames("maxParticipants")
    val maxParticipants: Int = 5,
    @SerialName("aiDailyLimit")
    @JsonNames("maxAiCallsPerDay")
    val maxAiCallsPerDay: Int = 10,
    val features: List<String> = emptyList(),
    val description: String = "",
    val id: String = ""
) {
    val maxActiveRooms: Int get() = maxRooms
    val maxParticipantsPerRoom: Int get() = maxParticipants
    val aiDailyLimit: Int get() = maxAiCallsPerDay
}

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class SubscriptionMeResponse(
    val planCode: String = "FREE",
    val status: String = "ACTIVE",
    @SerialName("maxActiveRooms")
    @JsonNames("maxRooms")
    val maxRooms: Int = 3,
    @SerialName("maxParticipantsPerRoom")
    @JsonNames("maxParticipants")
    val maxParticipants: Int = 5,
    @SerialName("aiDailyLimit")
    @JsonNames("maxAiCallsPerDay")
    val maxAiCallsPerDay: Int = 10,
    val currentPeriodEnd: String? = null,
    val cancelAtPeriodEnd: Boolean = false,
    val planName: String = planCode
) {
    val maxActiveRooms: Int get() = maxRooms
    val maxParticipantsPerRoom: Int get() = maxParticipants
    val aiDailyLimit: Int get() = maxAiCallsPerDay
}

@Serializable
data class BillingRecord(
    val id: String = "",
    val planCode: String = "",
    val amountCents: Int = 0,
    val currency: String = "USD",
    val status: String = "",
    val paymentMethodLabel: String? = null,
    val createdAt: String = "",
    val invoiceNumber: String = id,
    val eventType: String = "INVOICE_PAID"
)

@Serializable
data class RoomUsageResponse(
    val activeRoomsCount: Int = 0
)

@Serializable
data class PaymentConfigResponse(
    val mode: String = "SIMULATED",
    val provider: String = "SIMULATED",
    val availablePlans: List<String> = emptyList()
)

@Serializable
data class CheckoutRequest(
    val planCode: String,
    val returnOrigin: String
)

@Serializable
data class CheckoutResponse(
    val checkoutId: String = "",
    val checkoutUrl: String? = null
)

@Serializable
data class CheckoutConfirmRequest(
    val checkoutId: String
)

@Serializable
data class CheckoutConfirmResponse(
    val status: String = "",
    val alreadyProcessed: Boolean = false,
    val retryAfterMs: Long? = null
)

@Serializable
data class SubscribeRequest(
    val planCode: String,
    val paymentMethodLabel: String? = null
)

@Serializable
data class UpgradeRequest(
    val targetPlanCode: String,
    val paymentMethodLabel: String? = null
)
