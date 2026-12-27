package com.example.playground

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.UUID

private val Context.playgroundDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "swift_cube_playground",
)

interface PlaygroundPreferencesRepository {
    val selectedCubeSize: Flow<Int>
    val playbackSpeedMs: Flow<Int>
    val activeAppearance: Flow<CubeAppearanceConfig>
    val activePresetId: Flow<String>
    val customPresets: Flow<List<CubeAppearancePreset>>
    val savedAlgorithms: Flow<List<SavedAlgorithm>>

    suspend fun saveSelectedCubeSize(size: Int)
    suspend fun savePlaybackSpeedMs(speedMs: Int)
    suspend fun saveActiveAppearance(config: CubeAppearanceConfig, presetId: String)
    suspend fun saveCustomPresets(presets: List<CubeAppearancePreset>)
    suspend fun saveAlgorithms(algorithms: List<SavedAlgorithm>)
    suspend fun copyBackgroundImage(uri: Uri): String?
    suspend fun deleteBackgroundImage(path: String?)
}

class DataStorePlaygroundPreferencesRepository(
    context: Context,
    private val dataStore: DataStore<Preferences> = context.applicationContext.playgroundDataStore,
) : PlaygroundPreferencesRepository {

    private val context: Context = context.applicationContext

    private object Keys {
        val SELECTED_CUBE_SIZE = intPreferencesKey("playground_cube_size")
        val PLAYBACK_SPEED_MS = intPreferencesKey("playground_playback_speed_ms")
        val ACTIVE_APPEARANCE_JSON = stringPreferencesKey("playground_appearance_json")
        val ACTIVE_PRESET_ID = stringPreferencesKey("playground_preset_id")
        val CUSTOM_PRESETS_JSON = stringPreferencesKey("playground_custom_presets_json")
        val SAVED_ALGORITHMS_JSON = stringPreferencesKey("playground_saved_algorithms_json")
    }

    private val safeData: Flow<Preferences> = dataStore.data.catch { err ->
        if (err is IOException) emit(emptyPreferences()) else throw err
    }

    override val selectedCubeSize: Flow<Int> = safeData.map { prefs ->
        (prefs[Keys.SELECTED_CUBE_SIZE] ?: 3).coerceIn(2, 7)
    }

    override val playbackSpeedMs: Flow<Int> = safeData.map { prefs ->
        (prefs[Keys.PLAYBACK_SPEED_MS] ?: 380).coerceIn(120, 1200)
    }

    override val activeAppearance: Flow<CubeAppearanceConfig> = safeData.map { prefs ->
        val raw = prefs[Keys.ACTIVE_APPEARANCE_JSON]
        if (raw.isNullOrBlank()) {
            CubeAppearanceConfig()
        } else {
            runCatching { CubeAppearanceConfig.fromJson(JSONObject(raw)) }
                .getOrDefault(CubeAppearanceConfig())
        }
    }

    override val activePresetId: Flow<String> = safeData.map { prefs ->
        prefs[Keys.ACTIVE_PRESET_ID] ?: BuiltInCubePresets.swiftStandard.id
    }

    override val customPresets: Flow<List<CubeAppearancePreset>> = safeData.map { prefs ->
        CubeAppearancePreset.listFromJsonString(prefs[Keys.CUSTOM_PRESETS_JSON])
    }

    override val savedAlgorithms: Flow<List<SavedAlgorithm>> = safeData.map { prefs ->
        SavedAlgorithm.listFromJsonString(prefs[Keys.SAVED_ALGORITHMS_JSON])
    }

    override suspend fun saveSelectedCubeSize(size: Int) {
        dataStore.edit { prefs ->
            prefs[Keys.SELECTED_CUBE_SIZE] = size.coerceIn(2, 7)
        }
    }

    override suspend fun savePlaybackSpeedMs(speedMs: Int) {
        dataStore.edit { prefs ->
            prefs[Keys.PLAYBACK_SPEED_MS] = speedMs.coerceIn(120, 1200)
        }
    }

    override suspend fun saveActiveAppearance(config: CubeAppearanceConfig, presetId: String) {
        dataStore.edit { prefs ->
            prefs[Keys.ACTIVE_APPEARANCE_JSON] = config.toJson().toString()
            prefs[Keys.ACTIVE_PRESET_ID] = presetId
        }
    }

    override suspend fun saveCustomPresets(presets: List<CubeAppearancePreset>) {
        dataStore.edit { prefs ->
            prefs[Keys.CUSTOM_PRESETS_JSON] = CubeAppearancePreset.listToJsonString(presets)
        }
    }

    override suspend fun saveAlgorithms(algorithms: List<SavedAlgorithm>) {
        dataStore.edit { prefs ->
            prefs[Keys.SAVED_ALGORITHMS_JSON] = SavedAlgorithm.listToJsonString(algorithms)
        }
    }

    override suspend fun copyBackgroundImage(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.filesDir, "cube_backgrounds").apply { mkdirs() }
            val input = context.contentResolver.openInputStream(uri) ?: return@runCatching null
            val bitmap = input.use { BitmapFactory.decodeStream(it) } ?: return@runCatching null
            val maxDim = 1280
            val scaled = if (bitmap.width > maxDim || bitmap.height > maxDim) {
                val ratio = minOf(maxDim.toFloat() / bitmap.width, maxDim.toFloat() / bitmap.height)
                Bitmap.createScaledBitmap(
                    bitmap,
                    (bitmap.width * ratio).toInt().coerceAtLeast(1),
                    (bitmap.height * ratio).toInt().coerceAtLeast(1),
                    true,
                )
            } else {
                bitmap
            }
            val dest = File(dir, "cube_bg_${UUID.randomUUID().toString().take(8)}.jpg")
            FileOutputStream(dest).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 86, out)
            }
            if (scaled !== bitmap) scaled.recycle()
            bitmap.recycle()
            dest.absolutePath
        }.getOrNull()
    }

    override suspend fun deleteBackgroundImage(path: String?) {
        if (path.isNullOrBlank()) return
        withContext(Dispatchers.IO) {
            runCatching {
                val file = File(path)
                if (file.exists() && file.canonicalPath.startsWith(context.filesDir.canonicalPath)) {
                    file.delete()
                }
            }
        }
    }

    companion object {
        fun create(context: Context): PlaygroundPreferencesRepository =
            DataStorePlaygroundPreferencesRepository(context.applicationContext)
    }
}
