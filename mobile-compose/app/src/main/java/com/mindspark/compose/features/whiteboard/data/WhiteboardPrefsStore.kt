package com.mindspark.compose.features.whiteboard.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.mindspark.compose.features.whiteboard.logic.DEFAULT_DRAW_COLOR
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class WhiteboardPrefs(
    val sortBy: String = "createdAt",
    val drawColor: String = DEFAULT_DRAW_COLOR
)

interface WhiteboardPrefsStore {
    val prefs: Flow<WhiteboardPrefs>
    suspend fun setSortBy(sortBy: String)
    suspend fun setDrawColor(hex: String)
    suspend fun clear()
}

class DataStoreWhiteboardPrefsStore(
    private val dataStore: DataStore<Preferences>
) : WhiteboardPrefsStore {

    override val prefs: Flow<WhiteboardPrefs> = dataStore.data.map { prefs ->
        WhiteboardPrefs(
            sortBy = prefs[KEY_SORT_BY] ?: "createdAt",
            drawColor = prefs[KEY_DRAW_COLOR] ?: DEFAULT_DRAW_COLOR
        )
    }

    override suspend fun setSortBy(sortBy: String) {
        dataStore.edit { prefs ->
            prefs[KEY_SORT_BY] = sortBy
        }
    }

    override suspend fun setDrawColor(hex: String) {
        dataStore.edit { prefs ->
            prefs[KEY_DRAW_COLOR] = hex
        }
    }

    override suspend fun clear() {
        dataStore.edit { prefs ->
            prefs.clear()
        }
    }

    private companion object {
        val KEY_SORT_BY = stringPreferencesKey("sort_by")
        val KEY_DRAW_COLOR = stringPreferencesKey("draw_color")
    }
}
