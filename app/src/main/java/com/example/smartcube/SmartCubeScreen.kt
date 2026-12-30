package com.example.smartcube

import android.media.AudioManager
import android.media.ToneGenerator
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.BluetoothSearching
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.BatteryStd
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.BluetoothConnected
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SignalCellularAlt
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ThemeMode
import com.example.personalization.AppBackgroundType
import com.example.personalization.AppThemeConfig
import com.example.personalization.OutlinedHudText
import com.example.playground.CubeAppearanceConfig
import com.example.playground.CubeInteractionMode
import com.example.playground.InteractiveCube3D
import com.example.timer.cube.CubeState
import com.example.timer.cube.ScrambleDiagram2D
import com.example.timer.model.SolvePenalty
import com.example.timer.model.TimeFormatter
import com.example.timer.model.TimePrecision
import com.example.timer.ui.QuickSolvePenaltyBar
import com.example.timer.ui.SolveStatsDisplayFormatter
import com.example.timer.ui.SolveSummaryStatsCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.LocalAppThemeConfig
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
    inspectionEnabled: Boolean = true,
    inspectionDurationSec: Int = 15,
    inspectionAudioAlerts: Boolean = true,
    onToggleInspection: ((Boolean) -> Unit)? = null,
    onBack: () -> Unit,
    onOpenHistory: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onOpenConfigArchive: () -> Unit = {},
    onOpenMusicPlayer: () -> Unit = {},
    onOpenChangelog: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    // Check whether the user configured an app-wide wallpaper so it shines behind Smart Cube AR,
    // while keeping Smart Cube AR's own cards, buttons, and colors strictly in clean original monochrome.
    val outerThemeCfg = LocalAppThemeConfig.current
    val hasActiveWallpaper = outerThemeCfg.isUsingCustomWallpaper ||
        outerThemeCfg.isUsingLiveWallpaper ||
        outerThemeCfg.hasBuiltInWallpaperOverride ||
        outerThemeCfg.backgroundType != AppBackgroundType.THEME_DEFAULT
    val origThemeConfig = remember(
        outerThemeCfg.textStrokeEnabled,
        outerThemeCfg.textStrokeColorHex,
        outerThemeCfg.textStrokeWidthDp,
    ) {
        AppThemeConfig(
            textStrokeEnabled = outerThemeCfg.textStrokeEnabled,
            textStrokeColorHex = outerThemeCfg.textStrokeColorHex,
            textStrokeWidthDp = outerThemeCfg.textStrokeWidthDp,
        )
    }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var isUiHidden by rememberSaveable { mutableStateOf(false) }
    val canToggleHide = uiState.isVirtualCubeVisible || uiState.continueWithoutCube

    LaunchedEffect(canToggleHide) {
        if (!canToggleHide && isUiHidden) {
            isUiHidden = false
        }
    }

    BackHandler(enabled = isUiHidden && !showOverflowMenu) {
        isUiHidden = false
    }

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

    LaunchedEffect(inspectionEnabled, inspectionDurationSec) {
        viewModel.syncInspectionConfig(inspectionEnabled, inspectionDurationSec)
    }

    var lastAudioWarnLevel by remember { mutableIntStateOf(0) }
    var toneGen by remember { mutableStateOf<ToneGenerator?>(null) }
    DisposableEffect(Unit) {
        onDispose {
            runCatching { toneGen?.release() }
            toneGen = null
        }
    }
    val activeWarnLevel = when {
        uiState.noCubeInspectionActive -> uiState.noCubeInspectionWarningLevel
        uiState.solvePhase == SmartCubeSolvePhase.INSPECTION -> uiState.connectedInspectionWarningLevel
        else -> 0
    }
    LaunchedEffect(activeWarnLevel, inspectionAudioAlerts) {
        if (activeWarnLevel == 0) {
            lastAudioWarnLevel = 0
            return@LaunchedEffect
        }
        if (activeWarnLevel > lastAudioWarnLevel && inspectionAudioAlerts) {
            runCatching {
                val gen = toneGen ?: ToneGenerator(AudioManager.STREAM_NOTIFICATION, 75).also {
                    toneGen = it
                }
                val tone = if (activeWarnLevel >= 3) ToneGenerator.TONE_PROP_BEEP2 else ToneGenerator.TONE_PROP_BEEP
                gen.startTone(tone, 180)
            }
        }
        lastAudioWarnLevel = activeWarnLevel
    }

    // Smart Cube AR UI stays in clean original dark monochrome (isolated from custom UI theme tinting),
    // with transparent root background so the user's wallpaper remains visible behind the screen.
    SwiftCubeTheme(
        themeMode = ThemeMode.DARK,
        dynamicColor = false,
        appThemeConfig = origThemeConfig,
    ) {
        val rootBg = if (hasActiveWallpaper) Color.Transparent else MaterialTheme.colorScheme.background
        val headerColor = if (hasActiveWallpaper) {
            MaterialTheme.colorScheme.surface.copy(alpha = 0.36f)
        } else {
            MaterialTheme.colorScheme.surface
        }
        val cardColor = if (hasActiveWallpaper) {
            MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.24f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        }

        Column(
            modifier = modifier
                .fillMaxSize()
                .background(rootBg),
        ) {
            if (isUiHidden && canToggleHide) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = SwiftCubeSpacing.Sm, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (uiState.isVirtualCubeVisible) {
                        Surface(
                            color = headerColor,
                            border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                            shape = RoundedCornerShape(10.dp),
                            shadowElevation = 0.dp,
                            tonalElevation = 0.dp,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.BluetoothConnected,
                                    contentDescription = "Connected",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = (uiState.connectionState as? SmartCubeConnectionState.Connected)?.device?.name ?: "Smart Cube",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.width(1.dp))
                    }
                    Surface(
                        color = headerColor,
                        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                        shape = RoundedCornerShape(10.dp),
                        shadowElevation = 0.dp,
                        tonalElevation = 0.dp,
                    ) {
                        IconButton(
                            onClick = { isUiHidden = false },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("smart_cube_hide_toggle_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.VisibilityOff,
                                contentDescription = "Show controls",
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            } else {
                // Original clean monochrome top header bar (zero heavy shadow over wallpaper)
                Surface(
                    color = headerColor,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (hasActiveWallpaper) 0.55f else 1f)),
                    shadowElevation = 0.dp,
                    tonalElevation = 0.dp,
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
                            OutlinedHudText(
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
                                uiState.continueWithoutCube -> "No cube connected · Timer & 2D preview"
                                connState is SmartCubeConnectionState.Connecting ->
                                    "Connecting to ${connState.device.name}..."
                                connState is SmartCubeConnectionState.Scanning -> "Scanning nearby BLE smart cubes..."
                                connState is SmartCubeConnectionState.Error -> "Connection attention needed"
                                else -> "Disconnected · Connect cube to unlock 3D AR"
                            }
                            OutlinedHudText(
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
                        if (canToggleHide) {
                            IconButton(
                                onClick = { isUiHidden = true },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("smart_cube_hide_toggle_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Visibility,
                                    contentDescription = "Hide extra controls",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("smart_cube_quick_settings_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Settings,
                                contentDescription = "Settings",
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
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
                                DropdownMenuItem(
                                    text = { Text("Solve History") },
                                    leadingIcon = { Icon(Icons.Outlined.History, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        onOpenHistory()
                                    },
                                    modifier = Modifier.testTag("smart_cube_menu_history"),
                                )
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
            }

            // Transient status note / error banner
            val activeError = (uiState.connectionState as? SmartCubeConnectionState.Error)?.message
            val bannerText = activeError ?: uiState.statusNote
            AnimatedVisibility(visible = !isUiHidden && !bannerText.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (activeError != null) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = if (hasActiveWallpaper) 0.55f else 1f)
                    },
                    border = BorderStroke(
                        1.dp,
                        if (activeError != null) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        },
                    ),
                    shadowElevation = 0.dp,
                    tonalElevation = 0.dp,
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
                    hasActiveWallpaper = hasActiveWallpaper,
                    cardColor = cardColor,
                    isUiHidden = isUiHidden,
                    onOpenHistory = onOpenHistory,
                    modifier = Modifier.weight(1f),
                )
            } else if (uiState.continueWithoutCube) {
                NoCubeTimerWorkspace(
                    uiState = uiState,
                    timerPrecision = timerPrecision,
                    hasActiveWallpaper = hasActiveWallpaper,
                    cardColor = cardColor,
                    isUiHidden = isUiHidden,
                    onTapTimer = viewModel::onNoCubeTimerTap,
                    onCancelInspection = viewModel::cancelNoCubeInspection,
                    onTogglePenalty = viewModel::toggleLastSolvePenalty,
                    onDeleteLastSolve = viewModel::deleteLastSolve,
                    onToggleSolveLock = viewModel::toggleSolveLock,
                    onOpenHistory = onOpenHistory,
                    onToggleInspection = { next ->
                        viewModel.setInspectionEnabled(next)
                        onToggleInspection?.invoke(next)
                    },
                    onNewScramble = viewModel::generateNewScramble,
                    onConnectCube = viewModel::exitNoCubeMode,
                    modifier = Modifier.weight(1f),
                )
            } else {
                DisconnectedSmartCubeContent(
                    uiState = uiState,
                    cardColor = cardColor,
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
    cardColor: Color,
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
                color = cardColor,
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
                color = cardColor,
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
 * - Timer + WCA Inspection countdown
 * - Scrambler + quick Inspection toggle
 * - Small 2D scramble preview
 * - Vertical 3-dots menu in top header (Settings, Configs, Music, Changelog, Connect Cube)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NoCubeTimerWorkspace(
    uiState: SmartCubeUiState,
    timerPrecision: TimePrecision,
    hasActiveWallpaper: Boolean,
    cardColor: Color,
    isUiHidden: Boolean,
    onTapTimer: () -> Unit,
    onCancelInspection: () -> Unit,
    onTogglePenalty: (SolvePenalty) -> Unit,
    onDeleteLastSolve: () -> Unit,
    onToggleSolveLock: (Long) -> Unit,
    onOpenHistory: () -> Unit,
    onToggleInspection: (Boolean) -> Unit,
    onNewScramble: () -> Unit,
    onConnectCube: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var confirmDeleteDialog by remember { mutableStateOf(false) }

    val previewCubeState = remember(uiState.scrambleText) {
        if (uiState.scrambleText.isBlank()) {
            CubeState.solved(3)
        } else {
            runCatching { CubeState.solved(3).applyScramble(uiState.scrambleText) }
                .getOrElse { CubeState.solved(3) }
        }
    }

    val lastSolve = uiState.lastSavedSolveId?.let { id ->
        uiState.solves.firstOrNull { it.id == id }
    }

    val digitText = when {
        uiState.noCubeInspectionActive -> when (uiState.noCubeInspectionPenalty) {
            SolvePenalty.DNF -> "DNF"
            SolvePenalty.PLUS_TWO -> "+2"
            SolvePenalty.NONE -> "${uiState.noCubeInspectionRemainingSec.coerceAtLeast(0)}"
        }
        uiState.noCubeTimerRunning -> TimeFormatter.format(uiState.noCubeElapsedMs, timerPrecision)
        uiState.noCubeElapsedMs > 0L -> TimeFormatter.format(
            uiState.noCubeElapsedMs,
            timerPrecision,
            lastSolve?.penalty ?: uiState.noCubeLastPenalty,
        )
        else -> TimeFormatter.format(0L, timerPrecision)
    }

    val digitColor = when {
        uiState.noCubeInspectionActive && uiState.noCubeInspectionWarningLevel >= 3 -> Color(0xFFD94848)
        uiState.noCubeInspectionActive && uiState.noCubeInspectionWarningLevel >= 1 -> Color(0xFFD9822B)
        else -> MaterialTheme.colorScheme.onBackground
    }

    val hintText = when {
        uiState.noCubeTimerRunning -> "Tap anywhere to stop"
        uiState.noCubeInspectionActive -> "Inspecting · Tap timer to start solve"
        uiState.inspectionEnabled -> "Tap to inspect (${uiState.inspectionDurationSec}s)"
        else -> "Tap to start timer"
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(if (hasActiveWallpaper) Color.Transparent else MaterialTheme.colorScheme.background)
            .padding(horizontal = SwiftCubeSpacing.Base, vertical = 4.dp)
            .testTag("smart_cube_no_cube_workspace"),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (isUiHidden) {
            // Hidden focus mode: show ONLY clean scrambler text without extra toolbar buttons
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (hasActiveWallpaper) Color.Black.copy(alpha = 0.20f) else Color.Transparent,
                border = null,
                shadowElevation = 0.dp,
                tonalElevation = 0.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("smart_cube_no_cube_scrambler"),
            ) {
                OutlinedHudText(
                    text = uiState.scrambleText.ifBlank { "Generating scramble..." },
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFeatureSettings = "tnum",
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        } else {
            // Original clean monochrome scrambler strip (shadow-free)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = cardColor,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (hasActiveWallpaper) 0.55f else 1f)),
                shadowElevation = 0.dp,
                tonalElevation = 0.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("smart_cube_no_cube_scrambler"),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedHudText(
                            text = "3×3 SCRAMBLE",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedHudText(
                            text = "No cube connected",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    OutlinedHudText(
                        text = uiState.scrambleText.ifBlank { "Generating scramble..." },
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFeatureSettings = "tnum",
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        val chipPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        OutlinedButton(
                            onClick = onNewScramble,
                            enabled = !uiState.scrambleLoading && !uiState.noCubeTimerRunning && !uiState.noCubeInspectionActive,
                            contentPadding = chipPadding,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("smart_cube_no_cube_new_scramble"),
                        ) {
                            Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("New Scramble", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { onToggleInspection(!uiState.inspectionEnabled) },
                            enabled = !uiState.noCubeTimerRunning,
                            contentPadding = chipPadding,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("smart_cube_inspection_toggle"),
                        ) {
                            Icon(Icons.Outlined.Timer, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (uiState.inspectionEnabled) {
                                    "Inspection: ${uiState.inspectionDurationSec}s"
                                } else {
                                    "Inspection: Off"
                                },
                                maxLines = 1,
                            )
                        }
                        OutlinedButton(
                            onClick = onConnectCube,
                            contentPadding = chipPadding,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("smart_cube_no_cube_troubleshoot"),
                        ) {
                            Icon(Icons.Outlined.Bluetooth, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Connect", maxLines = 1)
                        }
                    }
                }
            }
        }

        // Strict gating: [+2] [DNF] [DELETE] appears ONLY right after a solve finishes saving
        if (!uiState.noCubeTimerRunning && !uiState.noCubeInspectionActive &&
            uiState.noCubeElapsedMs > 0L && lastSolve != null
        ) {
            QuickSolvePenaltyBar(
                currentPenalty = lastSolve.penalty,
                isLocked = lastSolve.isLocked,
                onTogglePenalty = onTogglePenalty,
                onRequestDelete = { confirmDeleteDialog = true },
                plusTwoTestTag = "smart_cube_quick_plus2",
                dnfTestTag = "smart_cube_quick_dnf",
                deleteTestTag = "smart_cube_quick_delete",
                compact = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        // Open transparent timer area over wallpaper (NO shadows blocking wallpaper, NO 3D cube)
        androidx.compose.foundation.layout.BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(if (hasActiveWallpaper) Color.Transparent else MaterialTheme.colorScheme.background)
                .clickable(onClick = onTapTimer)
                .testTag("smart_cube_no_cube_timer"),
            contentAlignment = Alignment.Center,
        ) {
            val digitStyle = when {
                maxHeight < 105.dp -> MaterialTheme.typography.headlineLarge
                maxHeight < 145.dp -> MaterialTheme.typography.displayMedium
                else -> MaterialTheme.typography.displayLarge
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                OutlinedHudText(
                    text = digitText,
                    style = digitStyle.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                        letterSpacing = 0.5.sp,
                        shadow = null,
                    ),
                    color = digitColor,
                    maxLines = 1,
                )
                OutlinedHudText(
                    text = hintText,
                    style = MaterialTheme.typography.labelMedium.copy(
                        shadow = null,
                    ),
                    color = if (hasActiveWallpaper) {
                        MaterialTheme.colorScheme.onBackground.copy(alpha = 0.90f)
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    textAlign = TextAlign.Center,
                )
            }
        }

        // Bottom controls row: Inspection Cancel OR Stats (Average & Best when hidden; full 5-row when visible) + compact 2D scramble preview
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = SwiftCubeSpacing.Xs),
            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
            verticalAlignment = Alignment.Bottom,
        ) {
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (uiState.noCubeInspectionActive) {
                    OutlinedButton(
                        onClick = onCancelInspection,
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("smart_cube_cancel_inspection_button"),
                    ) {
                        Text("Cancel Inspection", maxLines = 1)
                    }
                } else {
                    SolveSummaryStatsCard(
                        stats = uiState.stats,
                        precision = timerPrecision,
                        containerColor = cardColor,
                        borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (hasActiveWallpaper) 0.55f else 1f),
                        labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        valueColor = MaterialTheme.colorScheme.onSurface,
                        onToggleBestLock = onToggleSolveLock,
                        onOpenHistory = null,
                        showHiddenOnlyAvgAndBest = isUiHidden,
                        minimalTransparent = isUiHidden || hasActiveWallpaper,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (hasActiveWallpaper && isUiHidden) Color.Transparent else cardColor,
                border = if (isUiHidden && hasActiveWallpaper) {
                    null
                } else {
                    BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (hasActiveWallpaper) 0.5f else 1f))
                },
                shadowElevation = 0.dp,
                tonalElevation = 0.dp,
                modifier = Modifier
                    .widthIn(min = if (isUiHidden) 96.dp else 112.dp, max = if (isUiHidden) 118.dp else 142.dp)
                    .height(if (isUiHidden) 76.dp else 88.dp)
                    .testTag("smart_cube_no_cube_2d_preview"),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(4.dp),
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

    if (confirmDeleteDialog) {
        val locked = lastSolve?.isLocked == true
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { confirmDeleteDialog = false },
            title = { Text(if (locked) "Solve is locked" else "Delete last solve?") },
            text = {
                Text(
                    if (locked) {
                        "This solve is locked to protect your best time. Unlock it first if you want to delete it."
                    } else {
                        "Delete the most recent solve from history?"
                    },
                )
            },
            confirmButton = {
                if (locked && lastSolve != null) {
                    OutlinedButton(
                        onClick = {
                            onToggleSolveLock(lastSolve.id)
                            confirmDeleteDialog = false
                        },
                    ) { Text("Unlock solve") }
                } else {
                    OutlinedButton(
                        onClick = {
                            onDeleteLastSolve()
                            confirmDeleteDialog = false
                        },
                        modifier = Modifier.testTag("smart_cube_delete_confirm_yes"),
                    ) { Text("Delete") }
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { confirmDeleteDialog = false }) { Text("Cancel") }
            },
        )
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
    hasActiveWallpaper: Boolean,
    cardColor: Color,
    isUiHidden: Boolean,
    onOpenHistory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val conn = uiState.connectionState as? SmartCubeConnectionState.Connected
    var confirmDeleteDialog by remember { mutableStateOf(false) }
    val lastSolve = uiState.lastSavedSolveId?.let { id ->
        uiState.solves.firstOrNull { it.id == id }
    }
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
            .background(if (hasActiveWallpaper) Color.Transparent else MaterialTheme.colorScheme.background)
            .padding(horizontal = SwiftCubeSpacing.Base, vertical = 2.dp)
            .testTag("smart_cube_connected_view"),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (!isUiHidden) {
            // Original monochrome device telemetry strip
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = cardColor,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (hasActiveWallpaper) 0.55f else 1f)),
                shadowElevation = 0.dp,
                tonalElevation = 0.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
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
        }

        if (uiState.scrambleText.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (isUiHidden && hasActiveWallpaper) Color.Black.copy(alpha = 0.20f) else cardColor,
                border = if (isUiHidden) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (hasActiveWallpaper) 0.55f else 1f)),
                shadowElevation = 0.dp,
                tonalElevation = 0.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("smart_cube_connected_scrambler"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedHudText(
                        text = uiState.scrambleText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = if (isUiHidden) TextAlign.Center else TextAlign.Start,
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

        // Live 3D AR magic cube — ONLY rendered when a real BLE smart cube is connected (remains visible in hidden mode too)!
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("smart_cube_virtual_3d_container"),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("smart_cube_virtual_3d"),
            ) {
                InteractiveCube3D(
                    cubeState = uiState.cubeState,
                    appearance = appearance,
                    cameraState = uiState.cameraState,
                    onCameraChanged = viewModel::onCameraChanged,
                    interactionMode = CubeInteractionMode.ORBIT,
                    activeAnimation = uiState.activeTurnAnimation,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            // Compact original monochrome timer & inspection/TPS badge
            val badgeTimeText = if (uiState.solvePhase == SmartCubeSolvePhase.INSPECTION) {
                when (uiState.connectedInspectionPenalty) {
                    SolvePenalty.DNF -> "DNF"
                    SolvePenalty.PLUS_TWO -> "+2"
                    SolvePenalty.NONE -> "${uiState.connectedInspectionRemainingSec.coerceAtLeast(0)}"
                }
            } else {
                TimeFormatter.format(uiState.elapsedMs, timerPrecision, lastSolve?.penalty ?: uiState.lastSolvePenalty)
            }
            val badgeColor = when {
                uiState.solvePhase == SmartCubeSolvePhase.INSPECTION &&
                    uiState.connectedInspectionWarningLevel >= 3 -> Color(0xFFD94848)
                uiState.solvePhase == SmartCubeSolvePhase.INSPECTION &&
                    uiState.connectedInspectionWarningLevel >= 1 -> Color(0xFFD9822B)
                else -> MaterialTheme.colorScheme.onSurface
            }
            val badgeSubtitle = if (uiState.solvePhase == SmartCubeSolvePhase.INSPECTION) {
                "Inspecting · Turn any face to start"
            } else {
                "${uiState.solvePhase.label} · ${uiState.moveHistory.size} moves · ${"%.1f".format(uiState.tps)} TPS"
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = if (hasActiveWallpaper) 0.45f else 0.88f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                shadowElevation = 0.dp,
                tonalElevation = 0.dp,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 6.dp),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    OutlinedHudText(
                        text = badgeTimeText,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                            letterSpacing = 0.5.sp,
                        ),
                        color = badgeColor,
                    )
                    OutlinedHudText(
                        text = badgeSubtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
        }

        // Strict gating: [+2] [DNF] [DELETE] appears ONLY right after a connected solve finishes saving
        if (uiState.solvePhase == SmartCubeSolvePhase.SOLVED && lastSolve != null) {
            QuickSolvePenaltyBar(
                currentPenalty = lastSolve.penalty,
                isLocked = lastSolve.isLocked,
                onTogglePenalty = viewModel::toggleLastSolvePenalty,
                onRequestDelete = { confirmDeleteDialog = true },
                plusTwoTestTag = "smart_cube_connected_plus2",
                dnfTestTag = "smart_cube_connected_dnf",
                deleteTestTag = "smart_cube_connected_delete",
                compact = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (isUiHidden) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = SwiftCubeSpacing.Xs),
                horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                verticalAlignment = Alignment.Bottom,
            ) {
                SolveSummaryStatsCard(
                    stats = uiState.stats,
                    precision = timerPrecision,
                    containerColor = cardColor,
                    borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                    labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    valueColor = MaterialTheme.colorScheme.onSurface,
                    onToggleBestLock = viewModel::toggleSolveLock,
                    onOpenHistory = null,
                    showHiddenOnlyAvgAndBest = true,
                    minimalTransparent = true,
                    modifier = Modifier.weight(1f),
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (hasActiveWallpaper) Color.Transparent else cardColor,
                    border = if (hasActiveWallpaper) null else BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant),
                    shadowElevation = 0.dp,
                    tonalElevation = 0.dp,
                    modifier = Modifier
                        .widthIn(min = 96.dp, max = 118.dp)
                        .height(76.dp)
                        .testTag("smart_cube_connected_2d_preview"),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(4.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        ScrambleDiagram2D(
                            cubeState = previewCubeState,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        } else {
            SolveSummaryStatsCard(
                stats = uiState.stats,
                precision = timerPrecision,
                containerColor = cardColor,
                borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (hasActiveWallpaper) 0.55f else 1f),
                labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                valueColor = MaterialTheme.colorScheme.onSurface,
                onToggleBestLock = viewModel::toggleSolveLock,
                onOpenHistory = onOpenHistory,
                minimalTransparent = hasActiveWallpaper,
                compactGrid = true,
                modifier = Modifier.fillMaxWidth(),
            )

            // Action row (single compact scrollable row so the 3D cube retains full height)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(bottom = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (uiState.solvePhase == SmartCubeSolvePhase.INSPECTION) {
                    OutlinedButton(
                        onClick = viewModel::cancelConnectedInspection,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("smart_cube_connected_cancel_inspect_button"),
                    ) {
                        Text("Cancel Inspect")
                    }
                } else if (uiState.inspectionEnabled && uiState.solvePhase != SmartCubeSolvePhase.RUNNING) {
                    OutlinedButton(
                        onClick = viewModel::startConnectedInspection,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("smart_cube_connected_inspect_button"),
                    ) {
                        Icon(Icons.Outlined.Timer, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Inspect (${uiState.inspectionDurationSec}s)")
                    }
                }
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

    if (confirmDeleteDialog) {
        val locked = lastSolve?.isLocked == true
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { confirmDeleteDialog = false },
            title = { Text(if (locked) "Solve is locked" else "Delete last solve?") },
            text = {
                Text(
                    if (locked) {
                        "This solve is locked to protect your best time. Unlock it first if you want to delete it."
                    } else {
                        "Delete the most recent smart cube solve from history?"
                    },
                )
            },
            confirmButton = {
                if (locked && lastSolve != null) {
                    OutlinedButton(
                        onClick = {
                            viewModel.toggleSolveLock(lastSolve.id)
                            confirmDeleteDialog = false
                        },
                    ) { Text("Unlock solve") }
                } else {
                    OutlinedButton(
                        onClick = {
                            viewModel.deleteLastSolve()
                            confirmDeleteDialog = false
                        },
                    ) { Text("Delete") }
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { confirmDeleteDialog = false }) { Text("Cancel") }
            },
        )
    }
}
