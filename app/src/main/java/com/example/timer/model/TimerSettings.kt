package com.example.timer.model

import org.json.JSONObject

enum class TimerBackgroundType(val storageKey: String, val label: String) {
    THEME_DEFAULT("theme_default", "Theme default"),
    SOLID("solid", "Solid color"),
    GRADIENT("gradient", "Gradient"),
    IMAGE("image", "Image"),
    ;

    companion object {
        fun fromKey(key: String?): TimerBackgroundType =
            entries.firstOrNull { it.storageKey == key } ?: THEME_DEFAULT
    }
}

enum class TimerFontId(val storageKey: String, val label: String) {
    JETBRAINS_MONO("jetbrains_mono", "JetBrains Mono"),
    ROBOTO_MONO("roboto_mono", "Roboto Mono"),
    IBM_PLEX_MONO("ibm_plex_mono", "IBM Plex Mono"),
    INTER("inter", "Inter"),
    SPACE_GROTESK("space_grotesk", "Space Grotesk"),
    DM_SANS("dm_sans", "DM Sans"),
    ;

    companion object {
        fun fromKey(key: String?): TimerFontId =
            entries.firstOrNull { it.storageKey == key } ?: JETBRAINS_MONO
    }
}

enum class TimerTextAlign(val storageKey: String, val label: String) {
    START("start", "Left"),
    CENTER("center", "Center"),
    END("end", "Right"),
    ;

    companion object {
        fun fromKey(key: String?): TimerTextAlign =
            entries.firstOrNull { it.storageKey == key } ?: CENTER
    }
}

enum class TimerVerticalPosition(val storageKey: String, val label: String) {
    TOP("top", "Top"),
    CENTER("center", "Center"),
    BOTTOM("bottom", "Bottom"),
    ;

    companion object {
        fun fromKey(key: String?): TimerVerticalPosition =
            entries.firstOrNull { it.storageKey == key } ?: CENTER
    }
}

enum class ScramblePlacement(val storageKey: String, val label: String) {
    TOP("top", "Top"),
    ABOVE_TIMER("above_timer", "Above timer"),
    BOTTOM("bottom", "Bottom"),
    ;

    companion object {
        fun fromKey(key: String?): ScramblePlacement =
            entries.firstOrNull { it.storageKey == key } ?: TOP
    }
}

enum class StatsPlacement(val storageKey: String, val label: String) {
    BOTTOM("bottom", "Bottom"),
    TOP("top", "Top"),
    HIDDEN("hidden", "Hidden"),
    ;

    companion object {
        fun fromKey(key: String?): StatsPlacement =
            entries.firstOrNull { it.storageKey == key } ?: BOTTOM
    }
}

enum class TimerImageScaleMode(val storageKey: String, val label: String) {
    CROP("crop", "Fill"),
    FIT("fit", "Fit"),
    ;

    companion object {
        fun fromKey(key: String?): TimerImageScaleMode =
            entries.firstOrNull { it.storageKey == key } ?: CROP
    }
}

enum class TimerDensity(val storageKey: String, val label: String) {
    COMPACT("compact", "Compact"),
    STANDARD("standard", "Standard"),
    SPACIOUS("spacious", "Spacious"),
    ;

    companion object {
        fun fromKey(key: String?): TimerDensity =
            entries.firstOrNull { it.storageKey == key } ?: STANDARD
    }
}

/**
 * Pure appearance snapshot stored inside presets and inside TimerSettings.
 * Sentinel `useThemeColors = true` lets default Swift Cube monochrome Light/Dark themes apply cleanly.
 */
data class TimerStyleConfig(
    // Background
    val useThemeColors: Boolean = true,
    val backgroundType: TimerBackgroundType = TimerBackgroundType.THEME_DEFAULT,
    val backgroundColorHex: Long = 0xFF0A0A0AL,
    val gradientStartHex: Long = 0xFF0A0A0AL,
    val gradientEndHex: Long = 0xFF262626L,
    val gradientAngleDeg: Float = 135f,
    val backgroundImagePath: String? = null,
    val imageScaleMode: TimerImageScaleMode = TimerImageScaleMode.CROP,
    val imageOffsetX: Float = 0f, // -1f..1f
    val imageOffsetY: Float = 0f, // -1f..1f
    val imageZoom: Float = 1f, // 1f..2.5f
    val overlayColorHex: Long = 0xFF000000L,
    val overlayOpacity: Float = 0.55f, // 0f..0.92f
    val boostTextContrast: Boolean = true,

    // Timer text
    val timerFontId: TimerFontId = TimerFontId.JETBRAINS_MONO,
    val timerFontSizeSp: Float = 68f, // 36..112
    val timerFontWeight: Int = 500, // 300, 400, 500, 600, 700
    val timerTextColorHex: Long = 0xFFF5F5F5L,
    val timerTextAlign: TimerTextAlign = TimerTextAlign.CENTER,
    val timerLetterSpacingSp: Float = -1.5f, // -4..8
    val timerPosition: TimerVerticalPosition = TimerVerticalPosition.CENTER,
    val timerFullWidth: Boolean = true,

    // Scramble text
    val scrambleFontId: TimerFontId = TimerFontId.JETBRAINS_MONO,
    val scrambleFontSizeSp: Float = 16f, // 12..26
    val scrambleTextColorHex: Long = 0xFFE5E5E5L,

    // Bars, panels & interface styling
    val panelBackgroundHex: Long = 0xFF141414L,
    val panelAlpha: Float = 0.90f, // 0f..1f
    val borderColorHex: Long = 0xFF2E2E2EL,
    val borderWidthDp: Float = 1f, // 0..2.5
    val accentColorHex: Long = 0xFFF5F5F5L,
    val iconColorHex: Long = 0xFFE5E5E5L,
    val controlBarBackgroundHex: Long = 0xFF111111L,
    val density: TimerDensity = TimerDensity.STANDARD,

    // Layout & visibility
    val scramblePlacement: ScramblePlacement = ScramblePlacement.TOP,
    val statsPlacement: StatsPlacement = StatsPlacement.BOTTOM,
    val showSessionInfo: Boolean = true,
    val showRecentHistoryStrip: Boolean = true,
    val showScrambleText: Boolean = true,
    val showScramblePreview: Boolean = true,
    val scramblePreviewMode: String = "3d", // "2d" | "3d"
    val compactMode: Boolean = false,
    val landscapeSideBySide: Boolean = true,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("useThemeColors", useThemeColors)
        put("backgroundType", backgroundType.storageKey)
        put("backgroundColorHex", backgroundColorHex)
        put("gradientStartHex", gradientStartHex)
        put("gradientEndHex", gradientEndHex)
        put("gradientAngleDeg", gradientAngleDeg.toDouble())
        if (backgroundImagePath != null) put("backgroundImagePath", backgroundImagePath)
        put("imageScaleMode", imageScaleMode.storageKey)
        put("imageOffsetX", imageOffsetX.toDouble())
        put("imageOffsetY", imageOffsetY.toDouble())
        put("imageZoom", imageZoom.toDouble())
        put("overlayColorHex", overlayColorHex)
        put("overlayOpacity", overlayOpacity.toDouble())
        put("boostTextContrast", boostTextContrast)
        put("timerFontId", timerFontId.storageKey)
        put("timerFontSizeSp", timerFontSizeSp.toDouble())
        put("timerFontWeight", timerFontWeight)
        put("timerTextColorHex", timerTextColorHex)
        put("timerTextAlign", timerTextAlign.storageKey)
        put("timerLetterSpacingSp", timerLetterSpacingSp.toDouble())
        put("timerPosition", timerPosition.storageKey)
        put("timerFullWidth", timerFullWidth)
        put("scrambleFontId", scrambleFontId.storageKey)
        put("scrambleFontSizeSp", scrambleFontSizeSp.toDouble())
        put("scrambleTextColorHex", scrambleTextColorHex)
        put("panelBackgroundHex", panelBackgroundHex)
        put("panelAlpha", panelAlpha.toDouble())
        put("borderColorHex", borderColorHex)
        put("borderWidthDp", borderWidthDp.toDouble())
        put("accentColorHex", accentColorHex)
        put("iconColorHex", iconColorHex)
        put("controlBarBackgroundHex", controlBarBackgroundHex)
        put("density", density.storageKey)
        put("scramblePlacement", scramblePlacement.storageKey)
        put("statsPlacement", statsPlacement.storageKey)
        put("showSessionInfo", showSessionInfo)
        put("showRecentHistoryStrip", showRecentHistoryStrip)
        put("showScrambleText", showScrambleText)
        put("showScramblePreview", showScramblePreview)
        put("scramblePreviewMode", scramblePreviewMode)
        put("compactMode", compactMode)
        put("landscapeSideBySide", landscapeSideBySide)
    }

    companion object {
        fun fromJson(obj: JSONObject): TimerStyleConfig = TimerStyleConfig(
            useThemeColors = obj.optBoolean("useThemeColors", true),
            backgroundType = TimerBackgroundType.fromKey(obj.optString("backgroundType")),
            backgroundColorHex = obj.optLong("backgroundColorHex", 0xFF0A0A0AL),
            gradientStartHex = obj.optLong("gradientStartHex", 0xFF0A0A0AL),
            gradientEndHex = obj.optLong("gradientEndHex", 0xFF262626L),
            gradientAngleDeg = obj.optDouble("gradientAngleDeg", 135.0).toFloat(),
            backgroundImagePath = obj.optString("backgroundImagePath").takeIf { it.isNotBlank() },
            imageScaleMode = TimerImageScaleMode.fromKey(obj.optString("imageScaleMode")),
            imageOffsetX = obj.optDouble("imageOffsetX", 0.0).toFloat().coerceIn(-1f, 1f),
            imageOffsetY = obj.optDouble("imageOffsetY", 0.0).toFloat().coerceIn(-1f, 1f),
            imageZoom = obj.optDouble("imageZoom", 1.0).toFloat().coerceIn(1f, 2.5f),
            overlayColorHex = obj.optLong("overlayColorHex", 0xFF000000L),
            overlayOpacity = obj.optDouble("overlayOpacity", 0.55).toFloat().coerceIn(0f, 0.92f),
            boostTextContrast = obj.optBoolean("boostTextContrast", true),
            timerFontId = TimerFontId.fromKey(obj.optString("timerFontId")),
            timerFontSizeSp = obj.optDouble("timerFontSizeSp", 68.0).toFloat().coerceIn(36f, 112f),
            timerFontWeight = obj.optInt("timerFontWeight", 500).coerceIn(300, 700),
            timerTextColorHex = obj.optLong("timerTextColorHex", 0xFFF5F5F5L),
            timerTextAlign = TimerTextAlign.fromKey(obj.optString("timerTextAlign")),
            timerLetterSpacingSp = obj.optDouble("timerLetterSpacingSp", -1.5).toFloat().coerceIn(-4f, 8f),
            timerPosition = TimerVerticalPosition.fromKey(obj.optString("timerPosition")),
            timerFullWidth = obj.optBoolean("timerFullWidth", true),
            scrambleFontId = TimerFontId.fromKey(obj.optString("scrambleFontId")),
            scrambleFontSizeSp = obj.optDouble("scrambleFontSizeSp", 16.0).toFloat().coerceIn(12f, 26f),
            scrambleTextColorHex = obj.optLong("scrambleTextColorHex", 0xFFE5E5E5L),
            panelBackgroundHex = obj.optLong("panelBackgroundHex", 0xFF141414L),
            panelAlpha = obj.optDouble("panelAlpha", 0.9).toFloat().coerceIn(0f, 1f),
            borderColorHex = obj.optLong("borderColorHex", 0xFF2E2E2EL),
            borderWidthDp = obj.optDouble("borderWidthDp", 1.0).toFloat().coerceIn(0f, 2.5f),
            accentColorHex = obj.optLong("accentColorHex", 0xFFF5F5F5L),
            iconColorHex = obj.optLong("iconColorHex", 0xFFE5E5E5L),
            controlBarBackgroundHex = obj.optLong("controlBarBackgroundHex", 0xFF111111L),
            density = TimerDensity.fromKey(obj.optString("density")),
            scramblePlacement = ScramblePlacement.fromKey(obj.optString("scramblePlacement")),
            statsPlacement = StatsPlacement.fromKey(obj.optString("statsPlacement")),
            showSessionInfo = obj.optBoolean("showSessionInfo", true),
            showRecentHistoryStrip = obj.optBoolean("showRecentHistoryStrip", true),
            showScrambleText = obj.optBoolean("showScrambleText", true),
            showScramblePreview = obj.optBoolean("showScramblePreview", true),
            scramblePreviewMode = if (obj.optString("scramblePreviewMode") == "2d") "2d" else "3d",
            compactMode = obj.optBoolean("compactMode", false),
            landscapeSideBySide = obj.optBoolean("landscapeSideBySide", true),
        )
    }
}

data class TimerBehaviorSettings(
    val inspectionEnabled: Boolean = true,
    val inspectionDurationSec: Int = 15,
    val inspectionAudioAlerts: Boolean = true,
    val inspectionVisualAlerts: Boolean = true,
    val startMode: StartMode = StartMode.HOLD_TO_START,
    val holdDelayMs: Long = 300L, // 0, 150, 300, 500
    val precision: TimePrecision = TimePrecision.CENTISECONDS,
    val keyboardShortcutsEnabled: Boolean = true,
    val soundEffectsEnabled: Boolean = false,
    val hapticsEnabled: Boolean = true,
    val animationsEnabled: Boolean = true,
    val fullscreenMode: Boolean = false,
    val defaultEventId: String = CubeEvent.THREE.id,
    val defaultSessionId: Long = 1L,
    val activePresetId: String = "builtin_swift_mono",
    val style: TimerStyleConfig = TimerStyleConfig(),
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("inspectionEnabled", inspectionEnabled)
        put("inspectionDurationSec", inspectionDurationSec)
        put("inspectionAudioAlerts", inspectionAudioAlerts)
        put("inspectionVisualAlerts", inspectionVisualAlerts)
        put("startMode", startMode.storageKey)
        put("holdDelayMs", holdDelayMs)
        put("precision", precision.storageKey)
        put("keyboardShortcutsEnabled", keyboardShortcutsEnabled)
        put("soundEffectsEnabled", soundEffectsEnabled)
        put("hapticsEnabled", hapticsEnabled)
        put("animationsEnabled", animationsEnabled)
        put("fullscreenMode", fullscreenMode)
        put("defaultEventId", defaultEventId)
        put("defaultSessionId", defaultSessionId)
        put("activePresetId", activePresetId)
        put("style", style.toJson())
    }

    companion object {
        fun fromJson(raw: String?): TimerBehaviorSettings {
            if (raw.isNullOrBlank()) return TimerBehaviorSettings()
            return runCatching {
                val obj = JSONObject(raw)
                TimerBehaviorSettings(
                    inspectionEnabled = obj.optBoolean("inspectionEnabled", true),
                    inspectionDurationSec = obj.optInt("inspectionDurationSec", 15).coerceIn(5, 60),
                    inspectionAudioAlerts = obj.optBoolean("inspectionAudioAlerts", true),
                    inspectionVisualAlerts = obj.optBoolean("inspectionVisualAlerts", true),
                    startMode = StartMode.fromStorageKey(obj.optString("startMode")),
                    holdDelayMs = obj.optLong("holdDelayMs", 300L).coerceIn(0L, 1_000L),
                    precision = TimePrecision.fromStorageKey(obj.optString("precision")),
                    keyboardShortcutsEnabled = obj.optBoolean("keyboardShortcutsEnabled", true),
                    soundEffectsEnabled = obj.optBoolean("soundEffectsEnabled", false),
                    hapticsEnabled = obj.optBoolean("hapticsEnabled", true),
                    animationsEnabled = obj.optBoolean("animationsEnabled", true),
                    fullscreenMode = obj.optBoolean("fullscreenMode", false),
                    defaultEventId = CubeEvent.fromId(obj.optString("defaultEventId")).id,
                    defaultSessionId = obj.optLong("defaultSessionId", 1L).coerceAtLeast(1L),
                    activePresetId = obj.optString("activePresetId", "builtin_swift_mono"),
                    style = obj.optJSONObject("style")?.let { TimerStyleConfig.fromJson(it) } ?: TimerStyleConfig(),
                )
            }.getOrDefault(TimerBehaviorSettings())
        }
    }
}
