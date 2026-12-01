package com.mindspark.compose.core.auth

import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class DataStoreTokenStoreTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun createDataStore(scope: kotlinx.coroutines.CoroutineScope, name: String = "auth.preferences_pb"): DataStore<Preferences> {
        return PreferenceDataStoreFactory.create(
            corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
            scope = scope,
            produceFile = { File(tempFolder.newFolder(), name) }
        )
    }

    @Test
    fun saveAndReadPersistsAcrossInstances() = runTest {
        val dir = tempFolder.newFolder()
        val file = File(dir, "auth.preferences_pb")

        val ds1 = PreferenceDataStoreFactory.create(scope = backgroundScope, produceFile = { file })
        val store1 = DataStoreTokenStore(ds1, IdentityTokenCipher, backgroundScope)
        val tokens = AuthTokens("acc-1", "ref-1", "id-1", 123456L)
        store1.save(tokens)
        advanceUntilIdle()

        val ds2 = PreferenceDataStoreFactory.create(scope = backgroundScope, produceFile = { file })
        val store2 = DataStoreTokenStore(ds2, IdentityTokenCipher, backgroundScope)
        advanceUntilIdle()
        assertEquals(tokens, store2.read())
    }

    @Test
    fun preloadDoesNotOverwriteDirtySave() = runTest(StandardTestDispatcher()) {
        val gate = CompletableDeferred<Unit>()
        val slowDataStore = object : DataStore<Preferences> {
            override val data: Flow<Preferences> = flow {
                gate.await()
                emit(emptyPreferences())
            }
            override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences = emptyPreferences()
        }

        val store = DataStoreTokenStore(slowDataStore, IdentityTokenCipher, backgroundScope)
        val fresh = AuthTokens("fresh-acc", "fresh-ref", "fresh-id", 999L)
        store.save(fresh)

        // Release preload after save already happened
        gate.complete(Unit)
        advanceUntilIdle()

        assertEquals(fresh, store.read())
    }

    @Test
    fun saveFollowedByClearPersistsLatestSnapshot() = runTest {
        val ds = createDataStore(backgroundScope)
        val store = DataStoreTokenStore(ds, IdentityTokenCipher, backgroundScope)
        advanceUntilIdle()

        store.save(AuthTokens("a1", "r1", "i1", 100L))
        store.clear()
        advanceUntilIdle()

        assertNull(store.read())
    }

    @Test
    fun preloadFailureStillCompletesPreloadGate() = runTest {
        val failingDataStore = object : DataStore<Preferences> {
            override val data: Flow<Preferences> = flow { throw IOException("disk read error") }
            override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences = emptyPreferences()
        }

        val store = DataStoreTokenStore(failingDataStore, IdentityTokenCipher, backgroundScope)
        advanceUntilIdle()

        // Should return null without hanging
        assertNull(store.read())
    }
}
