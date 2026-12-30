package com.example.timer.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.ColorLens
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Usb
import androidx.compose.material.icons.outlined.ViewInAr
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.timer.cube.ScramblePreviewMode
import com.example.timer.cube.ScramblePreviewPanel
import com.example.timer.model.ScramblePlacement
import com.example.timer.model.TimeFormatter
import com.example.ui.components.HairlinePanel
import com.example.ui.components.SectionHeader
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.SwiftCubeSpacing

/**
 * Three-line timer menu sheet containing all 7 Phase 2 sections:
 * 1. Scramble Preview (3D + 2D + notation)
 * 2. Scramble Controls (New, Previous, Next, History)
 * 3. Event and Session
 * 4. Statistics overview & link
 * 5. Timer Personalization & Global Theme Editor
 * 6. Timer Settings & Assistant
 * 7. Display and Layout toggles
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TimerMenuSheet(
    uiState: TimerUiState,
    onDismiss: () -> Unit,
    onNewScramble: () -> Unit,
    onPrevScramble: () -> Unit,
    onNextScramble: () -> Unit,
    onSelectScrambleIndex: (Int) -> Unit,
    onOpenEventDialog: () -> Unit,
    onOpenSessionDialog: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenTimerCustomize: () -> Unit,
    onOpenGlobalThemeEditor: () -> Unit,
    onOpenTimerSettings: () -> Unit,
    onOpenAssistant: () -> Unit,
    onOpenPlayground: () -> Unit = {},
    onOpenCameraTimer: (() -> Unit)? = null,
    onOpenAutoTrackSettings: (() -> Unit)? = null,
    onOpenExternalTimer: (() -> Unit)? = null,
    onOpenMusicPlayer: () -> Unit = {},
    onOpenConfigArchive: () -> Unit = {},
    onOpenChangelog: () -> Unit = {},
    externalTimerStatusLabel: String? = null,
    onToggleFullscreen: () -> Unit,
    onUpdateSettingsInspection: (Boolean) -> Unit = {},
    onUpdateStyle: ((com.example.timer.model.TimerStyleConfig) -> com.example.timer.model.TimerStyleConfig) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showScrambleHistory by remember { mutableStateOf(false) }
    val style = uiState.settings.style
    val previewMode = ScramblePreviewMode.fromKey(style.scramblePreviewMode)
    val precision = uiState.settings.precision

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.testTag("timer_menu_sheet"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = SwiftCubeSpacing.Base, vertical = SwiftCubeSpacing.Sm),
            verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Lg),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Timer Menu",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.heightIn(min = SwiftCubeSpacing.MinTouchTarget),
                ) {
                    Text("Close")
                }
            }

            // 1. Scramble Preview (3D + 2D + notation)
            Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                SectionHeader(title = "1. Scramble Preview", trailing = uiState.activeEvent.shortLabel)
                ScramblePreviewPanel(
                    event = uiState.activeEvent,
                    scramble = uiState.currentScramble,
                    mode = previewMode,
                    height = 172.dp,
                    onModeChanged = { newMode ->
                        onUpdateStyle { it.copy(scramblePreviewMode = newMode.storageKey) }
                    },
                )
                if (uiState.currentScramble.isNotBlank()) {
                    HairlinePanel {
                        Text(
                            text = uiState.currentScramble,
                            style = MonoCodeStyle,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(SwiftCubeSpacing.Md),
                        )
                    }
                }
            }

            // 2. Scramble Controls
            Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                SectionHeader(
                    title = "2. Scramble Controls",
                    trailing = "${uiState.scrambleHistory.size} saved",
                )
                HairlinePanel {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(SwiftCubeSpacing.Sm),
                        horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
                    ) {
                        OutlinedButton(
                            onClick = onPrevScramble,
                            enabled = uiState.canStepBackScramble,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.weight(1f).heightIn(min = SwiftCubeSpacing.MinTouchTarget),
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.size(4.dp))
                            Text("Prev")
                        }
                        OutlinedButton(
                            onClick = onNextScramble,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.weight(1f).heightIn(min = SwiftCubeSpacing.MinTouchTarget),
                        ) {
                            Text("Next")
                            Spacer(modifier = Modifier.size(4.dp))
                            Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                        OutlinedButton(
                            onClick = onNewScramble,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.weight(1f).heightIn(min = SwiftCubeSpacing.MinTouchTarget),
                        ) {
                            Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.size(4.dp))
                            Text("New")
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    MenuNavRow(
                        icon = Icons.Outlined.History,
                        title = "Scramble history",
                        trailing = "${uiState.scrambleHistory.size}",
                        onClick = { showScrambleHistory = true },
                        showDivider = false,
                        testTag = "menu_scramble_history",
                    )
                }
            }

            // 3. Event and Session
            Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                SectionHeader(title = "3. Event and Session")
                HairlinePanel {
                    MenuNavRow(
                        icon = Icons.Outlined.Tune,
                        title = "Change event",
                        trailing = uiState.activeEvent.displayName,
                        onClick = {
                            onDismiss()
                            onOpenEventDialog()
                        },
                        showDivider = true,
                        testTag = "menu_change_event",
                    )
                    MenuNavRow(
                        icon = Icons.Outlined.History,
                        title = "Select / create / manage sessions",
                        trailing = uiState.activeSession?.name ?: "Main",
                        onClick = {
                            onDismiss()
                            onOpenSessionDialog()
                        },
                        showDivider = false,
                        testTag = "menu_manage_sessions",
                    )
                }
            }

            // 4. Statistics
            Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                SectionHeader(title = "4. Statistics", trailing = "${uiState.stats.totalCount} solves")
                HairlinePanel {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(SwiftCubeSpacing.Base),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text("BEST", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = uiState.stats.bestSingleMs?.let { TimeFormatter.format(it, precision) } ?: "—",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Column {
                            Text("AO5", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = uiState.stats.currentAo5Ms?.let { TimeFormatter.format(it, precision) } ?: "—",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Column {
                            Text("AO12", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = uiState.stats.currentAo12Ms?.let { TimeFormatter.format(it, precision) } ?: "—",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    MenuNavRow(
                        icon = Icons.Outlined.BarChart,
                        title = "Open full statistics & charts",
                        trailing = "Session",
                        onClick = {
                            onDismiss()
                            onOpenStats()
                        },
                        showDivider = true,
                        testTag = "menu_open_stats",
                    )
                    MenuNavRow(
                        icon = Icons.Outlined.History,
                        title = "Recent solves & history",
                        trailing = "${uiState.solves.size}",
                        onClick = {
                            onDismiss()
                            onOpenHistory()
                        },
                        showDivider = false,
                        testTag = "menu_open_history",
                    )
                }
            }

            // 5. Personalization & Theme Editor
            Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                SectionHeader(title = "5. Timer Personalization")
                HairlinePanel {
                    MenuNavRow(
                        icon = Icons.Outlined.Palette,
                        title = "Timer customization editor",
                        trailing = "BG · Font · Layout",
                        onClick = {
                            onDismiss()
                            onOpenTimerCustomize()
                        },
                        showDivider = true,
                        testTag = "menu_open_timer_customize",
                    )
                    MenuNavRow(
                        icon = Icons.Outlined.ColorLens,
                        title = "Global app theme editor",
                        trailing = "App-wide",
                        onClick = {
                            onDismiss()
                            onOpenGlobalThemeEditor()
                        },
                        showDivider = false,
                        testTag = "menu_open_theme_editor",
                    )
                }
            }

            // 6. Settings & Assistant
            Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                SectionHeader(title = "6. Timer Settings & Assistant")
                HairlinePanel {
                    MenuNavRow(
                        icon = Icons.Outlined.Settings,
                        title = "Timer settings",
                        trailing = "Inspection · Sound",
                        onClick = {
                            onDismiss()
                            onOpenTimerSettings()
                        },
                        showDivider = true,
                        testTag = "menu_open_timer_settings",
                    )
                    MenuNavRow(
                        icon = Icons.Outlined.AutoAwesome,
                        title = "SWIFT AI Assistant",
                        trailing = "Online + Offline",
                        onClick = {
                            onDismiss()
                            onOpenAssistant()
                        },
                        showDivider = true,
                        testTag = "menu_open_assistant",
                    )
                    MenuNavRow(
                        icon = Icons.Outlined.ViewInAr,
                        title = "Open in 3D Playground",
                        trailing = "Interactive",
                        onClick = {
                            onDismiss()
                            onOpenPlayground()
                        },
                        showDivider = onOpenCameraTimer != null || onOpenExternalTimer != null,
                        testTag = "menu_open_playground",
                    )
                    if (onOpenCameraTimer != null) {
                        MenuNavRow(
                            icon = Icons.Outlined.Bluetooth,
                            title = "Smart Cube AR (Bluetooth)",
                            trailing = if (uiState.settings.arTimerEnabled) "BLE · Ready" else "Connect",
                            onClick = {
                                onDismiss()
                                onOpenCameraTimer()
                            },
                            showDivider = onOpenExternalTimer != null,
                            testTag = "menu_open_smart_cube",
                        )
                    }
                    if (onOpenExternalTimer != null) {
                        MenuNavRow(
                            icon = Icons.Outlined.Usb,
                            title = "Connect external timer",
                            trailing = externalTimerStatusLabel ?: "BLE · HID",
                            onClick = {
                                onDismiss()
                                onOpenExternalTimer()
                            },
                            showDivider = true,
                            testTag = "menu_open_external_timer",
                        )
                    }
                    MenuNavRow(
                        icon = Icons.Outlined.MusicNote,
                        title = "Music Player",
                        trailing = "Local MP3",
                        onClick = {
                            onDismiss()
                            onOpenMusicPlayer()
                        },
                        showDivider = true,
                        testTag = "menu_open_music_player",
                    )
                    MenuNavRow(
                        icon = Icons.Outlined.Archive,
                        title = "Config & Archive",
                        trailing = "Export / Import",
                        onClick = {
                            onDismiss()
                            onOpenConfigArchive()
                        },
                        showDivider = true,
                        testTag = "menu_open_config_archive",
                    )
                    MenuNavRow(
                        icon = Icons.Outlined.History,
                        title = "What's New (Changelog)",
                        trailing = "Releases",
                        onClick = {
                            onDismiss()
                            onOpenChangelog()
                        },
                        showDivider = false,
                        testTag = "menu_open_changelog",
                    )
                }
            }

            // 7. Display and Layout
            Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                SectionHeader(title = "7. Display and Layout")
                HairlinePanel {
                    MenuSwitchRow(
                        title = "WCA Inspection (${uiState.settings.inspectionDurationSec}s)",
                        checked = uiState.settings.inspectionEnabled,
                        onCheckedChange = { v -> onUpdateSettingsInspection(v) },
                        testTag = "menu_toggle_inspection",
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    MenuSwitchRow(
                        title = "Fullscreen mode",
                        checked = uiState.settings.fullscreenMode,
                        onCheckedChange = { onToggleFullscreen() },
                        testTag = "menu_toggle_fullscreen",
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    MenuSwitchRow(
                        title = "Show scramble text",
                        checked = style.showScrambleText,
                        onCheckedChange = { v -> onUpdateStyle { it.copy(showScrambleText = v) } },
                        testTag = "menu_toggle_scramble",
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    MenuSwitchRow(
                        title = "Show cube preview on timer",
                        checked = style.showScramblePreview,
                        onCheckedChange = { v -> onUpdateStyle { it.copy(showScramblePreview = v) } },
                        testTag = "menu_toggle_preview",
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Column(
                        modifier = Modifier.padding(SwiftCubeSpacing.Base),
                        verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                    ) {
                        Text(
                            text = "Scramble placement",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                            verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                        ) {
                            ScramblePlacement.entries.forEach { place ->
                                Surface(
                                    onClick = { onUpdateStyle { it.copy(scramblePlacement = place) } },
                                    shape = MaterialTheme.shapes.small,
                                    color = if (style.scramblePlacement == place) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerLow
                                    },
                                    border = BorderStroke(
                                        1.dp,
                                        if (style.scramblePlacement == place) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.outlineVariant
                                        },
                                    ),
                                    modifier = Modifier.heightIn(min = SwiftCubeSpacing.MinTouchTarget),
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 12.dp),
                                    ) {
                                        Text(
                                            text = place.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (style.scramblePlacement == place) {
                                                MaterialTheme.colorScheme.onPrimary
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            },
                                        )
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

    if (showScrambleHistory) {
        AlertDialog(
            onDismissRequest = { showScrambleHistory = false },
            title = { Text("Scramble history (${uiState.activeEvent.shortLabel})") },
            text = {
                if (uiState.scrambleHistory.isEmpty()) {
                    Text("No scrambles generated yet.")
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        uiState.scrambleHistory.forEachIndexed { idx, scr ->
                            val isCurrent = idx == uiState.scrambleIndex
                            Surface(
                                onClick = {
                                    onSelectScrambleIndex(idx)
                                    showScrambleHistory = false
                                },
                                shape = MaterialTheme.shapes.small,
                                color = if (isCurrent) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = "#${idx + 1}: $scr",
                                    style = MonoCodeStyle,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(10.dp),
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showScrambleHistory = false }) { Text("Close") }
            },
        )
    }
}

@Composable
private fun MenuNavRow(
    icon: ImageVector,
    title: String,
    trailing: String,
    onClick: () -> Unit,
    showDivider: Boolean,
    testTag: String,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .clickable(onClick = onClick)
                .testTag(testTag)
                .padding(horizontal = SwiftCubeSpacing.Base, vertical = SwiftCubeSpacing.Md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(18.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = trailing,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Icon(
                Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
        }
        if (showDivider) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

@Composable
private fun MenuSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable { onCheckedChange(!checked) }
            .testTag(testTag)
            .padding(horizontal = SwiftCubeSpacing.Base, vertical = SwiftCubeSpacing.Sm),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
