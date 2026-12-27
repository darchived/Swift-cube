package com.example.cameratimer

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.cameraSolvesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "swift_cube_camera_solves",
)

interface CameraSolveRepository {
    val records: Flow<List<CameraSolveRecord>>
    suspend fun saveRecord(record: CameraSolveRecord)
    suspend fun deleteRecord(id: String)
    suspend fun clearAll()
    suspend fun getSnapshot(): List<CameraSolveRecord>
}

/**
 * Local DataStore repository persisting ONLY camera-derived solve metadata, reconstructed moves,
 * stage splits, and analysis reports. Raw camera video is NEVER persisted.
 */
class DataStoreCameraSolveRepository(
    private val dataStore: DataStore<Preferences>,
) : CameraSolveRepository {

    private val keyRecords = stringPreferencesKey("camera_solve_records_v1")

    override val records: Flow<List<CameraSolveRecord>> = dataStore.data
        .catch { err ->
            if (err is IOException) emit(emptyPreferences()) else throw err
        }
        .map { prefs ->
            CameraSolveRecord.listFromJson(prefs[keyRecords])
        }

    override suspend fun saveRecord(record: CameraSolveRecord) {
        dataStore.edit { prefs ->
            val current = CameraSolveRecord.listFromJson(prefs[keyRecords]).toMutableList()
            current.removeAll { it.id == record.id }
            current.add(0, record)
            // Cap stored metadata history cleanly.
            val capped = if (current.size > 100) current.take(100) else current
            prefs[keyRecords] = CameraSolveRecord.listToJson(capped)
        }
    }

    override suspend fun deleteRecord(id: String) {
        dataStore.edit { prefs ->
            val updated = CameraSolveRecord.listFromJson(prefs[keyRecords]).filterNot { it.id == id }
            prefs[keyRecords] = CameraSolveRecord.listToJson(updated)
        }
    }

    override suspend fun clearAll() {
        dataStore.edit { prefs ->
            prefs.remove(keyRecords)
        }
    }

    override suspend fun getSnapshot(): List<CameraSolveRecord> = records.first()

    companion object {
        fun create(context: Context): DataStoreCameraSolveRepository =
            DataStoreCameraSolveRepository(context.applicationContext.cameraSolvesDataStore)
    }
}
