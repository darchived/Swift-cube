package com.example.externaltimer

import android.content.Context
import android.view.KeyEvent
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.externalTimerDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "swift_cube_external_timer",
)

interface ExternalTimerRepository {
    val preferences: Flow<ExternalTimerPreferences>
    suspend fun saveMapping(mapping: ExternalTimerInputMapping)
    suspend fun saveLastDevice(address: String?, name: String?)
}

class DataStoreExternalTimerRepository(
    private val dataStore: DataStore<Preferences>,
) : ExternalTimerRepository {

    private object Keys {
        val START_STOP_KEY = intPreferencesKey("start_stop_key")
        val INSPECT_KEY = intPreferencesKey("inspect_key")
        val RESET_KEY = intPreferencesKey("reset_key")
        val DEBOUNCE_MS = longPreferencesKey("debounce_ms")
        val HID_ENABLED = booleanPreferencesKey("hid_enabled")
        val LAST_ADDRESS = stringPreferencesKey("last_device_address")
        val LAST_NAME = stringPreferencesKey("last_device_name")
    }

    override val preferences: Flow<ExternalTimerPreferences> = dataStore.data
        .catch { err ->
            if (err is IOException) emit(emptyPreferences()) else throw err
        }
        .map { prefs ->
            ExternalTimerPreferences(
                mapping = ExternalTimerInputMapping(
                    startStopKeyCode = prefs[Keys.START_STOP_KEY] ?: KeyEvent.KEYCODE_SPACE,
                    inspectKeyCode = prefs[Keys.INSPECT_KEY] ?: KeyEvent.KEYCODE_I,
                    resetKeyCode = prefs[Keys.RESET_KEY] ?: KeyEvent.KEYCODE_ESCAPE,
                    debounceMs = (prefs[Keys.DEBOUNCE_MS] ?: 120L).coerceIn(40L, 500L),
                    hidEnabled = prefs[Keys.HID_ENABLED] ?: true,
                ),
                lastDeviceAddress = prefs[Keys.LAST_ADDRESS]?.takeIf { it.isNotBlank() },
                lastDeviceName = prefs[Keys.LAST_NAME]?.takeIf { it.isNotBlank() },
            )
        }

    override suspend fun saveMapping(mapping: ExternalTimerInputMapping) {
        dataStore.edit { prefs ->
            prefs[Keys.START_STOP_KEY] = mapping.startStopKeyCode
            prefs[Keys.INSPECT_KEY] = mapping.inspectKeyCode
            prefs[Keys.RESET_KEY] = mapping.resetKeyCode
            prefs[Keys.DEBOUNCE_MS] = mapping.debounceMs.coerceIn(40L, 500L)
            prefs[Keys.HID_ENABLED] = mapping.hidEnabled
        }
    }

    override suspend fun saveLastDevice(address: String?, name: String?) {
        dataStore.edit { prefs ->
            if (address.isNullOrBlank()) {
                prefs.remove(Keys.LAST_ADDRESS)
                prefs.remove(Keys.LAST_NAME)
            } else {
                prefs[Keys.LAST_ADDRESS] = address
                prefs[Keys.LAST_NAME] = name.orEmpty()
            }
        }
    }

    companion object {
        fun create(context: Context): DataStoreExternalTimerRepository {
            val appCtx = context.applicationContext
            return DataStoreExternalTimerRepository(appCtx.externalTimerDataStore)
        }
    }
}
