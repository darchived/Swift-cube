package com.example.playground

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.example.personalization.ThemeColorSwatchRow
import com.example.personalization.ThemeOptionChip
import com.example.personalization.ThemeSliderRow
import com.example.personalization.ThemeSwitchRow
import com.example.personalization.formatPercent
import com.example.ui.components.HairlinePanel
import com.example.ui.components.SectionHeader
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.SwiftCubeSpacing
import kotlin.math.roundToInt

private enum class CubeAppearanceTab(val label: String) {
    COLORS("Colors"),
    STYLE("Style"),
    SCENE("Scene"),
    PRESETS("Presets"),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CubeAppearanceScreen(
    uiState: PlaygroundUiState,
    viewModel: PlaygroundViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedTab by remember { mutableStateOf(CubeAppearanceTab.COLORS) }
    var previewPreset by remember { mutableStateOf<CubeAppearancePreset?>(null) }
    var saveDialogOpen by remember { mutableStateOf(false) }
    var importDialogOpen by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<CubeAppearancePreset?>(null) }
    var deleteTarget by remember { mutableStateOf<CubeAppearancePreset?>(null) }

    val clipboard = LocalClipboardManager.current
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) viewModel.setBackgroundImageFromUri(uri)
    }

    val previewAppearance = previewPreset?.config ?: uiState.appearance

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(horizontal = SwiftCubeSpacing.Xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("cube_appearance_back"),
            ) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Cube Appearance",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = previewPreset?.let { "Previewing: ${it.name}" } ?: "Applies live to the 3D playground",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(
                onClick = {
                    previewPreset = null
                    viewModel.resetAppearanceToDefault()
                },
                modifier = Modifier.testTag("cube_appearance_reset"),
            ) {
                Icon(Icons.Outlined.RestartAlt, contentDescription = "Reset cube appearance")
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Live 3D Preview
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
                .padding(SwiftCubeSpacing.Md)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape = MaterialTheme.shapes.medium)
                .background(MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.medium),
        ) {
            InteractiveCube3D(
                cubeState = uiState.cubeState,
                appearance = previewAppearance,
                cameraState = uiState.cameraState,
                onCameraChanged = viewModel::updateCamera,
                interactionMode = CubeInteractionMode.ORBIT,
            )
            previewPreset?.let { pending ->
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.92f))
                        .padding(horizontal = SwiftCubeSpacing.Sm, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Preview: ${pending.name}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = { previewPreset = null }) { Text("Cancel") }
                        Button(onClick = {
                            viewModel.applyAppearancePreset(pending)
                            previewPreset = null
                        }) { Text("Apply") }
                    }
                }
            }
        }

        // Tabs
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)) {
            CubeAppearanceTab.entries.forEach { tab ->
                val selected = selectedTab == tab
                Column(modifier = Modifier.weight(1f)) {
                    Surface(
                        onClick = { selectedTab = tab },
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                            .testTag("cube_appearance_tab_${tab.name.lowercase()}"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp)
                            .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface),
                    )
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(SwiftCubeSpacing.Base),
            verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
        ) {
            val cfg = uiState.appearance
            when (selectedTab) {
                CubeAppearanceTab.COLORS -> {
                    HairlinePanel {
                        Column(
                            modifier = Modifier.padding(SwiftCubeSpacing.Base),
                            verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
                        ) {
                            SectionHeader(title = "Individual face colors")
                            ThemeColorSwatchRow("Up (U)", cfg.uColorHex, CubeFaceColorSwatches) { hex ->
                                viewModel.updateAppearance { it.copy(uColorHex = hex) }
                            }
                            ThemeColorSwatchRow("Front (F)", cfg.fColorHex, CubeFaceColorSwatches) { hex ->
                                viewModel.updateAppearance { it.copy(fColorHex = hex) }
                            }
                            ThemeColorSwatchRow("Right (R)", cfg.rColorHex, CubeFaceColorSwatches) { hex ->
                                viewModel.updateAppearance { it.copy(rColorHex = hex) }
                            }
                            ThemeColorSwatchRow("Down (D)", cfg.dColorHex, CubeFaceColorSwatches) { hex ->
                                viewModel.updateAppearance { it.copy(dColorHex = hex) }
                            }
                            ThemeColorSwatchRow("Left (L)", cfg.lColorHex, CubeFaceColorSwatches) { hex ->
                                viewModel.updateAppearance { it.copy(lColorHex = hex) }
                            }
                            ThemeColorSwatchRow("Back (B)", cfg.bColorHex, CubeFaceColorSwatches) { hex ->
                                viewModel.updateAppearance { it.copy(bColorHex = hex) }
                            }
                        }
                    }
                    HairlinePanel {
                        Column(
                            modifier = Modifier.padding(SwiftCubeSpacing.Base),
                            verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
                        ) {
                            SectionHeader(title = "Cube body & border")
                            ThemeColorSwatchRow("Body / plastic color", cfg.bodyColorHex, CubeFaceColorSwatches) { hex ->
                                viewModel.updateAppearance { it.copy(bodyColorHex = hex) }
                            }
                            ThemeColorSwatchRow("Sticker border color", cfg.borderColorHex, CubeFaceColorSwatches) { hex ->
                                viewModel.updateAppearance { it.copy(borderColorHex = hex) }
                            }
                        }
                    }
                }

                CubeAppearanceTab.STYLE -> {
                    HairlinePanel {
                        Column(
                            modifier = Modifier.padding(SwiftCubeSpacing.Base),
                            verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
                        ) {
                            SectionHeader(title = "Rendering style")
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                                verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                            ) {
                                CubeRenderingStyle.entries.forEach { style ->
                                    ThemeOptionChip(
                                        label = style.label,
                                        selected = cfg.renderingStyle == style,
                                        onClick = { viewModel.updateAppearance { it.copy(renderingStyle = style) } },
                                    )
                                }
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                            SectionHeader(title = "Sticker style")
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                                verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                            ) {
                                CubeStickerStyle.entries.forEach { style ->
                                    ThemeOptionChip(
                                        label = style.label,
                                        selected = cfg.stickerStyle == style,
                                        onClick = { viewModel.updateAppearance { it.copy(stickerStyle = style) } },
                                    )
                                }
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                            ThemeSliderRow(
                                label = "Sticker border width",
                                value = cfg.borderWidth,
                                valueRange = 0f..3.5f,
                                formattedValue = "${String.format("%.1f", cfg.borderWidth)} px",
                                onValueChange = { v -> viewModel.updateAppearance { it.copy(borderWidth = v) } },
                            )
                            ThemeSliderRow(
                                label = "Sticker spacing",
                                value = cfg.stickerSpacing,
                                valueRange = 0.01f..0.16f,
                                formattedValue = formatPercent(cfg.stickerSpacing * 6f),
                                onValueChange = { v -> viewModel.updateAppearance { it.copy(stickerSpacing = v) } },
                            )
                            ThemeSliderRow(
                                label = "Sticker rounding",
                                value = cfg.stickerRounding,
                                valueRange = 0f..0.45f,
                                formattedValue = formatPercent(cfg.stickerRounding / 0.45f),
                                onValueChange = { v -> viewModel.updateAppearance { it.copy(stickerRounding = v) } },
                            )
                            ThemeSwitchRow(
                                title = "Face-turn touch gestures",
                                subtitle = "Allow dragging facelets in Turn mode",
                                checked = cfg.turnGesturesEnabled,
                                onCheckedChange = { enabled ->
                                    viewModel.updateAppearance { it.copy(turnGesturesEnabled = enabled) }
                                },
                            )
                        }
                    }
                }

                CubeAppearanceTab.SCENE -> {
                    HairlinePanel {
                        Column(
                            modifier = Modifier.padding(SwiftCubeSpacing.Base),
                            verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
                        ) {
                            SectionHeader(title = "Viewport background")
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                                verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                            ) {
                                CubeBackgroundMode.entries.forEach { mode ->
                                    ThemeOptionChip(
                                        label = mode.label,
                                        selected = cfg.backgroundMode == mode,
                                        onClick = { viewModel.updateAppearance { it.copy(backgroundMode = mode) } },
                                    )
                                }
                            }
                            when (cfg.backgroundMode) {
                                CubeBackgroundMode.SOLID -> {
                                    ThemeColorSwatchRow("Background color", cfg.backgroundColorHex) { hex ->
                                        viewModel.updateAppearance { it.copy(backgroundColorHex = hex) }
                                    }
                                }
                                CubeBackgroundMode.GRADIENT -> {
                                    ThemeColorSwatchRow("Top color", cfg.gradientStartHex) { hex ->
                                        viewModel.updateAppearance { it.copy(gradientStartHex = hex) }
                                    }
                                    ThemeColorSwatchRow("Bottom color", cfg.gradientEndHex) { hex ->
                                        viewModel.updateAppearance { it.copy(gradientEndHex = hex) }
                                    }
                                }
                                CubeBackgroundMode.IMAGE -> {
                                    Row(horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                                        Button(
                                            onClick = {
                                                photoPicker.launch(
                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                                )
                                            },
                                            modifier = Modifier.heightIn(min = SwiftCubeSpacing.MinTouchTarget),
                                        ) {
                                            Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Choose Photo")
                                        }
                                        if (cfg.backgroundImagePath != null) {
                                            OutlinedButton(
                                                onClick = viewModel::clearBackgroundImage,
                                                modifier = Modifier.heightIn(min = SwiftCubeSpacing.MinTouchTarget),
                                            ) {
                                                Text("Remove")
                                            }
                                        }
                                    }
                                    ThemeSliderRow(
                                        label = "Dark overlay",
                                        value = cfg.backgroundOverlayAlpha,
                                        valueRange = 0f..0.85f,
                                        formattedValue = formatPercent(cfg.backgroundOverlayAlpha),
                                        onValueChange = { v -> viewModel.updateAppearance { it.copy(backgroundOverlayAlpha = v) } },
                                    )
                                }
                                CubeBackgroundMode.THEME -> {
                                    Text(
                                        text = "Follows your active SWIFT CUBE app theme background.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    HairlinePanel {
                        Column(
                            modifier = Modifier.padding(SwiftCubeSpacing.Base),
                            verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
                        ) {
                            SectionHeader(title = "Lighting, shadows & motion")
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                                verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                            ) {
                                CubeLightingPreset.entries.forEach { preset ->
                                    ThemeOptionChip(
                                        label = preset.label,
                                        selected = cfg.lightingPreset == preset,
                                        onClick = { viewModel.updateAppearance { it.copy(lightingPreset = preset) } },
                                    )
                                }
                            }
                            ThemeSliderRow(
                                label = "Lighting intensity",
                                value = cfg.lightingIntensity,
                                valueRange = 0f..1f,
                                formattedValue = formatPercent(cfg.lightingIntensity),
                                onValueChange = { v -> viewModel.updateAppearance { it.copy(lightingIntensity = v) } },
                            )
                            ThemeSwitchRow(
                                title = "Contact shadow",
                                subtitle = "Subtle shadow beneath the cube",
                                checked = cfg.showShadow,
                                onCheckedChange = { show -> viewModel.updateAppearance { it.copy(showShadow = show) } },
                            )
                            ThemeSliderRow(
                                label = "Turn animation duration",
                                value = cfg.animationSpeedMs.toFloat(),
                                valueRange = 60f..600f,
                                formattedValue = "${cfg.animationSpeedMs} ms",
                                onValueChange = { v ->
                                    viewModel.updateAppearance { it.copy(animationSpeedMs = v.roundToInt()) }
                                },
                            )
                            OutlinedButton(
                                onClick = viewModel::captureCurrentCameraAsDefault,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = SwiftCubeSpacing.MinTouchTarget),
                            ) {
                                Text("Save Current Camera Angle as Default")
                            }
                        }
                    }
                }

                CubeAppearanceTab.PRESETS -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                    ) {
                        Button(
                            onClick = { saveDialogOpen = true },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                .testTag("cube_save_preset_button"),
                        ) {
                            Text("Save Preset")
                        }
                        OutlinedButton(
                            onClick = { importDialogOpen = true },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = SwiftCubeSpacing.MinTouchTarget),
                        ) {
                            Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Import")
                        }
                    }

                    OutlinedButton(
                        onClick = viewModel::exportCurrentAppearanceJson,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = SwiftCubeSpacing.MinTouchTarget),
                    ) {
                        Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Export Current Cube Config JSON")
                    }

                    SectionHeader(title = "Presets", trailing = "${uiState.allPresets.size}")
                    HairlinePanel {
                        uiState.allPresets.forEachIndexed { idx, preset ->
                            val isActive = uiState.activePresetId == preset.id
                            Column(modifier = Modifier.padding(horizontal = SwiftCubeSpacing.Base, vertical = SwiftCubeSpacing.Sm)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = preset.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = buildString {
                                                append(if (preset.isBuiltIn) "Built-in" else "Custom")
                                                append(" · ${preset.config.renderingStyle.label}")
                                                if (isActive) append(" · Active")
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        TextButton(onClick = { previewPreset = preset }) { Text("Preview") }
                                        Button(onClick = {
                                            previewPreset = null
                                            viewModel.applyAppearancePreset(preset)
                                        }) { Text("Apply") }
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    TextButton(onClick = { viewModel.duplicatePreset(preset) }) {
                                        Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Duplicate")
                                    }
                                    TextButton(onClick = { viewModel.exportPresetJson(preset) }) {
                                        Text("Export")
                                    }
                                    if (!preset.isBuiltIn) {
                                        TextButton(onClick = { renameTarget = preset }) {
                                            Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Rename")
                                        }
                                        TextButton(onClick = { deleteTarget = preset }) {
                                            Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Delete")
                                        }
                                    }
                                }
                            }
                            if (idx < uiState.allPresets.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(SwiftCubeSpacing.Xl))
        }
    }

    if (saveDialogOpen) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { saveDialogOpen = false },
            title = { Text("Save Cube Preset") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Preset name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.saveCustomAppearancePreset(name)
                    saveDialogOpen = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { saveDialogOpen = false }) { Text("Cancel") } },
        )
    }

    if (importDialogOpen) {
        var raw by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { importDialogOpen = false },
            title = { Text("Import Cube Preset JSON") },
            text = {
                OutlinedTextField(
                    value = raw,
                    onValueChange = { raw = it },
                    placeholder = { Text("Paste swift_cube_appearance_v1 JSON") },
                    minLines = 4,
                    maxLines = 8,
                    textStyle = MonoCodeStyle,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (viewModel.importPresetJson(raw)) importDialogOpen = false
                }) { Text("Import") }
            },
            dismissButton = { TextButton(onClick = { importDialogOpen = false }) { Text("Cancel") } },
        )
    }

    renameTarget?.let { target ->
        var newName by remember(target.id) { mutableStateOf(target.name) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename Preset") },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.renameCustomPreset(target.id, newName)
                    renameTarget = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("Cancel") } },
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete Preset?") },
            text = { Text("Delete '${target.name}'?") },
            confirmButton = {
                Button(onClick = {
                    viewModel.deleteCustomPreset(target.id)
                    deleteTarget = null
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Cancel") } },
        )
    }

    uiState.exportedPresetJson?.let { json ->
        AlertDialog(
            onDismissRequest = viewModel::clearExportedPresetJson,
            title = { Text("Export Cube Config") },
            text = {
                OutlinedTextField(
                    value = json,
                    onValueChange = {},
                    readOnly = true,
                    textStyle = MonoCodeStyle,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    clipboard.setText(AnnotatedString(json))
                    viewModel.clearExportedPresetJson()
                }) { Text("Copy & Close") }
            },
            dismissButton = { TextButton(onClick = viewModel::clearExportedPresetJson) { Text("Close") } },
        )
    }
}
