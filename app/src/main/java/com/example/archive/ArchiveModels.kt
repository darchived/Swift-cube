package com.example.archive

import com.example.music.MusicPlayerSettings
import com.example.personalization.AppThemeConfig
import com.example.timer.model.TimerBehaviorSettings
import org.json.JSONObject

data class ArchiveSelection(
    val personalization: Boolean = true,
    val times: Boolean = true,
    val timerSettings: Boolean = true,
    val musicSettings: Boolean = true,
) {
    val all: Boolean
        get() = personalization && times && timerSettings && musicSettings

    val hasAnySelected: Boolean
        get() = personalization || times || timerSettings || musicSettings

    fun withAll(selected: Boolean): ArchiveSelection = ArchiveSelection(
        personalization = selected,
        times = selected,
        timerSettings = selected,
        musicSettings = selected,
    )
}

data class ArchiveImportPreview(
    val schema: String,
    val appVersion: String,
    val exportedAtMs: Long,
    val hasPersonalization: Boolean,
    val hasTimes: Boolean,
    val hasTimerSettings: Boolean,
    val hasMusicSettings: Boolean,
    val sessionCount: Int,
    val solveCount: Int,
    val rawJson: String,
)

data class ArchiveImportResult(
    val success: Boolean,
    val message: String,
    val appliedSections: List<String> = emptyList(),
)

object ArchiveSchema {
    const val SCHEMA_ID = "swiftcube.archive.v1"

    fun sanitizeThemeForExport(config: AppThemeConfig): JSONObject {
        val obj = config.toJson()
        // Never leak private device filesystem paths when exporting/sharing configs.
        obj.remove("backgroundImagePath")
        obj.remove("backgroundVideoPath")
        return obj
    }

    fun buildPayloadJson(
        selection: ArchiveSelection,
        appVersion: String,
        themeConfig: AppThemeConfig? = null,
        timesBackupJson: String? = null,
        timerSettings: TimerBehaviorSettings? = null,
        musicSettings: MusicPlayerSettings? = null,
        exportedAtMs: Long = System.currentTimeMillis(),
    ): String {
        val root = JSONObject().apply {
            put("schema", SCHEMA_ID)
            put("appVersion", appVersion)
            put("exportedAtMs", exportedAtMs)
        }
        val sections = JSONObject()
        if (selection.personalization && themeConfig != null) {
            sections.put("personalization", sanitizeThemeForExport(themeConfig))
        }
        if (selection.times && !timesBackupJson.isNullOrBlank()) {
            val parsedTimes = runCatching { JSONObject(timesBackupJson) }.getOrNull()
            if (parsedTimes != null) {
                sections.put("times", parsedTimes)
            }
        }
        if (selection.timerSettings && timerSettings != null) {
            sections.put("timerSettings", timerSettings.toJson())
        }
        if (selection.musicSettings && musicSettings != null) {
            sections.put("musicSettings", musicSettings.toJson(includeLocalPaths = false))
        }
        root.put("sections", sections)
        return root.toString(2)
    }

    fun inspectPayload(rawJson: String): Result<ArchiveImportPreview> = runCatching {
        val trimmed = rawJson.trim()
        require(trimmed.isNotEmpty()) { "Config file is empty." }
        val root = JSONObject(trimmed)
        val schema = root.optString("schema")
        require(schema == SCHEMA_ID) { "Not a valid Swift Cube archive/config file." }
        val sections = root.optJSONObject("sections")
            ?: throw IllegalArgumentException("Archive is missing sections data.")
        val timesObj = sections.optJSONObject("times")
        val sessionsArr = timesObj?.optJSONArray("sessions")
        val solvesArr = timesObj?.optJSONArray("solves")
        ArchiveImportPreview(
            schema = schema,
            appVersion = root.optString("appVersion").ifBlank { "1.0.0" },
            exportedAtMs = root.optLong("exportedAtMs", 0L),
            hasPersonalization = sections.optJSONObject("personalization") != null,
            hasTimes = timesObj != null,
            hasTimerSettings = sections.optJSONObject("timerSettings") != null,
            hasMusicSettings = sections.optJSONObject("musicSettings") != null,
            sessionCount = sessionsArr?.length() ?: 0,
            solveCount = solvesArr?.length() ?: 0,
            rawJson = trimmed,
        )
    }
}
