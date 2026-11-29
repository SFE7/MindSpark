package com.mindspark.compose.features.billing.data

import android.content.Context

class SharedPrefsPendingCheckoutStore(
    context: Context,
    private val clock: () -> Long = { System.currentTimeMillis() }
) : PendingCheckoutStore {

    private val prefs = context.getSharedPreferences("mindspark_pending_checkout", Context.MODE_PRIVATE)

    override fun read(): PendingCheckout? {
        val id = prefs.getString(KEY_ID, null) ?: return null
        val createdAt = prefs.getLong(KEY_CREATED_AT, 0L)
        if (clock() - createdAt > PENDING_TTL_MILLIS) {
            clear()
            return null
        }
        return PendingCheckout(id = id, createdAtMillis = createdAt)
    }

    override fun save(id: String, nowMillis: Long) {
        prefs.edit()
            .putString(KEY_ID, id)
            .putLong(KEY_CREATED_AT, nowMillis)
            .apply()
    }

    override fun clear() {
        prefs.edit().clear().apply()
    }

    private companion object {
        const val KEY_ID = "checkout_id"
        const val KEY_CREATED_AT = "created_at_millis"
    }
}
