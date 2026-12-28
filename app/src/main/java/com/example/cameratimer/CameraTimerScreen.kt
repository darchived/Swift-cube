package com.example.cameratimer

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.WindowManager
import android.speech.tts.TextToSpeech
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Cameraswitch
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.personalization.AppBackgroundHost
import com.example.personalization.AppThemeConfig
import com.example.personalization.AutoTrackEnvironmentMode
import com.example.personalization.HudBarFillStyle
import com.example.personalization.HudBarShape
import com.example.personalization.PersonalizationColorMath
import com.example.personalization.PreviewPositionPreset
import com.example.playground.CubeAppearanceConfig
import com.example.playground.CubeInteractionMode
import com.example.playground.InteractiveCube3D
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.TextButton
import com.example.timer.cube.CubeColor
import com.example.timer.cube.ScrambleDiagram2D
import com.example.timer.model.AutoTrackCameraLens
import com.example.timer.model.SolvePenalty
import com.example.timer.model.TimeFormatter
import com.example.timer.model.TimerBehaviorSettings
import com.example.ui.theme.MonoMetricStyle
import com.example.ui.theme.SwiftCubeSpacing
import kotlinx.coroutines.delay
import java.util.Locale

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun AppThemeConfig.resolveHudShape(): Shape = when (hudBarShape) {
    HudBarShape.TILE -> RoundedCornerShape(4.dp)
    HudBarShape.ROUNDED -> RoundedCornerShape(12.dp)
    HudBarShape.BUBBLE -> RoundedCornerShape(999.dp)
}

private fun AppThemeConfig.resolveHudDockColor(): Color {
    val alpha = when (hudBarFillStyle) {
        HudBarFillStyle.TRANSPARENT -> 0.10f
        HudBarFillStyle.GLASS -> hudFillOpacity.coerceIn(0.20f, 0.78f)
        HudBarFillStyle.FILLED -> hudFillOpacity.coerceIn(0.75f, 0.98f)
    }
    return if (useDefaultPalette) {
        Color.Black.copy(alpha = alpha)
    } else {
        Color(navBarColorHex or 0xFF000000L).copy(alpha = alpha)
    }
}

private fun AppThemeConfig.resolveHudBorderColor(): Color = if (useDefaultPalette) {
    Color.White.copy(alpha = 0.22f)
} else {
    Color(secondaryColorHex or 0xFF000000L).copy(alpha = 0.55f)
}

/**
 * Full-screen Landscape-locked Auto Track (AR Camera Solve) HUD matching the exact MP4 layout:
 * - Strict landscape lock (`SCREEN_ORIENTATION_SENSOR_LANDSCAPE`)
 * - Front Camera default (widest desk FOV + horizontal mirror compensation), Back & External Webcam supported
 * - Default full-bleed personalized wallpaper backdrop while CameraX ImageAnalysis runs invisibly
 * - Distraction-free RUNNING mode: ONLY large floating 3D cube + huge white tabular timer digits
 * - Clean Result HUD on completion with quick Full Report / Delete / Next Solve controls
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
    drawOwnBackground: Boolean = true,
    onSelectCameraLens: ((AutoTrackCameraLens) -> Unit)? = null,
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

    // Lock screen to sensor landscape + full-bleed edge-to-edge under display cutout + transient system bars
    DisposableEffect(context) {
        val activity = context.findActivity()
        val window = activity?.window
        val previousOrientation = activity?.requestedOrientation
        val previousCutoutMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window?.attributes?.layoutInDisplayCutoutMode
        } else {
            null
        }
        runCatching {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            if (window != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val attrs = window.attributes
                    attrs.layoutInDisplayCutoutMode =
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                    window.attributes = attrs
                }
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    systemBarsBehavior =
                        WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    hide(WindowInsetsCompat.Type.systemBars())
                }
            }
        }
        onDispose {
            runCatching {
                if (window != null) {
                    WindowCompat.getInsetsController(window, window.decorView)
                        .show(WindowInsetsCompat.Type.systemBars())
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && previousCutoutMode != null) {
                        val attrs = window.attributes
                        attrs.layoutInDisplayCutoutMode = previousCutoutMode
                        window.attributes = attrs
                    }
                }
                if (activity != null && previousOrientation != null) {
                    activity.requestedOrientation = previousOrientation
                }
            }
        }
    }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED,
        )
    }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var cameraRetryNonce by remember { mutableStateOf(0) }
    var ttsReady by remember { mutableStateOf(false) }
    var hudDimmed by remember { mutableStateOf(false) }
    var showLandscapeCameraDrawer by remember { mutableStateOf(false) }
    var runningControlsVisible by remember { mutableStateOf(false) }
    var showFullReportModal by remember { mutableStateOf(false) }
    var activeLens by remember(timerSettings.arCameraLens) { mutableStateOf(timerSettings.arCameraLens) }

    val ttsEngine = remember(context) {
        var instance: TextToSpeech? = null
        runCatching {
            instance = TextToSpeech(context.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    runCatching { instance?.language = Locale.US }
                    ttsReady = true
                }
            }
        }
        instance
    }

    DisposableEffect(ttsEngine) {
        onDispose {
            runCatching {
                ttsEngine?.stop()
                ttsEngine?.shutdown()
            }
        }
    }

    LaunchedEffect(uiState.voiceAlertSequence, ttsReady) {
        val phrase = uiState.voiceAlertText
        if (uiState.voiceAlertSequence > 0L && uiState.inspectionVoiceAlertEnabled && !phrase.isNullOrBlank() && ttsReady) {
            runCatching {
                ttsEngine?.speak(phrase, TextToSpeech.QUEUE_FLUSH, null, "swift_cube_ar_cue_${uiState.voiceAlertSequence}")
            }
        }
    }

    LaunchedEffect(uiState.phase) {
        if (uiState.phase != CameraSolveModePhase.RUNNING) {
            runningControlsVisible = false
        }
        if (uiState.phase != CameraSolveModePhase.REPORT) {
            showFullReportModal = false
        }
    }

    LaunchedEffect(runningControlsVisible, uiState.phase) {
        if (runningControlsVisible && uiState.phase == CameraSolveModePhase.RUNNING) {
            delay(4_000L)
            runningControlsVisible = false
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
        if (showFullReportModal) {
            showFullReportModal = false
        } else {
            onBack()
        }
    }

    val isRunningCleanMode = uiState.phase == CameraSolveModePhase.RUNNING && !runningControlsVisible
    val isScanningSixFaces = uiState.sixFaceScan.active
    val useFullCameraBg = isScanningSixFaces || (personalization.arEnvironmentMode != AutoTrackEnvironmentMode.WALLPAPER_BACKDROP)
    val mirrorFront = activeLens == AutoTrackCameraLens.FRONT

    val hudBody: @Composable BoxScope.() -> Unit = {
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
                onFrame = { image -> viewModel.onCameraFrame(image, mirrorHorizontal = mirrorFront) },
                lifecycleOwner = lifecycleOwner,
                environmentMode = if (isScanningSixFaces) AutoTrackEnvironmentMode.CAMERA_LIVE else personalization.arEnvironmentMode,
                cameraLens = activeLens,
                useFitCenterScale = isScanningSixFaces,
                modifier = Modifier.fillMaxSize(),
            )
            if (!isScanningSixFaces && hasCameraPermission && cameraError == null) {
                ARCubeTrackingOverlay(
                    bounds = uiState.detectedBounds,
                    detectedColors = uiState.liveDetectedColors,
                    cubeLocked = uiState.cubeLocked,
                    frameAspect = uiState.liveFrameAspect,
                    physicalTrack = uiState.physicalTrack,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        } else if (hasCameraPermission) {
            val pipOpen = showLandscapeCameraDrawer && !isRunningCleanMode
            val pipModifier = if (pipOpen) {
                Modifier
                    .align(Alignment.BottomEnd)
                    .displayCutoutPadding()
                    .padding(SwiftCubeSpacing.Md)
                    .size(width = 188.dp, height = 118.dp)
                    .clip(personalization.resolveHudShape())
                    .border(1.dp, personalization.resolveHudBorderColor(), personalization.resolveHudShape())
            } else {
                Modifier.align(Alignment.TopStart)
            }
            // Headless ImageAnalysis over pure full-bleed wallpaper (binds Preview only if user opens PIP from menu)
            Box(modifier = pipModifier) {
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
                    onFrame = { image -> viewModel.onCameraFrame(image, mirrorHorizontal = mirrorFront) },
                    lifecycleOwner = lifecycleOwner,
                    environmentMode = personalization.arEnvironmentMode,
                    cameraLens = activeLens,
                    hiddenMinimized = !pipOpen,
                    modifier = if (pipOpen) Modifier.fillMaxSize() else Modifier,
                )
                if (pipOpen && cameraError == null) {
                    ARCubeTrackingOverlay(
                        bounds = uiState.detectedBounds,
                        detectedColors = uiState.liveDetectedColors,
                        cubeLocked = uiState.cubeLocked,
                        frameAspect = uiState.liveFrameAspect,
                        physicalTrack = uiState.physicalTrack,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        // Only add a whisper-light readability tint in non-scanner live camera mode; wallpaper mode stays 100% pure & bright
        if (useFullCameraBg && !isScanningSixFaces) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.08f)),
            )
        }

        if (isScanningSixFaces) {
            FullScreenSixFaceScannerHud(
                scan = uiState.sixFaceScan,
                hasCameraPermission = hasCameraPermission,
                frameAspect = uiState.liveFrameAspect,
                onRequestPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                onCycleCellColor = viewModel::cycleLiveScanCellColor,
                onCaptureNow = viewModel::captureCurrentScanFaceManual,
                onRedoFace = viewModel::redoScanFace,
                onStartSolvedInstead = {
                    viewModel.cancelSixFaceScan()
                    viewModel.resetToSolvedStart()
                },
                onCancel = viewModel::cancelSixFaceScan,
            )
        } else {
        val runningTapModifier = if (uiState.phase == CameraSolveModePhase.RUNNING) {
            Modifier.clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                runningControlsVisible = !runningControlsVisible
            }
        } else {
            Modifier
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(runningTapModifier),
        ) {
            val activeScramble = uiState.scrambleText.ifBlank { initialScramble }
            val pTrack = uiState.physicalTrack
            val statusBadge = when (uiState.phase) {
                CameraSolveModePhase.SETUP -> when {
                    !hasCameraPermission -> null
                    pTrack?.trackingState == PhysicalTrackingState.PREDICTED_OCCLUDED ->
                        "OCCLUDED #${pTrack.objectId}"
                    pTrack?.trackingState == PhysicalTrackingState.REACQUIRED ->
                        "REACQUIRED #${pTrack.objectId}"
                    pTrack?.isVisibleNow == true && !pTrack.colorsReadable ->
                        "GEO #${pTrack.objectId} ${(pTrack.trackingConfidence * 100).toInt()}%"
                    pTrack?.isVisibleNow == true ->
                        "LOCKED #${pTrack.objectId} ${(pTrack.trackingConfidence * 100).toInt()}%"
                    uiState.cubeLocked -> "LOCKED ${(uiState.poseConfidence * 100).toInt()}%"
                    uiState.frameProfile.framesAnalyzed > 0L -> "SEARCHING"
                    else -> null
                }
                CameraSolveModePhase.SCRAMBLE_CHECK -> "VERIFY ${uiState.scrambleMatchCount}/9"
                CameraSolveModePhase.INSPECTION -> "INSPECTION"
                CameraSolveModePhase.RUNNING -> uiState.recognitionState.label.uppercase()
                CameraSolveModePhase.PAUSED -> "PAUSED"
                CameraSolveModePhase.REPORT -> if (uiState.report?.isVerifiedSolved == true) "SOLVED" else "STOPPED"
            }

            // Minimal transparent top row: ONLY Back + floating scramble + ONE overflow menu icon (zero dark bar!)
            if (!isRunningCleanMode) {
                AutoTrackTopActionBar(
                    statusLabel = statusBadge,
                    scrambleText = if (!hudDimmed) activeScramble else "",
                    activeLens = activeLens,
                    hasCameraPermission = hasCameraPermission,
                    onRequestPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                    onStartSession = {
                        viewModel.beginArSession(
                            scrambleVerificationRequired = false,
                            inspectionEnabled = timerSettings.inspectionEnabled,
                            voiceAlertEnabled = timerSettings.arInspectionVoiceAlert,
                            inspectionDurationSec = timerSettings.inspectionDurationSec,
                        )
                    },
                    onCycleLens = {
                        val next = when (activeLens) {
                            AutoTrackCameraLens.FRONT -> AutoTrackCameraLens.BACK
                            AutoTrackCameraLens.BACK -> AutoTrackCameraLens.EXTERNAL
                            AutoTrackCameraLens.EXTERNAL -> AutoTrackCameraLens.FRONT
                        }
                        activeLens = next
                        onSelectCameraLens?.invoke(next)
                    },
                    showCameraToggle = personalization.arEnvironmentMode == AutoTrackEnvironmentMode.WALLPAPER_BACKDROP,
                    cameraDrawerOpen = showLandscapeCameraDrawer,
                    onToggleCameraDrawer = { showLandscapeCameraDrawer = !showLandscapeCameraDrawer },
                    onScanSixFaces = viewModel::startSixFaceScan,
                    onResetSolved = viewModel::resetToSolvedStart,
                    onNewScramble = viewModel::generateFreshScramble,
                    onOpenSettings = onOpenSettings,
                    onOpenPrivacy = { viewModel.setPrivacyNoticeVisible(true) },
                    onOpenDiagnostics = { viewModel.setDiagnosticsSheetVisible(true) },
                    onBack = onBack,
                    themeConfig = personalization,
                )
            }

                if (!isRunningCleanMode) {
                    uiState.statusBanner?.let { banner ->
                        Surface(
                            color = personalization.resolveHudDockColor(),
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
                                    Icon(
                                        Icons.Outlined.Close,
                                        contentDescription = "Dismiss banner",
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                LandscapeAutoTrackHud(
                    uiState = uiState,
                    viewModel = viewModel,
                    initialScramble = initialScramble,
                    effectiveAppearance = effectiveAppearance,
                    personalization = personalization,
                    timerSettings = timerSettings,
                    hudDimmed = hudDimmed,
                    onToggleDimmed = { hudDimmed = !hudDimmed },
                    hasCameraPermission = hasCameraPermission,
                    onRequestPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                    isRunningCleanMode = isRunningCleanMode,
                    runningControlsVisible = runningControlsVisible,
                    onOpenFullReport = { showFullReportModal = true },
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )
            }
        }
        }

    Box(modifier = modifier.fillMaxSize()) {
        if (drawOwnBackground) {
            AppBackgroundHost(
                config = personalization,
                showOverlay = false,
                modifier = Modifier.fillMaxSize(),
                content = hudBody,
            )
        } else {
            Box(modifier = Modifier.fillMaxSize(), content = hudBody)
        }
    }

    if (showFullReportModal && uiState.report != null) {
        Dialog(
            onDismissRequest = { showFullReportModal = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(SwiftCubeSpacing.Base),
                shape = personalization.resolveHudShape(),
                color = MaterialTheme.colorScheme.background,
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = SwiftCubeSpacing.Base, vertical = SwiftCubeSpacing.Sm),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Solve Analysis Report",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        IconButton(
                            onClick = { showFullReportModal = false },
                            modifier = Modifier.testTag("camera_report_modal_close_btn"),
                        ) {
                            Icon(Icons.Outlined.Close, contentDescription = "Close report")
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    CameraPostSolveReportView(
                        report = uiState.report,
                        savedToHistory = uiState.savedToHistory,
                        savedRecords = uiState.savedRecords,
                        onSaveToHistory = { viewModel.saveReportToHistory() },
                        onDeleteRecord = viewModel::deleteSavedRecord,
                        onNewCameraSolve = {
                            showFullReportModal = false
                            viewModel.returnToSetup(generateNextScramble = true)
                        },
                        onExitToTimer = {
                            showFullReportModal = false
                            onBack()
                        },
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                    )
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
    statusLabel: String?,
    scrambleText: String,
    activeLens: AutoTrackCameraLens,
    hasCameraPermission: Boolean,
    onRequestPermission: () -> Unit,
    onStartSession: () -> Unit,
    onCycleLens: () -> Unit,
    showCameraToggle: Boolean,
    cameraDrawerOpen: Boolean,
    onToggleCameraDrawer: () -> Unit,
    onScanSixFaces: () -> Unit,
    onResetSolved: () -> Unit,
    onNewScramble: () -> Unit,
    onOpenSettings: (() -> Unit)?,
    onOpenPrivacy: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onBack: () -> Unit,
    themeConfig: AppThemeConfig,
) {
    val primaryColor = if (themeConfig.useDefaultPalette) Color(0xFFB91C1C) else Color(themeConfig.primaryColorHex or 0xFF000000L)
    val onPrimaryColor = if (themeConfig.useDefaultPalette) Color.White else Color(PersonalizationColorMath.computeOnAccentArgb(themeConfig.primaryColorHex))
    val pillShape = themeConfig.resolveHudShape()
    var menuExpanded by remember { mutableStateOf(false) }

    val lensShort = when (activeLens) {
        AutoTrackCameraLens.FRONT -> "Front"
        AutoTrackCameraLens.BACK -> "Back"
        AutoTrackCameraLens.EXTERNAL -> "Webcam"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .displayCutoutPadding()
            .heightIn(min = 48.dp)
            .padding(horizontal = SwiftCubeSpacing.Sm, vertical = 4.dp),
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

        if (!statusLabel.isNullOrBlank()) {
            Surface(
                color = primaryColor.copy(alpha = 0.85f),
                shape = pillShape,
                modifier = Modifier.testTag("camera_hud_status_pill"),
            ) {
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = onPrimaryColor,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }

        if (scrambleText.isNotBlank()) {
            Text(
                text = scrambleText,
                style = MonoMetricStyle.copy(
                    color = Color.White,
                    shadow = Shadow(color = Color.Black.copy(alpha = 0.85f), offset = Offset(0f, 1f), blurRadius = 8f),
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp)
                    .testTag("camera_landscape_scramble"),
            )
        } else {
            Spacer(modifier = Modifier.weight(1f))
        }

        // Single clean overflow menu holding all controls (zero permanent buttons blocking the wallpaper!)
        Box {
            IconButton(
                onClick = { menuExpanded = true },
                modifier = Modifier.testTag("camera_hud_menu_btn"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.MoreVert,
                    contentDescription = "AR Timer menu",
                    tint = Color.White,
                )
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
            ) {
                if (!hasCameraPermission) {
                    DropdownMenuItem(
                        text = { Text("Allow Camera") },
                        leadingIcon = { Icon(Icons.Outlined.CameraAlt, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onRequestPermission()
                        },
                        modifier = Modifier.testTag("camera_permission_grant_btn"),
                    )
                }
                DropdownMenuItem(
                    text = { Text("Start / Inspect") },
                    leadingIcon = { Icon(Icons.Outlined.PlayArrow, contentDescription = null) },
                    onClick = {
                        menuExpanded = false
                        onStartSession()
                    },
                    modifier = Modifier.testTag("camera_menu_start_btn"),
                )
                DropdownMenuItem(
                    text = { Text("Scan 6 Faces") },
                    leadingIcon = { Icon(Icons.Outlined.CenterFocusStrong, contentDescription = null) },
                    onClick = {
                        menuExpanded = false
                        onScanSixFaces()
                    },
                    modifier = Modifier.testTag("camera_menu_scan_6"),
                )
                DropdownMenuItem(
                    text = { Text("Reset Cube to Solved") },
                    leadingIcon = { Icon(Icons.Outlined.Replay, contentDescription = null) },
                    onClick = {
                        menuExpanded = false
                        onResetSolved()
                    },
                )
                DropdownMenuItem(
                    text = { Text("New Scramble") },
                    leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                    onClick = {
                        menuExpanded = false
                        onNewScramble()
                    },
                )
                DropdownMenuItem(
                    text = { Text("Camera: $lensShort (tap to switch)") },
                    leadingIcon = { Icon(Icons.Outlined.Cameraswitch, contentDescription = null) },
                    onClick = {
                        menuExpanded = false
                        onCycleLens()
                    },
                    modifier = Modifier.testTag("camera_hud_lens_btn"),
                )
                if (showCameraToggle) {
                    DropdownMenuItem(
                        text = { Text(if (cameraDrawerOpen) "Hide Camera PIP" else "Show Camera PIP") },
                        leadingIcon = { Icon(Icons.Outlined.CameraAlt, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onToggleCameraDrawer()
                        },
                        modifier = Modifier.testTag("camera_hud_toggle_preview_btn"),
                    )
                }
                if (onOpenSettings != null) {
                    DropdownMenuItem(
                        text = { Text("Auto Track Settings") },
                        leadingIcon = { Icon(Icons.Outlined.Tune, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onOpenSettings()
                        },
                        modifier = Modifier.testTag("camera_timer_settings_btn"),
                    )
                }
                DropdownMenuItem(
                    text = { Text("Privacy Notice") },
                    leadingIcon = { Icon(Icons.Outlined.PrivacyTip, contentDescription = null) },
                    onClick = {
                        menuExpanded = false
                        onOpenPrivacy()
                    },
                    modifier = Modifier.testTag("camera_timer_privacy_btn"),
                )
                DropdownMenuItem(
                    text = { Text("Diagnostics") },
                    leadingIcon = { Icon(Icons.Outlined.BugReport, contentDescription = null) },
                    onClick = {
                        menuExpanded = false
                        onOpenDiagnostics()
                    },
                    modifier = Modifier.testTag("camera_timer_diagnostics_btn"),
                )
            }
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
    hasCameraPermission: Boolean,
    onRequestPermission: () -> Unit,
    isRunningCleanMode: Boolean,
    runningControlsVisible: Boolean,
    onOpenFullReport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isCleanArena = isRunningCleanMode || (uiState.phase == CameraSolveModePhase.SETUP && !uiState.sixFaceScan.active)
    val isActiveSolveLayout = uiState.phase == CameraSolveModePhase.RUNNING || uiState.phase == CameraSolveModePhase.INSPECTION

    val cubePanel: @Composable (Modifier) -> Unit = { panelModifier ->
        Box(
            modifier = panelModifier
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
                showFaceLabels = false,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val baseScale = personalization.arCubeScale.coerceIn(0.65f, 1.45f)
                        val activeBoost = if (isActiveSolveLayout) 1.18f else 0.96f
                        scaleX = baseScale * activeBoost
                        scaleY = baseScale * activeBoost
                        translationX = personalization.arCubePositionX.coerceIn(-1f, 1f) * 60f
                        translationY = personalization.arCubePositionY.coerceIn(-1f, 1f) * 60f
                    },
            )
        }
    }

    val timerPanel: @Composable (Modifier) -> Unit = { panelModifier ->
        Column(
            modifier = panelModifier.fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            // Keep the center arena ultra-clean: only show OK/+2/DNF when PAUSED or REPORT
            if (uiState.phase == CameraSolveModePhase.PAUSED || uiState.phase == CameraSolveModePhase.REPORT) {
                HudPenaltyPillBar(
                    activePenalty = uiState.activeSolvePenalty,
                    hudDimmed = hudDimmed,
                    onSelectPenalty = viewModel::setActiveSolvePenalty,
                    onToggleHideHud = onToggleDimmed,
                    themeConfig = personalization,
                )
                Spacer(Modifier.height(2.dp))
            }

            val timerFontSize = (personalization.timerTextSizeSp * if (isActiveSolveLayout) 1.38f else 1.26f)
                .coerceIn(72f, 134f).sp
            val displayDigits = if (uiState.phase == CameraSolveModePhase.INSPECTION) {
                when (uiState.inspectionPenalty) {
                    SolvePenalty.DNF -> "DNF"
                    SolvePenalty.PLUS_TWO -> "+2"
                    SolvePenalty.NONE -> "${uiState.inspectionSecondsDisplay.coerceAtLeast(0)}"
                }
            } else {
                TimeFormatter.format(uiState.elapsedMs, personalization.timerDisplayPrecision)
            }

            val timerTapModifier = when (uiState.phase) {
                CameraSolveModePhase.SETUP -> Modifier.clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) {
                    viewModel.beginArSession(
                        scrambleVerificationRequired = false,
                        inspectionEnabled = timerSettings.inspectionEnabled,
                        voiceAlertEnabled = timerSettings.arInspectionVoiceAlert,
                        inspectionDurationSec = timerSettings.inspectionDurationSec,
                    )
                }
                CameraSolveModePhase.INSPECTION -> Modifier.clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) {
                    viewModel.startCameraSolve()
                }
                else -> Modifier
            }

            Text(
                text = displayDigits,
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = timerFontSize,
                    lineHeight = timerFontSize,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                    shadow = Shadow(
                        color = Color.Black.copy(alpha = 0.88f),
                        offset = Offset(0f, 3f),
                        blurRadius = 24f,
                    ),
                ),
                color = if (uiState.phase == CameraSolveModePhase.INSPECTION && uiState.inspectionPenalty != SolvePenalty.NONE) {
                    MaterialTheme.colorScheme.error
                } else {
                    Color.White
                },
                maxLines = 1,
                modifier = Modifier
                    .then(timerTapModifier)
                    .testTag("camera_elapsed_time"),
            )

            if (!isRunningCleanMode &&
                !hudDimmed &&
                personalization.arShowOptionalOverlays &&
                (uiState.phase == CameraSolveModePhase.PAUSED || uiState.phase == CameraSolveModePhase.REPORT)
            ) {
                Text(
                    text = "${uiState.faceTurnCount} moves · ${String.format(Locale.US, "%.2f", uiState.avgTps)} TPS · ${uiState.turningStyle.shortBadge}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        shadow = Shadow(color = Color.Black.copy(alpha = 0.80f), offset = Offset(0f, 1f), blurRadius = 8f),
                    ),
                    color = Color.White.copy(alpha = 0.90f),
                    modifier = Modifier.testTag("camera_turning_style_badge"),
                )
            }
        }
    }

    Box(
        modifier = modifier
            .displayCutoutPadding()
            .padding(horizontal = SwiftCubeSpacing.Md, vertical = SwiftCubeSpacing.Xs),
    ) {
        // Matches all 3 reference videos:
        // - Active solve (RUNNING / INSPECTION): big white timer digits on LEFT + large live 3D cube on RIGHT
        // - Idle / PAUSED / REPORT: smaller tilted 3D cube on LEFT + centered giant timer digits on RIGHT
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = if (isCleanArena) 8.dp else 52.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
        ) {
            if (isActiveSolveLayout) {
                timerPanel(Modifier.weight(0.92f))
                cubePanel(Modifier.weight(1.08f))
            } else {
                cubePanel(Modifier.weight(0.84f))
                timerPanel(Modifier.weight(1.16f))
            }
        }

        // Bottom dock, mismatch warning & uncertain move recovery
        if (!isRunningCleanMode || uiState.uncertainPrompt != null) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = SwiftCubeSpacing.Sm),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
            ) {
                if (!isRunningCleanMode && uiState.showMismatchWarning && uiState.mismatchWarningReason != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.94f),
                        shape = personalization.resolveHudShape(),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("camera_mismatch_warning_banner"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.WarningAmber,
                                contentDescription = "Cube mismatch warning",
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = uiState.mismatchWarningReason,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (uiState.cubeScanStatus == CubeScanStatus.SOLVED_DETECTED) {
                                TextButton(
                                    onClick = viewModel::resolveMismatchStartSolved,
                                    modifier = Modifier.heightIn(min = SwiftCubeSpacing.MinTouchTarget).testTag("camera_mismatch_start_solved_btn"),
                                ) {
                                    Text("Start Solved", color = MaterialTheme.colorScheme.onErrorContainer)
                                }
                            }
                            TextButton(
                                onClick = viewModel::dismissMismatchWarning,
                                modifier = Modifier.heightIn(min = SwiftCubeSpacing.MinTouchTarget).testTag("camera_mismatch_dismiss_btn"),
                            ) {
                                Text("Dismiss", color = MaterialTheme.colorScheme.onErrorContainer)
                            }
                        }
                    }
                }

                uiState.uncertainPrompt?.let { prompt ->
                    UncertainRecoveryCard(
                        prompt = prompt,
                        onConfirmSuggested = viewModel::confirmSuggestedMove,
                        onOpenManualSheet = { viewModel.setManualMoveSheetVisible(true) },
                        onSkip = viewModel::skipUncertainEvent,
                        onCorrectAlternative = viewModel::correctUncertainMove,
                    )
                }

                if (
                    uiState.phase == CameraSolveModePhase.SCRAMBLE_CHECK ||
                    uiState.phase == CameraSolveModePhase.INSPECTION ||
                    uiState.phase == CameraSolveModePhase.REPORT ||
                    uiState.phase == CameraSolveModePhase.PAUSED ||
                    runningControlsVisible
                ) {
                    LandscapeHudBottomDock(
                        uiState = uiState,
                        viewModel = viewModel,
                        initialScramble = initialScramble,
                        timerSettings = timerSettings,
                        personalization = personalization,
                        hasCameraPermission = hasCameraPermission,
                        onRequestPermission = onRequestPermission,
                        onOpenFullReport = onOpenFullReport,
                    )
                }
            }
        }
    }
}

@Composable
private fun LandscapeHudBottomDock(
    uiState: CameraTimerUiState,
    viewModel: CameraTimerViewModel,
    initialScramble: String,
    timerSettings: TimerBehaviorSettings,
    personalization: AppThemeConfig,
    hasCameraPermission: Boolean,
    onRequestPermission: () -> Unit,
    onOpenFullReport: () -> Unit,
) {
    val dockShape = personalization.resolveHudShape()
    val dockBg = personalization.resolveHudDockColor()
    val dockBorder = personalization.resolveHudBorderColor()
    val primaryColor = if (personalization.useDefaultPalette) MaterialTheme.colorScheme.primary else Color(personalization.primaryColorHex or 0xFF000000L)
    val onPrimaryColor = if (personalization.useDefaultPalette) MaterialTheme.colorScheme.onPrimary else Color(PersonalizationColorMath.computeOnAccentArgb(personalization.primaryColorHex))
    val secondaryColor = if (personalization.useDefaultPalette) Color.White.copy(alpha = 0.85f) else Color(personalization.secondaryColorHex or 0xFF000000L)

    Row(
        modifier = Modifier
            .horizontalScroll(rememberScrollState())
            .background(dockBg, dockShape)
            .border(1.dp, dockBorder, dockShape)
            .padding(horizontal = 10.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when (uiState.phase) {
            CameraSolveModePhase.SETUP -> {
                if (!hasCameraPermission) {
                    Surface(
                        onClick = onRequestPermission,
                        shape = dockShape,
                        color = Color.White.copy(alpha = 0.14f),
                        modifier = Modifier
                            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                            .testTag("camera_permission_grant_btn"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            Icon(Icons.Outlined.CameraAlt, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Allow Camera", style = MaterialTheme.typography.labelMedium, color = Color.White)
                        }
                    }
                }
                OutlinedButton(
                    onClick = viewModel::startSixFaceScan,
                    shape = dockShape,
                    border = BorderStroke(1.dp, secondaryColor.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                        .testTag("camera_scan_6_faces_btn"),
                ) {
                    Icon(Icons.Outlined.CenterFocusStrong, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Scan 6 Faces", color = Color.White, maxLines = 1)
                }
                Button(
                    onClick = {
                        viewModel.beginArSession(
                            scrambleVerificationRequired = false,
                            inspectionEnabled = timerSettings.inspectionEnabled,
                            voiceAlertEnabled = timerSettings.arInspectionVoiceAlert,
                            inspectionDurationSec = timerSettings.inspectionDurationSec,
                        )
                    },
                    shape = dockShape,
                    colors = ButtonDefaults.buttonColors(containerColor = primaryColor, contentColor = onPrimaryColor),
                    modifier = Modifier
                        .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                        .testTag("camera_ar_start_btn"),
                ) {
                    Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Start", maxLines = 1)
                }
            }

            CameraSolveModePhase.SCRAMBLE_CHECK -> {
                if (uiState.observedFrontColors.size == 9) {
                    LiveScannedFaceChip(colors = uiState.observedFrontColors)
                }
                Text(
                    text = "CHECK ${uiState.scrambleMatchCount}/9 · Yellow Top · White Bot",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
                    modifier = Modifier
                        .padding(horizontal = 8.dp)
                        .testTag("ar_scramble_check_panel"),
                )
                OutlinedButton(
                    onClick = { viewModel.returnToSetup(generateNextScramble = false) },
                    shape = dockShape,
                    border = BorderStroke(1.dp, secondaryColor.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                        .testTag("ar_cancel_check_btn"),
                ) {
                    Text("Back", color = Color.White)
                }
                Button(
                    onClick = {
                        viewModel.confirmScrambleAndStartInspection(
                            inspectionEnabled = timerSettings.inspectionEnabled,
                            voiceAlertEnabled = timerSettings.arInspectionVoiceAlert,
                        )
                    },
                    shape = dockShape,
                    colors = ButtonDefaults.buttonColors(containerColor = primaryColor, contentColor = onPrimaryColor),
                    modifier = Modifier
                        .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                        .testTag("ar_confirm_scrambled_btn"),
                ) {
                    Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (timerSettings.inspectionEnabled) "Confirm & Inspect" else "Confirm & Start")
                }
            }

            CameraSolveModePhase.INSPECTION -> {
                val countdownLabel = when (uiState.inspectionPenalty) {
                    SolvePenalty.DNF -> "DNF"
                    SolvePenalty.PLUS_TWO -> "+2"
                    SolvePenalty.NONE -> "${uiState.inspectionSecondsDisplay.coerceAtLeast(0)}s"
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .padding(horizontal = 8.dp)
                        .testTag("ar_inspection_panel"),
                ) {
                    Text(
                        text = "INSPECTION ",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.85f),
                    )
                    Text(
                        text = countdownLabel,
                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                        color = Color.White,
                        modifier = Modifier.testTag("camera_inspection_countdown"),
                    )
                }
                OutlinedButton(
                    onClick = { viewModel.returnToSetup(generateNextScramble = false) },
                    shape = dockShape,
                    border = BorderStroke(1.dp, secondaryColor.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                        .testTag("ar_cancel_inspection_btn"),
                ) {
                    Text("Cancel", color = Color.White)
                }
                Button(
                    onClick = viewModel::startCameraSolve,
                    shape = dockShape,
                    colors = ButtonDefaults.buttonColors(containerColor = primaryColor, contentColor = onPrimaryColor),
                    modifier = Modifier
                        .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                        .testTag("ar_force_start_btn"),
                ) {
                    Text("Start Now")
                }
            }

            CameraSolveModePhase.RUNNING,
            CameraSolveModePhase.PAUSED,
            -> {
                OutlinedButton(
                    onClick = {
                        if (uiState.phase == CameraSolveModePhase.RUNNING) viewModel.pauseSolve() else viewModel.resumeSolve()
                    },
                    shape = dockShape,
                    border = BorderStroke(1.dp, secondaryColor.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                        .testTag("camera_pause_resume_btn"),
                ) {
                    Icon(
                        imageVector = if (uiState.phase == CameraSolveModePhase.RUNNING) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(if (uiState.phase == CameraSolveModePhase.RUNNING) "Pause" else "Resume", color = Color.White)
                }
                Button(
                    onClick = viewModel::stopAndReview,
                    shape = dockShape,
                    colors = ButtonDefaults.buttonColors(containerColor = primaryColor, contentColor = onPrimaryColor),
                    modifier = Modifier
                        .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                        .testTag("camera_stop_review_btn"),
                ) {
                    Icon(Icons.Outlined.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Stop")
                }
                IconButton(
                    onClick = { viewModel.setManualMoveSheetVisible(true) },
                    modifier = Modifier.testTag("camera_manual_move_btn"),
                ) {
                    Icon(Icons.Outlined.Edit, contentDescription = "Add / Correct Move", tint = Color.White, modifier = Modifier.size(18.dp))
                }
                IconButton(
                    onClick = viewModel::undoLastMove,
                    enabled = uiState.recognizedMoves.isNotEmpty(),
                    modifier = Modifier.testTag("camera_undo_move_btn"),
                ) {
                    Icon(
                        Icons.AutoMirrored.Outlined.Undo,
                        contentDescription = "Undo last move",
                        tint = if (uiState.recognizedMoves.isNotEmpty()) Color.White else Color.White.copy(alpha = 0.35f),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            CameraSolveModePhase.REPORT -> {
                OutlinedButton(
                    onClick = onOpenFullReport,
                    shape = dockShape,
                    border = BorderStroke(1.dp, secondaryColor.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                        .testTag("camera_report_full_btn"),
                ) {
                    Icon(Icons.Outlined.Assessment, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Full Report", color = Color.White)
                }
                OutlinedButton(
                    onClick = { viewModel.deleteLastSavedSolve() },
                    enabled = uiState.savedToHistory,
                    shape = dockShape,
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                    modifier = Modifier
                        .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                        .testTag("camera_report_delete_btn"),
                ) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (uiState.savedToHistory) "Delete" else "Deleted", color = Color.White)
                }
                Button(
                    onClick = { viewModel.returnToSetup(generateNextScramble = true) },
                    shape = dockShape,
                    colors = ButtonDefaults.buttonColors(containerColor = primaryColor, contentColor = onPrimaryColor),
                    modifier = Modifier
                        .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                        .testTag("camera_report_next_btn"),
                ) {
                    Icon(Icons.Outlined.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Next Solve")
                }
            }
        }
    }
}

@Composable
private fun LiveScannedFaceChip(colors: List<CubeColor>) {
    Column(
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier
            .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(4.dp))
            .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(4.dp))
            .padding(3.dp)
            .testTag("camera_live_scanned_face_chip"),
    ) {
        for (r in 0 until 3) {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                for (c in 0 until 3) {
                    val idx = r * 3 + c
                    val swatch = when (colors.getOrNull(idx)) {
                        CubeColor.WHITE -> Color(0xFFF8FAFC)
                        CubeColor.YELLOW -> Color(0xFFFFF000)
                        CubeColor.GREEN -> Color(0xFF22C55E)
                        CubeColor.BLUE -> Color(0xFF3B82F6)
                        CubeColor.RED -> Color(0xFFEF4444)
                        CubeColor.ORANGE -> Color(0xFFF97316)
                        else -> Color(0xFF475569)
                    }
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .background(swatch, RoundedCornerShape(2.dp)),
                    )
                }
            }
        }
    }
}
