package com.mindspark.compose.features.billing.data

import com.mindspark.compose.core.config.EnvConfig
import com.mindspark.compose.features.billing.model.BillingRecord
import com.mindspark.compose.features.billing.model.CheckoutConfirmRequest
import com.mindspark.compose.features.billing.model.CheckoutConfirmResponse
import com.mindspark.compose.features.billing.model.CheckoutRequest
import com.mindspark.compose.features.billing.model.CheckoutResponse
import com.mindspark.compose.features.billing.model.PaymentConfigResponse
import com.mindspark.compose.features.billing.model.Plan
import com.mindspark.compose.features.billing.model.RoomUsageResponse
import com.mindspark.compose.features.billing.model.SubscribeRequest
import com.mindspark.compose.features.billing.model.SubscriptionMeResponse
import com.mindspark.compose.features.billing.model.UpgradeRequest
import retrofit2.Response

class BillingRepository(
    private val api: BillingApi,
    private val env: EnvConfig
) {
    suspend fun plans(): List<Plan> = api.plans()

    suspend fun subscriptionMe(): SubscriptionMeResponse = api.subscriptionMe()

    suspend fun roomUsage(): RoomUsageResponse = api.roomUsage()

    suspend fun history(): List<BillingRecord> = api.history()

    suspend fun paymentConfig(): PaymentConfigResponse = api.paymentConfig()

    suspend fun startCheckout(planCode: String): CheckoutResponse =
        api.startCheckout(CheckoutRequest(planCode = planCode, returnOrigin = env.webOrigin))

    suspend fun confirmCheckout(checkoutId: String): Response<CheckoutConfirmResponse> =
        api.confirmCheckout(CheckoutConfirmRequest(checkoutId = checkoutId))

    suspend fun subscribe(planCode: String, label: String? = null): SubscriptionMeResponse =
        api.subscribe(SubscribeRequest(planCode = planCode, paymentMethodLabel = label))

    suspend fun upgrade(target: String, label: String? = null): SubscriptionMeResponse =
        api.upgrade(UpgradeRequest(targetPlanCode = target, paymentMethodLabel = label))

    suspend fun cancel(): SubscriptionMeResponse = api.cancel()
}
