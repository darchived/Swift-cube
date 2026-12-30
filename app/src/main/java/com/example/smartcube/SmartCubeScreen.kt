package com.example.smartcube

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.BluetoothSearching
import androidx.compose.material.icons.outlined.BatteryStd
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.BluetoothConnected
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SignalCellularAlt
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.widthIn
import com.example.timer.cube.CubeState
import com.example.timer.cube.ScrambleDiagram2D
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ThemeMode
import com.example.personalization.AppThemeConfig
import com.example.playground.CubeAppearanceConfig
import com.example.playground.CubeInteractionMode
import com.example.playground.InteractiveCube3D
import com.example.timer.model.TimeFormatter
import com.example.timer.model.TimePrecision
import com.example.ui.components.SectionHeader
import com.example.ui.theme.SwiftCubeSpacing
import com.example.ui.theme.SwiftCubeTheme

/**
 * CubePulse-style Smart Cube AR screen.
 *
 * Strictly hides the 3D virtual cube until a real Bluetooth LE smart cube GATT
 * connection succeeds (`uiState.isVirtualCubeVisible == true`).
 * Zero mock devices or simulated connections are ever injected.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SmartCubeScreen(
    uiState: SmartCubeUiState,
    viewModel: SmartCubeViewModel,
    initialScramble: String = "",
    appearance: CubeAppearanceConfig = CubeAppearanceConfig(),
    timerPrecision: TimePrecision = TimePrecision.CENTISECONDS,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit = {},
    onOpenConfigArchive: () -> Unit = {},
    onOpenMusicPlayer: () -> Unit = {},
    onOpenChangelog: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val origThemeConfig = remember { AppThemeConfig() }
    var showOverflowMenu by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        viewModel.refreshDeviceStatus()
        if (results.values.all { it }) {
            viewModel.startScan()
        }
    }

    LaunchedEffect(initialScramble) {
        viewModel.seedScrambleIfBlank(initialScramble)
        viewModel.refreshDeviceStatus()
    }

    // Smart Cube AR stays strictly isolated from user personalization, wallpapers, and custom themes.
    SwiftCubeTheme(
        themeMode = ThemeMode.DARK,
        dynamicColor = false,
        appThemeConfig = origThemeConfig,
    ) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
        ) {
            // Original clean monochrome top header bar
            Surface(
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = {
                            viewModel.stopScan()
                            onBack()
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("smart_cube_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Icon(
                        imageVector = if (uiState.isVirtualCubeVisible) {
                            Icons.Outlined.BluetoothConnected
                        } else {
                            Icons.Outlined.Bluetooth
                        },
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Smart Cube AR",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val connState = uiState.connectionState
                        val sub = when {
                            uiState.isVirtualCubeVisible && connState is SmartCubeConnectionState.Connected ->
                                "${connState.device.name} · Connected"
                            uiState.continueWithoutCube -> "No cube connected · Timer & 2D preview only"
                            connState is SmartCubeConnectionState.Connecting ->
                                "Connecting to ${connState.device.name}..."
                            connState is SmartCubeConnectionState.Scanning -> "Scanning nearby BLE smart cubes..."
                            connState is SmartCubeConnectionState.Error -> "Connection attention needed"
                            else -> "Disconnected · Connect cube to unlock 3D AR"
                        }
                        Text(
                            text = sub,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (uiState.isVirtualCubeVisible) {
                        IconButton(
                            onClick = viewModel::disconnect,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("smart_cube_disconnect_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LinkOff,
                                contentDescription = "Disconnect smart cube",
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                    Box {
                        IconButton(
                            onClick = { showOverflowMenu = true },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("smart_cube_more_menu_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.MoreVert,
                                contentDescription = "More options",
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false },
                        ) {
                            if (uiState.continueWithoutCube && !uiState.isVirtualCubeVisible) {
                                DropdownMenuItem(
                                    text = { Text("Connect Smart Cube") },
                                    leadingIcon = { Icon(Icons.Outlined.Bluetooth, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        viewModel.exitNoCubeMode()
                                    },
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Music Player") },
                                leadingIcon = { Icon(Icons.Outlined.MusicNote, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    onOpenMusicPlayer()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Config & Archive") },
                                leadingIcon = { Icon(Icons.Outlined.Archive, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    onOpenConfigArchive()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("What's New") },
                                leadingIcon = { Icon(Icons.Outlined.History, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    onOpenChangelog()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Settings") },
                                leadingIcon = { Icon(Icons.Outlined.Settings, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    onOpenSettings()
                                },
                            )
                        }
                    }
                }
            }

            // Transient status note / error banner
            val activeError = (uiState.connectionState as? SmartCubeConnectionState.Error)?.message
            val bannerText = activeError ?: uiState.statusNote
            AnimatedVisibility(visible = !bannerText.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (activeError != null) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    border = BorderStroke(
                        1.dp,
                        if (activeError != null) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        },
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = SwiftCubeSpacing.Base, vertical = 6.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = bannerText.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (activeError != null) {
                                MaterialTheme.colorScheme.onErrorContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = viewModel::clearStatusNote,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Dismiss message",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }

            if (uiState.isVirtualCubeVisible) {
                ConnectedSmartCubeContent(
                    uiState = uiState,
                    viewModel = viewModel,
                    appearance = appearance,
                    timerPrecision = timerPrecision,
                    modifier = Modifier.weight(1f),
                )
            } else if (uiState.continueWithoutCube) {
                NoCubeTimerWorkspace(
                    uiState = uiState,
                    timerPrecision = timerPrecision,
                    onToggleTimer = viewModel::toggleNoCubeTimer,
                    onResetTimer = viewModel::resetNoCubeTimer,
                    onNewScramble = viewModel::generateNewScramble,
                    onConnectCube = viewModel::exitNoCubeMode,
                    modifier = Modifier.weight(1f),
                )
            } else {
                DisconnectedSmartCubeContent(
                    uiState = uiState,
                    onRequestScan = {
                        if (uiState.connectionState is SmartCubeConnectionState.Scanning) {
                            viewModel.stopScan()
                        } else if (uiState.hasBlePermissions) {
                            viewModel.startScan()
                        } else {
                            permissionLauncher.launch(viewModel.requiredPermissions())
                        }
                    },
                    onConnect = viewModel::connect,
                    onContinueAnyway = viewModel::enterNoCubeMode,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun DisconnectedSmartCubeContent(
    uiState: SmartCubeUiState,
    onRequestScan: () -> Unit,
    onConnect: (DiscoveredSmartCube) -> Unit,
    onContinueAnyway: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isScanning = uiState.connectionState is SmartCubeConnectionState.Scanning
    val isConnecting = uiState.connectionState is SmartCubeConnectionState.Connecting

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = SwiftCubeSpacing.Base)
            .testTag("smart_cube_disconnected_view"),
        verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
    ) {
        item {
            Spacer(modifier = Modifier.height(6.dp))
            // Radar hero card — original monochrome surface, NO 3D virtual cube shown here
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(SwiftCubeSpacing.Lg),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isScanning || isConnecting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(56.dp),
                            color = MaterialTheme.colorScheme.primary,
                            strokeWidth = 2.5.dp,
                        )
                    }
                    Icon(
                        imageVector = if (isScanning) {
                            Icons.AutoMirrored.Outlined.BluetoothSearching
                        } else {
                            Icons.Outlined.Bluetooth
                        },
                        contentDescription = "Bluetooth smart cube status",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(30.dp),
                    )
                }
                Text(
                    text = "Connect a smart cube",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = "The live 3D AR cube stays hidden until a real Bluetooth smart cube connects — just like CubePulse. Twist your cube to wake it, then tap Scan.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(4.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = onRequestScan,
                        enabled = !isConnecting,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("smart_cube_scan_button"),
                    ) {
                        Icon(
                            imageVector = if (isScanning) Icons.Outlined.Close else Icons.AutoMirrored.Outlined.BluetoothSearching,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (isScanning) "Stop scanning" else "Scan for smart cubes")
                    }
                    OutlinedButton(
                        onClick = onContinueAnyway,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("smart_cube_continue_anyway_button"),
                    ) {
                        Text("Continue Anyway")
                    }
                }
                if (!uiState.bleSupported) {
                    Text(
                        text = "Bluetooth LE is unavailable on this device.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                } else if (!uiState.bluetoothEnabled) {
                    Text(
                        text = "Turn on Bluetooth in Android Settings to discover nearby cubes.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                    }
                }
            }
        }

        if (uiState.discoveredCubes.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Nearby Smart Cubes",
                    trailing = "${uiState.discoveredCubes.size} found",
                )
            }
            items(uiState.discoveredCubes, key = { it.address }) { cube ->
                DiscoveredCubeCard(
                    cube = cube,
                    isConnecting = (uiState.connectionState as? SmartCubeConnectionState.Connecting)?.device?.address == cube.address,
                    onConnect = { onConnect(cube) },
                )
            }
        } else if (isScanning) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = SwiftCubeSpacing.Md),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Listening for GAN, GoCube, Giiker, QiYi & MoYu BLE advertisements...",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }

        item {
            SectionHeader(title = "Supported Smart Cubes", trailing = "BLE GATT")
        }
        items(
            items = listOf(
                SmartCubeBrand.GAN,
                SmartCubeBrand.GOCUBE,
                SmartCubeBrand.GIIKER,
                SmartCubeBrand.QIYI,
                SmartCubeBrand.MOYU,
            ),
            key = { it.name },
        ) { brand ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = brand.displayName,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (brand.supportsGyro) "Gyro + Moves" else "Moves",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = brand.protocolLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = brand.verificationNote,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                    )
                }
            }
        }
        item {
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

/**
 * V1.0.0 "Continue Anyway" workspace when no real BLE smart cube is connected.
 * Strictly renders NO 3D virtual cube — ONLY:
 * - Timer (tap to start/stop)
 * - Scrambler
 * - Small 2D scramble preview
 * - Vertical 3-dots menu in top header (Settings, Configs, Music, Changelog, Connect Cube)
 */
@Composable
private fun NoCubeTimerWorkspace(
    uiState: SmartCubeUiState,
    timerPrecision: TimePrecision,
    onToggleTimer: () -> Unit,
    onResetTimer: () -> Unit,
    onNewScramble: () -> Unit,
    onConnectCube: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val previewCubeState = remember(uiState.scrambleText) {
        if (uiState.scrambleText.isBlank()) {
            CubeState.solved(3)
        } else {
            runCatching { CubeState.solved(3).applyScramble(uiState.scrambleText) }
                .getOrElse { CubeState.solved(3) }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = SwiftCubeSpacing.Base, vertical = SwiftCubeSpacing.Sm)
            .testTag("smart_cube_no_cube_workspace"),
        verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
    ) {
        // Original clean monochrome scrambler strip
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("smart_cube_no_cube_scrambler"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "3×3 SCRAMBLE",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "No cube connected",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = uiState.scrambleText.ifBlank { "Generating scramble..." },
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFeatureSettings = "tnum",
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                ) {
                    OutlinedButton(
                        onClick = onNewScramble,
                        enabled = !uiState.scrambleLoading,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("smart_cube_no_cube_new_scramble"),
                    ) {
                        Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("New Scramble")
                    }
                    OutlinedButton(
                        onClick = onConnectCube,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("smart_cube_no_cube_troubleshoot"),
                    ) {
                        Icon(Icons.Outlined.Bluetooth, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Connect")
                    }
                }
            }
        }

        // Open clean original monochrome timer area (NO purple card, NO personalization, NO 3D cube)
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.background)
                .clickable(onClick = onToggleTimer)
                .testTag("smart_cube_no_cube_timer"),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = TimeFormatter.format(uiState.noCubeElapsedMs, timerPrecision),
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                        letterSpacing = 0.5.sp,
                    ),
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                )
                Text(
                    text = if (uiState.noCubeTimerRunning) "Tap anywhere to stop" else "Tap to start timer",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (!uiState.noCubeTimerRunning && uiState.noCubeElapsedMs > 0L) {
                    OutlinedButton(
                        onClick = onResetTimer,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text("Reset")
                    }
                }
            }
        }

        // Small clean monochrome 2D scramble preview (NO 3D virtual cube)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = SwiftCubeSpacing.Sm),
            contentAlignment = Alignment.CenterEnd,
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .widthIn(min = 148.dp, max = 188.dp)
                    .height(112.dp)
                    .testTag("smart_cube_no_cube_2d_preview"),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    ScrambleDiagram2D(
                        cubeState = previewCubeState,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }
}

@Composable
private fun DiscoveredCubeCard(
    cube: DiscoveredSmartCube,
    isConnecting: Boolean,
    onConnect: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.Bluetooth,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(22.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = cube.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = cube.brand.displayName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Icon(
                        imageVector = Icons.Outlined.SignalCellularAlt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(12.dp),
                    )
                    Text(
                        text = "${cube.rssi} dBm",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Button(
                onClick = onConnect,
                enabled = !isConnecting,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("smart_cube_connect_${cube.address}"),
            ) {
                Text(if (isConnecting) "Linking..." else "Connect")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ConnectedSmartCubeContent(
    uiState: SmartCubeUiState,
    viewModel: SmartCubeViewModel,
    appearance: CubeAppearanceConfig,
    timerPrecision: TimePrecision,
    modifier: Modifier = Modifier,
) {
    val conn = uiState.connectionState as? SmartCubeConnectionState.Connected

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = SwiftCubeSpacing.Base, vertical = SwiftCubeSpacing.Xs)
            .testTag("smart_cube_connected_view"),
        verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
    ) {
        // Original monochrome device telemetry strip
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = conn?.device?.brand?.displayName ?: "Smart Cube",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (conn?.batteryPercent != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.BatteryStd,
                                contentDescription = "Battery",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "${conn.batteryPercent}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                    Text(
                        text = if (conn?.supportsGyro == true) "GYRO" else "NO GYRO",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        if (uiState.scrambleText.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = uiState.scrambleText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (uiState.scrambleMatched) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Outlined.CheckCircle,
                            contentDescription = "Scramble matched",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }

        // Live 3D AR cube — ONLY rendered when a real BLE smart cube is connected!
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("smart_cube_virtual_3d_container"),
            contentAlignment = Alignment.Center,
        ) {
            InteractiveCube3D(
                cubeState = uiState.cubeState,
                appearance = appearance,
                cameraState = uiState.cameraState,
                onCameraChanged = viewModel::onCameraChanged,
                interactionMode = CubeInteractionMode.ORBIT,
                activeAnimation = uiState.activeTurnAnimation,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("smart_cube_virtual_3d"),
            )
            // Compact original monochrome timer & TPS badge
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 6.dp),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = TimeFormatter.format(uiState.elapsedMs, timerPrecision),
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                            letterSpacing = 0.5.sp,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "${uiState.solvePhase.label} · ${uiState.moveHistory.size} moves · ${"%.1f".format(uiState.tps)} TPS",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
        }

        // Action row
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = SwiftCubeSpacing.Sm),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = viewModel::resetToSolved,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("smart_cube_reset_sync_button"),
            ) {
                Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Reset Sync")
            }
            OutlinedButton(
                onClick = viewModel::generateNewScramble,
                enabled = !uiState.scrambleLoading,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("smart_cube_new_scramble_button"),
            ) {
                Text("New Scramble")
            }
            AnimatedVisibility(
                visible = uiState.solvePhase == SmartCubeSolvePhase.SOLVED && !uiState.savedLastSolve,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                Button(
                    onClick = viewModel::saveLastSolve,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("smart_cube_save_solve_button"),
                ) {
                    Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Save Solve")
                }
            }
        }
    }
}
