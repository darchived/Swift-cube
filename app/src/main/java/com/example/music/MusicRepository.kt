package com.example.music

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.UUID

private val Context.musicDataStore: DataStore<Preferences> by preferencesDataStore(name = "swift_music_prefs")

interface MusicRepository {
    val settings: Flow<MusicPlayerSettings>
    suspend fun updateSettings(transform: (MusicPlayerSettings) -> MusicPlayerSettings)
    suspend fun importAudioFromUri(uri: Uri): MusicTrack?
    suspend fun deleteTrack(trackId: String)
}

class DataStoreMusicRepository(
    private val context: Context,
    private val dataStore: DataStore<Preferences>,
) : MusicRepository {

    private object Keys {
        val SETTINGS_JSON = stringPreferencesKey("music_settings_json")
    }

    override val settings: Flow<MusicPlayerSettings> = dataStore.data
        .catch { e ->
            if (e is IOException) emit(emptyPreferences()) else throw e
        }
        .map { prefs ->
            val raw = prefs[Keys.SETTINGS_JSON]
            if (raw.isNullOrBlank()) {
                MusicPlayerSettings()
            } else {
                runCatching { MusicPlayerSettings.fromJson(JSONObject(raw)) }
                    .getOrDefault(MusicPlayerSettings())
            }
        }

    override suspend fun updateSettings(transform: (MusicPlayerSettings) -> MusicPlayerSettings) {
        dataStore.edit { prefs ->
            val current = prefs[Keys.SETTINGS_JSON]
                ?.let { runCatching { MusicPlayerSettings.fromJson(JSONObject(it)) }.getOrNull() }
                ?: MusicPlayerSettings()
            val updated = transform(current).let { it.copy(volume = it.clampedVolume()) }
            prefs[Keys.SETTINGS_JSON] = updated.toJson(includeLocalPaths = true).toString()
        }
    }

    override suspend fun importAudioFromUri(uri: Uri): MusicTrack? = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val displayName = resolveDisplayName(uri) ?: "Audio_${System.currentTimeMillis()}.mp3"
            val sanitizedBase = displayName
                .substringBeforeLast('.')
                .replace(Regex("[^a-zA-Z0-9._ -]"), "_")
                .trim()
                .ifBlank { "Track" }
            val ext = displayName.substringAfterLast('.', missingDelimiterValue = "mp3")
                .lowercase()
                .takeIf { it in setOf("mp3", "m4a", "wav", "ogg", "flac", "aac") }
                ?: "mp3"

            val musicDir = File(context.filesDir, "music").apply { mkdirs() }
            val id = UUID.randomUUID().toString()
            val targetFile = File(musicDir, "${id}.$ext")

            resolver.openInputStream(uri)?.use { input ->
                targetFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            } ?: return@withContext null

            if (!targetFile.exists() || targetFile.length() == 0L) {
                runCatching { targetFile.delete() }
                return@withContext null
            }

            val track = MusicTrack(
                id = id,
                title = sanitizedBase,
                localPath = targetFile.absolutePath,
            )
            updateSettings { current ->
                current.copy(
                    tracks = current.tracks + track,
                    activeTrackId = current.activeTrackId ?: track.id,
                )
            }
            track
        }.getOrNull()
    }

    override suspend fun deleteTrack(trackId: String) {
        var removedPath: String? = null
        updateSettings { current ->
            val target = current.tracks.firstOrNull { it.id == trackId }
            removedPath = target?.localPath
            val remaining = current.tracks.filterNot { it.id == trackId }
            val nextActive = if (current.activeTrackId == trackId) remaining.firstOrNull()?.id else current.activeTrackId
            current.copy(tracks = remaining, activeTrackId = nextActive)
        }
        if (!removedPath.isNullOrBlank()) {
            withContext(Dispatchers.IO) {
                runCatching { File(removedPath!!).delete() }
            }
        }
    }

    private fun resolveDisplayName(uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) cursor.getString(idx) else null
            } else {
                null
            }
        }
    }.getOrNull() ?: uri.lastPathSegment

    companion object {
        fun create(context: Context): MusicRepository =
            DataStoreMusicRepository(context.applicationContext, context.applicationContext.musicDataStore)
    }
}
