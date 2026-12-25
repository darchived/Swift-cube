package com.example.timer.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileCopy
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.example.timer.model.ScramblePlacement
import com.example.timer.model.StatsPlacement
import com.example.timer.model.TimerBackgroundType
import com.example.timer.model.TimerDashboardPanel
import com.example.timer.model.TimerDensity
import com.example.timer.model.TimerFontId
import com.example.timer.model.TimerImageScaleMode
import com.example.timer.model.TimerLayoutPreset
import com.example.timer.model.TimerPreset
import com.example.timer.model.TimerSnapshot
import com.example.timer.model.TimerStyleConfig
import com.example.timer.model.TimerTextAlign
import com.example.timer.model.TimerVerticalPosition
import com.example.ui.components.HairlinePanel
import com.example.ui.components.SectionHeader
import com.example.ui.theme.SwiftCubeSpacing

private val neutralSwatches: List<Long> = listOf(
    0xFF000000L,
    0xFF0A0A0AL,
    0xFF1A1A1AL,
    0xFF2E2E2EL,
    0xFF525252L,
    0xFF8C8C8CL,
    0xFFD4D4D4L,
    0xFFF5F5F5L,
    0xFFFFFFFFL,
    0xFF1E293BL,
    0xFF18261FL,
    0xFF2A1D1DL,
)

@Composable
fun TimerCustomizationScreen(
    uiState: TimerUiState,
    onUpdateStyle: ((TimerStyleConfig) -> TimerStyleConfig) -> Unit,
    onPickBackgroundImage: (Uri) -> Unit,
    onClearBackgroundImage: () -> Unit,
    onApplyPreset: (TimerPreset) -> Unit,
    onSaveNewPreset: (String, TimerStyleConfig) -> Unit,
    onRenamePreset: (String, String) -> Unit,
    onDuplicatePreset: (TimerPreset) -> Unit,
    onDeletePreset: (String) -> Unit,
    onRestoreDefault: () -> Unit,
    onExportPreset: (TimerPreset) -> Unit,
    onClearExportedPreset: () -> Unit,
    onImportPreset: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val tabs = listOf("Background", "Text", "Interface", "Layout", "Presets")
    val style = uiState.settings.style

    // Zero-permission Android Photo Picker (Google Play Policy compliant).
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? ->
        if (uri != null) {
            onPickBackgroundImage(uri)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = SwiftCubeSpacing.MaxContentWidth),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = SwiftCubeSpacing.Sm, vertical = SwiftCubeSpacing.Xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("customize_back_button"),
                ) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back to timer")
                }
                Text(
                    text = "Timer customization",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = onRestoreDefault,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("customize_reset_button"),
                ) {
                    Text("Reset")
                }
            }

            // Live 1:1 preview using the exact same TimerVisualPreviewSurface renderer
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = SwiftCubeSpacing.Base, vertical = SwiftCubeSpacing.Xs)
                    .height(172.dp)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium),
            ) {
                TimerVisualPreviewSurface(
                    style = style,
                    precision = uiState.settings.precision,
                    snapshot = TimerSnapshot(lastCompletedRawMs = 12_345L),
                    eventLabel = uiState.activeEvent.shortLabel,
                    sessionName = uiState.activeSession?.name ?: "Main",
                    scrambleText = uiState.currentScramble.ifBlank { "R U R' U' R' F R2 U' R' U' R U R' F'" },
                    stats = uiState.stats,
                    recentLabels = listOf("12.34", "13.10", "11.88"),
                    isMiniPreview = true,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            ScrollableTabRow(
                selectedTabIndex = selectedTab,
                edgePadding = SwiftCubeSpacing.Base,
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ) {
                tabs.forEachIndexed { idx, label ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = { Text(label) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("customize_tab_$idx"),
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(SwiftCubeSpacing.Base),
                verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Base),
            ) {
                when (selectedTab) {
                    0 -> BackgroundCustomizationTab(
                        style = style,
                        onUpdateStyle = onUpdateStyle,
                        onLaunchPhotoPicker = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                        onClearImage = onClearBackgroundImage,
                    )
                    1 -> TextCustomizationTab(style = style, onUpdateStyle = onUpdateStyle)
                    2 -> InterfaceCustomizationTab(style = style, onUpdateStyle = onUpdateStyle)
                    3 -> LayoutCustomizationTab(style = style, onUpdateStyle = onUpdateStyle)
                    else -> PresetsCustomizationTab(
                        activePresetId = uiState.settings.activePresetId,
                        presets = uiState.allPresets,
                        currentStyle = style,
                        exportedJson = uiState.exportedPresetJson,
                        onApply = onApplyPreset,
                        onSaveNew = onSaveNewPreset,
                        onRename = onRenamePreset,
                        onDuplicate = onDuplicatePreset,
                        onDelete = onDeletePreset,
                        onExport = onExportPreset,
                        onClearExport = onClearExportedPreset,
                        onImport = onImportPreset,
                    )
                }
                Spacer(modifier = Modifier.height(SwiftCubeSpacing.Lg))
            }
        }
    }
}

@Composable
private fun BackgroundCustomizationTab(
    style: TimerStyleConfig,
    onUpdateStyle: ((TimerStyleConfig) -> TimerStyleConfig) -> Unit,
    onLaunchPhotoPicker: () -> Unit,
    onClearImage: () -> Unit,
) {
    OptionRow("Background mode") {
        TimerBackgroundType.entries.forEach { mode ->
            val selected = if (mode == TimerBackgroundType.THEME_DEFAULT) {
                style.useThemeColors || style.backgroundType == TimerBackgroundType.THEME_DEFAULT
            } else {
                !style.useThemeColors && style.backgroundType == mode
            }
            SmallChoiceChip(
                label = mode.label,
                selected = selected,
                onClick = {
                    onUpdateStyle {
                        if (mode == TimerBackgroundType.THEME_DEFAULT) {
                            it.copy(useThemeColors = true, backgroundType = mode)
                        } else {
                            it.copy(useThemeColors = false, backgroundType = mode)
                        }
                    }
                },
            )
        }
    }

    if (!style.useThemeColors && style.backgroundType == TimerBackgroundType.SOLID) {
        ColorSwatchRow("Solid color", style.backgroundColorHex) { hex ->
            onUpdateStyle { it.copy(useThemeColors = false, backgroundColorHex = hex) }
        }
    }

    if (!style.useThemeColors && style.backgroundType == TimerBackgroundType.GRADIENT) {
        ColorSwatchRow("Gradient start", style.gradientStartHex) { hex ->
            onUpdateStyle { it.copy(useThemeColors = false, gradientStartHex = hex) }
        }
        ColorSwatchRow("Gradient end", style.gradientEndHex) { hex ->
            onUpdateStyle { it.copy(useThemeColors = false, gradientEndHex = hex) }
        }
        SliderRow("Gradient angle", style.gradientAngleDeg, 0f..360f, "${style.gradientAngleDeg.toInt()}°") { angle ->
            onUpdateStyle { it.copy(gradientAngleDeg = angle) }
        }
    }

    if (!style.useThemeColors && style.backgroundType == TimerBackgroundType.IMAGE) {
        HairlinePanel {
            Column(modifier = Modifier.padding(SwiftCubeSpacing.Base), verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                Row(horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                    Button(
                        onClick = onLaunchPhotoPicker,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("pick_bg_image_button"),
                    ) {
                        Icon(Icons.Outlined.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(if (style.backgroundImagePath == null) "Choose photo" else "Replace photo")
                    }
                    if (style.backgroundImagePath != null) {
                        OutlinedButton(
                            onClick = onClearImage,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text("Remove")
                        }
                    }
                }
                Text(
                    text = "Uses Android Photo Picker (no storage permissions). Image is copied privately inside app storage.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        OptionRow("Image scaling") {
            TimerImageScaleMode.entries.forEach { m ->
                SmallChoiceChip(m.label, style.imageScaleMode == m) {
                    onUpdateStyle { it.copy(imageScaleMode = m) }
                }
            }
        }
        SliderRow("Zoom", style.imageZoom, 1f..2.5f, String.format("%.2fx", style.imageZoom)) { v ->
            onUpdateStyle { it.copy(imageZoom = v) }
        }
        SliderRow("Horizontal offset", style.imageOffsetX, -1f..1f, String.format("%.2f", style.imageOffsetX)) { v ->
            onUpdateStyle { it.copy(imageOffsetX = v) }
        }
        SliderRow("Vertical offset", style.imageOffsetY, -1f..1f, String.format("%.2f", style.imageOffsetY)) { v ->
            onUpdateStyle { it.copy(imageOffsetY = v) }
        }
    }

    if (!style.useThemeColors && style.backgroundType != TimerBackgroundType.SOLID) {
        ColorSwatchRow("Overlay color", style.overlayColorHex) { hex ->
            onUpdateStyle { it.copy(overlayColorHex = hex) }
        }
        SliderRow("Overlay opacity", style.overlayOpacity, 0f..0.92f, "${(style.overlayOpacity * 100).toInt()}%") { v ->
            onUpdateStyle { it.copy(overlayOpacity = v) }
        }
    }

    SwitchRow(
        title = "Text readability boost",
        subtitle = "Adds subtle contrast backing behind timer digits on custom backgrounds.",
        checked = style.boostTextContrast,
    ) { checked ->
        onUpdateStyle { it.copy(boostTextContrast = checked) }
    }
}

@Composable
private fun TextCustomizationTab(
    style: TimerStyleConfig,
    onUpdateStyle: ((TimerStyleConfig) -> TimerStyleConfig) -> Unit,
) {
    OptionRow("Timer font") {
        TimerFontId.entries.forEach { font ->
            SmallChoiceChip(font.label, style.timerFontId == font) {
                onUpdateStyle { it.copy(timerFontId = font) }
            }
        }
    }
    SliderRow("Timer font size", style.timerFontSizeSp, 36f..112f, "${style.timerFontSizeSp.toInt()} sp") { v ->
        onUpdateStyle { it.copy(timerFontSizeSp = v) }
    }
    OptionRow("Font weight") {
        listOf(300 to "Light", 400 to "Regular", 500 to "Medium", 600 to "SemiBold", 700 to "Bold").forEach { (w, label) ->
            SmallChoiceChip(label, style.timerFontWeight == w) {
                onUpdateStyle { it.copy(timerFontWeight = w) }
            }
        }
    }
    SliderRow("Letter spacing", style.timerLetterSpacingSp, -4f..8f, String.format("%.1f sp", style.timerLetterSpacingSp)) { v ->
        onUpdateStyle { it.copy(timerLetterSpacingSp = v) }
    }
    OptionRow("Text alignment") {
        TimerTextAlign.entries.forEach { align ->
            SmallChoiceChip(align.label, style.timerTextAlign == align) {
                onUpdateStyle { it.copy(timerTextAlign = align) }
            }
        }
    }
    OptionRow("Vertical position") {
        TimerVerticalPosition.entries.forEach { pos ->
            SmallChoiceChip(pos.label, style.timerPosition == pos) {
                onUpdateStyle { it.copy(timerPosition = pos) }
            }
        }
    }
    ColorSwatchRow("Timer digit color", style.timerTextColorHex) { hex ->
        onUpdateStyle { it.copy(useThemeColors = false, timerTextColorHex = hex) }
    }
    SwitchRow("Full-width timer text", "Stretches text box across available width for alignment.", style.timerFullWidth) {
        onUpdateStyle { s -> s.copy(timerFullWidth = it) }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    OptionRow("Scramble font") {
        TimerFontId.entries.forEach { font ->
            SmallChoiceChip(font.label, style.scrambleFontId == font) {
                onUpdateStyle { it.copy(scrambleFontId = font) }
            }
        }
    }
    SliderRow("Scramble size", style.scrambleFontSizeSp, 12f..26f, "${style.scrambleFontSizeSp.toInt()} sp") { v ->
        onUpdateStyle { it.copy(scrambleFontSizeSp = v) }
    }
    ColorSwatchRow("Scramble color", style.scrambleTextColorHex) { hex ->
        onUpdateStyle { it.copy(useThemeColors = false, scrambleTextColorHex = hex) }
    }
}

@Composable
private fun InterfaceCustomizationTab(
    style: TimerStyleConfig,
    onUpdateStyle: ((TimerStyleConfig) -> TimerStyleConfig) -> Unit,
) {
    OptionRow("Density & spacing") {
        TimerDensity.entries.forEach { d ->
            SmallChoiceChip(d.label, style.density == d) {
                onUpdateStyle { it.copy(density = d) }
            }
        }
    }
    ColorSwatchRow("Panel background", style.panelBackgroundHex) { hex ->
        onUpdateStyle { it.copy(useThemeColors = false, panelBackgroundHex = hex) }
    }
    SliderRow("Panel opacity", style.panelAlpha, 0f..1f, "${(style.panelAlpha * 100).toInt()}%") { v ->
        onUpdateStyle { it.copy(useThemeColors = false, panelAlpha = v) }
    }
    ColorSwatchRow("Border & separator color", style.borderColorHex) { hex ->
        onUpdateStyle { it.copy(useThemeColors = false, borderColorHex = hex) }
    }
    SliderRow("Border width", style.borderWidthDp, 0f..2.5f, String.format("%.1f dp", style.borderWidthDp)) { v ->
        onUpdateStyle { it.copy(borderWidthDp = v, layoutPreset = TimerLayoutPreset.CUSTOM) }
    }
    SliderRow("Panel corner radius", style.panelCornerRadiusDp, 0f..20f, "${style.panelCornerRadiusDp.toInt()} dp") { v ->
        onUpdateStyle { it.copy(panelCornerRadiusDp = v, layoutPreset = TimerLayoutPreset.CUSTOM) }
    }
    SliderRow("Panel spacing", style.panelSpacingDp, 4f..20f, "${style.panelSpacingDp.toInt()} dp") { v ->
        onUpdateStyle { it.copy(panelSpacingDp = v, layoutPreset = TimerLayoutPreset.CUSTOM) }
    }
    SwitchRow(
        title = "Outlined top toolbar",
        subtitle = "Draws a hairline border around the top timer toolbar.",
        checked = style.toolbarOutlined,
    ) { checked ->
        onUpdateStyle { it.copy(toolbarOutlined = checked, layoutPreset = TimerLayoutPreset.CUSTOM) }
    }
    ColorSwatchRow("Control bar background", style.controlBarBackgroundHex) { hex ->
        onUpdateStyle { it.copy(useThemeColors = false, controlBarBackgroundHex = hex) }
    }
    ColorSwatchRow("Accent color", style.accentColorHex) { hex ->
        onUpdateStyle { it.copy(useThemeColors = false, accentColorHex = hex) }
    }
    ColorSwatchRow("Icon color", style.iconColorHex) { hex ->
        onUpdateStyle { it.copy(useThemeColors = false, iconColorHex = hex) }
    }
}

@Composable
private fun LayoutCustomizationTab(
    style: TimerStyleConfig,
    onUpdateStyle: ((TimerStyleConfig) -> TimerStyleConfig) -> Unit,
) {
    OptionRow("Layout preset") {
        TimerLayoutPreset.entries.forEach { preset ->
            SmallChoiceChip(preset.label, style.layoutPreset == preset) {
                onUpdateStyle { it.withLayoutPreset(preset) }
            }
        }
    }
    OptionRow("Scramble placement") {
        ScramblePlacement.entries.forEach { p ->
            SmallChoiceChip(p.label, style.scramblePlacement == p) {
                onUpdateStyle { it.copy(scramblePlacement = p, layoutPreset = TimerLayoutPreset.CUSTOM) }
            }
        }
    }
    OptionRow("Stats strip placement") {
        StatsPlacement.entries.forEach { p ->
            SmallChoiceChip(p.label, style.statsPlacement == p) {
                onUpdateStyle { it.copy(statsPlacement = p, layoutPreset = TimerLayoutPreset.CUSTOM) }
            }
        }
    }
    SwitchRow("Show event & session badge", "Displays current event and session above the timer.", style.showSessionInfo) {
        onUpdateStyle { s -> s.copy(showSessionInfo = it, layoutPreset = TimerLayoutPreset.CUSTOM) }
    }
    SwitchRow("Show 2D / 3D scramble preview", "Displays interactive cube scramble preview outside the timer touch pad.", style.showScramblePreview) {
        onUpdateStyle { s -> s.copy(showScramblePreview = it, layoutPreset = TimerLayoutPreset.CUSTOM) }
    }
    SwitchRow("Show recent solve strip", "Shows latest solves below the timer when not compact.", style.showRecentHistoryStrip) {
        onUpdateStyle { s -> s.copy(showRecentHistoryStrip = it, layoutPreset = TimerLayoutPreset.CUSTOM) }
    }
    SwitchRow("Show session goal panel", "Tracks solves completed and target time progress from real session solves.", style.showGoalsPanel) {
        onUpdateStyle { s -> s.copy(showGoalsPanel = it, layoutPreset = TimerLayoutPreset.CUSTOM) }
    }
    SwitchRow("Show mini solve trend chart", "Plots real solve times chronologically.", style.showMiniChartPanel) {
        onUpdateStyle { s -> s.copy(showMiniChartPanel = it, layoutPreset = TimerLayoutPreset.CUSTOM) }
    }
    SwitchRow("Show distribution bars", "Plots real solve-time bucket counts for this session.", style.showDistributionPanel) {
        onUpdateStyle { s -> s.copy(showDistributionPanel = it, layoutPreset = TimerLayoutPreset.CUSTOM) }
    }
    if (style.showGoalsPanel) {
        SliderRow(
            label = "Goal solve count",
            value = style.sessionGoalTargetCount.toFloat(),
            range = 5f..100f,
            valueLabel = "${style.sessionGoalTargetCount} solves",
        ) { v ->
            onUpdateStyle { it.copy(sessionGoalTargetCount = v.toInt().coerceIn(1, 500)) }
        }
        SliderRow(
            label = "Target time",
            value = (style.sessionGoalTargetMs / 1_000f).coerceIn(5f, 120f),
            range = 5f..120f,
            valueLabel = "${(style.sessionGoalTargetMs / 1_000L)}s",
        ) { v ->
            onUpdateStyle { it.copy(sessionGoalTargetMs = (v.toLong() * 1_000L).coerceIn(1_000L, 600_000L)) }
        }
    }
    SwitchRow("Compact mode", "Hides extra strips for minimal distraction.", style.compactMode) {
        onUpdateStyle { s -> s.copy(compactMode = it, layoutPreset = TimerLayoutPreset.CUSTOM) }
    }
    SwitchRow("Landscape split layout", "Places timer digits beside scramble and stats on wide screens.", style.landscapeSideBySide) {
        onUpdateStyle { s -> s.copy(landscapeSideBySide = it) }
    }

    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    SectionHeader("Panel arrangement", trailing = "Reorder / hide")
    val order = remember(style.panelOrder) {
        val missing = TimerDashboardPanel.defaultOrder.filter { it !in style.panelOrder }
        style.panelOrder + missing
    }
    HairlinePanel {
        order.forEachIndexed { idx, panel ->
            val locked = panel == TimerDashboardPanel.TIMER
            val visible = panel !in style.hiddenPanels
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .padding(horizontal = SwiftCubeSpacing.Sm, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = panel.label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (visible) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f).padding(start = SwiftCubeSpacing.Xs),
                )
                IconButton(
                    onClick = {
                        if (idx > 0) {
                            val next = order.toMutableList().apply {
                                val item = removeAt(idx)
                                add(idx - 1, item)
                            }
                            onUpdateStyle { it.copy(panelOrder = next, layoutPreset = TimerLayoutPreset.CUSTOM) }
                        }
                    },
                    enabled = idx > 0,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("panel_up_${panel.storageKey}"),
                ) {
                    Icon(Icons.Outlined.ArrowUpward, contentDescription = "Move ${panel.label} up", modifier = Modifier.size(18.dp))
                }
                IconButton(
                    onClick = {
                        if (idx < order.lastIndex) {
                            val next = order.toMutableList().apply {
                                val item = removeAt(idx)
                                add(idx + 1, item)
                            }
                            onUpdateStyle { it.copy(panelOrder = next, layoutPreset = TimerLayoutPreset.CUSTOM) }
                        }
                    },
                    enabled = idx < order.lastIndex,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("panel_down_${panel.storageKey}"),
                ) {
                    Icon(Icons.Outlined.ArrowDownward, contentDescription = "Move ${panel.label} down", modifier = Modifier.size(18.dp))
                }
                Switch(
                    checked = visible,
                    enabled = !locked,
                    onCheckedChange = { checked ->
                        if (!locked) {
                            val nextHidden = if (checked) style.hiddenPanels - panel else style.hiddenPanels + panel
                            onUpdateStyle { it.copy(hiddenPanels = nextHidden, layoutPreset = TimerLayoutPreset.CUSTOM) }
                        }
                    },
                    modifier = Modifier.testTag("panel_vis_${panel.storageKey}"),
                )
            }
            if (idx < order.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

@Composable
private fun PresetsCustomizationTab(
    activePresetId: String,
    presets: List<TimerPreset>,
    currentStyle: TimerStyleConfig,
    exportedJson: String?,
    onApply: (TimerPreset) -> Unit,
    onSaveNew: (String, TimerStyleConfig) -> Unit,
    onRename: (String, String) -> Unit,
    onDuplicate: (TimerPreset) -> Unit,
    onDelete: (String) -> Unit,
    onExport: (TimerPreset) -> Unit,
    onClearExport: () -> Unit,
    onImport: (String) -> Unit,
) {
    var newName by remember { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<TimerPreset?>(null) }
    var renameText by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<TimerPreset?>(null) }
    var showImportDialog by remember { mutableStateOf(false) }
    var importText by remember { mutableStateOf("") }
    val clipboard = LocalClipboardManager.current

    HairlinePanel {
        Column(modifier = Modifier.padding(SwiftCubeSpacing.Base), verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
            Text("Save current appearance as preset", style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("Preset name") },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("preset_name_input"),
                )
                Button(
                    onClick = {
                        if (newName.isNotBlank()) {
                            onSaveNew(newName, currentStyle)
                            newName = ""
                        }
                    },
                    enabled = newName.isNotBlank(),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("preset_save_button"),
                ) {
                    Text("Save")
                }
            }
            OutlinedButton(
                onClick = { showImportDialog = true },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Text("Import preset JSON")
            }
        }
    }

    SectionHeader("Built-in & saved presets", trailing = "${presets.size}")
    HairlinePanel {
        presets.forEachIndexed { idx, preset ->
            val isActive = preset.id == activePresetId
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onApply(preset) }
                    .padding(horizontal = SwiftCubeSpacing.Base, vertical = SwiftCubeSpacing.Sm)
                    .heightIn(min = 52.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = preset.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = buildString {
                            append(if (preset.isBuiltIn) "Built-in" else "Custom")
                            if (isActive) append(" · Active")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = { onDuplicate(preset) }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.Outlined.FileCopy, contentDescription = "Duplicate preset", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = { onExport(preset) }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = "Export preset JSON", modifier = Modifier.size(18.dp))
                }
                if (!preset.isBuiltIn) {
                    IconButton(
                        onClick = {
                            renameTarget = preset
                            renameText = preset.name
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Outlined.Edit, contentDescription = "Rename preset", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { deleteTarget = preset }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete preset", modifier = Modifier.size(18.dp))
                    }
                }
            }
            if (idx < presets.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename preset") },
            text = { OutlinedTextField(value = renameText, onValueChange = { renameText = it }, singleLine = true) },
            confirmButton = {
                Button(onClick = {
                    onRename(target.id, renameText)
                    renameTarget = null
                }, enabled = renameText.isNotBlank()) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("Cancel") } },
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete '${target.name}'?") },
            text = { Text("This custom preset will be removed permanently.") },
            confirmButton = {
                OutlinedButton(onClick = {
                    onDelete(target.id)
                    deleteTarget = null
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Cancel") } },
        )
    }

    if (exportedJson != null) {
        AlertDialog(
            onDismissRequest = onClearExport,
            title = { Text("Exported preset JSON") },
            text = {
                OutlinedTextField(
                    value = exportedJson,
                    onValueChange = {},
                    readOnly = true,
                    maxLines = 10,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(onClick = {
                    clipboard.setText(AnnotatedString(exportedJson))
                    onClearExport()
                }) { Text("Copy & Close") }
            },
            dismissButton = { TextButton(onClick = onClearExport) { Text("Close") } },
        )
    }

    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            title = { Text("Import preset JSON") },
            text = {
                OutlinedTextField(
                    value = importText,
                    onValueChange = { importText = it },
                    label = { Text("Paste preset JSON") },
                    minLines = 5,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(onClick = {
                    onImport(importText)
                    importText = ""
                    showImportDialog = false
                }, enabled = importText.isNotBlank()) { Text("Import") }
            },
            dismissButton = { TextButton(onClick = { showImportDialog = false }) { Text("Cancel") } },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OptionRow(label: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
        Text(label.uppercase(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
            verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
        ) { content() }
    }
}

@Composable
private fun SmallChoiceChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.small,
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.heightIn(min = 48.dp),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColorSwatchRow(label: String, selectedHex: Long, onSelect: (Long) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
        Text(label.uppercase(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            neutralSwatches.forEach { hex ->
                val isSelected = hex == selectedHex
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clickable { onSelect(hex) },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(Color(hex.toInt()))
                            .border(
                                width = if (isSelected) 2.5.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                shape = CircleShape,
                            ),
                    )
                }
            }
        }
    }
}

@Composable
private fun SliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    valueLabel: String,
    onChange: (Float) -> Unit,
) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(valueLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Slider(value = value, onValueChange = onChange, valueRange = range)
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable { onCheckedChange(!checked) },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
