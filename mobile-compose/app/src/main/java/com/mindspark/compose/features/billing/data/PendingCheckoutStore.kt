package com.mindspark.compose.features.billing.data

const val PENDING_TTL_MILLIS = 30 * 60 * 1000L

data class PendingCheckout(
    val id: String,
    val createdAtMillis: Long
)

interface PendingCheckoutStore {
    fun read(): PendingCheckout?
    fun save(id: String, nowMillis: Long)
    fun clear()
}
