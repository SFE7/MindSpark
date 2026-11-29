package com.mindspark.compose.features.billing.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.testing.TestLifecycleOwner
import androidx.compose.runtime.CompositionLocalProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.mindspark.compose.features.billing.data.BillingApi
import com.mindspark.compose.features.billing.data.BillingRepository
import com.mindspark.compose.features.billing.data.PendingCheckoutStore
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
import com.mindspark.compose.ui.theme.MindSparkTheme
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

class BillingScreenTest {

    @get:Rule
    val rule = createComposeRule()

    private val freePlan = Plan(
        id = "p-free",
        code = "FREE",
        name = "Free",
        description = "For small brainstorms",
        priceCents = 0,
        maxActiveRooms = 3,
        maxParticipantsPerRoom = 5,
        aiDailyLimit = 10
    )
    private val proPlan = Plan(
        id = "p-pro",
        code = "PREMIUM",
        name = "Premium",
        description = "For growing teams",
        priceCents = 1900,
        maxActiveRooms = 20,
        maxParticipantsPerRoom = 25,
        aiDailyLimit = 100
    )
    private val teamPlan = Plan(
        id = "p-team",
        code = "TEAM",
        name = "Team",
        description = "For large organizations",
        priceCents = 4900,
        maxActiveRooms = 100,
        maxParticipantsPerRoom = 100,
        aiDailyLimit = 500
    )

    private val freeSub = SubscriptionMeResponse(
        planCode = "FREE",
        planName = "Free",
        status = "ACTIVE",
        maxActiveRooms = 3,
        maxParticipantsPerRoom = 5,
        aiDailyLimit = 10
    )

    @Test
    fun simulatedMode_showsUsageAndSubscribeOpensDialog() {
        val api = FakeBillingApi(
            plans = listOf(freePlan, proPlan, teamPlan),
            sub = freeSub,
            usage = RoomUsageResponse(activeRoomsCount = 1),
            config = PaymentConfigResponse(mode = "SIMULATED", provider = "SIMULATED")
        )
        val vm = BillingViewModel(
            repository = BillingRepository(api, "http://localhost:4200"),
            pendingStore = InMemoryPendingStore(),
            refreshToken = { true }
        )

        rule.setContent {
            MindSparkTheme {
                BillingScreen(viewModel = vm, onOpenBrowser = {})
            }
        }

        rule.onNodeWithText("1 / 3").assertIsDisplayed()
        rule.onNodeWithText("10 calls / day").assertIsDisplayed()
        rule.onNodeWithText("Current Plan").assertIsDisplayed()
        rule.onNodeWithText("Subscribe").assertIsDisplayed()

        rule.onNodeWithText("Subscribe").performClick()
        rule.onNodeWithText("Simulated Card •••• 4242").assertIsDisplayed()
        rule.onNodeWithText("Confirm").performClick()

        rule.waitForIdle()
        assertEquals(1, api.subscribeCalls)
    }

    @Test
    fun polarMode_invokesBrowserLauncherOnce() {
        val api = FakeBillingApi(
            plans = listOf(freePlan, proPlan),
            sub = freeSub,
            config = PaymentConfigResponse(mode = "POLAR_SANDBOX", provider = "POLAR")
        )
        val vm = BillingViewModel(
            repository = BillingRepository(api, "http://localhost:4200"),
            pendingStore = InMemoryPendingStore(),
            refreshToken = { true }
        )
        val openedUrls = mutableListOf<String>()

        rule.setContent {
            MindSparkTheme {
                BillingScreen(viewModel = vm, onOpenBrowser = { openedUrls.add(it) })
            }
        }

        rule.onNodeWithText("Subscribe").performClick()
        rule.waitForIdle()
        assertEquals(listOf("https://polar.sh/checkout/123"), openedUrls)
    }

    @Test
    fun resumeWithPendingId_verifiesOnceAndHandlesOpenWithoutErrorBanner() {
        val store = InMemoryPendingStore(initialId = "chk_1", initialTs = System.currentTimeMillis())
        val api = FakeBillingApi(
            plans = listOf(freePlan, proPlan),
            sub = freeSub,
            config = PaymentConfigResponse(mode = "POLAR_SANDBOX", provider = "POLAR"),
            confirmError = http409("PAYMENT_NOT_COMPLETED", "Payment not completed yet.", "open")
        )
        val vm = BillingViewModel(
            repository = BillingRepository(api, "http://localhost:4200"),
            pendingStore = store,
            refreshToken = { true }
        )
        val lifecycleOwner = TestLifecycleOwner(Lifecycle.State.STARTED)

        rule.setContent {
            MindSparkTheme {
                CompositionLocalProvider(LocalLifecycleOwner provides lifecycleOwner) {
                    BillingScreen(viewModel = vm, onOpenBrowser = {})
                }
            }
        }

        rule.runOnIdle {
            lifecycleOwner.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
            lifecycleOwner.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        }

        rule.waitForIdle()
        assertEquals(1, api.confirmCalls)
        rule.onNodeWithText("Payment not completed yet. Complete checkout in Polar or dismiss.").assertIsDisplayed()
        assertEquals("chk_1", store.load()?.checkoutId)
    }

    @Test
    fun resumeWithExpiredPendingId_clearsPendingStore() {
        val store = InMemoryPendingStore(initialId = "chk_exp", initialTs = System.currentTimeMillis())
        val api = FakeBillingApi(
            plans = listOf(freePlan, proPlan),
            sub = freeSub,
            config = PaymentConfigResponse(mode = "POLAR_SANDBOX", provider = "POLAR"),
            confirmError = http409("PAYMENT_NOT_COMPLETED", "Checkout expired.", "expired")
        )
        val vm = BillingViewModel(
            repository = BillingRepository(api, "http://localhost:4200"),
            pendingStore = store,
            refreshToken = { true }
        )
        val lifecycleOwner = TestLifecycleOwner(Lifecycle.State.STARTED)

        rule.setContent {
            MindSparkTheme {
                CompositionLocalProvider(LocalLifecycleOwner provides lifecycleOwner) {
                    BillingScreen(viewModel = vm, onOpenBrowser = {})
                }
            }
        }

        rule.runOnIdle {
            lifecycleOwner.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        }

        rule.waitForIdle()
        assertNull(store.load())
    }

    private fun http409(code: String, message: String, polarStatus: String): HttpException {
        val json = """{"error":"$code","message":"$message","polarStatus":"$polarStatus"}"""
        val body = json.toResponseBody("application/json".toMediaType())
        return HttpException(Response.error<CheckoutConfirmResponse>(409, body))
    }

    private class InMemoryPendingStore(
        initialId: String? = null,
        initialTs: Long = 0L
    ) : PendingCheckoutStore {
        private var data: PendingCheckoutStore.PendingCheckout? =
            if (initialId != null) PendingCheckoutStore.PendingCheckout(initialId, initialTs) else null

        override fun save(checkoutId: String, createdAtMs: Long) {
            data = PendingCheckoutStore.PendingCheckout(checkoutId, createdAtMs)
        }

        override fun load(): PendingCheckoutStore.PendingCheckout? = data

        override fun clear() {
            data = null
        }
    }

    private class FakeBillingApi(
        private val plans: List<Plan>,
        private var sub: SubscriptionMeResponse,
        private val usage: RoomUsageResponse = RoomUsageResponse(0),
        private val history: List<BillingRecord> = emptyList(),
        private val config: PaymentConfigResponse = PaymentConfigResponse(),
        private val confirmError: HttpException? = null
    ) : BillingApi {
        var subscribeCalls = 0
        var confirmCalls = 0

        override suspend fun plans(): List<Plan> = plans
        override suspend fun subscriptionMe(): SubscriptionMeResponse = sub
        override suspend fun roomUsage(): RoomUsageResponse = usage
        override suspend fun history(): List<BillingRecord> = history
        override suspend fun paymentConfig(): PaymentConfigResponse = config
        override suspend fun startCheckout(body: CheckoutRequest): CheckoutResponse =
            CheckoutResponse(checkoutId = "chk_123", checkoutUrl = "https://polar.sh/checkout/123")

        override suspend fun confirmCheckout(body: CheckoutConfirmRequest): Response<CheckoutConfirmResponse> {
            confirmCalls++
            if (confirmError != null) throw confirmError
            return Response.success(CheckoutConfirmResponse(status = "ACTIVATED", subscription = sub))
        }

        override suspend fun subscribe(body: SubscribeRequest): SubscriptionMeResponse {
            subscribeCalls++
            sub = sub.copy(planCode = body.planCode, planName = body.planCode)
            return sub
        }

        override suspend fun upgrade(body: UpgradeRequest): SubscriptionMeResponse = sub
        override suspend fun cancel(): SubscriptionMeResponse = sub
    }
}
