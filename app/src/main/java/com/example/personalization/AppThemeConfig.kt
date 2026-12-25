package com.example.personalization

import com.example.timer.model.TimerDensity
import com.example.timer.model.TimerFontId
import com.example.timer.model.TimerImageScaleMode
import org.json.JSONObject

enum class AppBackgroundType(val storageKey: String, val label: String) {
    THEME_DEFAULT("theme_default", "Theme default"),
    SOLID("solid", "Solid color"),
    GRADIENT("gradient", "Gradient"),
    IMAGE("image", "Image"),
    ;

    companion object {
        fun fromKey(key: String?): AppBackgroundType =
            entries.firstOrNull { it.storageKey == key } ?: THEME_DEFAULT
    }
}

/**
 * Extensible registry allowing future modules (Phases 3-8) to plug into the
 * global personalization system without refactoring theme storage.
 */
data class ModulePersonalizationSlot(
    val moduleId: String,
    val label: String,
    val availablePhase: String,
    val isActive: Boolean,
)

object PersonalizationSlotRegistry {
    val slots: List<ModulePersonalizationSlot> = listOf(
        ModulePersonalizationSlot("timer", "Precision Timer", "Phase 2", true),
        ModulePersonalizationSlot("assistant", "SWIFT AI Assistant", "Phase 2", true),
        ModulePersonalizationSlot("cube_3d", "3D Cube & Playground", "Phase 3", false),
        ModulePersonalizationSlot("solver", "Cube Solver", "Phase 4", false),
        ModulePersonalizationSlot("learning", "Learning & Algorithms", "Phase 5", false),
        ModulePersonalizationSlot("social", "Multiplayer & Social", "Phase 7", false),
    )
}

/**
 * App-wide personalization configuration persisted via DataStore.
 * Default values keep `useDefaultPalette = true` so SWIFT CUBE preserves its
 * crisp monochrome black/white/neutral-gray identity until customized.
 */
data class AppThemeConfig(
    val useDefaultPalette: Boolean = true,

    // Global background
    val backgroundType: AppBackgroundType = AppBackgroundType.THEME_DEFAULT,
    val backgroundColorHex: Long = 0xFF0A0A0AL,
    val gradientStartHex: Long = 0xFF0A0A0AL,
    val gradientEndHex: Long = 0xFF232323L,
    val gradientAngleDeg: Float = 135f,
    val backgroundImagePath: String? = null,
    val imageScaleMode: TimerImageScaleMode = TimerImageScaleMode.CROP,
    val imageZoom: Float = 1f,
    val imageOffsetX: Float = 0f,
    val imageOffsetY: Float = 0f,
    val overlayColorHex: Long = 0xFF000000L,
    val overlayOpacity: Float = 0.55f,

    // Bars, surfaces, borders & spacing
    val surfaceColorHex: Long = 0xFF141414L,
    val navBarColorHex: Long = 0xFF0F0F0FL,
    val borderColorHex: Long = 0xFF2B2B2BL,
    val borderWidthDp: Float = 1f,
    val cornerRadiusDp: Float = 8f,
    val panelAlpha: Float = 1f,
    val density: TimerDensity = TimerDensity.STANDARD,

    // Interactive controls & accents
    val primaryColorHex: Long = 0xFFF5F5F5L,
    val onPrimaryColorHex: Long = 0xFF0A0A0AL,
    val iconColorHex: Long = 0xFFE5E5E5L,
    val selectedIndicatorHex: Long = 0xFFF5F5F5L,
    val unselectedContentHex: Long = 0xFF9E9E9EL,

    // Global typography
    val fontId: TimerFontId = TimerFontId.INTER,
    val textColorHex: Long = 0xFFF5F5F5L,
    val secondaryTextColorHex: Long = 0xFFA3A3A3L,
    val fontScale: Float = 1f, // 0.85f..1.25f
    val letterSpacingSp: Float = 0f, // -0.5f..1.5f
    val headlineWeight: Int = 600, // 400..700

    // Motion & accessibility
    val reducedMotion: Boolean = false,

    // Assistant personalization
    val assistantName: String = "SWIFT Assistant",
    val assistantLanguage: String = "en",
    val assistantCompactBubbles: Boolean = false,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("useDefaultPalette", useDefaultPalette)
        put("backgroundType", backgroundType.storageKey)
        put("backgroundColorHex", backgroundColorHex)
        put("gradientStartHex", gradientStartHex)
        put("gradientEndHex", gradientEndHex)
        put("gradientAngleDeg", gradientAngleDeg.toDouble())
        if (backgroundImagePath != null) put("backgroundImagePath", backgroundImagePath)
        put("imageScaleMode", imageScaleMode.storageKey)
        put("imageZoom", imageZoom.toDouble())
        put("imageOffsetX", imageOffsetX.toDouble())
        put("imageOffsetY", imageOffsetY.toDouble())
        put("overlayColorHex", overlayColorHex)
        put("overlayOpacity", overlayOpacity.toDouble())
        put("surfaceColorHex", surfaceColorHex)
        put("navBarColorHex", navBarColorHex)
        put("borderColorHex", borderColorHex)
        put("borderWidthDp", borderWidthDp.toDouble())
        put("cornerRadiusDp", cornerRadiusDp.toDouble())
        put("panelAlpha", panelAlpha.toDouble())
        put("density", density.storageKey)
        put("primaryColorHex", primaryColorHex)
        put("onPrimaryColorHex", onPrimaryColorHex)
        put("iconColorHex", iconColorHex)
        put("selectedIndicatorHex", selectedIndicatorHex)
        put("unselectedContentHex", unselectedContentHex)
        put("fontId", fontId.storageKey)
        put("textColorHex", textColorHex)
        put("secondaryTextColorHex", secondaryTextColorHex)
        put("fontScale", fontScale.toDouble())
        put("letterSpacingSp", letterSpacingSp.toDouble())
        put("headlineWeight", headlineWeight)
        put("reducedMotion", reducedMotion)
        put("assistantName", assistantName)
        put("assistantLanguage", assistantLanguage)
        put("assistantCompactBubbles", assistantCompactBubbles)
    }

    companion object {
        fun fromJson(obj: JSONObject): AppThemeConfig = AppThemeConfig(
            useDefaultPalette = obj.optBoolean("useDefaultPalette", true),
            backgroundType = AppBackgroundType.fromKey(obj.optString("backgroundType")),
            backgroundColorHex = obj.optLong("backgroundColorHex", 0xFF0A0A0AL),
            gradientStartHex = obj.optLong("gradientStartHex", 0xFF0A0A0AL),
            gradientEndHex = obj.optLong("gradientEndHex", 0xFF232323L),
            gradientAngleDeg = obj.optDouble("gradientAngleDeg", 135.0).toFloat(),
            backgroundImagePath = obj.optString("backgroundImagePath").takeIf { it.isNotBlank() },
            imageScaleMode = TimerImageScaleMode.fromKey(obj.optString("imageScaleMode")),
            imageZoom = obj.optDouble("imageZoom", 1.0).toFloat().coerceIn(1f, 2.5f),
            imageOffsetX = obj.optDouble("imageOffsetX", 0.0).toFloat().coerceIn(-1f, 1f),
            imageOffsetY = obj.optDouble("imageOffsetY", 0.0).toFloat().coerceIn(-1f, 1f),
            overlayColorHex = obj.optLong("overlayColorHex", 0xFF000000L),
            overlayOpacity = obj.optDouble("overlayOpacity", 0.55).toFloat().coerceIn(0f, 0.92f),
            surfaceColorHex = obj.optLong("surfaceColorHex", 0xFF141414L),
            navBarColorHex = obj.optLong("navBarColorHex", 0xFF0F0F0FL),
            borderColorHex = obj.optLong("borderColorHex", 0xFF2B2B2BL),
            borderWidthDp = obj.optDouble("borderWidthDp", 1.0).toFloat().coerceIn(0f, 2.5f),
            cornerRadiusDp = obj.optDouble("cornerRadiusDp", 8.0).toFloat().coerceIn(0f, 20f),
            panelAlpha = obj.optDouble("panelAlpha", 1.0).toFloat().coerceIn(0.4f, 1f),
            density = TimerDensity.fromKey(obj.optString("density")),
            primaryColorHex = obj.optLong("primaryColorHex", 0xFFF5F5F5L),
            onPrimaryColorHex = obj.optLong("onPrimaryColorHex", 0xFF0A0A0AL),
            iconColorHex = obj.optLong("iconColorHex", 0xFFE5E5E5L),
            selectedIndicatorHex = obj.optLong("selectedIndicatorHex", 0xFFF5F5F5L),
            unselectedContentHex = obj.optLong("unselectedContentHex", 0xFF9E9E9EL),
            fontId = TimerFontId.fromKey(obj.optString("fontId")),
            textColorHex = obj.optLong("textColorHex", 0xFFF5F5F5L),
            secondaryTextColorHex = obj.optLong("secondaryTextColorHex", 0xFFA3A3A3L),
            fontScale = obj.optDouble("fontScale", 1.0).toFloat().coerceIn(0.85f, 1.25f),
            letterSpacingSp = obj.optDouble("letterSpacingSp", 0.0).toFloat().coerceIn(-0.5f, 1.5f),
            headlineWeight = obj.optInt("headlineWeight", 600).coerceIn(400, 700),
            reducedMotion = obj.optBoolean("reducedMotion", false),
            assistantName = obj.optString("assistantName", "SWIFT Assistant").ifBlank { "SWIFT Assistant" }.take(28),
            assistantLanguage = obj.optString("assistantLanguage", "en").ifBlank { "en" },
            assistantCompactBubbles = obj.optBoolean("assistantCompactBubbles", false),
        )
    }
}
