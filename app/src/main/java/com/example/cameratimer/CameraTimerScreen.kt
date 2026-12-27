package com.example.cameratimer

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.personalization.AppBackgroundHost
import com.example.personalization.AppThemeConfig
import com.example.personalization.AutoTrackEnvironmentMode
import com.example.personalization.PreviewPositionPreset
import com.example.playground.CubeAppearanceConfig
import com.example.playground.CubeInteractionMode
import com.example.playground.InteractiveCube3D
import com.example.timer.cube.ScrambleDiagram2D
import com.example.timer.model.SolvePenalty
import com.example.timer.model.TimeFormatter
import com.example.timer.model.TimerBehaviorSettings
import com.example.ui.components.HairlinePanel
import com.example.ui.theme.MonoMetricStyle
import com.example.ui.theme.SwiftCubeSpacing

/**
 * Full-screen Auto Track (AR Camera Solve) HUD supporting both wide landscape solve layout
 * (animated Standby -> Inspection -> Solving -> Post-Solve transitions matching the reference
 * recordings: top scramble strip, slim left vertical quick dock, tilted 3D cube that scales
 * toward center while solving and settles back left on completion, massive centered white
 * tnum digits with OK/+2/DNF/HIDE pills, and compact bottom-right 2D net + real stats)
 * and stacked portrait mode. CameraX ImageAnalysis runs cleanly on-device with zero overlays
 * on PreviewView, strict ON_PAUSE/ON_RESUME teardown, and zero stored video.
 */
@Composable
fun CameraTimerScreen(
    uiState: CameraTimerUiState,
    viewModel: CameraTimerViewModel,
    initialScramble: String,
    appearance: CubeAppearanceConfig,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    personalization: AppThemeConfig = AppThemeConfig(),
    timerSettings: TimerBehaviorSettings = TimerBehaviorSettings(),
    onOpenSettings: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val effectiveAppearance = remember(
        appearance,
        personalization.arRenderingStyle,
        personalization.arLightingIntensity,
        personalization.arShadowIntensity,
    ) {
        personalization.arRenderingStyle.applyToCubeAppearance(
            base = appearance,
            lightingIntensity = personalization.arLightingIntensity,
            shadowIntensity = personalization.arShadowIntensity,
        )
    }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED,
        )
    }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var cameraRetryNonce by remember { mutableStateOf(0) }
    var hudDimmed by remember { mutableStateOf(false) }
    var showFullReportOverlay by remember { mutableStateOf(false) }
    var showLandscapeCameraDrawer by remember {
        mutableStateOf(personalization.arEnvironmentMode != AutoTrackEnvironmentMode.WALLPAPER_BACKDROP)
    }

    // Automatically close the full report sheet when returning to SETUP / next solve.
    LaunchedEffect(uiState.phase) {
        if (uiState.phase != CameraSolveModePhase.REPORT) {
            showFullReportOverlay = false
        }
    }

    val voiceController = remember(context) { AutoTrackVoiceController(context) }

    LaunchedEffect(uiState.inspectionVoiceAlertEnabled) {
        voiceController.setEnabled(uiState.inspectionVoiceAlertEnabled)
    }

    DisposableEffect(voiceController) {
        onDispose { voiceController.dispose() }
    }

    LaunchedEffect(uiState.voiceAlertSequence) {
        val phrase = uiState.voiceAlertText
        if (uiState.voiceAlertSequence > 0L && uiState.inspectionVoiceAlertEnabled && !phrase.isNullOrBlank()) {
            voiceController.speakPriority(phrase)
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasCameraPermission = granted
        cameraError = if (!granted) {
            "Camera permission is required for live camera tracking. Your manual timer continues to work normally."
        } else {
            null
        }
    }

    val openAppSettingsAction: () -> Unit = {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.fromParts("package", context.packageName, null)
                },
            )
        }
    }

    LaunchedEffect(Unit) {
        viewModel.setMediaPipeAssetPresent(MediaPipeAssetStatus.isTaskAssetPresent(context))
        if (uiState.phase == CameraSolveModePhase.SETUP && uiState.scrambleText.isEmpty() && initialScramble.isNotBlank()) {
            viewModel.loadInitialScramble(initialScramble)
        }
    }

    BackHandler {
        if (showFullReportOverlay) showFullReportOverlay = false else onBack()
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWide = maxWidth >= 680.dp
        val boxMaxHeight = maxHeight

        if (uiState.phase == CameraSolveModePhase.REPORT && uiState.report != null && (showFullReportOverlay || !isWide)) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
            ) {
                AutoTrackTopActionBar(
                    statusLabel = "SOLVE REPORT",
                    scrambleText = "",
                    hudDimmed = false,
                    onToggleDimmed = {},
                    showCameraToggle = false,
                    cameraDrawerOpen = false,
                    onToggleCameraDrawer = {},
                    onOpenSettings = onOpenSettings,
                    onOpenPrivacy = { viewModel.setPrivacyNoticeVisible(true) },
                    onOpenDiagnostics = { viewModel.setDiagnosticsSheetVisible(true) },
                    onBack = {
                        if (isWide) showFullReportOverlay = false else onBack()
                    },
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                CameraPostSolveReportView(
                    report = uiState.report,
                    savedToHistory = uiState.savedToHistory,
                    savedRecords = uiState.savedRecords,
                    onSaveToHistory = { viewModel.saveReportToHistory() },
                    onDeleteRecord = viewModel::deleteSavedRecord,
                    onNewCameraSolve = {
                        showFullReportOverlay = false
                        viewModel.returnToSetup(generateNextScramble = true)
                    },
                    onExitToTimer = onBack,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )
            }
        } else {
            val useFullCameraBg = isWide &&
                personalization.arEnvironmentMode != AutoTrackEnvironmentMode.WALLPAPER_BACKDROP
            val showCameraToggleInHud = isWide &&
                personalization.arEnvironmentMode == AutoTrackEnvironmentMode.WALLPAPER_BACKDROP

            // Layer 1: Full-screen personalized wallpaper / backdrop OR full-bleed camera feed
            AppBackgroundHost(
                config = personalization,
                modifier = Modifier.fillMaxSize(),
            ) {
                if (useFullCameraBg) {
                    CleanCameraPreviewBox(
                        hasPermission = hasCameraPermission,
                        cameraError = cameraError,
                        retryNonce = cameraRetryNonce,
                        onRequestPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                        onOpenAppSettings = openAppSettingsAction,
                        onRetryCamera = {
                            cameraError = null
                            cameraRetryNonce++
                        },
                        onCameraError = { cameraError = it },
                        onFrame = viewModel::onCameraFrame,
                        lifecycleOwner = lifecycleOwner,
                        environmentMode = personalization.arEnvironmentMode,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else if (isWide && hasCameraPermission) {
                    // Keep CameraX ImageAnalysis running continuously even when HUD is over Wallpaper Frame
                    CleanCameraPreviewBox(
                        hasPermission = hasCameraPermission,
                        cameraError = cameraError,
                        retryNonce = cameraRetryNonce,
                        onRequestPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                        onOpenAppSettings = openAppSettingsAction,
                        onRetryCamera = {
                            cameraError = null
                            cameraRetryNonce++
                        },
                        onCameraError = { cameraError = it },
                        onFrame = viewModel::onCameraFrame,
                        lifecycleOwner = lifecycleOwner,
                        environmentMode = personalization.arEnvironmentMode,
                        hiddenMinimized = !showLandscapeCameraDrawer,
                        modifier = if (showLandscapeCameraDrawer) {
                            Modifier
                                .align(Alignment.BottomEnd)
                                .padding(SwiftCubeSpacing.Md)
                                .size(width = 188.dp, height = 122.dp)
                                .clip(MaterialTheme.shapes.medium)
                                .border(1.dp, Color.White.copy(alpha = 0.28f), MaterialTheme.shapes.medium)
                        } else {
                            Modifier.align(Alignment.TopStart)
                        },
                    )
                }

                // Subtle vignette so white HUD digits and scramble stay legible on any wallpaper/room lighting
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = if (useFullCameraBg) 0.22f else 0.30f)),
                )

                Column(modifier = Modifier.fillMaxSize()) {
                    val activeScramble = uiState.scrambleText.ifBlank { initialScramble }
                    val isSolvingPhase = uiState.phase == CameraSolveModePhase.RUNNING || uiState.phase == CameraSolveModePhase.PAUSED
                    val statusBadge = when (uiState.phase) {
                        CameraSolveModePhase.SETUP -> if (uiState.opticalCalibrationActive) "AR READY · CAL" else "AR TIMER"
                        CameraSolveModePhase.SCRAMBLE_CHECK -> "VERIFY ${uiState.scrambleMatchCount}/9"
                        CameraSolveModePhase.INSPECTION -> "INSPECTION"
                        CameraSolveModePhase.RUNNING -> uiState.recognitionState.label.uppercase()
                        CameraSolveModePhase.PAUSED -> "PAUSED"
                        CameraSolveModePhase.REPORT -> if (uiState.report?.isVerifiedSolved == true) "SOLVED" else "STOPPED"
                    }

                    AutoTrackTopActionBar(
                        statusLabel = statusBadge,
                        scrambleText = if (isWide && !hudDimmed && !isSolvingPhase) activeScramble else "",
                        hudDimmed = hudDimmed,
                        onToggleDimmed = { hudDimmed = !hudDimmed },
                        showCameraToggle = showCameraToggleInHud,
                        cameraDrawerOpen = showLandscapeCameraDrawer,
                        onToggleCameraDrawer = { showLandscapeCameraDrawer = !showLandscapeCameraDrawer },
                        onOpenSettings = onOpenSettings,
                        onOpenPrivacy = { viewModel.setPrivacyNoticeVisible(true) },
                        onOpenDiagnostics = { viewModel.setDiagnosticsSheetVisible(true) },
                        onBack = onBack,
                    )

                    uiState.statusBanner?.let { banner ->
                        Surface(
                            color = Color.Black.copy(alpha = 0.72f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = SwiftCubeSpacing.Base, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = banner,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(onClick = viewModel::dismissBanner) {
                                    Icon(Icons.Outlined.Close, contentDescription = "Dismiss banner", tint = Color.White, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }

                    if (isWide) {
                        LandscapeAutoTrackHud(
                            uiState = uiState,
                            viewModel = viewModel,
                            initialScramble = initialScramble,
                            effectiveAppearance = effectiveAppearance,
                            personalization = personalization,
                            timerSettings = timerSettings,
                            hudDimmed = hudDimmed,
                            onToggleDimmed = { hudDimmed = !hudDimmed },
                            showCameraToggle = showCameraToggleInHud,
                            cameraDrawerOpen = showLandscapeCameraDrawer,
                            onToggleCameraDrawer = { showLandscapeCameraDrawer = !showLandscapeCameraDrawer },
                            onOpenSettings = onOpenSettings,
                            onOpenFullReport = { showFullReportOverlay = true },
                            hasCameraPermission = hasCameraPermission,
                            onRequestPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                        )
                    } else {
                        PortraitAutoTrackLayout(
                            uiState = uiState,
                            viewModel = viewModel,
                            initialScramble = initialScramble,
                            effectiveAppearance = effectiveAppearance,
                            personalization = personalization,
                            timerSettings = timerSettings,
                            hasCameraPermission = hasCameraPermission,
                            cameraError = cameraError,
                            cameraRetryNonce = cameraRetryNonce,
                            onRequestPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                            onOpenAppSettings = openAppSettingsAction,
                            onRetryCamera = {
                                cameraError = null
                                cameraRetryNonce++
                            },
                            onCameraError = { cameraError = it },
                            lifecycleOwner = lifecycleOwner,
                            previewHeight = (boxMaxHeight * 0.30f).coerceIn(160.dp, 240.dp),
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }

    CameraTimerDialogsAndSheets(
        uiState = uiState,
        onDismissPrivacy = { viewModel.setPrivacyNoticeVisible(false) },
        onDismissDiagnostics = { viewModel.setDiagnosticsSheetVisible(false) },
        onDismissManualMove = { viewModel.setManualMoveSheetVisible(false) },
        onApplyManualMove = viewModel::applyManualMove,
        onResetCalibration = viewModel::resetOpticalCalibration,
    )
}

@Composable
private fun AutoTrackTopActionBar(
    statusLabel: String,
    scrambleText: String,
    hudDimmed: Boolean,
    onToggleDimmed: () -> Unit,
    showCameraToggle: Boolean,
    cameraDrawerOpen: Boolean,
    onToggleCameraDrawer: () -> Unit,
    onOpenSettings: (() -> Unit)?,
    onOpenPrivacy: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onBack: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .background(Color.Black.copy(alpha = 0.42f))
            .padding(horizontal = SwiftCubeSpacing.Xs, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("camera_timer_back_btn"),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                contentDescription = "Back to manual timer",
                tint = Color.White,
            )
        }

        Surface(
            color = Color(0xFFB91C1C).copy(alpha = 0.86f),
            shape = RoundedCornerShape(999.dp),
            modifier = Modifier.testTag("camera_hud_status_pill"),
        ) {
            Text(
                text = statusLabel,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }

        if (scrambleText.isNotBlank()) {
            Text(
                text = scrambleText,
                style = MonoMetricStyle.copy(
                    color = Color.White,
                    shadow = Shadow(color = Color.Black.copy(alpha = 0.7f), offset = Offset(0f, 1f), blurRadius = 6f),
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp)
                    .testTag("camera_landscape_scramble"),
            )
        } else {
            Text(
                text = "AR Timer",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                maxLines = 1,
                modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
            )
        }

        if (showCameraToggle) {
            IconButton(
                onClick = onToggleCameraDrawer,
                modifier = Modifier.testTag("camera_hud_toggle_preview_btn"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.CameraAlt,
                    contentDescription = if (cameraDrawerOpen) "Hide calibration camera box" else "Show calibration camera box",
                    tint = if (cameraDrawerOpen) MaterialTheme.colorScheme.primary else Color.White,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        if (onOpenSettings != null) {
            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier.testTag("camera_timer_settings_btn"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Tune,
                    contentDescription = "Auto Track settings",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        IconButton(
            onClick = onOpenPrivacy,
            modifier = Modifier.testTag("camera_timer_privacy_btn"),
        ) {
            Icon(
                imageVector = Icons.Outlined.PrivacyTip,
                contentDescription = "Camera privacy notice",
                tint = Color.White,
                modifier = Modifier.size(20.dp),
            )
        }
        IconButton(
            onClick = onOpenDiagnostics,
            modifier = Modifier.testTag("camera_timer_diagnostics_btn"),
        ) {
            Icon(
                imageVector = Icons.Outlined.BugReport,
                contentDescription = "Open developer diagnostics",
                tint = Color.White,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun LandscapeAutoTrackHud(
    uiState: CameraTimerUiState,
    viewModel: CameraTimerViewModel,
    initialScramble: String,
    effectiveAppearance: CubeAppearanceConfig,
    personalization: AppThemeConfig,
    timerSettings: TimerBehaviorSettings,
    hudDimmed: Boolean,
    onToggleDimmed: () -> Unit,
    showCameraToggle: Boolean,
    cameraDrawerOpen: Boolean,
    onToggleCameraDrawer: () -> Unit,
    onOpenSettings: (() -> Unit)?,
    onOpenFullReport: () -> Unit,
    hasCameraPermission: Boolean,
    onRequestPermission: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isSolving = uiState.phase == CameraSolveModePhase.RUNNING || uiState.phase == CameraSolveModePhase.PAUSED
    val isInspecting = uiState.phase == CameraSolveModePhase.INSPECTION
    val isStandbyOrPostSolve = uiState.phase == CameraSolveModePhase.SETUP ||
        uiState.phase == CameraSolveModePhase.SCRAMBLE_CHECK ||
        uiState.phase == CameraSolveModePhase.REPORT

    // Smoothly transition cube prominence across Standby -> Inspection -> Solving -> Post-Solve
    // matching the three supplied reference recordings.
    val phaseCubeScale by animateFloatAsState(
        targetValue = when {
            isSolving -> 1.18f
            isInspecting -> 1.07f
            else -> 1.0f
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioNoBouncy),
        label = "autoTrackCubeScale",
    )
    val phaseCubeOffsetX by animateFloatAsState(
        targetValue = when {
            isSolving -> 32f
            isInspecting -> 14f
            else -> 0f
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioNoBouncy),
        label = "autoTrackCubeShift",
    )

    Box(modifier = modifier.padding(horizontal = SwiftCubeSpacing.Md, vertical = SwiftCubeSpacing.Sm)) {
        // Slim vertical quick-action dock along the left edge during Standby / Post-Solve
        AnimatedVisibility(
            visible = isStandbyOrPostSolve && !hudDimmed,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.CenterStart),
        ) {
            AutoTrackQuickDock(
                showCameraToggle = showCameraToggle,
                cameraDrawerOpen = cameraDrawerOpen,
                onNewScramble = {
                    if (uiState.phase == CameraSolveModePhase.REPORT) {
                        viewModel.returnToSetup(generateNextScramble = true)
                    } else {
                        viewModel.generateFreshScramble()
                    }
                },
                onToggleCameraDrawer = onToggleCameraDrawer,
                onOpenSettings = onOpenSettings,
                onOpenDiagnostics = { viewModel.setDiagnosticsSheetVisible(true) },
            )
        }

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = if (isStandbyOrPostSolve && !hudDimmed) 48.dp else 0.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
        ) {
            // Left-middle floating 3D Cube (transparent container matching reference HUD)
            Box(
                modifier = Modifier
                    .weight(if (isSolving) 0.94f else 0.78f)
                    .fillMaxHeight()
                    .testTag("camera_ar_cube_container"),
                contentAlignment = Alignment.Center,
            ) {
                InteractiveCube3D(
                    cubeState = uiState.cubeState,
                    appearance = effectiveAppearance,
                    cameraState = uiState.cameraState,
                    onCameraChanged = viewModel::updateCameraState,
                    interactionMode = CubeInteractionMode.ORBIT,
                    activeAnimation = uiState.activeAnimation,
                    showFaceLabels = personalization.arShowOptionalOverlays && !hudDimmed && !isSolving,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val scale = (personalization.arCubeScale * phaseCubeScale).coerceIn(0.65f, 1.55f)
                            scaleX = scale
                            scaleY = scale
                            translationX = personalization.arCubePositionX.coerceIn(-1f, 1f) * 60f + phaseCubeOffsetX
                            translationY = personalization.arCubePositionY.coerceIn(-1f, 1f) * 60f
                        },
                )
            }

            // Center-right focus zone: Penalty pills + Massive white timer digits + compact phase controls
            Column(
                modifier = Modifier
                    .weight(if (isSolving) 1.06f else 1.22f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                AnimatedVisibility(
                    visible = !isSolving,
                    enter = fadeIn(),
                    exit = fadeOut(),
                ) {
                    HudPenaltyPillBar(
                        activePenalty = uiState.activeSolvePenalty,
                        hudDimmed = hudDimmed,
                        onSelectPenalty = viewModel::setActiveSolvePenalty,
                        onToggleHideHud = onToggleDimmed,
                    )
                }

                Spacer(Modifier.height(4.dp))

                val timerFontSize = (personalization.timerTextSizeSp * (if (isSolving) 1.18f else 1.10f))
                    .coerceIn(58f, 114f).sp
                val displayDigits = if (isInspecting) {
                    when (uiState.inspectionPenalty) {
                        SolvePenalty.DNF -> "DNF"
                        SolvePenalty.PLUS_TWO -> "+2"
                        SolvePenalty.NONE -> "${uiState.inspectionSecondsDisplay.coerceAtLeast(0)}"
                    }
                } else {
                    TimeFormatter.format(uiState.elapsedMs, personalization.timerDisplayPrecision)
                }

                val digitColor = when {
                    isInspecting && uiState.inspectionPenalty != SolvePenalty.NONE -> MaterialTheme.colorScheme.error
                    isInspecting && uiState.inspectionRemainingMs in 1L..8_000L -> Color(0xFFF59E0B)
                    else -> Color.White
                }

                Text(
                    text = displayDigits,
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = timerFontSize,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                        shadow = Shadow(
                            color = Color.Black.copy(alpha = 0.78f),
                            offset = Offset(0f, 3f),
                            blurRadius = 18f,
                        ),
                    ),
                    color = digitColor,
                    modifier = Modifier.testTag("camera_elapsed_time"),
                )

                if (!hudDimmed && personalization.arShowOptionalOverlays) {
                    val infoLine = when (uiState.phase) {
                        CameraSolveModePhase.REPORT -> {
                            val rep = uiState.report
                            val status = if (rep?.isVerifiedSolved == true) "Verified solved" else "Stopped (unverified)"
                            "$status · ${uiState.faceTurnCount} moves · ${String.format(java.util.Locale.US, "%.2f", uiState.avgTps)} TPS"
                        }
                        CameraSolveModePhase.INSPECTION ->
                            if (uiState.inspectionRemainingMs in 1L..8_000L) "8 seconds left — start on first turn"
                            else "First physical turn starts timer automatically"
                        else -> "${uiState.faceTurnCount} moves · ${String.format(java.util.Locale.US, "%.2f", uiState.avgTps)} TPS · ${uiState.currentStage.label}"
                    }
                    Text(
                        text = infoLine,
                        style = MaterialTheme.typography.labelSmall.copy(
                            shadow = Shadow(color = Color.Black.copy(alpha = 0.75f), offset = Offset(0f, 1f), blurRadius = 8f),
                        ),
                        color = Color.White.copy(alpha = 0.85f),
                    )
                }

                Spacer(Modifier.height(SwiftCubeSpacing.Sm))

                if (!hasCameraPermission && uiState.phase == CameraSolveModePhase.SETUP) {
                    OutlinedButton(
                        onClick = onRequestPermission,
                        modifier = Modifier
                            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                            .testTag("camera_permission_grant_btn"),
                    ) {
                        Icon(Icons.Outlined.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Allow Camera Access", color = Color.White)
                    }
                    Spacer(Modifier.height(SwiftCubeSpacing.Xs))
                }

                uiState.uncertainPrompt?.let { prompt ->
                    UncertainRecoveryCard(
                        prompt = prompt,
                        onConfirmSuggested = viewModel::confirmSuggestedMove,
                        onOpenManualSheet = { viewModel.setManualMoveSheetVisible(true) },
                        onSkip = viewModel::reacquireCube,
                        onCorrectAlternative = viewModel::correctUncertainMove,
                    )
                    Spacer(Modifier.height(SwiftCubeSpacing.Xs))
                }

                AutoTrackPhaseControls(
                    uiState = uiState,
                    viewModel = viewModel,
                    initialScramble = initialScramble,
                    timerSettings = timerSettings,
                    compactLandscape = true,
                    onOpenFullReport = onOpenFullReport,
                )
            }
        }

        // Bottom-right compact 2D unfolded net + real solve stats in Standby / Post-Solve
        AnimatedVisibility(
            visible = personalization.scramblePreviewEnabled && !hudDimmed && isStandbyOrPostSolve,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(
                if (personalization.scramblePreviewPosition == PreviewPositionPreset.TOP) {
                    Alignment.TopEnd
                } else {
                    Alignment.BottomEnd
                },
            ),
        ) {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(
                            width = (personalization.scramblePreviewSize.heightDp * 1.45f).dp,
                            height = personalization.scramblePreviewSize.heightDp.dp,
                        )
                        .background(Color.Black.copy(alpha = 0.50f), MaterialTheme.shapes.small)
                        .border(1.dp, Color.White.copy(alpha = 0.18f), MaterialTheme.shapes.small)
                        .padding(4.dp)
                        .testTag("camera_preview_2d_container"),
                ) {
                    ScrambleDiagram2D(cubeState = uiState.cubeState)
                }
                AutoTrackStatsSummary(
                    savedRecords = uiState.savedRecords,
                    precision = personalization.timerDisplayPrecision,
                )
            }
        }
    }
}

@Composable
private fun PortraitAutoTrackLayout(
    uiState: CameraTimerUiState,
    viewModel: CameraTimerViewModel,
    initialScramble: String,
    effectiveAppearance: CubeAppearanceConfig,
    personalization: AppThemeConfig,
    timerSettings: TimerBehaviorSettings,
    hasCameraPermission: Boolean,
    cameraError: String?,
    cameraRetryNonce: Int,
    onRequestPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onRetryCamera: () -> Unit,
    onCameraError: (String) -> Unit,
    lifecycleOwner: androidx.lifecycle.LifecycleOwner,
    previewHeight: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        CleanCameraPreviewBox(
            hasPermission = hasCameraPermission,
            cameraError = cameraError,
            retryNonce = cameraRetryNonce,
            onRequestPermission = onRequestPermission,
            onOpenAppSettings = onOpenAppSettings,
            onRetryCamera = onRetryCamera,
            onCameraError = onCameraError,
            onFrame = viewModel::onCameraFrame,
            lifecycleOwner = lifecycleOwner,
            environmentMode = personalization.arEnvironmentMode,
            modifier = Modifier
                .fillMaxWidth()
                .height(previewHeight)
                .padding(horizontal = SwiftCubeSpacing.Md, vertical = SwiftCubeSpacing.Sm)
                .clip(MaterialTheme.shapes.medium)
                .border(1.dp, Color.White.copy(alpha = 0.2f), MaterialTheme.shapes.medium),
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = SwiftCubeSpacing.Base, vertical = SwiftCubeSpacing.Sm),
            verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            HudPenaltyPillBar(
                activePenalty = uiState.activeSolvePenalty,
                hudDimmed = false,
                onSelectPenalty = viewModel::setActiveSolvePenalty,
                onToggleHideHud = {},
            )

            Text(
                text = TimeFormatter.format(uiState.elapsedMs, personalization.timerDisplayPrecision),
                style = MaterialTheme.typography.displayMedium.copy(
                    fontSize = (personalization.timerTextSizeSp * 0.72f).coerceIn(36f, 68f).sp,
                    fontFeatureSettings = "tnum",
                ),
                color = Color.White,
                modifier = Modifier.testTag("camera_elapsed_time"),
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(168.dp)
                    .testTag("camera_ar_cube_container"),
            ) {
                InteractiveCube3D(
                    cubeState = uiState.cubeState,
                    appearance = effectiveAppearance,
                    cameraState = uiState.cameraState,
                    onCameraChanged = viewModel::updateCameraState,
                    interactionMode = CubeInteractionMode.ORBIT,
                    activeAnimation = uiState.activeAnimation,
                    showFaceLabels = personalization.arShowOptionalOverlays,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            if (personalization.scramblePreviewEnabled) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(personalization.scramblePreviewSize.heightDp.dp)
                        .background(Color.Black.copy(alpha = 0.45f), MaterialTheme.shapes.medium)
                        .border(1.dp, Color.White.copy(alpha = 0.16f), MaterialTheme.shapes.medium)
                        .padding(4.dp)
                        .testTag("camera_preview_2d_container"),
                ) {
                    ScrambleDiagram2D(cubeState = uiState.cubeState)
                }
            }

            uiState.uncertainPrompt?.let { prompt ->
                UncertainRecoveryCard(
                    prompt = prompt,
                    onConfirmSuggested = viewModel::confirmSuggestedMove,
                    onOpenManualSheet = { viewModel.setManualMoveSheetVisible(true) },
                    onSkip = viewModel::reacquireCube,
                    onCorrectAlternative = viewModel::correctUncertainMove,
                )
            }

            AutoTrackPhaseControls(
                uiState = uiState,
                viewModel = viewModel,
                initialScramble = initialScramble,
                timerSettings = timerSettings,
                compactLandscape = false,
            )

            Spacer(Modifier.height(SwiftCubeSpacing.Lg))
        }
    }
}

@Composable
private fun AutoTrackPhaseControls(
    uiState: CameraTimerUiState,
    viewModel: CameraTimerViewModel,
    initialScramble: String,
    timerSettings: TimerBehaviorSettings,
    compactLandscape: Boolean,
    onOpenFullReport: () -> Unit = {},
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        when (uiState.phase) {
            CameraSolveModePhase.SETUP -> {
                if (!compactLandscape && uiState.scrambleText.isNotBlank()) {
                    HairlinePanel {
                        Text(
                            text = "Scramble: ${uiState.scrambleText}",
                            style = MonoMetricStyle,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(SwiftCubeSpacing.Md),
                        )
                    }
                }
                Button(
                    onClick = {
                        viewModel.beginArSession(
                            scrambleVerificationRequired = timerSettings.arScrambleVerificationRequired,
                            inspectionEnabled = timerSettings.inspectionEnabled,
                            voiceAlertEnabled = timerSettings.arInspectionVoiceAlert,
                            inspectionDurationSec = timerSettings.inspectionDurationSec,
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                        .testTag("camera_ar_start_btn"),
                ) {
                    Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(8.dp))
                    Text(
                        if (timerSettings.arScrambleVerificationRequired && uiState.scrambleText.isNotBlank()) {
                            "Verify Scramble & Start AR Solve"
                        } else if (timerSettings.inspectionEnabled) {
                            "Start AR Inspection (${timerSettings.inspectionDurationSec}s)"
                        } else {
                            "Start AR Solve"
                        },
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                ) {
                    OutlinedButton(
                        onClick = viewModel::startCameraSolve,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                            .testTag("camera_start_btn"),
                    ) {
                        Text("Quick Start")
                    }
                    OutlinedButton(
                        onClick = viewModel::generateFreshScramble,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                            .testTag("camera_new_scramble_btn"),
                    ) {
                        Text("New Scramble")
                    }
                    if (initialScramble.isNotBlank() && uiState.scrambleText != initialScramble) {
                        OutlinedButton(
                            onClick = { viewModel.loadInitialScramble(initialScramble) },
                            modifier = Modifier.weight(1f).heightIn(min = SwiftCubeSpacing.MinTouchTarget),
                        ) {
                            Text("Sync")
                        }
                    }
                }
            }

            CameraSolveModePhase.SCRAMBLE_CHECK -> {
                HairlinePanel {
                    Column(
                        modifier = Modifier
                            .padding(SwiftCubeSpacing.Md)
                            .testTag("ar_scramble_check_panel"),
                        verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
                    ) {
                        Text(
                            text = "SCRAMBLE CHECK · ${uiState.scrambleMatchCount}/9 FRONT STICKERS",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = uiState.scrambleCheckStatus,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                ) {
                    OutlinedButton(
                        onClick = { viewModel.returnToSetup(generateNextScramble = false) },
                        modifier = Modifier
                            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                            .testTag("ar_cancel_check_btn"),
                    ) {
                        Text("Back")
                    }
                    Button(
                        onClick = {
                            viewModel.confirmScrambleAndStartInspection(
                                inspectionEnabled = timerSettings.inspectionEnabled,
                                voiceAlertEnabled = timerSettings.arInspectionVoiceAlert,
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                            .testTag("ar_confirm_scrambled_btn"),
                    ) {
                        Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text(if (timerSettings.inspectionEnabled) "Confirm & Inspect" else "Confirm & Start")
                    }
                }
            }

            CameraSolveModePhase.INSPECTION -> {
                val countdownLabel = when (uiState.inspectionPenalty) {
                    SolvePenalty.DNF -> "DNF"
                    SolvePenalty.PLUS_TWO -> "+2"
                    SolvePenalty.NONE -> "${uiState.inspectionSecondsDisplay.coerceAtLeast(0)}s"
                }
                HairlinePanel {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(SwiftCubeSpacing.Md)
                            .testTag("ar_inspection_panel"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "WCA INSPECTION · ${if (uiState.inspectionVoiceAlertEnabled) "VOICE AT 8s" else "SILENT"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "First physical turn starts timer automatically.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = countdownLabel,
                            style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                            color = if (uiState.inspectionPenalty != SolvePenalty.NONE) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            modifier = Modifier.testTag("camera_inspection_countdown"),
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                ) {
                    OutlinedButton(
                        onClick = { viewModel.returnToSetup(generateNextScramble = false) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                            .testTag("ar_cancel_inspection_btn"),
                    ) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = viewModel::startCameraSolve,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                            .testTag("ar_force_start_btn"),
                    ) {
                        Text("Start Now")
                    }
                }
            }

            CameraSolveModePhase.RUNNING,
            CameraSolveModePhase.PAUSED,
            -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                ) {
                    OutlinedButton(
                        onClick = {
                            if (uiState.phase == CameraSolveModePhase.RUNNING) viewModel.pauseSolve() else viewModel.resumeSolve()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                            .testTag("camera_pause_resume_btn"),
                    ) {
                        Icon(
                            imageVector = if (uiState.phase == CameraSolveModePhase.RUNNING) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.size(4.dp))
                        Text(if (uiState.phase == CameraSolveModePhase.RUNNING) "Pause" else "Resume")
                    }
                    Button(
                        onClick = viewModel::stopAndReview,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                            .testTag("camera_stop_review_btn"),
                    ) {
                        Icon(Icons.Outlined.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(4.dp))
                        Text("Stop")
                    }
                    OutlinedButton(
                        onClick = { viewModel.setManualMoveSheetVisible(true) },
                        modifier = Modifier
                            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                            .testTag("camera_manual_move_btn"),
                    ) {
                        Icon(Icons.Outlined.Edit, contentDescription = "Add / Correct Move", modifier = Modifier.size(16.dp))
                    }
                    OutlinedButton(
                        onClick = viewModel::undoLastMove,
                        enabled = uiState.recognizedMoves.isNotEmpty(),
                        modifier = Modifier
                            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                            .testTag("camera_undo_move_btn"),
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = "Undo last move", modifier = Modifier.size(16.dp))
                    }
                }
            }

            CameraSolveModePhase.REPORT -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                ) {
                    Button(
                        onClick = { viewModel.returnToSetup(generateNextScramble = true) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                            .testTag("camera_post_solve_next_btn"),
                    ) {
                        Text("New Scramble")
                    }
                    OutlinedButton(
                        onClick = onOpenFullReport,
                        modifier = Modifier
                            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                            .testTag("camera_post_solve_report_btn"),
                    ) {
                        Text("Report", color = Color.White)
                    }
                    if (uiState.savedToHistory) {
                        OutlinedButton(
                            onClick = viewModel::deleteLatestSavedRecord,
                            modifier = Modifier
                                .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                .testTag("camera_post_solve_delete_btn"),
                        ) {
                            Text("Delete", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}
