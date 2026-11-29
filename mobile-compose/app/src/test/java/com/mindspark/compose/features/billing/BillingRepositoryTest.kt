package com.mindspark.compose.features.billing

import com.mindspark.compose.core.config.EnvConfig
import com.mindspark.compose.features.billing.data.BillingApi
import com.mindspark.compose.features.billing.data.BillingRepository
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
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import retrofit2.Response

private class FakeBillingApi : BillingApi {
    var lastCheckoutRequest: CheckoutRequest? = null

    override suspend fun plans(): List<Plan> = emptyList()
    override suspend fun subscriptionMe(): SubscriptionMeResponse = SubscriptionMeResponse()
    override suspend fun roomUsage(): RoomUsageResponse = RoomUsageResponse(0)
    override suspend fun history(): List<BillingRecord> = emptyList()
    override suspend fun paymentConfig(): PaymentConfigResponse = PaymentConfigResponse()
    override suspend fun startCheckout(request: CheckoutRequest): CheckoutResponse {
        lastCheckoutRequest = request
        return CheckoutResponse(checkoutId = "c1", checkoutUrl = "https://polar.sh/c1")
    }
    override suspend fun confirmCheckout(request: CheckoutConfirmRequest): Response<CheckoutConfirmResponse> =
        Response.success(CheckoutConfirmResponse(status = "ACTIVATED"))
    override suspend fun subscribe(request: SubscribeRequest): SubscriptionMeResponse = SubscriptionMeResponse()
    override suspend fun upgrade(request: UpgradeRequest): SubscriptionMeResponse = SubscriptionMeResponse()
    override suspend fun cancel(): SubscriptionMeResponse = SubscriptionMeResponse()
}

class BillingRepositoryTest {

    @Test
    fun `startCheckout sends EnvConfig webOrigin as returnOrigin`() = runBlocking {
        val api = FakeBillingApi()
        val env = EnvConfig("192.168.1.20")
        val repo = BillingRepository(api, env)

        val res = repo.startCheckout("PRO")
        assertEquals("c1", res.checkoutId)
        assertEquals("PRO", api.lastCheckoutRequest?.planCode)
        assertEquals("http://192.168.1.20:4200", api.lastCheckoutRequest?.returnOrigin)
    }
}
