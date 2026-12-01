package com.mindspark.compose.features.billing.ui

import com.mindspark.compose.features.billing.model.BillingRecord
import com.mindspark.compose.features.billing.model.PaymentConfigResponse
import com.mindspark.compose.features.billing.model.Plan
import com.mindspark.compose.features.billing.model.SubscriptionMeResponse

sealed interface BillingUiState {
    data object Loading : BillingUiState
    data class Ready(
        val plans: List<Plan>,
        val subscription: SubscriptionMeResponse,
        val activeRooms: Int,
        val history: List<BillingRecord>,
        val paymentConfig: PaymentConfigResponse,
        val notice: String? = null,
        val error: String? = null,
        val verifying: Boolean = false,
        val submitting: Boolean = false,
        val hasPendingCheckout: Boolean = false
    ) : BillingUiState
    data class Error(val message: String) : BillingUiState
}
