package com.example.assistant

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.assistantDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "swift_cube_assistant",
)

interface AssistantHistoryRepository {
    val messages: Flow<List<AssistantMessage>>
    suspend fun saveMessages(messages: List<AssistantMessage>)
    suspend fun clear()
}

class DataStoreAssistantHistoryRepository(
    private val dataStore: DataStore<Preferences>,
) : AssistantHistoryRepository {

    private object Keys {
        val HISTORY_JSON = stringPreferencesKey("assistant_history_json")
    }

    override val messages: Flow<List<AssistantMessage>> = dataStore.data
        .catch { err ->
            if (err is IOException) emit(emptyPreferences()) else throw err
        }
        .map { prefs ->
            AssistantMessage.listFromJsonString(prefs[Keys.HISTORY_JSON])
        }

    override suspend fun saveMessages(messages: List<AssistantMessage>) {
        // Keep the latest 120 messages locally to avoid unbounded DataStore growth.
        val trimmed = messages.takeLast(120)
        dataStore.edit { prefs ->
            prefs[Keys.HISTORY_JSON] = AssistantMessage.listToJsonString(trimmed)
        }
    }

    override suspend fun clear() {
        dataStore.edit { prefs ->
            prefs.remove(Keys.HISTORY_JSON)
        }
    }

    companion object {
        fun create(context: Context): AssistantHistoryRepository =
            DataStoreAssistantHistoryRepository(context.applicationContext.assistantDataStore)
    }
}
