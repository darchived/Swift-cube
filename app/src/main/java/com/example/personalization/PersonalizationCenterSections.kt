package com.example.personalization

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.ThemeMode
import com.example.timer.model.TimePrecision
import com.example.timer.model.TimerImageScaleMode
import com.example.ui.components.HairlinePanel
import com.example.ui.components.SectionHeader
import com.example.ui.theme.SwiftCubeSpacing
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Appearance & Accent Color section for SWIFT CUBE v1.0.2 Personalization Center.
 * Accent colors only theme UI controls — Rubik's Cube sticker colors remain untouched.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PersonalizationAccentSection(
    cfg: AppThemeConfig,
    themeMode: ThemeMode,
    isDarkTheme: Boolean,
    onSelectThemeMode: ((ThemeMode) -> Unit)?,
    onUpdatePreview: ((AppThemeConfig) -> AppThemeConfig) -> Unit,
) {
    var customHexInput by remember(cfg.customAccentHex) {
        mutableStateOf(PersonalizationColorMath.formatHexRgb(cfg.customAccentHex))
    }
    val parsedCustom = remember(customHexInput) {
        PersonalizationColorMath.parseHexColorOrNull(customHexInput)
    }
    val (accentArgb, onAccentArgb) = remember(cfg, isDarkTheme) {
        cfg.resolveAccentPair(isDarkTheme)
    }
    val contrastRatio = remember(accentArgb, onAccentArgb) {
        PersonalizationColorMath.contrastRatio(onAccentArgb, accentArgb)
    }

    Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md)) {
        if (onSelectThemeMode != null) {
            SectionHeader(title = "Theme Mode")
            HairlinePanel {
                Column(
                    modifier = Modifier.padding(SwiftCubeSpacing.Base),
                    verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                    ) {
                        ThemeMode.entries.forEach { mode ->
                            Box(modifier = Modifier.weight(1f)) {
                                ThemeOptionChip(
                                    label = mode.label,
                                    selected = themeMode == mode,
                                    onClick = { onSelectThemeMode(mode) },
                                    testTag = "personalization_theme_mode_${mode.storageKey}",
                                )
                            }
                        }
                    }
                    Text(
                        text = "Light, Dark, or follow system appearance.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        SectionHeader(title = "Accent Color")
        HairlinePanel {
            Column(
                modifier = Modifier.padding(SwiftCubeSpacing.Base),
                verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
            ) {
                Text(
                    text = "Applies across buttons, toggles, active tabs, and highlights. Cube sticker colors are never altered.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                    verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                ) {
                    AccentColorPreset.entries.forEach { preset ->
                        val selected = cfg.accentPreset == preset
                        val swatchColor = Color(preset.resolveArgb(isDarkTheme, cfg.customAccentHex).toInt())
                        Surface(
                            onClick = {
                                onUpdatePreview { it.copy(accentPreset = preset) }
                            },
                            shape = MaterialTheme.shapes.small,
                            color = if (selected) {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            },
                            border = BorderStroke(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                },
                            ),
                            modifier = Modifier
                                .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                .testTag("accent_preset_${preset.storageKey}")
                                .semantics { contentDescription = "${preset.label} accent color" },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(swatchColor)
                                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Outlined.Check,
                                            contentDescription = null,
                                            tint = Color(PersonalizationColorMath.computeOnAccentArgb(preset.resolveArgb(isDarkTheme, cfg.customAccentHex)).toInt()),
                                            modifier = Modifier.size(12.dp),
                                        )
                                    }
                                }
                                Text(
                                    text = preset.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }

                if (cfg.accentPreset == AccentColorPreset.CUSTOM) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                    ) {
                        OutlinedTextField(
                            value = customHexInput,
                            onValueChange = { raw ->
                                customHexInput = raw.take(9)
                                val valid = PersonalizationColorMath.parseHexColorOrNull(raw)
                                if (valid != null) {
                                    onUpdatePreview { it.copy(customAccentHex = valid) }
                                }
                            },
                            label = { Text("Custom Hex (#RRGGBB)") },
                            singleLine = true,
                            isError = parsedCustom == null,
                            supportingText = {
                                Text(
                                    if (parsedCustom == null) {
                                        "Enter a valid 6-digit hex color (e.g. #3B82F6)."
                                    } else {
                                        "Contrast ratio: ${String.format(Locale.US, "%.1f", contrastRatio)}:1"
                                    },
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("accent_custom_hex_input"),
                        )
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color(accentArgb.toInt()))
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
                        )
                    }
                } else {
                    Text(
                        text = "Active contrast: ${String.format(Locale.US, "%.1f", contrastRatio)}:1 (WCAG accessible text pairing)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ThemeSwitchRow(
                    title = "Use default SWIFT monochrome palette",
                    subtitle = "Turn off when customizing raw background, surface, and typography colors.",
                    checked = cfg.useDefaultPalette,
                    onCheckedChange = { useDef ->
                        onUpdatePreview {
                            it.copy(
                                useDefaultPalette = useDef,
                                backgroundType = if (useDef && it.backgroundType != AppBackgroundType.IMAGE) {
                                    AppBackgroundType.THEME_DEFAULT
                                } else {
                                    it.backgroundType
                                },
                            )
                        }
                    },
                    testTag = "theme_toggle_default_palette",
                )
            }
        }
    }
}

/**
 * Curated built-in wallpapers + zero-permission Android Photo Picker custom image controls.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PersonalizationWallpaperSection(
    cfg: AppThemeConfig,
    onPickPhoto: () -> Unit,
    onClearCustomPhoto: () -> Unit,
    onUpdatePreview: ((AppThemeConfig) -> AppThemeConfig) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md)) {
        SectionHeader(title = "Built-In Wallpapers")
        HairlinePanel {
            Column(
                modifier = Modifier.padding(SwiftCubeSpacing.Base),
                verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
            ) {
                Text(
                    text = "Locally rendered monochrome and dark backdrops — instant, static, and offline-ready.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                    verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                ) {
                    WallpaperId.entries.forEach { wp ->
                        val isSelected = !cfg.isUsingCustomWallpaper && cfg.resolvedWallpaper == wp
                        Column(
                            modifier = Modifier
                                .width(98.dp)
                                .clip(MaterialTheme.shapes.small)
                                .clickable {
                                    onUpdatePreview {
                                        it.copy(
                                            selectedWallpaperId = wp.storageKey,
                                            backgroundType = AppBackgroundType.THEME_DEFAULT,
                                            useDefaultPalette = true,
                                        )
                                    }
                                }
                                .testTag("wallpaper_swatch_${wp.storageKey}"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(58.dp)
                                    .clip(MaterialTheme.shapes.small)
                                    .border(
                                        width = if (isSelected) 2.dp else 1.dp,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.outlineVariant
                                        },
                                        shape = MaterialTheme.shapes.small,
                                    ),
                            ) {
                                BuiltInWallpaperLayer(wallpaperId = wp)
                                if (isSelected) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.primary,
                                        shape = CircleShape,
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(4.dp)
                                            .size(18.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Check,
                                            contentDescription = "Selected wallpaper",
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.padding(2.dp),
                                        )
                                    }
                                }
                            }
                            Text(
                                text = wp.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        SectionHeader(title = "Custom Photo Wallpaper")
        HairlinePanel {
            Column(
                modifier = Modifier.padding(SwiftCubeSpacing.Base),
                verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                ) {
                    Button(
                        onClick = onPickPhoto,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                            .testTag("wallpaper_pick_photo_btn"),
                    ) {
                        Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Import Photo")
                    }
                    if (!cfg.backgroundImagePath.isNullOrBlank()) {
                        OutlinedButton(
                            onClick = onClearCustomPhoto,
                            modifier = Modifier
                                .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                .testTag("wallpaper_remove_photo_btn"),
                        ) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Remove")
                        }
                    }
                }
                Text(
                    text = "Uses Android Photo Picker (zero storage permission required). Images are downscaled and stored privately on this device only.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                if (cfg.isUsingCustomWallpaper) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TimerImageScaleMode.entries.forEach { mode ->
                            ThemeOptionChip(
                                label = mode.label,
                                selected = cfg.imageScaleMode == mode,
                                onClick = { onUpdatePreview { it.copy(imageScaleMode = mode) } },
                            )
                        }
                    }
                    ThemeSliderRow("Zoom / Crop", cfg.imageZoom, 1f..2.5f, "${String.format(Locale.US, "%.1f", cfg.imageZoom)}×") { z ->
                        onUpdatePreview { it.copy(imageZoom = z) }
                    }
                    ThemeSliderRow("Horizontal offset", cfg.imageOffsetX, -1f..1f, "${(cfg.imageOffsetX * 100).roundToInt()}%") { ox ->
                        onUpdatePreview { it.copy(imageOffsetX = ox) }
                    }
                    ThemeSliderRow("Vertical offset", cfg.imageOffsetY, -1f..1f, "${(cfg.imageOffsetY * 100).roundToInt()}%") { oy ->
                        onUpdatePreview { it.copy(imageOffsetY = oy) }
                    }
                    ThemeSliderRow("Dim overlay", cfg.overlayOpacity, 0f..0.92f, formatPercent(cfg.overlayOpacity)) { op ->
                        onUpdatePreview { it.copy(overlayOpacity = op) }
                    }
                    TextButton(
                        onClick = {
                            onUpdatePreview {
                                it.copy(
                                    imageZoom = 1f,
                                    imageOffsetX = 0f,
                                    imageOffsetY = 0f,
                                    imageScaleMode = TimerImageScaleMode.CROP,
                                )
                            }
                        },
                        modifier = Modifier.heightIn(min = SwiftCubeSpacing.MinTouchTarget),
                    ) {
                        Icon(Icons.Outlined.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Reset Crop & Position")
                    }
                }
            }
        }

        SectionHeader(title = "Backdrop Tuning")
        HairlinePanel {
            Column(
                modifier = Modifier.padding(SwiftCubeSpacing.Base),
                verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
            ) {
                ThemeSliderRow(
                    label = "Brightness",
                    value = cfg.wallpaperBrightness,
                    valueRange = 0.25f..1.4f,
                    formattedValue = formatPercent(cfg.wallpaperBrightness),
                    onValueChange = { b -> onUpdatePreview { it.copy(wallpaperBrightness = b) } },
                )
                ThemeSliderRow(
                    label = "Opacity",
                    value = cfg.wallpaperOpacity,
                    valueRange = 0f..1f,
                    formattedValue = formatPercent(cfg.wallpaperOpacity),
                    onValueChange = { op -> onUpdatePreview { it.copy(wallpaperOpacity = op) } },
                )
                ThemeSliderRow(
                    label = "Blur (Android 12+)",
                    value = cfg.wallpaperBlurDp,
                    valueRange = 0f..20f,
                    formattedValue = "${cfg.wallpaperBlurDp.roundToInt()} dp",
                    onValueChange = { blur -> onUpdatePreview { it.copy(wallpaperBlurDp = blur) } },
                )
            }
        }
    }
}

/**
 * Auto Track (Camera Solve Mode) presentation controls.
 * Strictly visual — never alters the CameraX analysis feed or authoritative CubeState.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PersonalizationAutoTrackSection(
    cfg: AppThemeConfig,
    onUpdatePreview: ((AppThemeConfig) -> AppThemeConfig) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md)) {
        SectionHeader(title = "3D Tracked Cube Appearance")
        HairlinePanel {
            Column(
                modifier = Modifier.padding(SwiftCubeSpacing.Base),
                verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
            ) {
                Text(
                    text = "Adjust how the synchronized cube appears inside Auto Track. Real camera recognition remains completely unchanged.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Text("Cube size presets", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                    listOf("Compact" to 0.8f, "Standard" to 1.0f, "Large" to 1.25f).forEach { (label, scale) ->
                        ThemeOptionChip(
                            label = label,
                            selected = kotlin.math.abs(cfg.arCubeScale - scale) < 0.04f,
                            onClick = { onUpdatePreview { it.copy(arCubeScale = scale) } },
                            testTag = "autotrack_scale_${label.lowercase()}",
                        )
                    }
                }
                ThemeSliderRow(
                    label = "Custom scale",
                    value = cfg.arCubeScale,
                    valueRange = 0.65f..1.45f,
                    formattedValue = "${String.format(Locale.US, "%.2f", cfg.arCubeScale)}×",
                    onValueChange = { s -> onUpdatePreview { it.copy(arCubeScale = s) } },
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text("Rendering style", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                    AutoTrackCubeStyle.entries.forEach { style ->
                        ThemeOptionChip(
                            label = style.label,
                            selected = cfg.arRenderingStyle == style,
                            onClick = { onUpdatePreview { it.copy(arRenderingStyle = style) } },
                            testTag = "autotrack_style_${style.storageKey}",
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ThemeSliderRow(
                    label = "Horizontal position",
                    value = cfg.arCubePositionX,
                    valueRange = -1f..1f,
                    formattedValue = "${(cfg.arCubePositionX * 100).roundToInt()}%",
                    onValueChange = { x -> onUpdatePreview { it.copy(arCubePositionX = x) } },
                )
                ThemeSliderRow(
                    label = "Vertical position",
                    value = cfg.arCubePositionY,
                    valueRange = -1f..1f,
                    formattedValue = "${(cfg.arCubePositionY * 100).roundToInt()}%",
                    onValueChange = { y -> onUpdatePreview { it.copy(arCubePositionY = y) } },
                )
                TextButton(
                    onClick = { onUpdatePreview { it.copy(arCubePositionX = 0f, arCubePositionY = 0f) } },
                    modifier = Modifier.heightIn(min = SwiftCubeSpacing.MinTouchTarget),
                ) {
                    Icon(Icons.Outlined.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Reset Cube Position")
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ThemeSliderRow(
                    label = "Lighting intensity",
                    value = cfg.arLightingIntensity,
                    valueRange = 0f..1f,
                    formattedValue = formatPercent(cfg.arLightingIntensity),
                    onValueChange = { l -> onUpdatePreview { it.copy(arLightingIntensity = l) } },
                )
                ThemeSliderRow(
                    label = "Shadow strength",
                    value = cfg.arShadowIntensity,
                    valueRange = 0f..1f,
                    formattedValue = formatPercent(cfg.arShadowIntensity),
                    onValueChange = { sh -> onUpdatePreview { it.copy(arShadowIntensity = sh) } },
                )
            }
        }

        SectionHeader(title = "Environment & Overlays")
        HairlinePanel {
            Column(
                modifier = Modifier.padding(SwiftCubeSpacing.Base),
                verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
            ) {
                Text("Background mode", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                    AutoTrackEnvironmentMode.entries.forEach { mode ->
                        ThemeOptionChip(
                            label = mode.label,
                            selected = cfg.arEnvironmentMode == mode,
                            onClick = { onUpdatePreview { it.copy(arEnvironmentMode = mode) } },
                            testTag = "autotrack_env_${mode.storageKey}",
                        )
                    }
                }
                Text(
                    text = "Darkened View dims the camera preview visually. Wallpaper Frame places your selected wallpaper behind the 3D cube panel. Live CameraX input stays active in all modes.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ThemeSwitchRow(
                    title = "Show optional telemetry overlays",
                    subtitle = "Critical calibration, uncertain move, and camera error alerts are always shown.",
                    checked = cfg.arShowOptionalOverlays,
                    onCheckedChange = { show -> onUpdatePreview { it.copy(arShowOptionalOverlays = show) } },
                    testTag = "autotrack_optional_overlays_switch",
                )
            }
        }
    }
}

/**
 * Timer & 2D Scramble Preview presentation controls.
 * Strictly visual — never alters TimerEngine timing math or ScrambleService state.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PersonalizationTimerSection(
    cfg: AppThemeConfig,
    onUpdatePreview: ((AppThemeConfig) -> AppThemeConfig) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md)) {
        SectionHeader(title = "Timer Presentation")
        HairlinePanel {
            Column(
                modifier = Modifier.padding(SwiftCubeSpacing.Base),
                verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
            ) {
                ThemeSliderRow(
                    label = "Timer text size",
                    value = cfg.timerTextSizeSp,
                    valueRange = 36f..104f,
                    formattedValue = "${cfg.timerTextSizeSp.roundToInt()} sp",
                    onValueChange = { sz -> onUpdatePreview { it.copy(timerTextSizeSp = sz) } },
                )
                Text("Display precision", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                    TimePrecision.entries.forEach { prec ->
                        ThemeOptionChip(
                            label = prec.label,
                            selected = cfg.timerDisplayPrecision == prec,
                            onClick = { onUpdatePreview { it.copy(timerDisplayPrecision = prec) } },
                            testTag = "timer_precision_${prec.storageKey}",
                        )
                    }
                }
                Text("Layout style", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                    TimerPresentationStyle.entries.forEach { style ->
                        ThemeOptionChip(
                            label = style.label,
                            selected = cfg.timerStyle == style,
                            onClick = { onUpdatePreview { it.copy(timerStyle = style) } },
                            testTag = "timer_style_${style.storageKey}",
                        )
                    }
                }
                Text(
                    text = "Minimal hides secondary hint lines while keeping digits readable. Underlying solve timing stays millisecond-accurate.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        SectionHeader(title = "2D Cube Preview")
        HairlinePanel {
            Column(
                modifier = Modifier.padding(SwiftCubeSpacing.Base),
                verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
            ) {
                ThemeSwitchRow(
                    title = "Enable compact 2D cube preview",
                    subtitle = "Displays an unfolded 2D net synchronized with the authoritative cube state.",
                    checked = cfg.scramblePreviewEnabled,
                    onCheckedChange = { enabled -> onUpdatePreview { it.copy(scramblePreviewEnabled = enabled) } },
                    testTag = "preview_2d_enabled_switch",
                )
                if (cfg.scramblePreviewEnabled) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text("Preview size", style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                        PreviewSizePreset.entries.forEach { preset ->
                            ThemeOptionChip(
                                label = preset.label,
                                selected = cfg.scramblePreviewSize == preset,
                                onClick = { onUpdatePreview { it.copy(scramblePreviewSize = preset) } },
                                testTag = "preview_2d_size_${preset.storageKey}",
                            )
                        }
                    }
                    Text("Preview position in Auto Track", style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                        PreviewPositionPreset.entries.forEach { pos ->
                            ThemeOptionChip(
                                label = pos.label,
                                selected = cfg.scramblePreviewPosition == pos,
                                onClick = { onUpdatePreview { it.copy(scramblePreviewPosition = pos) } },
                                testTag = "preview_2d_pos_${pos.storageKey}",
                            )
                        }
                    }
                }
            }
        }
    }
}
