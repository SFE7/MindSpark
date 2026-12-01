package com.mindspark.compose.features.billing

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.mindspark.compose.features.billing.data.DataStorePendingCheckoutStore
import com.mindspark.compose.features.billing.data.PENDING_TTL_MILLIS
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class DataStorePendingCheckoutStoreTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun saveReadClearAndTtlExpiry() = runTest {
        var now = 1_000L
        val file = File(tempFolder.newFolder(), "pending.preferences_pb")
        val ds = PreferenceDataStoreFactory.create(scope = backgroundScope, produceFile = { file })
        val store = DataStorePendingCheckoutStore(ds, backgroundScope, clock = { now })
        advanceUntilIdle()

        assertNull(store.read())

        store.save("chk-123", now)
        advanceUntilIdle()
        assertEquals("chk-123", store.read()?.id)

        // Advance past 30 min TTL
        now += PENDING_TTL_MILLIS + 1L
        assertNull(store.read())
        advanceUntilIdle()

        // Save again and clear explicitly
        store.save("chk-456", now)
        advanceUntilIdle()
        assertEquals("chk-456", store.read()?.id)

        store.clear()
        advanceUntilIdle()
        assertNull(store.read())
    }
}
