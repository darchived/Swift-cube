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

enum class TouchActivationMode(val storageKey: String, val label: String) {
    ONE_FINGER("one_finger", "1 Finger"),
    TWO_FINGER("two_finger", "2 Fingers"),
    ;

    companion object {
        fun fromStorageKey(key: String?): TouchActivationMode =
            entries.firstOrNull { it.storageKey == key } ?: ONE_FINGER
    }
}

enum class AutoTrackCameraLens(val storageKey: String, val label: String) {
    FRONT("front", "Front Camera (Desk)"),
    BACK("back", "Back Camera"),
    EXTERNAL("external", "External Webcam"),
    ;

    companion object {
        fun fromStorageKey(key: String?): AutoTrackCameraLens =
            entries.firstOrNull { it.storageKey == key } ?: FRONT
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

enum class TimerLayoutPreset(val storageKey: String, val label: String) {
    CLASSIC("classic", "Classic"),
    DETAILED_DASHBOARD("detailed_dashboard", "Detailed Dashboard"),
    COMPACT("compact", "Compact"),
    CUSTOM("custom", "Custom"),
    ;

    companion object {
        fun fromKey(key: String?): TimerLayoutPreset =
            entries.firstOrNull { it.storageKey == key } ?: CLASSIC
    }
}

enum class TimerDashboardPanel(val storageKey: String, val label: String) {
    SESSION_BAR("session_bar", "Session badge"),
    SCRAMBLE("scramble", "Scramble"),
    TIMER("timer", "Timer digits"),
    PREVIEW("preview", "2D / 3D preview"),
    STATS("stats", "Stats strip"),
    RECENT_SOLVES("recent_solves", "Recent solves"),
    GOALS("goals", "Session goal"),
    CHART("chart", "Trend & distribution"),
    ;

    companion object {
        val defaultOrder: List<TimerDashboardPanel> = listOf(
            SESSION_BAR,
            SCRAMBLE,
            TIMER,
            PREVIEW,
            STATS,
            RECENT_SOLVES,
            GOALS,
            CHART,
        )

        fun fromKey(key: String?): TimerDashboardPanel? =
            entries.firstOrNull { it.storageKey == key }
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
    val panelCornerRadiusDp: Float = 8f, // 0..20
    val panelSpacingDp: Float = 8f, // 4..20
    val toolbarOutlined: Boolean = false,
    val accentColorHex: Long = 0xFFF5F5F5L,
    val iconColorHex: Long = 0xFFE5E5E5L,
    val controlBarBackgroundHex: Long = 0xFF111111L,
    val density: TimerDensity = TimerDensity.STANDARD,

    // Layout, dashboard preset & visibility
    val layoutPreset: TimerLayoutPreset = TimerLayoutPreset.CLASSIC,
    val panelOrder: List<TimerDashboardPanel> = TimerDashboardPanel.defaultOrder,
    val hiddenPanels: Set<TimerDashboardPanel> = emptySet(),
    val scramblePlacement: ScramblePlacement = ScramblePlacement.TOP,
    val statsPlacement: StatsPlacement = StatsPlacement.BOTTOM,
    val showSessionInfo: Boolean = true,
    val showRecentHistoryStrip: Boolean = true,
    val showScrambleText: Boolean = true,
    val showScramblePreview: Boolean = true,
    val showGoalsPanel: Boolean = false,
    val showMiniChartPanel: Boolean = false,
    val showDistributionPanel: Boolean = false,
    val sessionGoalTargetCount: Int = 12,
    val sessionGoalTargetMs: Long = 20_000L,
    val scramblePreviewMode: String = "2d", // "2d" | "3d"
    val compactMode: Boolean = false,
    val landscapeSideBySide: Boolean = true,
) {
    fun withLayoutPreset(preset: TimerLayoutPreset): TimerStyleConfig = when (preset) {
        TimerLayoutPreset.CLASSIC -> copy(
            layoutPreset = preset,
            compactMode = false,
            density = TimerDensity.STANDARD,
            panelCornerRadiusDp = 8f,
            panelSpacingDp = 8f,
            borderWidthDp = 1f,
            showSessionInfo = true,
            showScrambleText = true,
            showScramblePreview = true,
            showRecentHistoryStrip = true,
            showGoalsPanel = false,
            showMiniChartPanel = false,
            showDistributionPanel = false,
            statsPlacement = StatsPlacement.BOTTOM,
            scramblePlacement = ScramblePlacement.TOP,
            toolbarOutlined = false,
            panelOrder = TimerDashboardPanel.defaultOrder,
            hiddenPanels = emptySet(),
        )
        TimerLayoutPreset.DETAILED_DASHBOARD -> copy(
            layoutPreset = preset,
            compactMode = false,
            density = TimerDensity.STANDARD,
            panelCornerRadiusDp = 10f,
            panelSpacingDp = 8f,
            borderWidthDp = 1f,
            showSessionInfo = true,
            showScrambleText = true,
            showScramblePreview = true,
            showRecentHistoryStrip = true,
            showGoalsPanel = true,
            showMiniChartPanel = true,
            showDistributionPanel = true,
            statsPlacement = StatsPlacement.BOTTOM,
            scramblePlacement = ScramblePlacement.TOP,
            toolbarOutlined = true,
            panelOrder = TimerDashboardPanel.defaultOrder,
            hiddenPanels = emptySet(),
        )
        TimerLayoutPreset.COMPACT -> copy(
            layoutPreset = preset,
            compactMode = true,
            density = TimerDensity.COMPACT,
            panelCornerRadiusDp = 6f,
            panelSpacingDp = 6f,
            borderWidthDp = 1f,
            showSessionInfo = false,
            showScrambleText = true,
            showScramblePreview = false,
            showRecentHistoryStrip = false,
            showGoalsPanel = false,
            showMiniChartPanel = false,
            showDistributionPanel = false,
            statsPlacement = StatsPlacement.HIDDEN,
            toolbarOutlined = false,
            hiddenPanels = setOf(
                TimerDashboardPanel.PREVIEW,
                TimerDashboardPanel.STATS,
                TimerDashboardPanel.RECENT_SOLVES,
                TimerDashboardPanel.GOALS,
                TimerDashboardPanel.CHART,
            ),
        )
        TimerLayoutPreset.CUSTOM -> copy(layoutPreset = preset)
    }

    fun isPanelVisible(panel: TimerDashboardPanel): Boolean {
        if (panel == TimerDashboardPanel.TIMER) return true
        if (panel in hiddenPanels) return false
        return when (panel) {
            TimerDashboardPanel.SESSION_BAR -> showSessionInfo
            TimerDashboardPanel.SCRAMBLE -> showScrambleText
            TimerDashboardPanel.TIMER -> true
            TimerDashboardPanel.PREVIEW -> showScramblePreview && !compactMode
            TimerDashboardPanel.STATS -> statsPlacement != StatsPlacement.HIDDEN && !compactMode
            TimerDashboardPanel.RECENT_SOLVES -> showRecentHistoryStrip && !compactMode
            TimerDashboardPanel.GOALS -> showGoalsPanel && !compactMode
            TimerDashboardPanel.CHART -> (showMiniChartPanel || showDistributionPanel) && !compactMode
        }
    }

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
        put("panelCornerRadiusDp", panelCornerRadiusDp.toDouble())
        put("panelSpacingDp", panelSpacingDp.toDouble())
        put("toolbarOutlined", toolbarOutlined)
        put("accentColorHex", accentColorHex)
        put("iconColorHex", iconColorHex)
        put("controlBarBackgroundHex", controlBarBackgroundHex)
        put("density", density.storageKey)
        put("layoutPreset", layoutPreset.storageKey)
        put("panelOrder", panelOrder.joinToString(",") { it.storageKey })
        put("hiddenPanels", hiddenPanels.joinToString(",") { it.storageKey })
        put("scramblePlacement", scramblePlacement.storageKey)
        put("statsPlacement", statsPlacement.storageKey)
        put("showSessionInfo", showSessionInfo)
        put("showRecentHistoryStrip", showRecentHistoryStrip)
        put("showScrambleText", showScrambleText)
        put("showScramblePreview", showScramblePreview)
        put("showGoalsPanel", showGoalsPanel)
        put("showMiniChartPanel", showMiniChartPanel)
        put("showDistributionPanel", showDistributionPanel)
        put("sessionGoalTargetCount", sessionGoalTargetCount)
        put("sessionGoalTargetMs", sessionGoalTargetMs)
        put("scramblePreviewMode", scramblePreviewMode)
        put("compactMode", compactMode)
        put("landscapeSideBySide", landscapeSideBySide)
    }

    companion object {
        private fun parsePanelOrder(raw: String): List<TimerDashboardPanel> {
            if (raw.isBlank()) return TimerDashboardPanel.defaultOrder
            val parsed = raw.split(",")
                .mapNotNull { TimerDashboardPanel.fromKey(it.trim()) }
                .distinct()
            val missing = TimerDashboardPanel.defaultOrder.filter { it !in parsed }
            return parsed + missing
        }

        private fun parseHiddenPanels(raw: String): Set<TimerDashboardPanel> {
            if (raw.isBlank()) return emptySet()
            return raw.split(",")
                .mapNotNull { TimerDashboardPanel.fromKey(it.trim()) }
                .filterNot { it == TimerDashboardPanel.TIMER }
                .toSet()
        }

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
            panelCornerRadiusDp = obj.optDouble("panelCornerRadiusDp", 8.0).toFloat().coerceIn(0f, 20f),
            panelSpacingDp = obj.optDouble("panelSpacingDp", 8.0).toFloat().coerceIn(4f, 20f),
            toolbarOutlined = obj.optBoolean("toolbarOutlined", false),
            accentColorHex = obj.optLong("accentColorHex", 0xFFF5F5F5L),
            iconColorHex = obj.optLong("iconColorHex", 0xFFE5E5E5L),
            controlBarBackgroundHex = obj.optLong("controlBarBackgroundHex", 0xFF111111L),
            density = TimerDensity.fromKey(obj.optString("density")),
            layoutPreset = TimerLayoutPreset.fromKey(obj.optString("layoutPreset")),
            panelOrder = parsePanelOrder(obj.optString("panelOrder")),
            hiddenPanels = parseHiddenPanels(obj.optString("hiddenPanels")),
            scramblePlacement = ScramblePlacement.fromKey(obj.optString("scramblePlacement")),
            statsPlacement = StatsPlacement.fromKey(obj.optString("statsPlacement")),
            showSessionInfo = obj.optBoolean("showSessionInfo", true),
            showRecentHistoryStrip = obj.optBoolean("showRecentHistoryStrip", true),
            showScrambleText = obj.optBoolean("showScrambleText", true),
            showScramblePreview = obj.optBoolean("showScramblePreview", true),
            showGoalsPanel = obj.optBoolean("showGoalsPanel", false),
            showMiniChartPanel = obj.optBoolean("showMiniChartPanel", false),
            showDistributionPanel = obj.optBoolean("showDistributionPanel", false),
            sessionGoalTargetCount = obj.optInt("sessionGoalTargetCount", 12).coerceIn(1, 500),
            sessionGoalTargetMs = obj.optLong("sessionGoalTargetMs", 20_000L).coerceIn(1_000L, 600_000L),
            scramblePreviewMode = if (obj.optString("scramblePreviewMode") == "3d") "3d" else "2d",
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
    val arTimerEnabled: Boolean = false,
    val arInspectionVoiceAlert: Boolean = true,
    val arScrambleVerificationRequired: Boolean = true,
    val arCameraLens: AutoTrackCameraLens = AutoTrackCameraLens.FRONT,
    val startMode: StartMode = StartMode.HOLD_TO_START,
    val touchActivationMode: TouchActivationMode = TouchActivationMode.ONE_FINGER,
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
        put("arTimerEnabled", arTimerEnabled)
        put("arInspectionVoiceAlert", arInspectionVoiceAlert)
        put("arScrambleVerificationRequired", arScrambleVerificationRequired)
        put("arCameraLens", arCameraLens.storageKey)
        put("startMode", startMode.storageKey)
        put("touchActivationMode", touchActivationMode.storageKey)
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
                    arTimerEnabled = obj.optBoolean("arTimerEnabled", false),
                    arInspectionVoiceAlert = obj.optBoolean("arInspectionVoiceAlert", true),
                    arScrambleVerificationRequired = obj.optBoolean("arScrambleVerificationRequired", true),
                    arCameraLens = AutoTrackCameraLens.fromStorageKey(obj.optString("arCameraLens")),
                    startMode = StartMode.fromStorageKey(obj.optString("startMode")),
                    touchActivationMode = TouchActivationMode.fromStorageKey(obj.optString("touchActivationMode")),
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
