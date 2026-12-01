package com.mindspark.compose.features.billing

import com.mindspark.compose.core.config.EnvConfig
import com.mindspark.compose.features.billing.data.BillingApi
import com.mindspark.compose.features.billing.data.BillingRepository
import com.mindspark.compose.features.billing.data.PENDING_TTL_MILLIS
import com.mindspark.compose.features.billing.data.PendingCheckout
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
import com.mindspark.compose.features.billing.ui.BillingUiState
import com.mindspark.compose.features.billing.ui.BillingViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Response
import java.io.IOException

private class InMemoryPendingStore(private val clock: () -> Long) : PendingCheckoutStore {
    var stored: PendingCheckout? = null
    override fun read(): PendingCheckout? {
        val current = stored ?: return null
        if (clock() - current.createdAtMillis > PENDING_TTL_MILLIS) {
            stored = null
            return null
        }
        return current
    }
    override fun save(id: String, nowMillis: Long) {
        stored = PendingCheckout(id, nowMillis)
    }
    override fun clear() {
        stored = null
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class BillingViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun baseApi(
        plansBlock: suspend () -> List<Plan> = { listOf(Plan("FREE", "Free", 0), Plan("TEAM", "Team", 4900)) },
        confirmBlock: suspend (CheckoutConfirmRequest) -> Response<CheckoutConfirmResponse> = {
            Response.success(CheckoutConfirmResponse("ACTIVATED"))
        }
    ) = object : BillingApi {
        override suspend fun plans(): List<Plan> = plansBlock()
        override suspend fun subscriptionMe() = SubscriptionMeResponse(planCode = "FREE", status = "ACTIVE")
        override suspend fun roomUsage() = RoomUsageResponse(1)
        override suspend fun history() = emptyList<BillingRecord>()
        override suspend fun paymentConfig() = PaymentConfigResponse(mode = "POLAR_SANDBOX", provider = "POLAR")
        override suspend fun startCheckout(request: CheckoutRequest) =
            CheckoutResponse(checkoutId = "chk-1", checkoutUrl = "https://polar.sh/chk-1")
        override suspend fun confirmCheckout(request: CheckoutConfirmRequest) = confirmBlock(request)
        override suspend fun subscribe(request: SubscribeRequest) = SubscriptionMeResponse("PREMIUM", "ACTIVE")
        override suspend fun upgrade(request: UpgradeRequest) = SubscriptionMeResponse("TEAM", "ACTIVE")
        override suspend fun cancel() = SubscriptionMeResponse("FREE", "ACTIVE")
    }

    @Test
    fun `loadAll with plans failing still produces Ready with FREE fallback`() = runTest {
        val api = baseApi(plansBlock = { throw IOException("down") })
        val vm = BillingViewModel(
            repository = BillingRepository(api, EnvConfig("192.168.1.20")),
            pendingStore = InMemoryPendingStore { 1000L },
            refreshToken = { true },
            clock = { 1000L },
            ioDispatcher = dispatcher
        )
        advanceUntilIdle()
        val state = vm.uiState.value as BillingUiState.Ready
        assertEquals(emptyList<Plan>(), state.plans)
        assertEquals("FREE", state.subscription.planCode)
    }

    @Test
    fun `openCheckout in POLAR mode saves checkoutId and emits URL once`() = runTest {
        val store = InMemoryPendingStore { 1000L }
        val vm = BillingViewModel(
            repository = BillingRepository(baseApi(), EnvConfig("192.168.1.20")),
            pendingStore = store,
            refreshToken = { true },
            clock = { 1000L },
            ioDispatcher = dispatcher
        )
        advanceUntilIdle()
        vm.openCheckout(Plan("TEAM", "Team", 4900))
        advanceUntilIdle()

        assertEquals("chk-1", store.read()?.id)
        assertEquals("https://polar.sh/chk-1", vm.openBrowser.value)
        vm.browserOpened()
        assertNull(vm.openBrowser.value)
    }

    @Test
    fun `verifyPending 409 PAYMENT_NOT_COMPLETED open keeps pending and sets neutral notice`() = runTest {
        val store = InMemoryPendingStore { 1000L }.apply { save("chk-1", 1000L) }
        val body = """{"error":"PAYMENT_NOT_COMPLETED","message":"Not paid","polarStatus":"open"}"""
            .toResponseBody("application/json".toMediaType())
        val api = baseApi(confirmBlock = { Response.error(409, body) })
        val vm = BillingViewModel(
            repository = BillingRepository(api, EnvConfig("192.168.1.20")),
            pendingStore = store,
            refreshToken = { true },
            clock = { 1000L },
            ioDispatcher = dispatcher
        )
        advanceUntilIdle()
        vm.verifyPending()
        advanceUntilIdle()

        assertNotNull(store.read())
        val state = vm.uiState.value as BillingUiState.Ready
        assertEquals("Payment not completed yet. Finish checkout in the browser, then come back.", state.notice)
        assertNull(state.error)
    }

    @Test
    fun `verifyPending 409 PAYMENT_NOT_COMPLETED expired clears pending`() = runTest {
        val store = InMemoryPendingStore { 1000L }.apply { save("chk-1", 1000L) }
        val body = """{"error":"PAYMENT_NOT_COMPLETED","message":"Expired","polarStatus":"expired"}"""
            .toResponseBody("application/json".toMediaType())
        val api = baseApi(confirmBlock = { Response.error(409, body) })
        val vm = BillingViewModel(
            repository = BillingRepository(api, EnvConfig("192.168.1.20")),
            pendingStore = store,
            refreshToken = { true },
            clock = { 1000L },
            ioDispatcher = dispatcher
        )
        advanceUntilIdle()
        vm.verifyPending()
        advanceUntilIdle()

        assertNull(store.read())
    }

    @Test
    fun `verifyPending 403 CHECKOUT_OWNERSHIP_MISMATCH clears pending`() = runTest {
        val store = InMemoryPendingStore { 1000L }.apply { save("chk-1", 1000L) }
        val body = """{"error":"CHECKOUT_OWNERSHIP_MISMATCH","message":"Mismatch"}"""
            .toResponseBody("application/json".toMediaType())
        val api = baseApi(confirmBlock = { Response.error(403, body) })
        val vm = BillingViewModel(
            repository = BillingRepository(api, EnvConfig("192.168.1.20")),
            pendingStore = store,
            refreshToken = { true },
            clock = { 1000L },
            ioDispatcher = dispatcher
        )
        advanceUntilIdle()
        vm.verifyPending()
        advanceUntilIdle()

        assertNull(store.read())
        val state = vm.uiState.value as BillingUiState.Ready
        assertNotNull(state.error)
    }

    @Test
    fun `verifyPending IOException keeps pending without retry`() = runTest {
        var calls = 0
        val store = InMemoryPendingStore { 1000L }.apply { save("chk-1", 1000L) }
        val api = baseApi(confirmBlock = {
            calls++
            throw IOException("offline")
        })
        val vm = BillingViewModel(
            repository = BillingRepository(api, EnvConfig("192.168.1.20")),
            pendingStore = store,
            refreshToken = { true },
            clock = { 1000L },
            ioDispatcher = dispatcher
        )
        advanceUntilIdle()
        vm.verifyPending()
        advanceUntilIdle()

        assertEquals(1, calls)
        assertNotNull(store.read())
    }

    @Test
    fun `pending id older than 30 min is dropped on read and dismissPending clears it`() = runTest {
        var now = 1000L
        val store = InMemoryPendingStore { now }
        store.save("chk-1", now)
        now += PENDING_TTL_MILLIS + 1
        assertNull(store.read())

        store.save("chk-2", now)
        val vm = BillingViewModel(
            repository = BillingRepository(baseApi(), EnvConfig("192.168.1.20")),
            pendingStore = store,
            refreshToken = { true },
            clock = { now },
            ioDispatcher = dispatcher
        )
        advanceUntilIdle()
        vm.dismissPending()
        assertNull(store.read())
    }

    @Test
    fun `reset clears state`() = runTest {
        val store = InMemoryPendingStore { 1000L }.apply { save("chk-1", 1000L) }
        val vm = BillingViewModel(
            repository = BillingRepository(baseApi(), EnvConfig("192.168.1.20")),
            pendingStore = store,
            refreshToken = { true },
            clock = { 1000L },
            ioDispatcher = dispatcher
        )
        advanceUntilIdle()
        vm.reset()
        assertNull(store.read())
        assertEquals(BillingUiState.Loading, vm.uiState.value)
    }

    @Test
    fun `verifyPending before loadAll finishes buffers notice and keeps hasPendingCheckout`() = runTest {
        val gate = kotlinx.coroutines.CompletableDeferred<Unit>()
        val store = InMemoryPendingStore { 1000L }.apply { save("chk-1", 1000L) }
        val body = """{"error":"PAYMENT_NOT_COMPLETED","message":"Not paid","polarStatus":"open"}"""
            .toResponseBody("application/json".toMediaType())
        val api = baseApi(
            plansBlock = {
                gate.await()
                listOf(Plan("FREE", "Free", 0), Plan("TEAM", "Team", 4900))
            },
            confirmBlock = { Response.error(409, body) }
        )
        val vm = BillingViewModel(
            repository = BillingRepository(api, EnvConfig("192.168.1.20")),
            pendingStore = store,
            refreshToken = { true },
            clock = { 1000L },
            ioDispatcher = dispatcher
        )
        // verifyPending while loadAll is still suspended in Loading
        vm.verifyPending()
        kotlinx.coroutines.test.runCurrent()
        assertEquals(BillingUiState.Loading, vm.uiState.value)

        gate.complete(Unit)
        advanceUntilIdle()

        val state = vm.uiState.value as BillingUiState.Ready
        assertTrue(state.hasPendingCheckout)
        assertFalse(state.verifying)
        assertEquals("Payment not completed yet. Finish checkout in the browser, then come back.", state.notice)
    }

    @Test
    fun `dismissError clears error on Ready`() = runTest {
        val store = InMemoryPendingStore { 1000L }.apply { save("chk-1", 1000L) }
        val api = baseApi(confirmBlock = { throw IOException("offline") })
        val vm = BillingViewModel(
            repository = BillingRepository(api, EnvConfig("192.168.1.20")),
            pendingStore = store,
            refreshToken = { true },
            clock = { 1000L },
            ioDispatcher = dispatcher
        )
        advanceUntilIdle()
        vm.verifyPending()
        advanceUntilIdle()
        val errState = vm.uiState.value as BillingUiState.Ready
        assertNotNull(errState.error)
        assertTrue(errState.hasPendingCheckout)

        vm.dismissError()
        val cleared = vm.uiState.value as BillingUiState.Ready
        assertNull(cleared.error)
    }

    @Test
    fun `loadAll after reset transitions from Loading back to Ready`() = runTest {
        val store = InMemoryPendingStore { 1000L }
        val api = baseApi()
        val vm = BillingViewModel(
            repository = BillingRepository(api, EnvConfig("192.168.1.20")),
            pendingStore = store,
            refreshToken = { true },
            clock = { 1000L },
            ioDispatcher = dispatcher
        )
        advanceUntilIdle()
        assertTrue(vm.uiState.value is BillingUiState.Ready)

        vm.reset()
        assertEquals(BillingUiState.Loading, vm.uiState.value)

        vm.loadAll()
        advanceUntilIdle()
        assertTrue(vm.uiState.value is BillingUiState.Ready)
    }
}
