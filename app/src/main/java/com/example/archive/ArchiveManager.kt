package com.example.archive

import com.example.core.AppVersion
import com.example.music.MusicPlayerSettings
import com.example.music.MusicRepository
import com.example.personalization.AppThemeConfig
import com.example.personalization.AppThemePreferencesRepository
import com.example.timer.data.BackupManager
import com.example.timer.data.TimerPreferencesRepository
import com.example.timer.model.TimerBehaviorSettings
import kotlinx.coroutines.flow.first
import org.json.JSONObject

class ArchiveManager(
    private val themeRepository: AppThemePreferencesRepository,
    private val timerPreferencesRepository: TimerPreferencesRepository,
    private val backupManager: BackupManager,
    private val musicRepository: MusicRepository,
) {
    suspend fun exportArchive(selection: ArchiveSelection): Result<String> = runCatching {
        require(selection.hasAnySelected) { "Select at least one section to export." }
        val themeCfg = if (selection.personalization) themeRepository.activeConfig.first() else null
        val timesJson = if (selection.times) backupManager.exportJson() else null
        val timerCfg = if (selection.timerSettings) timerPreferencesRepository.settings.first() else null
        val musicCfg = if (selection.musicSettings) musicRepository.settings.first() else null
        ArchiveSchema.buildPayloadJson(
            selection = selection,
            appVersion = AppVersion.displayVersion,
            themeConfig = themeCfg,
            timesBackupJson = timesJson,
            timerSettings = timerCfg,
            musicSettings = musicCfg,
        )
    }

    suspend fun importArchive(
        preview: ArchiveImportPreview,
        selection: ArchiveSelection,
    ): ArchiveImportResult {
        if (!selection.hasAnySelected) {
            return ArchiveImportResult(success = false, message = "Select at least one section to import.")
        }
        return runCatching {
            val root = JSONObject(preview.rawJson)
            val sections = root.getJSONObject("sections")
            val applied = mutableListOf<String>()

            if (selection.personalization) {
                sections.optJSONObject("personalization")?.let { obj ->
                    val cfg = AppThemeConfig.fromJson(obj)
                    themeRepository.saveActiveTheme(cfg, "imported_config")
                    applied.add("Personalization & Design")
                }
            }
            if (selection.times) {
                sections.optJSONObject("times")?.let { timesObj ->
                    val summary = backupManager.importJson(timesObj.toString())
                    if (summary.success) {
                        applied.add("Times (${summary.solvesImported} solves)")
                    }
                }
            }
            if (selection.timerSettings) {
                sections.optJSONObject("timerSettings")?.let { obj ->
                    val settings = TimerBehaviorSettings.fromJson(obj.toString())
                    timerPreferencesRepository.saveSettings(settings)
                    applied.add("Timer Settings")
                }
            }
            if (selection.musicSettings) {
                sections.optJSONObject("musicSettings")?.let { obj ->
                    val incoming = MusicPlayerSettings.fromJson(obj)
                    musicRepository.updateSettings { current ->
                        current.copy(
                            volume = incoming.clampedVolume(),
                            loopEnabled = incoming.loopEnabled,
                        )
                    }
                    applied.add("Music Settings (volume & loop)")
                }
            }

            if (applied.isEmpty()) {
                ArchiveImportResult(success = false, message = "No matching sections found in this archive.")
            } else {
                ArchiveImportResult(
                    success = true,
                    message = "Imported: ${applied.joinToString(", ")}.",
                    appliedSections = applied,
                )
            }
        }.getOrElse { err ->
            ArchiveImportResult(
                success = false,
                message = err.message ?: "Failed to import archive.",
            )
        }
    }
}
