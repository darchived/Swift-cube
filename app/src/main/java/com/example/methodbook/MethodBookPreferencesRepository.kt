package com.example.methodbook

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

private val Context.methodBookDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "swift_cube_method_book",
)

interface MethodBookPreferencesRepository {
    val progressState: Flow<MethodBookProgressState>
    suspend fun saveProgressState(state: MethodBookProgressState)
}

class DataStoreMethodBookPreferencesRepository(
    private val dataStore: DataStore<Preferences>,
) : MethodBookPreferencesRepository {

    private object Keys {
        val PROGRESS_JSON = stringPreferencesKey("method_book_progress_json")
    }

    override val progressState: Flow<MethodBookProgressState> = dataStore.data
        .catch { err ->
            if (err is IOException) emit(emptyPreferences()) else throw err
        }
        .map { prefs ->
            MethodBookProgressState.fromJsonString(prefs[Keys.PROGRESS_JSON])
        }

    override suspend fun saveProgressState(state: MethodBookProgressState) {
        dataStore.edit { prefs ->
            prefs[Keys.PROGRESS_JSON] = state.toJsonString()
        }
    }

    companion object {
        fun create(context: Context): MethodBookPreferencesRepository =
            DataStoreMethodBookPreferencesRepository(context.applicationContext.methodBookDataStore)
    }
}
