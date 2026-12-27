package com.example.timer.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.timer.model.TimerBehaviorSettings
import com.example.timer.model.TimerPreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import kotlin.math.max

private val Context.timerDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "swift_cube_timer_settings",
)

interface TimerPreferencesRepository {
    val settings: Flow<TimerBehaviorSettings>
    val customPresets: Flow<List<TimerPreset>>
    suspend fun saveSettings(settings: TimerBehaviorSettings)
    suspend fun saveCustomPresets(presets: List<TimerPreset>)
    suspend fun copyBackgroundImage(sourceUri: Uri): String?
    suspend fun deleteBackgroundImage(path: String?)
}

class DataStoreTimerPreferencesRepository(
    private val context: Context,
    private val dataStore: DataStore<Preferences>,
) : TimerPreferencesRepository {

    private object Keys {
        val TIMER_SETTINGS_JSON = stringPreferencesKey("timer_settings_json")
        val CUSTOM_PRESETS_JSON = stringPreferencesKey("custom_presets_json")
    }

    private val safeData: Flow<Preferences> = dataStore.data.catch { err ->
        if (err is IOException) emit(emptyPreferences()) else throw err
    }

    override val settings: Flow<TimerBehaviorSettings> = safeData.map { prefs ->
        TimerBehaviorSettings.fromJson(prefs[Keys.TIMER_SETTINGS_JSON])
    }

    override val customPresets: Flow<List<TimerPreset>> = safeData.map { prefs ->
        TimerPreset.listFromJsonString(prefs[Keys.CUSTOM_PRESETS_JSON])
    }

    override suspend fun saveSettings(settings: TimerBehaviorSettings) {
        dataStore.edit { prefs ->
            prefs[Keys.TIMER_SETTINGS_JSON] = settings.toJson().toString()
        }
    }

    override suspend fun saveCustomPresets(presets: List<TimerPreset>) {
        dataStore.edit { prefs ->
            prefs[Keys.CUSTOM_PRESETS_JSON] = TimerPreset.listToJsonString(presets)
        }
    }

    /**
     * Copies a Photo Picker image into private app storage and downscales if needed
     * so custom backgrounds remain readable and survive app restarts with zero storage permissions.
     */
    override suspend fun copyBackgroundImage(sourceUri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(sourceUri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            } ?: return@withContext null

            val maxDim = max(bounds.outWidth, bounds.outHeight)
            var sample = 1
            while (maxDim / sample > 1600) {
                sample *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
            val bitmap = resolver.openInputStream(sourceUri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return@withContext null

            val bgDir = File(context.filesDir, "timer_backgrounds").apply { mkdirs() }
            val outFile = File(bgDir, "bg_${System.currentTimeMillis()}.jpg")
            FileOutputStream(outFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 88, out)
            }
            bitmap.recycle()
            outFile.absolutePath
        }.getOrNull()
    }

    override suspend fun deleteBackgroundImage(path: String?) {
        if (path.isNullOrBlank()) return
        withContext(Dispatchers.IO) {
            runCatching {
                val file = File(path)
                val expectedParent = File(context.filesDir, "timer_backgrounds").canonicalPath
                if (file.exists() && file.canonicalPath.startsWith(expectedParent)) {
                    file.delete()
                }
            }
        }
    }

    companion object {
        fun create(context: Context): DataStoreTimerPreferencesRepository {
            val appCtx = context.applicationContext
            return DataStoreTimerPreferencesRepository(appCtx, appCtx.timerDataStore)
        }
    }
}
