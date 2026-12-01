package com.mindspark.compose.features.whiteboard

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.mindspark.compose.features.whiteboard.data.DataStoreWhiteboardPrefsStore
import com.mindspark.compose.features.whiteboard.logic.DEFAULT_DRAW_COLOR
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class DataStoreWhiteboardPrefsStoreTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun emitsDefaultsThenUpdatesAndClears() = runTest {
        val file = File(tempFolder.newFolder(), "whiteboard.preferences_pb")
        val ds = PreferenceDataStoreFactory.create(scope = backgroundScope, produceFile = { file })
        val store = DataStoreWhiteboardPrefsStore(ds)

        val initial = store.prefs.first()
        assertEquals("createdAt", initial.sortBy)
        assertEquals(DEFAULT_DRAW_COLOR, initial.drawColor)

        store.setSortBy("voteCount")
        store.setDrawColor("#ff00aa")
        val updated = store.prefs.first()
        assertEquals("voteCount", updated.sortBy)
        assertEquals("#ff00aa", updated.drawColor)

        store.clear()
        val cleared = store.prefs.first()
        assertEquals("createdAt", cleared.sortBy)
        assertEquals(DEFAULT_DRAW_COLOR, cleared.drawColor)
    }
}
