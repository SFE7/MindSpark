package com.mindspark.compose.core.auth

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

class DataStoreTokenStore(
    private val dataStore: DataStore<Preferences>,
    private val cipher: TokenCipher,
    private val scope: CoroutineScope
) : TokenStore {

    @Volatile
    private var cache: AuthTokens? = null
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

    override fun read(): AuthTokens? {
        if (!preloadDone.isCompleted) {
            runBlocking(Dispatchers.IO) { preloadDone.await() }
        }
        return synchronized(stateLock) { cache }
    }

    override fun save(t: AuthTokens) {
        synchronized(stateLock) {
            dirty = true
            cache = t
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
                        prefs[KEY_ACCESS] = cipher.encrypt(snapshot.accessToken)
                        prefs[KEY_REFRESH] = cipher.encrypt(snapshot.refreshToken)
                        prefs[KEY_ID] = cipher.encrypt(snapshot.idToken)
                        prefs[KEY_EXPIRY] = snapshot.expiresAtMillis
                    }
                }
            }
        }
    }

    private fun decode(prefs: Preferences): AuthTokens? {
        val encAccess = prefs[KEY_ACCESS] ?: return null
        val encRefresh = prefs[KEY_REFRESH] ?: return null
        val access = cipher.decrypt(encAccess) ?: return null
        val refresh = cipher.decrypt(encRefresh) ?: return null
        val id = prefs[KEY_ID]?.let { cipher.decrypt(it) } ?: ""
        val expiry = prefs[KEY_EXPIRY] ?: 0L
        return AuthTokens(access, refresh, id, expiry)
    }

    companion object {
        private val KEY_ACCESS = stringPreferencesKey("access_token")
        private val KEY_REFRESH = stringPreferencesKey("refresh_token")
        private val KEY_ID = stringPreferencesKey("id_token")
        private val KEY_EXPIRY = longPreferencesKey("expires_at_millis")
    }
}
