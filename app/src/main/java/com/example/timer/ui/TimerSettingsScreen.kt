package com.example.timer.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.timer.model.StartMode
import com.example.timer.model.TimePrecision
import com.example.timer.model.TimerBehaviorSettings
import com.example.timer.model.TouchActivationMode
import com.example.timer.scramble.ScrambleService
import com.example.ui.components.HairlinePanel
import com.example.ui.components.KeyValueRow
import com.example.ui.components.SectionHeader
import com.example.ui.theme.SwiftCubeSpacing

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TimerSettingsScreen(
    uiState: TimerUiState,
    onUpdateSettings: ((TimerBehaviorSettings) -> TimerBehaviorSettings) -> Unit,
    onOpenCustomize: () -> Unit,
    onExportBackup: () -> Unit,
    onClearExportedBackup: () -> Unit,
    onImportBackup: (String) -> Unit,
    onClearImportSummary: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenArTimer: (() -> Unit)? = null,
    onOpenAutoTrackSettings: (() -> Unit)? = null,
    onExportCsv: () -> Unit = {},
    onClearExportedCsv: () -> Unit = {},
) {
    val context = LocalContext.current
    val s = uiState.settings
    var showImportDialog by remember { mutableStateOf(false) }
    var importJson by remember { mutableStateOf("") }
    val clipboard = LocalClipboardManager.current
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED,
        )
    }
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasCameraPermission = granted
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
                    modifier = Modifier.heightIn(min = 48.dp).testTag("timer_settings_back"),
                ) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back to timer")
                }
                Text("Timer settings", style = MaterialTheme.typography.titleLarge)
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(SwiftCubeSpacing.Base),
                verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xl),
            ) {
                // Smart Cube AR (Bluetooth)
                Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                    SectionHeader("Smart Cube AR")
                    HairlinePanel {
                        SettingSwitch(
                            title = "Smart Cube AR shortcut",
                            subtitle = "Show the Bluetooth Smart Cube AR button on the Timer toolbar. The 3D AR cube only appears once a real smart cube connects.",
                            checked = s.arTimerEnabled,
                            switchTestTag = "ar_timer_switch",
                        ) { checked ->
                            onUpdateSettings { it.copy(arTimerEnabled = checked) }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Column(
                            modifier = Modifier.padding(SwiftCubeSpacing.Base),
                            verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                        ) {
                            Text(
                                text = "Supports Bluetooth LE smart cubes (GAN i2/i3/i4/iCarry/12 ui/14 ui, GoCube, Giiker, QiYi & MoYu AI). Camera-based fake AR has been replaced.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (onOpenArTimer != null) {
                                Button(
                                    onClick = onOpenArTimer,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("ar_timer_open_button"),
                                ) {
                                    Text("Open Smart Cube AR")
                                }
                            }
                        }
                    }
                }

                // Inspection
                Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                    SectionHeader("Inspection & penalties")
                    HairlinePanel {
                        SettingSwitch(
                            "Inspection enabled",
                            "Starts a WCA-style countdown before solving. Penalties apply only when enabled.",
                            s.inspectionEnabled,
                        ) { checked -> onUpdateSettings { it.copy(inspectionEnabled = checked) } }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Column(modifier = Modifier.padding(SwiftCubeSpacing.Base)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Inspection duration", style = MaterialTheme.typography.bodyMedium)
                                Text("${s.inspectionDurationSec}s", style = MaterialTheme.typography.labelSmall)
                            }
                            Slider(
                                value = s.inspectionDurationSec.toFloat(),
                                onValueChange = { v -> onUpdateSettings { it.copy(inspectionDurationSec = v.toInt()) } },
                                valueRange = 5f..60f,
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingSwitch("Audio alerts (8s / 12s / +2 / DNF)", "Uses built-in system tones safely.", s.inspectionAudioAlerts) { checked ->
                            onUpdateSettings { it.copy(inspectionAudioAlerts = checked) }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingSwitch("Visual alerts", "Highlights countdown color at warning thresholds.", s.inspectionVisualAlerts) { checked ->
                            onUpdateSettings { it.copy(inspectionVisualAlerts = checked) }
                        }
                    }
                }

                // Controls & precision
                Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                    SectionHeader("Timing & controls")
                    HairlinePanel {
                        Column(
                            modifier = Modifier.padding(SwiftCubeSpacing.Base),
                            verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
                        ) {
                            Text("Start mode", style = MaterialTheme.typography.titleSmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                                StartMode.entries.forEach { mode ->
                                    val selected = s.startMode == mode
                                    Surface(
                                        onClick = { onUpdateSettings { it.copy(startMode = mode) } },
                                        shape = MaterialTheme.shapes.small,
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
                                        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = mode.label,
                                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                                style = MaterialTheme.typography.labelLarge,
                                            )
                                        }
                                    }
                                }
                            }

                            Text("Touch activation", style = MaterialTheme.typography.titleSmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                                TouchActivationMode.entries.forEach { mode ->
                                    val selected = s.touchActivationMode == mode
                                    Surface(
                                        onClick = { onUpdateSettings { it.copy(touchActivationMode = mode) } },
                                        shape = MaterialTheme.shapes.small,
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
                                        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("timer_touch_mode_${mode.storageKey}"),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = mode.label,
                                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                                style = MaterialTheme.typography.labelLarge,
                                            )
                                        }
                                    }
                                }
                            }
                            Text(
                                text = if (s.touchActivationMode == TouchActivationMode.TWO_FINGER) {
                                    "Requires two fingers held simultaneously on the timer pad to arm and start."
                                } else {
                                    "Default single-finger hold or tap activation on the timer pad."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )

                            if (s.startMode == StartMode.HOLD_TO_START) {
                                Text("Hold delay", style = MaterialTheme.typography.titleSmall)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                                    listOf(150L, 300L, 500L, 750L).forEach { delayMs ->
                                        val selected = s.holdDelayMs == delayMs
                                        Surface(
                                            onClick = { onUpdateSettings { it.copy(holdDelayMs = delayMs) } },
                                            shape = MaterialTheme.shapes.small,
                                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
                                            border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                                            modifier = Modifier.heightIn(min = 48.dp),
                                        ) {
                                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                                                Text(
                                                    text = "${delayMs} ms",
                                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                                    style = MaterialTheme.typography.labelLarge,
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            Text("Decimal precision", style = MaterialTheme.typography.titleSmall)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                                TimePrecision.entries.forEach { p ->
                                    val selected = s.precision == p
                                    Surface(
                                        onClick = { onUpdateSettings { it.copy(precision = p) } },
                                        shape = MaterialTheme.shapes.small,
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
                                        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                                            Text(
                                                text = p.label,
                                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                                style = MaterialTheme.typography.labelLarge,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingSwitch("Keyboard shortcuts", "Space start/stop, Esc cancel, N new scramble, 2 for +2, D for DNF.", s.keyboardShortcutsEnabled) {
                            onUpdateSettings { cur -> cur.copy(keyboardShortcutsEnabled = it) }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingSwitch("Start / stop sound cues", "Short tone on solve start and stop.", s.soundEffectsEnabled) {
                            onUpdateSettings { cur -> cur.copy(soundEffectsEnabled = it) }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingSwitch("Haptic feedback", "Subtle vibration when timer readies, starts, or stops.", s.hapticsEnabled) {
                            onUpdateSettings { cur -> cur.copy(hapticsEnabled = it) }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingSwitch("Timer animations", "Smooth state transitions where appropriate.", s.animationsEnabled) {
                            onUpdateSettings { cur -> cur.copy(animationsEnabled = it) }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingSwitch("Fullscreen timer mode", "Hides navigation bar while timing.", s.fullscreenMode) {
                            onUpdateSettings { cur -> cur.copy(fullscreenMode = it) }
                        }
                    }
                }

                // Appearance shortcut
                OutlinedButton(
                    onClick = onOpenCustomize,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Text("Open full timer appearance customization")
                }

                // Backup & restore
                Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                    SectionHeader("Local backup & restore")
                    HairlinePanel {
                        Column(modifier = Modifier.padding(SwiftCubeSpacing.Base), verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                            Text(
                                text = "Exports all sessions and solves as validated JSON. Import skips duplicates and rejects invalid entries without overwriting existing records.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                                Button(
                                    onClick = onExportBackup,
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("backup_export_button"),
                                ) {
                                    Text("Export JSON")
                                }
                                OutlinedButton(
                                    onClick = { showImportDialog = true },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("backup_import_button"),
                                ) {
                                    Text("Import JSON")
                                }
                            }
                            OutlinedButton(
                                onClick = onExportCsv,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("backup_export_csv_button"),
                            ) {
                                Text("Export CSV")
                            }
                        }
                    }
                }

                // Scramble engine info
                Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                    SectionHeader("Scramble engine & license")
                    HairlinePanel {
                        KeyValueRow("Library", ScrambleService.LIBRARY_NAME)
                        KeyValueRow("License", ScrambleService.LIBRARY_LICENSE, showDivider = false)
                    }
                }

                Spacer(modifier = Modifier.height(SwiftCubeSpacing.Sm))
            }
        }
    }

    uiState.exportedBackupJson?.let { json ->
        AlertDialog(
            onDismissRequest = onClearExportedBackup,
            title = { Text("Exported backup JSON") },
            text = {
                OutlinedTextField(
                    value = json,
                    onValueChange = {},
                    readOnly = true,
                    maxLines = 10,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(onClick = {
                    clipboard.setText(AnnotatedString(json))
                    onClearExportedBackup()
                }) { Text("Copy & Close") }
            },
            dismissButton = { TextButton(onClick = onClearExportedBackup) { Text("Close") } },
        )
    }

    uiState.exportedCsvText?.let { csv ->
        AlertDialog(
            onDismissRequest = onClearExportedCsv,
            title = { Text("Exported solve history CSV") },
            text = {
                OutlinedTextField(
                    value = csv,
                    onValueChange = {},
                    readOnly = true,
                    maxLines = 10,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(onClick = {
                    clipboard.setText(AnnotatedString(csv))
                    onClearExportedCsv()
                }) { Text("Copy & Close") }
            },
            dismissButton = { TextButton(onClick = onClearExportedCsv) { Text("Close") } },
        )
    }

    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            title = { Text("Import solve backup JSON") },
            text = {
                OutlinedTextField(
                    value = importJson,
                    onValueChange = { importJson = it },
                    label = { Text("Paste swift_cube_backup_v1 JSON") },
                    minLines = 6,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onImportBackup(importJson)
                        importJson = ""
                        showImportDialog = false
                    },
                    enabled = importJson.isNotBlank(),
                ) { Text("Import") }
            },
            dismissButton = { TextButton(onClick = { showImportDialog = false }) { Text("Cancel") } },
        )
    }

    uiState.importSummary?.let { summary ->
        AlertDialog(
            onDismissRequest = onClearImportSummary,
            title = { Text(if (summary.success) "Import finished" else "Import rejected") },
            text = { Text(summary.message) },
            confirmButton = {
                Button(onClick = onClearImportSummary) { Text("OK") }
            },
        )
    }
}

@Composable
private fun SettingSwitch(
    title: String,
    subtitle: String,
    checked: Boolean,
    switchTestTag: String? = null,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = SwiftCubeSpacing.Base, vertical = SwiftCubeSpacing.Sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = if (switchTestTag != null) Modifier.testTag(switchTestTag) else Modifier,
        )
    }
}
