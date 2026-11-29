package com.mindspark.compose.features.billing.data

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
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST

interface BillingApi {
    @GET("api/plans")
    suspend fun plans(): List<Plan>

    @GET("api/subscriptions/me")
    suspend fun subscriptionMe(): SubscriptionMeResponse

    @GET("api/rooms/usage")
    suspend fun roomUsage(): RoomUsageResponse

    @GET("api/billing/history")
    suspend fun history(): List<BillingRecord>

    @GET("api/subscriptions/payment-config")
    suspend fun paymentConfig(): PaymentConfigResponse

    @POST("api/subscriptions/checkout")
    suspend fun startCheckout(@Body request: CheckoutRequest): CheckoutResponse

    @POST("api/subscriptions/checkout/confirm")
    suspend fun confirmCheckout(@Body request: CheckoutConfirmRequest): Response<CheckoutConfirmResponse>

    @POST("api/subscriptions/subscribe")
    suspend fun subscribe(@Body request: SubscribeRequest): SubscriptionMeResponse

    @POST("api/subscriptions/upgrade")
    suspend fun upgrade(@Body request: UpgradeRequest): SubscriptionMeResponse

    @POST("api/subscriptions/cancel")
    suspend fun cancel(): SubscriptionMeResponse
}
