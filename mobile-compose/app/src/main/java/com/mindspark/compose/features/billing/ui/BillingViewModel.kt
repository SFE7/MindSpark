package com.mindspark.compose.features.billing.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.mindspark.compose.features.billing.data.BillingRepository
import com.mindspark.compose.features.billing.data.PendingCheckoutStore
import com.mindspark.compose.features.billing.logic.PlanRules
import com.mindspark.compose.features.billing.model.PaymentConfigResponse
import com.mindspark.compose.features.billing.model.Plan
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import retrofit2.HttpException
import java.io.IOException

class BillingViewModel(
    private val repository: BillingRepository,
    private val pendingStore: PendingCheckoutStore,
    private val refreshToken: suspend () -> Boolean,
    private val clock: () -> Long = { System.currentTimeMillis() }
) : ViewModel() {

    private val _uiState = MutableStateFlow<BillingUiState>(BillingUiState.Loading)
    val uiState: StateFlow<BillingUiState> = _uiState.asStateFlow()

    private val _openBrowser = MutableStateFlow<String?>(null)
    val openBrowser: StateFlow<String?> = _openBrowser.asStateFlow()

    private val _simulatedPlan = MutableStateFlow<Plan?>(null)
    val simulatedPlan: StateFlow<Plan?> = _simulatedPlan.asStateFlow()

    private var verifying = false

    init {
        loadAll()
    }

    fun loadAll() {
        viewModelScope.launch {
            if (_uiState.value !is BillingUiState.Ready) {
                _uiState.value = BillingUiState.Loading
            }
            var ioFailures = 0
            val plans = try { repository.plans() } catch (e: CancellationException) { throw e } catch (_: IOException) { ioFailures++; emptyList() } catch (_: Exception) { emptyList() }
            val sub = try { repository.subscriptionMe() } catch (e: CancellationException) { throw e } catch (_: IOException) { ioFailures++; PlanRules.FREE_FALLBACK } catch (_: Exception) { PlanRules.FREE_FALLBACK }
            val usage = try { repository.roomUsage().activeRoomsCount } catch (e: CancellationException) { throw e } catch (_: IOException) { ioFailures++; 0 } catch (_: Exception) { 0 }
            val history = try { repository.history() } catch (e: CancellationException) { throw e } catch (_: IOException) { ioFailures++; emptyList() } catch (_: Exception) { emptyList() }
            val config = try { repository.paymentConfig() } catch (e: CancellationException) { throw e } catch (_: IOException) { ioFailures++; PaymentConfigResponse() } catch (_: Exception) { PaymentConfigResponse() }

            if (ioFailures == 5) {
                _uiState.value = BillingUiState.Error("Unable to reach billing service. Check your connection.")
            } else {
                val prev = _uiState.value as? BillingUiState.Ready
                _uiState.value = BillingUiState.Ready(
                    plans = plans,
                    subscription = sub,
                    activeRooms = usage,
                    history = history,
                    paymentConfig = config,
                    notice = prev?.notice,
                    error = prev?.error,
                    verifying = verifying
                )
            }
        }
    }

    fun openCheckout(plan: Plan) {
        val ready = _uiState.value as? BillingUiState.Ready ?: return
        if (ready.paymentConfig.mode != "POLAR_SANDBOX") {
            _simulatedPlan.value = plan
            return
        }
        viewModelScope.launch {
            updateReady { it.copy(submitting = true, error = null, notice = null) }
            try {
                val res = repository.startCheckout(plan.code)
                if (!res.checkoutUrl.isNullOrBlank()) {
                    pendingStore.save(res.checkoutId, clock())
                    _openBrowser.value = res.checkoutUrl
                } else {
                    _simulatedPlan.value = plan
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: HttpException) {
                updateReady { it.copy(error = "Could not start checkout (${e.code()}).") }
            } catch (_: IOException) {
                updateReady { it.copy(error = "Connection error while starting checkout.") }
            } finally {
                updateReady { it.copy(submitting = false) }
            }
        }
    }

    fun browserOpened() {
        _openBrowser.value = null
    }

    fun dismissSimulated() {
        _simulatedPlan.value = null
    }

    fun submitSimulated(plan: Plan) {
        val ready = _uiState.value as? BillingUiState.Ready ?: return
        viewModelScope.launch {
            updateReady { it.copy(submitting = true, error = null, notice = null) }
            try {
                val label = "Simulated Card •••• 4242"
                if (ready.subscription.planCode == "FREE") {
                    repository.subscribe(plan.code, label)
                } else {
                    repository.upgrade(plan.code, label)
                }
                _simulatedPlan.value = null
                updateReady { it.copy(notice = "Subscription updated.") }
                postActionSync()
            } catch (e: CancellationException) {
                throw e
            } catch (e: HttpException) {
                updateReady { it.copy(error = "Subscription update failed (${e.code()}).") }
            } catch (_: IOException) {
                updateReady { it.copy(error = "Connection error while updating subscription.") }
            } finally {
                updateReady { it.copy(submitting = false) }
            }
        }
    }

    fun cancel() {
        viewModelScope.launch {
            updateReady { it.copy(submitting = true, error = null, notice = null) }
            try {
                repository.cancel()
                updateReady { it.copy(notice = "Subscription cancelled.") }
                postActionSync()
            } catch (e: CancellationException) {
                throw e
            } catch (e: HttpException) {
                updateReady { it.copy(error = "Cancel failed (${e.code()}).") }
            } catch (_: IOException) {
                updateReady { it.copy(error = "Connection error while cancelling.") }
            } finally {
                updateReady { it.copy(submitting = false) }
            }
        }
    }

    fun verifyPending() {
        val pending = pendingStore.read() ?: return
        if (verifying) return
        verifying = true
        updateReady { it.copy(verifying = true, error = null, notice = null) }

        viewModelScope.launch {
            try {
                for (attempt in 1..MAX_VERIFY_ATTEMPTS) {
                    val response = repository.confirmCheckout(pending.id)
                    if (response.isSuccessful) {
                        val body = response.body()
                        if (body?.status == "ACTIVATED") {
                            pendingStore.clear()
                            updateReady { it.copy(notice = "Subscription activated") }
                            postActionSync()
                            return@launch
                        }
                        if (attempt < MAX_VERIFY_ATTEMPTS) {
                            delay(body?.retryAfterMs ?: DEFAULT_RETRY_MS)
                            continue
                        }
                        updateReady { it.copy(error = "Payment is still finalizing in Polar. Please retry verification shortly.") }
                        return@launch
                    }

                    val code = response.code()
                    val errorJson = response.errorBody()?.string().orEmpty()
                    val errorCode = parseJsonField(errorJson, "error")
                    if (code == 409 && errorCode == "PAYMENT_NOT_COMPLETED") {
                        val polarStatus = parseJsonField(errorJson, "polarStatus")
                        if (polarStatus == "open") {
                            updateReady {
                                it.copy(
                                    notice = "Payment not completed yet. Finish checkout in the browser, then come back.",
                                    error = null
                                )
                            }
                        } else {
                            pendingStore.clear()
                            updateReady { it.copy(notice = "Checkout was not completed. Your plan was not changed.") }
                        }
                        return@launch
                    }
                    if (code == 403 || code == 400) {
                        pendingStore.clear()
                        updateReady { it.copy(error = "Checkout could not be verified (${errorCode ?: code}).") }
                        return@launch
                    }
                    updateReady { it.copy(error = "Could not verify the payment right now. Check your connection and retry.") }
                    return@launch
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: IOException) {
                updateReady { it.copy(error = "Could not verify the payment right now. Check your connection and retry.") }
            } finally {
                verifying = false
                updateReady { it.copy(verifying = false) }
            }
        }
    }

    fun dismissPending() {
        pendingStore.clear()
        updateReady { it.copy(notice = null, error = null) }
    }

    fun reset() {
        pendingStore.clear()
        verifying = false
        _openBrowser.value = null
        _simulatedPlan.value = null
        _uiState.value = BillingUiState.Loading
    }

    private suspend fun postActionSync() {
        try {
            refreshToken()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
        loadAll()
    }

    private fun updateReady(transform: (BillingUiState.Ready) -> BillingUiState.Ready) {
        val current = _uiState.value as? BillingUiState.Ready ?: return
        _uiState.value = transform(current)
    }

    private fun parseJsonField(raw: String, field: String): String? {
        return try {
            val obj = Json.parseToJsonElement(raw).jsonObject
            obj[field]?.jsonPrimitive?.content?.takeIf { it.isNotEmpty() }
        } catch (_: Exception) {
            null
        }
    }

    class Factory(
        private val repository: BillingRepository,
        private val pendingStore: PendingCheckoutStore,
        private val refreshToken: suspend () -> Boolean
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return BillingViewModel(repository, pendingStore, refreshToken) as T
        }
    }

    private companion object {
        const val MAX_VERIFY_ATTEMPTS = 6
        const val DEFAULT_RETRY_MS = 1500L
    }
}
