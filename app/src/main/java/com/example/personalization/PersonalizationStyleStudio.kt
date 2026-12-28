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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.outlined.VolumeOff
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.components.HairlinePanel
import com.example.ui.components.SectionHeader
import com.example.ui.theme.SwiftCubeSpacing
import kotlin.math.roundToInt

/**
 * Interactive v1.0.6 Custom UI Design & Blend Studio:
 * - One-tap Style Mix presets (Glass + Gradient, Liquid Crystal, Soft Pill, Brutalist, etc.)
 * - Selectable Glass Type (Frosted, Liquid Clear, Tinted Glow, Smoked Dark, Crystal Edge)
 * - Multi-select Blendable UI Style Layers (merge any combination together!)
 * - Real-time interactive preview showing card, pill badge, primary & secondary buttons
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PersonalizationUiStyleStudioSection(
    cfg: AppThemeConfig,
    onUpdatePreview: ((AppThemeConfig) -> AppThemeConfig) -> Unit,
) {
    val activeLayers = cfg.activeStyleLayers
    val activeMixSummary = if (activeLayers.isEmpty()) {
        if (cfg.useDefaultPalette) "Default Rounded" else cfg.hudBarFillStyle.label
    } else {
        activeLayers.joinToString(" + ") { it.label }
    }

    Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md)) {
        SectionHeader(title = "Live UI Style Preview", trailing = activeMixSummary)

        // Vibrant preview backdrop so glass + gradient transparency is immediately visible
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(
                    Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.38f),
                            Color(0xFF0E0B1EL),
                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.42f),
                        ),
                    ),
                )
                .padding(SwiftCubeSpacing.Base)
                .testTag("ui_style_live_preview"),
        ) {
            BlendSurfaceBox(
                config = cfg.copy(useDefaultPalette = false),
                baseColor = Color(cfg.surfaceColorHex.toInt()),
                borderColor = Color(cfg.borderColorHex.toInt()),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(SwiftCubeSpacing.Base),
                    verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = cfg.glassType.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.78f),
                            )
                            Text(
                                text = activeMixSummary,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.16f))
                                .border(1.dp, Color.White.copy(alpha = 0.38f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                    ) {
                        BlendActionButton(
                            onClick = {},
                            config = cfg.copy(useDefaultPalette = false),
                            isPrimary = true,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                text = "Primary",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = Color(PersonalizationColorMath.computeOnAccentArgb(cfg.primaryColorHex).toInt()),
                            )
                        }
                        BlendActionButton(
                            onClick = {},
                            config = cfg.copy(useDefaultPalette = false),
                            isPrimary = false,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                text = "Secondary",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White,
                            )
                        }
                    }
                }
            }
        }

        SectionHeader(title = "One-Tap Style Mixes")
        HairlinePanel {
            Column(
                modifier = Modifier.padding(SwiftCubeSpacing.Base),
                verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
            ) {
                Text(
                    text = "Quickly apply curated blends inspired by rounded pill, frosted glass, liquid gradient, neumorphic, and brutalist UI.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                    verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                ) {
                    UiStyleMixPresets.all.forEach { preset ->
                        val isMatch = !cfg.useDefaultPalette &&
                            cfg.activeStyleLayers == preset.layers.toSet() &&
                            cfg.glassType == preset.glassType
                        ThemeOptionChip(
                            label = preset.label,
                            selected = isMatch,
                            onClick = { onUpdatePreview { UiStyleMixPresets.applyTo(it, preset) } },
                            testTag = "ui_mix_${preset.id}",
                        )
                    }
                }
            }
        }

        SectionHeader(title = "Merge UI Layers", trailing = "Mix freely")
        HairlinePanel {
            Column(
                modifier = Modifier.padding(SwiftCubeSpacing.Base),
                verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
            ) {
                Text(
                    text = "Tap multiple styles to merge them together — for example Glass + Gradient, Glass + Outline, or Gradient + 3D.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                    verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                ) {
                    UiStyleLayer.entries.forEach { layer ->
                        val selected = layer in activeLayers
                        Surface(
                            onClick = { onUpdatePreview { it.toggleStyleLayer(layer) } },
                            shape = RoundedCornerShape(999.dp),
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                            ),
                            modifier = Modifier
                                .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                .testTag("ui_layer_${layer.storageKey}"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Outlined.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                                Text(
                                    text = layer.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }

        SectionHeader(title = "Glass Type")
        HairlinePanel {
            Column(
                modifier = Modifier.padding(SwiftCubeSpacing.Base),
                verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                    verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                ) {
                    GlassType.entries.forEach { gType ->
                        val selected = cfg.glassType == gType
                        ThemeOptionChip(
                            label = gType.label,
                            selected = selected,
                            onClick = {
                                onUpdatePreview { current ->
                                    val updatedLayers = (current.activeStyleLayers + UiStyleLayer.GLASS).map { it.storageKey }
                                    current.copy(
                                        useDefaultPalette = false,
                                        glassType = gType,
                                        hudBarFillStyle = HudBarFillStyle.GLASS,
                                        uiStyleLayers = updatedLayers,
                                    )
                                }
                            },
                            testTag = "glass_type_${gType.storageKey}",
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ThemeSliderRow(
                    label = "Corner roundness",
                    value = cfg.cornerRadiusDp,
                    valueRange = 0f..32f,
                    formattedValue = "${cfg.cornerRadiusDp.roundToInt()} dp",
                    testTag = "ui_corner_roundness_slider",
                    onValueChange = { r ->
                        onUpdatePreview {
                            it.copy(
                                useDefaultPalette = false,
                                cornerRadiusDp = r,
                                hudBarShape = when {
                                    r <= 8f -> HudBarShape.TILE
                                    r >= 22f -> HudBarShape.BUBBLE
                                    else -> HudBarShape.ROUNDED
                                },
                            )
                        }
                    },
                )
                ThemeSliderRow(
                    label = "Glass sheen & frost",
                    value = cfg.glassFrostIntensity,
                    valueRange = 0f..1f,
                    formattedValue = formatPercent(cfg.glassFrostIntensity),
                    testTag = "ui_glass_frost_slider",
                    onValueChange = { frost ->
                        onUpdatePreview { it.copy(useDefaultPalette = false, glassFrostIntensity = frost) }
                    },
                )
                ThemeSliderRow(
                    label = "Surface / bar opacity",
                    value = cfg.hudFillOpacity,
                    valueRange = 0.14f..1f,
                    formattedValue = formatPercent(cfg.hudFillOpacity),
                    testTag = "ui_bar_opacity_slider",
                    onValueChange = { alpha ->
                        onUpdatePreview { it.copy(useDefaultPalette = false, hudFillOpacity = alpha) }
                    },
                )
            }
        }
    }
}

/**
 * Lossless Live Video Wallpaper section — preserves 100% original video quality
 * with exact aspect-ratio scaling (Same as Wallpaper cover or Exact Fit without cropping).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PersonalizationLiveVideoSection(
    cfg: AppThemeConfig,
    onPickVideo: () -> Unit,
    onClearVideo: () -> Unit,
    onUpdatePreview: ((AppThemeConfig) -> AppThemeConfig) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md)) {
        SectionHeader(title = "Live Video Wallpaper", trailing = "Original quality")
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
                        onClick = onPickVideo,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                            .testTag("wallpaper_pick_video_btn"),
                    ) {
                        Icon(Icons.Outlined.VideoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Import Live Video")
                    }
                    if (!cfg.backgroundVideoPath.isNullOrBlank()) {
                        OutlinedButton(
                            onClick = onClearVideo,
                            modifier = Modifier
                                .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                .testTag("wallpaper_remove_video_btn"),
                        ) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Remove")
                        }
                    }
                }
                Text(
                    text = "Copied byte-for-byte with zero re-encoding — keeps full original resolution, FPS, and sharpness, scaled proportionally to fit your screen just like a normal wallpaper.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                if (!cfg.backgroundVideoPath.isNullOrBlank()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text("Screen fit mode", style = MaterialTheme.typography.titleSmall)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                        verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                    ) {
                        LiveWallpaperFitMode.entries.forEach { mode ->
                            ThemeOptionChip(
                                label = mode.label,
                                selected = cfg.liveWallpaperFitMode == mode,
                                onClick = {
                                    onUpdatePreview {
                                        it.copy(
                                            backgroundType = AppBackgroundType.LIVE_VIDEO,
                                            liveWallpaperFitMode = mode,
                                        )
                                    }
                                },
                                testTag = "live_video_fit_${mode.storageKey}",
                            )
                        }
                    }
                    ThemeSwitchRow(
                        title = "Mute video audio",
                        subtitle = if (cfg.liveWallpaperMuted) "Silent loop (recommended)" else "Plays original video audio",
                        checked = cfg.liveWallpaperMuted,
                        onCheckedChange = { muted -> onUpdatePreview { it.copy(liveWallpaperMuted = muted) } },
                        testTag = "live_video_mute_switch",
                    )
                    ThemeSliderRow(
                        label = "Dim overlay for text clarity",
                        value = cfg.overlayOpacity,
                        valueRange = 0f..0.85f,
                        formattedValue = formatPercent(cfg.overlayOpacity),
                        onValueChange = { op -> onUpdatePreview { it.copy(overlayOpacity = op) } },
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = if (cfg.liveWallpaperMuted) Icons.Outlined.VolumeOff else Icons.Outlined.VolumeUp,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = if (cfg.isUsingLiveWallpaper) "Active · loops smoothly & pauses when app backgrounds" else "Saved · tap Apply to activate live video",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
