package com.example.externaltimer

import android.view.KeyEvent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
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
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.BluetoothDisabled
import androidx.compose.material.icons.outlined.CheckCircleOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.components.HairlinePanel
import com.example.ui.components.SectionHeader
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.SwiftCubeSpacing

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExternalTimerScreen(
    uiState: ExternalTimerUiState,
    viewModel: ExternalTimerViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val testPadFocus = remember { FocusRequester() }
    var testPadActive by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        viewModel.refreshCapabilityState()
        if (results.values.all { it }) {
            viewModel.startScan()
        }
    }

    LaunchedEffect(Unit) {
        viewModel.refreshCapabilityState()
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
                    modifier = Modifier.heightIn(min = 48.dp).testTag("external_timer_back"),
                ) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back to timer")
                }
                Text(
                    text = "External timer",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = { viewModel.refreshCapabilityState() },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("external_timer_refresh"),
                ) {
                    Icon(Icons.Outlined.Refresh, contentDescription = "Refresh Bluetooth status")
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(SwiftCubeSpacing.Base),
                verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Lg),
            ) {
                // Connection status card
                HairlinePanel {
                    Column(
                        modifier = Modifier.padding(SwiftCubeSpacing.Base),
                        verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                    ) {
                        val conn = uiState.connectionState
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                        ) {
                            Icon(
                                imageVector = when (conn) {
                                    is ExternalTimerConnectionState.Connected -> Icons.Outlined.CheckCircleOutline
                                    ExternalTimerConnectionState.Scanning,
                                    is ExternalTimerConnectionState.Connecting,
                                    -> Icons.Outlined.Bluetooth
                                    else -> Icons.Outlined.BluetoothDisabled
                                },
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = when (conn) {
                                        ExternalTimerConnectionState.Disconnected -> "No external BLE timer connected"
                                        ExternalTimerConnectionState.Scanning -> "Scanning for BLE timers..."
                                        is ExternalTimerConnectionState.Connecting -> "Connecting to ${conn.deviceName}..."
                                        is ExternalTimerConnectionState.Connected -> "Connected · ${conn.deviceName}"
                                        is ExternalTimerConnectionState.Error -> "Connection error"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    text = when (conn) {
                                        is ExternalTimerConnectionState.Connected ->
                                            "${conn.transport.label} · Pad: ${conn.padState.label}" +
                                                (conn.lastReportedMs?.let { " · Last: ${it}ms" } ?: "")
                                        is ExternalTimerConnectionState.Error -> conn.message
                                        else -> "Touchscreen timer always stays available. Bluetooth is optional."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                            when (conn) {
                                ExternalTimerConnectionState.Scanning -> {
                                    OutlinedButton(
                                        onClick = { viewModel.stopScan() },
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("external_stop_scan"),
                                    ) { Text("Stop scan") }
                                }
                                is ExternalTimerConnectionState.Connected,
                                is ExternalTimerConnectionState.Connecting,
                                -> {
                                    OutlinedButton(
                                        onClick = { viewModel.disconnect() },
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("external_disconnect"),
                                    ) { Text("Disconnect") }
                                }
                                else -> {
                                    Button(
                                        onClick = {
                                            if (viewModel.uiState.value.hasBlePermissions) {
                                                viewModel.startScan()
                                            } else {
                                                permissionLauncher.launch(viewModel.requiredPermissions())
                                            }
                                        },
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("external_scan_button"),
                                    ) { Text("Scan BLE timers") }
                                    if (!uiState.preferences.lastDeviceAddress.isNullOrBlank()) {
                                        OutlinedButton(
                                            onClick = {
                                                if (viewModel.uiState.value.hasBlePermissions) {
                                                    viewModel.reconnectLastDevice()
                                                } else {
                                                    permissionLauncher.launch(viewModel.requiredPermissions())
                                                }
                                            },
                                            modifier = Modifier.heightIn(min = 48.dp).testTag("external_reconnect"),
                                        ) { Text("Reconnect") }
                                    }
                                }
                            }
                        }

                        uiState.statusNotice?.let { notice ->
                            Text(
                                text = notice,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                // Real discovered BLE devices
                Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                    SectionHeader("Discovered BLE devices", trailing = "${uiState.discoveredDevices.size}")
                    HairlinePanel {
                        if (uiState.discoveredDevices.isEmpty()) {
                            Text(
                                text = if (uiState.connectionState is ExternalTimerConnectionState.Scanning) {
                                    "Listening for nearby GAN Smart Timer, StackmatLink, or compatible BLE timer advertisements..."
                                } else {
                                    "No devices found yet. Put your timer in pairing/ready mode and tap Scan BLE timers."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(SwiftCubeSpacing.Base),
                            )
                        } else {
                            uiState.discoveredDevices.forEachIndexed { idx, device ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { viewModel.connect(device) }
                                        .padding(horizontal = SwiftCubeSpacing.Base, vertical = SwiftCubeSpacing.Md)
                                        .heightIn(min = 52.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(device.name, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            text = "${device.address} · ${device.rssi} dBm · " +
                                                if (device.advertisesGanService) "GAN 0xFFF0" else "Custom / Unverified",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    TextButton(
                                        onClick = { viewModel.connect(device) },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    ) { Text("Connect") }
                                }
                                if (idx < uiState.discoveredDevices.lastIndex) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                }
                            }
                        }
                    }
                }

                // HID / USB keyboard mapping & test pad
                Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                    SectionHeader("Bluetooth / USB HID mapping", trailing = "No scan needed")
                    val mapping = uiState.preferences.mapping
                    HairlinePanel {
                        Column(
                            modifier = Modifier.padding(SwiftCubeSpacing.Base),
                            verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Outlined.Keyboard, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.size(SwiftCubeSpacing.Sm))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Enable HID / keyboard timer input", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "Captures external keyboard/button events on the timer screen.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Switch(
                                    checked = mapping.hidEnabled,
                                    onCheckedChange = { enabled ->
                                        viewModel.updateMapping { it.copy(hidEnabled = enabled) }
                                    },
                                    modifier = Modifier.testTag("external_hid_toggle"),
                                )
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Text("START / STOP KEY", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                                listOf(KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_DPAD_CENTER).forEach { code ->
                                    MappingChip(
                                        label = ExternalTimerInputMapping.keyCodeLabel(code),
                                        selected = mapping.startStopKeyCode == code,
                                        onClick = { viewModel.updateMapping { it.copy(startStopKeyCode = code) } },
                                    )
                                }
                            }

                            Text("INSPECTION KEY", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                                listOf(KeyEvent.KEYCODE_I, KeyEvent.KEYCODE_R, KeyEvent.KEYCODE_ENTER).forEach { code ->
                                    MappingChip(
                                        label = ExternalTimerInputMapping.keyCodeLabel(code),
                                        selected = mapping.inspectKeyCode == code,
                                        onClick = { viewModel.updateMapping { it.copy(inspectKeyCode = code) } },
                                    )
                                }
                            }

                            Column {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Duplicate-input debounce", style = MaterialTheme.typography.bodyMedium)
                                    Text("${mapping.debounceMs} ms", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Slider(
                                    value = mapping.debounceMs.toFloat(),
                                    onValueChange = { v ->
                                        viewModel.updateMapping { it.copy(debounceMs = v.toLong().coerceIn(40L, 500L)) }
                                    },
                                    valueRange = 40f..500f,
                                )
                            }

                            // Live button test pad
                            Surface(
                                onClick = {
                                    testPadActive = true
                                    runCatching { testPadFocus.requestFocus() }
                                },
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(
                                    1.dp,
                                    if (testPadActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                ),
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 68.dp)
                                    .focusRequester(testPadFocus)
                                    .focusable()
                                    .onPreviewKeyEvent { keyEvent ->
                                        viewModel.handleHidKeyEvent(keyEvent.nativeKeyEvent)
                                    }
                                    .testTag("external_button_test_pad"),
                            ) {
                                Column(
                                    modifier = Modifier.padding(SwiftCubeSpacing.Md),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = if (testPadActive) "Test pad active — press external button" else "Tap to arm button test pad",
                                            style = MaterialTheme.typography.titleSmall,
                                        )
                                        if (uiState.testEvents.isNotEmpty()) {
                                            TextButton(
                                                onClick = { viewModel.clearTestEvents() },
                                                modifier = Modifier.heightIn(min = 48.dp),
                                            ) { Text("Clear") }
                                        }
                                    }
                                    if (uiState.testEvents.isEmpty()) {
                                        Text(
                                            text = "Real HID/BLE inputs appear here with debounce feedback.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    } else {
                                        uiState.testEvents.take(5).forEach { ev ->
                                            Text(
                                                text = "[${ev.source}] ${ev.label}",
                                                style = MonoCodeStyle,
                                                color = if (ev.wasDebounced) {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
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

                // Honest compatibility list
                Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                    SectionHeader("Device compatibility", trailing = "Honest status")
                    HairlinePanel {
                        uiState.compatibility.forEachIndexed { idx, spec ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(SwiftCubeSpacing.Base),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(spec.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceContainer,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        shape = MaterialTheme.shapes.small,
                                    ) {
                                        Text(
                                            text = spec.supportTier.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        )
                                    }
                                }
                                Text(
                                    text = "${spec.transport.label} · ${spec.protocolSummary}",
                                    style = MonoCodeStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = spec.notes,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (idx < uiState.compatibility.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = SwiftCubeSpacing.Lg),
                    horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        Icons.Outlined.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp).padding(top = 2.dp),
                    )
                    Text(
                        text = "Hardware verification note: real BLE packet parsing and GATT connection logic are implemented, " +
                            "but physical timer hardware has not been attached to this build environment.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun MappingChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.small,
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.heightIn(min = 48.dp),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
