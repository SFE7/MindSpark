package com.mindspark.compose.features.billing.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class DataStorePendingCheckoutStore(
    private val dataStore: DataStore<Preferences>,
    private val scope: CoroutineScope,
    private val clock: () -> Long = { System.currentTimeMillis() }
) : PendingCheckoutStore {

    @Volatile
    private var cache: PendingCheckout? = null
    private var dirty = false
    private val stateLock = Any()
    private val writeMutex = Mutex()
    private val preloadDone = CompletableDeferred<Unit>()

    init {
        scope.launch {
            try {
                val prefs = dataStore.data.first()
                val decoded = decode(prefs)
                synchronized(stateLock) {
                    if (!dirty) {
                        cache = decoded
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Keep cache null if DataStore read fails so preloadDone still completes.
            } finally {
                preloadDone.complete(Unit)
            }
        }
    }

    override fun read(): PendingCheckout? {
        if (!preloadDone.isCompleted) {
            runBlocking(Dispatchers.IO) { preloadDone.await() }
        }
        val current = synchronized(stateLock) { cache } ?: return null
        if (clock() - current.createdAtMillis > PENDING_TTL_MILLIS) {
            clear()
            return null
        }
        return current
    }

    override fun save(id: String, nowMillis: Long) {
        synchronized(stateLock) {
            dirty = true
            cache = PendingCheckout(id = id, createdAtMillis = nowMillis)
        }
        preloadDone.complete(Unit)
        persistLatestSnapshot()
    }

    override fun clear() {
        synchronized(stateLock) {
            dirty = true
            cache = null
        }
        preloadDone.complete(Unit)
        persistLatestSnapshot()
    }

    private fun persistLatestSnapshot() {
        scope.launch {
            writeMutex.withLock {
                val snapshot = synchronized(stateLock) { cache }
                dataStore.edit { prefs ->
                    if (snapshot == null) {
                        prefs.clear()
                    } else {
                        prefs[KEY_ID] = snapshot.id
                        prefs[KEY_CREATED_AT] = snapshot.createdAtMillis
                    }
                }
            }
        }
    }

    private fun decode(prefs: Preferences): PendingCheckout? {
        val id = prefs[KEY_ID] ?: return null
        val createdAt = prefs[KEY_CREATED_AT] ?: 0L
        return PendingCheckout(id = id, createdAtMillis = createdAt)
    }

    private companion object {
        val KEY_ID = stringPreferencesKey("checkout_id")
        val KEY_CREATED_AT = longPreferencesKey("created_at_millis")
    }
}
