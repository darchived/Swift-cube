package com.example.personalization

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.example.timer.model.TimerDensity
import com.example.timer.model.TimerFontId
import com.example.timer.model.TimerImageScaleMode
import com.example.ui.components.HairlinePanel
import com.example.ui.components.KeyValueRow
import com.example.ui.components.SectionHeader
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.SwiftCubeSpacing
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ThemeEditorScreen(
    uiState: ThemeUiState,
    onUpdateConfig: ((AppThemeConfig) -> AppThemeConfig) -> Unit,
    onApplyPreset: (AppThemePreset) -> Unit,
    onSaveNewPreset: (String) -> Unit,
    onRenamePreset: (String, String) -> Unit,
    onDuplicatePreset: (AppThemePreset) -> Unit,
    onDeletePreset: (String) -> Unit,
    onResetDefault: () -> Unit,
    onExportPreset: (AppThemePreset) -> Unit,
    onExportCurrent: () -> Unit,
    onClearExportedJson: () -> Unit,
    onImportJson: (String) -> Unit,
    onPickBackgroundImage: (Uri) -> Unit,
    onClearBackgroundImage: () -> Unit,
    onDismissBanner: () -> Unit,
    onBack: () -> Unit,
) {
    val cfg = uiState.config
    val clipboard = LocalClipboardManager.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var saveName by remember { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<AppThemePreset?>(null) }
    var renameText by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<AppThemePreset?>(null) }
    var showImportDialog by remember { mutableStateOf(false) }
    var importText by remember { mutableStateOf("") }
    var confirmReset by remember { mutableStateOf(false) }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri -> if (uri != null) onPickBackgroundImage(uri) }

    val tabs = listOf("Background", "Surfaces", "Controls", "Type", "Layout", "Assistant", "Themes")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        TopAppBar(
            title = { Text("Theme Editor") },
            navigationIcon = {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.heightIn(min = SwiftCubeSpacing.MinTouchTarget),
                ) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                }
            },
            actions = {
                TextButton(
                    onClick = { confirmReset = true },
                    modifier = Modifier.heightIn(min = SwiftCubeSpacing.MinTouchTarget).testTag("theme_reset_button"),
                ) {
                    Text("Reset")
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.surface,
            ),
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        uiState.statusBanner?.let { banner ->
            Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = SwiftCubeSpacing.Base, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(banner, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    IconButton(onClick = onDismissBanner, modifier = Modifier.heightIn(min = SwiftCubeSpacing.MinTouchTarget)) {
                        Icon(Icons.Outlined.Close, contentDescription = "Dismiss", modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        // Live preview card (actually reflects MaterialTheme overridden by SwiftCubeTheme in real time)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = SwiftCubeSpacing.Base, vertical = SwiftCubeSpacing.Sm),
            contentAlignment = Alignment.Center,
        ) {
            HairlinePanel(modifier = Modifier.widthIn(max = SwiftCubeSpacing.MaxContentWidth)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(SwiftCubeSpacing.Md),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
                        Text(
                            text = "LIVE APP PREVIEW",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = if (cfg.useDefaultPalette) "Default SWIFT monochrome" else "Custom global theme active",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Assistant: ${cfg.assistantName} · ${cfg.fontId.label}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.primary,
                        shape = MaterialTheme.shapes.small,
                    ) {
                        Text(
                            text = "LIVE",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }

        ScrollableTabRow(
            selectedTabIndex = selectedTab,
            containerColor = MaterialTheme.colorScheme.surface,
            edgePadding = SwiftCubeSpacing.Sm,
        ) {
            tabs.forEachIndexed { idx, title ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = { Text(title) },
                    modifier = Modifier.testTag("theme_tab_${title.lowercase()}"),
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(SwiftCubeSpacing.Base),
            verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Lg),
        ) {
            when (selectedTab) {
                0 -> { // Background
                    HairlinePanel {
                        Column(
                            modifier = Modifier.padding(SwiftCubeSpacing.Base),
                            verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
                        ) {
                            ThemeSwitchRow(
                                title = "Use default SWIFT monochrome palette",
                                subtitle = "Follows Light / Dark / System mode from Settings",
                                checked = cfg.useDefaultPalette,
                                onCheckedChange = { useDef ->
                                    onUpdateConfig {
                                        it.copy(
                                            useDefaultPalette = useDef,
                                            backgroundType = if (useDef) AppBackgroundType.THEME_DEFAULT else AppBackgroundType.SOLID,
                                        )
                                    }
                                },
                                testTag = "theme_toggle_default_palette",
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                AppBackgroundType.entries.forEach { bgType ->
                                    ThemeOptionChip(
                                        label = bgType.label,
                                        selected = cfg.backgroundType == bgType,
                                        onClick = {
                                            onUpdateConfig {
                                                it.copy(
                                                    useDefaultPalette = bgType == AppBackgroundType.THEME_DEFAULT,
                                                    backgroundType = bgType,
                                                )
                                            }
                                        },
                                    )
                                }
                            }
                            if (!cfg.useDefaultPalette && cfg.backgroundType == AppBackgroundType.SOLID) {
                                ThemeColorSwatchRow("Global background", cfg.backgroundColorHex) { hex ->
                                    onUpdateConfig { it.copy(backgroundColorHex = hex) }
                                }
                            }
                            if (!cfg.useDefaultPalette && cfg.backgroundType == AppBackgroundType.GRADIENT) {
                                ThemeColorSwatchRow("Gradient start", cfg.gradientStartHex) { hex ->
                                    onUpdateConfig { it.copy(gradientStartHex = hex) }
                                }
                                ThemeColorSwatchRow("Gradient end", cfg.gradientEndHex) { hex ->
                                    onUpdateConfig { it.copy(gradientEndHex = hex) }
                                }
                                ThemeSliderRow(
                                    label = "Gradient angle",
                                    value = cfg.gradientAngleDeg,
                                    valueRange = 0f..360f,
                                    formattedValue = "${cfg.gradientAngleDeg.roundToInt()}°",
                                    onValueChange = { deg -> onUpdateConfig { it.copy(gradientAngleDeg = deg) } },
                                )
                            }
                            if (!cfg.useDefaultPalette && cfg.backgroundType == AppBackgroundType.IMAGE) {
                                Row(horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                                    OutlinedButton(
                                        onClick = {
                                            imagePicker.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                            )
                                        },
                                        modifier = Modifier.heightIn(min = SwiftCubeSpacing.MinTouchTarget),
                                    ) { Text("Pick photo") }
                                    if (!cfg.backgroundImagePath.isNullOrBlank()) {
                                        TextButton(
                                            onClick = onClearBackgroundImage,
                                            modifier = Modifier.heightIn(min = SwiftCubeSpacing.MinTouchTarget),
                                        ) { Text("Remove") }
                                    }
                                }
                                Text(
                                    text = "Uses Android Photo Picker (no storage permission required). Images are copied privately to this device.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    TimerImageScaleMode.entries.forEach { mode ->
                                        ThemeOptionChip(
                                            label = mode.label,
                                            selected = cfg.imageScaleMode == mode,
                                            onClick = { onUpdateConfig { it.copy(imageScaleMode = mode) } },
                                        )
                                    }
                                }
                                ThemeSliderRow("Zoom", cfg.imageZoom, 1f..2.5f, "${"%.1f".format(cfg.imageZoom)}×") { z ->
                                    onUpdateConfig { it.copy(imageZoom = z) }
                                }
                                ThemeSliderRow("Overlay opacity", cfg.overlayOpacity, 0f..0.92f, formatPercent(cfg.overlayOpacity)) { op ->
                                    onUpdateConfig { it.copy(overlayOpacity = op) }
                                }
                                ThemeSliderRow("Horizontal position", cfg.imageOffsetX, -1f..1f, "${(cfg.imageOffsetX * 100).roundToInt()}%") { ox ->
                                    onUpdateConfig { it.copy(imageOffsetX = ox) }
                                }
                                ThemeSliderRow("Vertical position", cfg.imageOffsetY, -1f..1f, "${(cfg.imageOffsetY * 100).roundToInt()}%") { oy ->
                                    onUpdateConfig { it.copy(imageOffsetY = oy) }
                                }
                            }
                        }
                    }
                }

                1 -> { // Surfaces & Nav
                    HairlinePanel {
                        Column(
                            modifier = Modifier.padding(SwiftCubeSpacing.Base),
                            verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
                        ) {
                            ThemeColorSwatchRow("Surface / card color", cfg.surfaceColorHex) { hex ->
                                onUpdateConfig { it.copy(useDefaultPalette = false, surfaceColorHex = hex) }
                            }
                            ThemeColorSwatchRow("Top & bottom bars", cfg.navBarColorHex) { hex ->
                                onUpdateConfig { it.copy(useDefaultPalette = false, navBarColorHex = hex) }
                            }
                            ThemeColorSwatchRow("Borders & dividers", cfg.borderColorHex) { hex ->
                                onUpdateConfig { it.copy(useDefaultPalette = false, borderColorHex = hex) }
                            }
                            ThemeSliderRow("Panel opacity", cfg.panelAlpha, 0.4f..1f, formatPercent(cfg.panelAlpha)) { v ->
                                onUpdateConfig { it.copy(useDefaultPalette = false, panelAlpha = v) }
                            }
                            ThemeSliderRow("Border width", cfg.borderWidthDp, 0f..2.5f, "${"%.1f".format(cfg.borderWidthDp)} dp") { v ->
                                onUpdateConfig { it.copy(useDefaultPalette = false, borderWidthDp = v) }
                            }
                            ThemeSliderRow("Corner radius", cfg.cornerRadiusDp, 0f..20f, "${cfg.cornerRadiusDp.roundToInt()} dp") { v ->
                                onUpdateConfig { it.copy(useDefaultPalette = false, cornerRadiusDp = v) }
                            }
                        }
                    }
                }

                2 -> { // Controls
                    HairlinePanel {
                        Column(
                            modifier = Modifier.padding(SwiftCubeSpacing.Base),
                            verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
                        ) {
                            ThemeColorSwatchRow("Primary accent / active button", cfg.primaryColorHex) { hex ->
                                onUpdateConfig { it.copy(useDefaultPalette = false, primaryColorHex = hex, selectedIndicatorHex = hex) }
                            }
                            ThemeColorSwatchRow("Text on accent button", cfg.onPrimaryColorHex) { hex ->
                                onUpdateConfig { it.copy(useDefaultPalette = false, onPrimaryColorHex = hex) }
                            }
                            ThemeColorSwatchRow("Icon color", cfg.iconColorHex) { hex ->
                                onUpdateConfig { it.copy(useDefaultPalette = false, iconColorHex = hex) }
                            }
                            ThemeColorSwatchRow("Unselected item color", cfg.unselectedContentHex) { hex ->
                                onUpdateConfig { it.copy(useDefaultPalette = false, unselectedContentHex = hex) }
                            }
                        }
                    }
                }

                3 -> { // Typography
                    HairlinePanel {
                        Column(
                            modifier = Modifier.padding(SwiftCubeSpacing.Base),
                            verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
                        ) {
                            Text("Font family (bundled locally)", style = MaterialTheme.typography.titleSmall)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                TimerFontId.entries.forEach { font ->
                                    ThemeOptionChip(
                                        label = font.label,
                                        selected = cfg.fontId == font,
                                        onClick = { onUpdateConfig { it.copy(useDefaultPalette = false, fontId = font) } },
                                    )
                                }
                            }
                            ThemeSliderRow("Text size scale", cfg.fontScale, 0.85f..1.25f, formatPercent(cfg.fontScale)) { s ->
                                onUpdateConfig { it.copy(useDefaultPalette = false, fontScale = s) }
                            }
                            ThemeSliderRow("Letter spacing", cfg.letterSpacingSp, -0.5f..1.5f, "${"%.2f".format(cfg.letterSpacingSp)} sp") { sp ->
                                onUpdateConfig { it.copy(useDefaultPalette = false, letterSpacingSp = sp) }
                            }
                            ThemeSliderRow("Heading weight", cfg.headlineWeight.toFloat(), 400f..700f, "${cfg.headlineWeight}") { w ->
                                onUpdateConfig { it.copy(useDefaultPalette = false, headlineWeight = (w / 100f).roundToInt() * 100) }
                            }
                            ThemeColorSwatchRow("Primary text color", cfg.textColorHex) { hex ->
                                onUpdateConfig { it.copy(useDefaultPalette = false, textColorHex = hex) }
                            }
                            ThemeColorSwatchRow("Secondary text color", cfg.secondaryTextColorHex) { hex ->
                                onUpdateConfig { it.copy(useDefaultPalette = false, secondaryTextColorHex = hex) }
                            }
                        }
                    }
                }

                4 -> { // Layout & Motion
                    HairlinePanel {
                        Column(
                            modifier = Modifier.padding(SwiftCubeSpacing.Base),
                            verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
                        ) {
                            Text("Spacing density", style = MaterialTheme.typography.titleSmall)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                TimerDensity.entries.forEach { d ->
                                    ThemeOptionChip(
                                        label = d.label,
                                        selected = cfg.density == d,
                                        onClick = { onUpdateConfig { it.copy(density = d) } },
                                    )
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            ThemeSwitchRow(
                                title = "Reduced motion",
                                subtitle = "Minimizes decorative animations across screens",
                                checked = cfg.reducedMotion,
                                onCheckedChange = { v -> onUpdateConfig { it.copy(reducedMotion = v) } },
                                testTag = "theme_toggle_reduced_motion",
                            )
                        }
                    }
                    SectionHeader(title = "Future module theme slots")
                    HairlinePanel {
                        PersonalizationSlotRegistry.slots.forEachIndexed { idx, slot ->
                            KeyValueRow(
                                label = slot.label,
                                value = if (slot.isActive) "Active" else slot.availablePhase,
                                showDivider = idx < PersonalizationSlotRegistry.slots.lastIndex,
                            )
                        }
                    }
                }

                5 -> { // Assistant
                    HairlinePanel {
                        Column(
                            modifier = Modifier.padding(SwiftCubeSpacing.Base),
                            verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
                        ) {
                            OutlinedTextField(
                                value = cfg.assistantName,
                                onValueChange = { v -> onUpdateConfig { it.copy(assistantName = v.take(28)) } },
                                label = { Text("Assistant display name") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("theme_assistant_name_input"),
                            )
                            Text("Assistant language preference", style = MaterialTheme.typography.titleSmall)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("en" to "English", "es" to "Español", "fr" to "Français", "de" to "Deutsch").forEach { (code, label) ->
                                    ThemeOptionChip(
                                        label = label,
                                        selected = cfg.assistantLanguage == code,
                                        onClick = { onUpdateConfig { it.copy(assistantLanguage = code) } },
                                    )
                                }
                            }
                            Text(
                                text = "Offline Help Mode currently responds in English; your language preference is saved for future multilingual packs.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            ThemeSwitchRow(
                                title = "Compact chat bubbles",
                                checked = cfg.assistantCompactBubbles,
                                onCheckedChange = { v -> onUpdateConfig { it.copy(assistantCompactBubbles = v) } },
                            )
                        }
                    }
                }

                6 -> { // Themes CRUD
                    Row(horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                        Button(
                            onClick = {
                                saveName = ""
                                showSaveDialog = true
                            },
                            modifier = Modifier.weight(1f).heightIn(min = SwiftCubeSpacing.MinTouchTarget).testTag("theme_save_new_button"),
                        ) { Text("Save New") }
                        OutlinedButton(
                            onClick = onExportCurrent,
                            modifier = Modifier.heightIn(min = SwiftCubeSpacing.MinTouchTarget),
                        ) { Text("Export") }
                        OutlinedButton(
                            onClick = {
                                importText = ""
                                showImportDialog = true
                            },
                            modifier = Modifier.heightIn(min = SwiftCubeSpacing.MinTouchTarget),
                        ) { Text("Import") }
                    }

                    uiState.allPresets.forEach { preset ->
                        val isActive = preset.id == uiState.activePresetId
                        Surface(
                            color = if (isActive) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(if (isActive) 1.5.dp else 1.dp, if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(SwiftCubeSpacing.Base),
                                verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(preset.name, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = when {
                                            isActive -> "ACTIVE"
                                            preset.isBuiltIn -> "BUILT-IN"
                                            else -> "CUSTOM"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    ThemeOptionChip("Apply", isActive, { onApplyPreset(preset) }, "apply_theme_${preset.id}")
                                    ThemeOptionChip("Duplicate", false, { onDuplicatePreset(preset) })
                                    ThemeOptionChip("Export", false, { onExportPreset(preset) })
                                    if (!preset.isBuiltIn) {
                                        ThemeOptionChip("Rename", false, {
                                            renameTarget = preset
                                            renameText = preset.name
                                        })
                                        ThemeOptionChip("Delete", false, { deleteTarget = preset })
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(SwiftCubeSpacing.Xl))
        }
    }

    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text("Save custom theme") },
            text = {
                OutlinedTextField(
                    value = saveName,
                    onValueChange = { saveName = it.take(40) },
                    label = { Text("Theme name") },
                    singleLine = true,
                )
            },
            confirmButton = {
                Button(onClick = {
                    onSaveNewPreset(saveName)
                    showSaveDialog = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showSaveDialog = false }) { Text("Cancel") } },
        )
    }

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename theme") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it.take(40) },
                    label = { Text("New name") },
                    singleLine = true,
                )
            },
            confirmButton = {
                Button(onClick = {
                    onRenamePreset(target.id, renameText)
                    renameTarget = null
                }) { Text("Rename") }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("Cancel") } },
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete '${target.name}'?") },
            text = { Text("This custom theme will be permanently removed from this device.") },
            confirmButton = {
                OutlinedButton(onClick = {
                    onDeletePreset(target.id)
                    deleteTarget = null
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Cancel") } },
        )
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Reset global theme?") },
            text = { Text("Restore the default SWIFT CUBE monochrome Light/Dark/System palette and typography.") },
            confirmButton = {
                Button(onClick = {
                    onResetDefault()
                    confirmReset = false
                }) { Text("Reset") }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Cancel") } },
        )
    }

    uiState.exportedJson?.let { json ->
        AlertDialog(
            onDismissRequest = onClearExportedJson,
            title = { Text("Exported Theme JSON") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(json, style = MonoCodeStyle)
                }
            },
            confirmButton = {
                Button(onClick = {
                    clipboard.setText(AnnotatedString(json))
                    onClearExportedJson()
                }) { Text("Copy & Close") }
            },
            dismissButton = { TextButton(onClick = onClearExportedJson) { Text("Close") } },
        )
    }

    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            title = { Text("Import Theme JSON") },
            text = {
                OutlinedTextField(
                    value = importText,
                    onValueChange = { importText = it },
                    label = { Text("Paste swift_cube_theme_v1 JSON") },
                    minLines = 4,
                    maxLines = 8,
                )
            },
            confirmButton = {
                Button(onClick = {
                    onImportJson(importText)
                    showImportDialog = false
                }) { Text("Import") }
            },
            dismissButton = { TextButton(onClick = { showImportDialog = false }) { Text("Cancel") } },
        )
    }
}
