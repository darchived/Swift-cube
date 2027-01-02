package com.example.training

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.training.trainer.TrainerProgressState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.trainingDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "swift_cube_training",
)

interface TrainingPreferencesRepository {
    val progressState: Flow<TrainingProgressState>
    suspend fun saveProgressState(state: TrainingProgressState)

    val trainerProgressState: Flow<TrainerProgressState>
        get() = flowOf(TrainerProgressState())

    suspend fun saveTrainerProgressState(state: TrainerProgressState) {}
}

class DataStoreTrainingPreferencesRepository(
    private val dataStore: DataStore<Preferences>,
) : TrainingPreferencesRepository {

    private object Keys {
        val TRAINING_JSON = stringPreferencesKey("training_progress_json")
        val TRAINER_V2_JSON = stringPreferencesKey("trainer_progress_v2_json")
    }

    override val progressState: Flow<TrainingProgressState> = dataStore.data
        .catch { err ->
            if (err is IOException) emit(emptyPreferences()) else throw err
        }
        .map { prefs ->
            TrainingProgressState.fromJsonString(prefs[Keys.TRAINING_JSON])
        }

    override suspend fun saveProgressState(state: TrainingProgressState) {
        dataStore.edit { prefs ->
            prefs[Keys.TRAINING_JSON] = state.toJsonString()
        }
    }

    override val trainerProgressState: Flow<TrainerProgressState> = dataStore.data
        .catch { err ->
            if (err is IOException) emit(emptyPreferences()) else throw err
        }
        .map { prefs ->
            TrainerProgressState.fromJsonString(prefs[Keys.TRAINER_V2_JSON])
        }

    override suspend fun saveTrainerProgressState(state: TrainerProgressState) {
        dataStore.edit { prefs ->
            prefs[Keys.TRAINER_V2_JSON] = state.toJsonString()
        }
    }

    companion object {
        fun create(context: Context): TrainingPreferencesRepository =
            DataStoreTrainingPreferencesRepository(context.applicationContext.trainingDataStore)
    }
}
