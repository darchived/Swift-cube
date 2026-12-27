package com.example.cameratimer

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.speech.tts.TextToSpeech
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.personalization.AppThemeConfig
import com.example.personalization.AutoTrackEnvironmentMode
import com.example.personalization.BuiltInWallpaperLayer
import com.example.personalization.PreviewPositionPreset
import com.example.personalization.TimerPresentationStyle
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
import java.util.Locale
import java.util.concurrent.Executors

/**
 * Optional rear-camera solve tracking screen integrated directly inside SWIFT CUBE Timer.
 *
 * CRITICAL VISUAL POLICY:
 * - The CameraX [PreviewView] stays **100% clean** — zero hand skeletons, tracking dots,
 *   landmark numbers, tracking lines, debug rectangles, or confidence badges are ever drawn on it.
 * - All live tracking status, synchronized 3D cube, move strip, and recovery prompts sit in
 *   dedicated monochrome panels outside the camera preview.
 * - Developer diagnostics stay strictly inside an opt-in sheet.
 * - Raw camera video is NEVER stored to disk.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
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
    var ttsReady by remember { mutableStateOf(false) }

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

    LaunchedEffect(Unit) {
        viewModel.setMediaPipeAssetPresent(MediaPipeAssetStatus.isTaskAssetPresent(context))
        if (uiState.phase == CameraSolveModePhase.SETUP && uiState.scrambleText.isEmpty() && initialScramble.isNotBlank()) {
            viewModel.loadInitialScramble(initialScramble)
        }
    }

    BackHandler { onBack() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        // Header bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(horizontal = SwiftCubeSpacing.Xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("camera_timer_back_btn"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "Back to manual timer",
                    tint = MaterialTheme.colorScheme.onBackground,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "AR Timer",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "3×3 Front-Face Optical · Local · No video saved",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(
                onClick = { viewModel.setPrivacyNoticeVisible(true) },
                modifier = Modifier.testTag("camera_timer_privacy_btn"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.PrivacyTip,
                    contentDescription = "Camera privacy notice",
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(20.dp),
                )
            }
            IconButton(
                onClick = { viewModel.setDiagnosticsSheetVisible(true) },
                modifier = Modifier.testTag("camera_timer_diagnostics_btn"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.BugReport,
                    contentDescription = "Open developer diagnostics",
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Optional status banner
        uiState.statusBanner?.let { banner ->
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = SwiftCubeSpacing.Base, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = banner,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = viewModel::dismissBanner) {
                        Icon(Icons.Outlined.Close, contentDescription = "Dismiss banner", modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        if (uiState.phase == CameraSolveModePhase.REPORT && uiState.report != null) {
            CameraPostSolveReportView(
                report = uiState.report,
                savedToHistory = uiState.savedToHistory,
                savedRecords = uiState.savedRecords,
                onSaveToHistory = { viewModel.saveReportToHistory() },
                onDeleteRecord = viewModel::deleteSavedRecord,
                onNewCameraSolve = { viewModel.returnToSetup(generateNextScramble = true) },
                onExitToTimer = onBack,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
        } else {
            BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                val isWide = maxWidth >= 680.dp
                val previewHeight = (maxHeight * 0.34f).coerceIn(170.dp, 280.dp)

                if (isWide) {
                    val activeScramble = uiState.scrambleText.ifBlank { initialScramble }
                    Column(modifier = Modifier.fillMaxSize()) {
                        // Scramble strip anchored at top in landscape mode
                        if (activeScramble.isNotBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("camera_landscape_scramble"),
                            ) {
                                Text(
                                    text = activeScramble,
                                    style = MonoMetricStyle,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(
                                        horizontal = SwiftCubeSpacing.Base,
                                        vertical = SwiftCubeSpacing.Xs,
                                    ),
                                )
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }

                        if (personalization.scramblePreviewEnabled &&
                            personalization.scramblePreviewPosition == PreviewPositionPreset.TOP
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(personalization.scramblePreviewSize.heightDp.dp)
                                    .padding(horizontal = SwiftCubeSpacing.Md, vertical = 4.dp)
                                    .testTag("camera_preview_2d_container"),
                            ) {
                                ScrambleDiagram2D(cubeState = uiState.cubeState)
                            }
                        }

                        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            // Left-middle: Live tracked 3D AR cube (driven by authoritative uiState.cubeState)
                            Box(
                                modifier = Modifier
                                    .weight(0.95f)
                                    .fillMaxHeight()
                                    .padding(SwiftCubeSpacing.Sm)
                                    .clip(MaterialTheme.shapes.medium)
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
                                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                    .testTag("camera_ar_cube_container"),
                            ) {
                                if (personalization.arEnvironmentMode == AutoTrackEnvironmentMode.WALLPAPER_BACKDROP) {
                                    BuiltInWallpaperLayer(
                                        wallpaperId = personalization.resolvedWallpaper,
                                        alpha = personalization.wallpaperOpacity,
                                        brightness = personalization.wallpaperBrightness,
                                    )
                                }
                                InteractiveCube3D(
                                    cubeState = uiState.cubeState,
                                    appearance = effectiveAppearance,
                                    cameraState = uiState.cameraState,
                                    onCameraChanged = viewModel::updateCameraState,
                                    interactionMode = CubeInteractionMode.ORBIT,
                                    activeAnimation = uiState.activeAnimation,
                                    showFaceLabels = personalization.arShowOptionalOverlays,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer {
                                            val scale = personalization.arCubeScale.coerceIn(0.65f, 1.45f)
                                            scaleX = scale
                                            scaleY = scale
                                            translationX = personalization.arCubePositionX.coerceIn(-1f, 1f) * 60f
                                            translationY = personalization.arCubePositionY.coerceIn(-1f, 1f) * 60f
                                        },
                                )
                            }

                            // Center: Timer & controls (keeps camera live and uncluttered alongside)
                            CameraControlsColumn(
                                uiState = uiState,
                                viewModel = viewModel,
                                initialScramble = initialScramble,
                                appearance = effectiveAppearance,
                                personalization = personalization,
                                timerSettings = timerSettings,
                                showInlineCube = false,
                                modifier = Modifier
                                    .weight(1.2f)
                                    .fillMaxHeight(),
                            )

                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .fillMaxHeight()
                                    .background(MaterialTheme.colorScheme.outlineVariant),
                            )

                            // Live CameraX feed (ImageAnalysis stays active in ALL environment modes)
                            CleanCameraPreviewCard(
                                hasPermission = hasCameraPermission,
                                cameraError = cameraError,
                                retryNonce = cameraRetryNonce,
                                onRequestPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                                onOpenAppSettings = {
                                    runCatching {
                                        context.startActivity(
                                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                                data = Uri.fromParts("package", context.packageName, null)
                                            },
                                        )
                                    }
                                },
                                onRetryCamera = {
                                    cameraError = null
                                    cameraRetryNonce++
                                },
                                onCameraError = { cameraError = it },
                                onFrame = viewModel::onCameraFrame,
                                lifecycleOwner = lifecycleOwner,
                                environmentMode = personalization.arEnvironmentMode,
                                modifier = Modifier
                                    .weight(0.9f)
                                    .fillMaxHeight()
                                    .padding(SwiftCubeSpacing.Sm),
                            )
                        }

                        if (personalization.scramblePreviewEnabled &&
                            personalization.scramblePreviewPosition == PreviewPositionPreset.BOTTOM
                        ) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(personalization.scramblePreviewSize.heightDp.dp)
                                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                    .padding(horizontal = SwiftCubeSpacing.Md, vertical = 4.dp)
                                    .testTag("camera_preview_2d_container"),
                            ) {
                                ScrambleDiagram2D(cubeState = uiState.cubeState)
                            }
                        }
                    }
                } else {
                    Column(modifier = Modifier.fillMaxSize()) {
                        CleanCameraPreviewCard(
                            hasPermission = hasCameraPermission,
                            cameraError = cameraError,
                            retryNonce = cameraRetryNonce,
                            onRequestPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                            onOpenAppSettings = {
                                runCatching {
                                    context.startActivity(
                                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                            data = Uri.fromParts("package", context.packageName, null)
                                        },
                                    )
                                }
                            },
                            onRetryCamera = {
                                cameraError = null
                                cameraRetryNonce++
                            },
                            onCameraError = { cameraError = it },
                            onFrame = viewModel::onCameraFrame,
                            lifecycleOwner = lifecycleOwner,
                            environmentMode = personalization.arEnvironmentMode,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(previewHeight)
                                .padding(horizontal = SwiftCubeSpacing.Md, vertical = SwiftCubeSpacing.Sm),
                        )
                        CameraControlsColumn(
                            uiState = uiState,
                            viewModel = viewModel,
                            initialScramble = initialScramble,
                            appearance = effectiveAppearance,
                            personalization = personalization,
                            timerSettings = timerSettings,
                            showInlineCube = true,
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }

    // Privacy disclosure dialog (no raw video stored)
    if (uiState.showPrivacyNotice) {
        AlertDialog(
            onDismissRequest = { viewModel.setPrivacyNoticeVisible(false) },
            title = { Text("Camera Privacy & Local Processing") },
            text = {
                Text(
                    "All camera frames are processed strictly on your device in memory. " +
                        "Raw camera video is never recorded, saved, or uploaded. " +
                        "Only solve metadata (time, verified moves, pauses, and stage splits) is saved when you tap Save.",
                )
            },
            confirmButton = {
                TextButton(onClick = { viewModel.setPrivacyNoticeVisible(false) }) { Text("Got it") }
            },
        )
    }

    // Opt-in Developer Diagnostics sheet (NEVER overlaid on camera preview)
    if (uiState.showDiagnosticsSheet) {
        ModalBottomSheet(
            onDismissRequest = { viewModel.setDiagnosticsSheetVisible(false) },
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = SwiftCubeSpacing.Base, vertical = SwiftCubeSpacing.Sm),
                verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
            ) {
                Text(
                    text = "Developer Diagnostics (Opt-In)",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Diagnostic metrics stay here so the live camera preview remains 100% uncluttered.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                DiagRow("Frames analyzed", "${uiState.frameProfile.framesAnalyzed}")
                DiagRow("Frames skipped (throttle)", "${uiState.frameProfile.framesSkipped}")
                DiagRow("Last frame time", String.format(Locale.US, "%.1f ms", uiState.frameProfile.lastFrameMs))
                DiagRow("Avg frame time", String.format(Locale.US, "%.1f ms", uiState.frameProfile.avgFrameMs))
                DiagRow("Delegate", uiState.frameProfile.delegateMode)
                DiagRow("Hand tracker", uiState.frameProfile.handTrackerMode)
                DiagRow("MediaPipe task asset", if (uiState.mediaPipeAssetPresent) "Present in assets" else "Not bundled")
                DiagRow("Last hand energy (L/R)", String.format(Locale.US, "%.2f / %.2f", uiState.lastHandSnapshot.leftMotionEnergy, uiState.lastHandSnapshot.rightMotionEnergy))
                DiagRow("Cube occlusion estimate", String.format(Locale.US, "%.2f", uiState.lastHandSnapshot.cubeRegionOcclusion))
                DiagRow("Recognition state", uiState.recognitionState.label)
                DiagRow("Tracking interruptions", "${uiState.trackingInterruptions}")
                Spacer(Modifier.height(SwiftCubeSpacing.Lg))
            }
        }
    }

    // Manual move entry & correction sheet
    if (uiState.showManualMoveSheet) {
        ModalBottomSheet(
            onDismissRequest = { viewModel.setManualMoveSheetVisible(false) },
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = SwiftCubeSpacing.Base, vertical = SwiftCubeSpacing.Sm),
                verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
            ) {
                Text(
                    text = "Apply Manual Move / Correction",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                val tokens = listOf(
                    "R", "R'", "R2", "U", "U'", "U2",
                    "F", "F'", "F2", "L", "L'", "L2",
                    "D", "D'", "D2", "B", "B'", "B2",
                    "x", "x'", "y", "y'", "z", "z'",
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
                    verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
                ) {
                    tokens.forEach { tok ->
                        Surface(
                            onClick = { viewModel.applyManualMove(tok) },
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                .widthIn(min = 52.dp)
                                .testTag("camera_manual_move_$tok"),
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                                Text(tok, style = MonoMetricStyle, color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(SwiftCubeSpacing.Lg))
            }
        }
    }
}

/**
 * Pure, unobstructed CameraX rear-camera preview.
 * ZERO skeletons, dots, numbers, lines, rectangles, or confidence overlays are drawn on top.
 */
@Composable
private fun CleanCameraPreviewCard(
    hasPermission: Boolean,
    cameraError: String?,
    retryNonce: Int,
    onRequestPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onRetryCamera: () -> Unit,
    onCameraError: (String) -> Unit,
    onFrame: (androidx.camera.core.ImageProxy) -> Unit,
    lifecycleOwner: androidx.lifecycle.LifecycleOwner,
    modifier: Modifier = Modifier,
    environmentMode: AutoTrackEnvironmentMode = AutoTrackEnvironmentMode.CAMERA_LIVE,
) {
    Box(
        modifier = modifier
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceContainerLow, MaterialTheme.shapes.medium),
        contentAlignment = Alignment.Center,
    ) {
        when {
            !hasPermission -> {
                Column(
                    modifier = Modifier.padding(SwiftCubeSpacing.Base),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Videocam,
                        contentDescription = "Camera access required",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(32.dp),
                    )
                    Text(
                        text = "Rear camera access lets AR Timer track front-face 3×3 turns locally on-device.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                        Button(
                            onClick = onRequestPermission,
                            modifier = Modifier
                                .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                .testTag("camera_permission_grant_btn"),
                        ) {
                            Text("Allow Camera")
                        }
                        OutlinedButton(
                            onClick = onOpenAppSettings,
                            modifier = Modifier
                                .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                .testTag("camera_open_settings_btn"),
                        ) {
                            Text("App Settings")
                        }
                    }
                }
            }
            cameraError != null -> {
                Column(
                    modifier = Modifier.padding(SwiftCubeSpacing.Base),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                ) {
                    Text(
                        text = "Camera unavailable",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = cameraError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedButton(
                        onClick = onRetryCamera,
                        modifier = Modifier
                            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                            .testTag("camera_error_retry_btn"),
                    ) {
                        Text("Retry Camera")
                    }
                }
            }
            else -> {
                val context = LocalContext.current
                val analyzerExecutor = remember { Executors.newSingleThreadExecutor() }
                val previewView = remember {
                    PreviewView(context).apply {
                        scaleType = PreviewView.ScaleType.FILL_CENTER
                    }
                }

                DisposableEffect(lifecycleOwner, retryNonce) {
                    val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
                    var provider: ProcessCameraProvider? = null
                    val listener = Runnable {
                        runCatching {
                            val cp = cameraProviderFuture.get()
                            provider = cp
                            val preview = Preview.Builder().build().also {
                                it.surfaceProvider = previewView.surfaceProvider
                            }
                            val analysis = ImageAnalysis.Builder()
                                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888)
                                .build()
                                .also {
                                    it.setAnalyzer(analyzerExecutor) { image -> onFrame(image) }
                                }
                            cp.unbindAll()
                            cp.bindToLifecycle(
                                lifecycleOwner,
                                CameraSelector.DEFAULT_BACK_CAMERA,
                                preview,
                                analysis,
                            )
                        }.onFailure { err ->
                            onCameraError(err.localizedMessage ?: "Rear camera could not start on this device.")
                        }
                    }
                    cameraProviderFuture.addListener(listener, ContextCompat.getMainExecutor(context))
                    onDispose {
                        runCatching { provider?.unbindAll() }
                        analyzerExecutor.shutdown()
                    }
                }

                // 100% clean preview surface — ZERO skeletons, dots, numbers, or tracking lines drawn above AndroidView!
                AndroidView(
                    factory = { previewView },
                    modifier = Modifier.fillMaxSize().testTag("camera_clean_preview"),
                )
                if (environmentMode == AutoTrackEnvironmentMode.CAMERA_DARKENED) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.45f)),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CameraControlsColumn(
    uiState: CameraTimerUiState,
    viewModel: CameraTimerViewModel,
    initialScramble: String,
    appearance: CubeAppearanceConfig,
    modifier: Modifier = Modifier,
    personalization: AppThemeConfig = AppThemeConfig(),
    timerSettings: TimerBehaviorSettings = TimerBehaviorSettings(),
    showInlineCube: Boolean = true,
) {
    val isMinimal = personalization.timerStyle == TimerPresentationStyle.MINIMAL
    val timerFontSize = (personalization.timerTextSizeSp * 0.56f).coerceIn(24f, 52f).sp
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(SwiftCubeSpacing.Base),
        verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
    ) {
        if (personalization.scramblePreviewEnabled &&
            showInlineCube &&
            personalization.scramblePreviewPosition == PreviewPositionPreset.TOP
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(personalization.scramblePreviewSize.heightDp.dp)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
                    .background(MaterialTheme.colorScheme.surfaceContainerLow, MaterialTheme.shapes.medium)
                    .padding(4.dp)
                    .testTag("camera_preview_2d_container"),
            ) {
                ScrambleDiagram2D(cubeState = uiState.cubeState)
            }
        }

        // Elapsed timer & live metrics strip (OUTSIDE preview)
        HairlinePanel {
            Column(
                modifier = Modifier.padding(SwiftCubeSpacing.Base),
                verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = TimeFormatter.format(uiState.elapsedMs, personalization.timerDisplayPrecision),
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontSize = timerFontSize,
                            fontFeatureSettings = "tnum",
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("camera_elapsed_time"),
                    )
                    if (!isMinimal) {
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = uiState.currentStage.label.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = uiState.recognitionState.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                if (personalization.arShowOptionalOverlays && !isMinimal) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        StatCell("MOVES", "${uiState.faceTurnCount}")
                        StatCell("ROTATIONS", "${uiState.rotationCount}")
                        StatCell("LIVE TPS", String.format(Locale.US, "%.2f", uiState.liveTps))
                        StatCell("AVG TPS", String.format(Locale.US, "%.2f", uiState.avgTps))
                    }
                }
                if (!isMinimal || uiState.statusNote.contains("error", ignoreCase = true) || uiState.statusNote.contains("warning", ignoreCase = true)) {
                    Text(
                        text = uiState.statusNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Non-intrusive uncertain move recovery card (never silently guesses)
        uiState.uncertainPrompt?.let { prompt ->
            HairlinePanel {
                Column(
                    modifier = Modifier
                        .padding(SwiftCubeSpacing.Base)
                        .testTag("camera_uncertain_prompt"),
                    verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                ) {
                    Text(
                        text = "LOW-CONFIDENCE EVENT · STATE PRESERVED",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                    Text(
                        text = prompt.reason,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                    ) {
                        if (prompt.suggestedMove != null) {
                            Button(
                                onClick = viewModel::confirmSuggestedMove,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                    .testTag("camera_uncertain_confirm"),
                            ) {
                                Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.size(4.dp))
                                Text("Confirm ${prompt.suggestedMove}")
                            }
                        }
                        OutlinedButton(
                            onClick = { viewModel.setManualMoveSheetVisible(true) },
                            modifier = Modifier
                                .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                .testTag("camera_uncertain_correct"),
                        ) {
                            Text("Correct")
                        }
                        OutlinedButton(
                            onClick = viewModel::skipUncertainEvent,
                            modifier = Modifier
                                .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                .testTag("camera_uncertain_skip"),
                        ) {
                            Text("Skip")
                        }
                    }
                    if (prompt.alternatives.isNotEmpty()) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            prompt.alternatives.take(4).forEach { alt ->
                                Surface(
                                    onClick = { viewModel.correctUncertainMove(alt) },
                                    shape = MaterialTheme.shapes.small,
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.heightIn(min = SwiftCubeSpacing.MinTouchTarget),
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                                        Text(alt, style = MonoMetricStyle, color = MaterialTheme.colorScheme.onSurface)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Synchronized real 3D cube preview (portrait inline; landscape shows it dedicated left-middle)
        if (showInlineCube) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
                    .background(MaterialTheme.colorScheme.surfaceContainerLow, MaterialTheme.shapes.medium)
                    .testTag("camera_ar_cube_container"),
            ) {
                if (personalization.arEnvironmentMode == AutoTrackEnvironmentMode.WALLPAPER_BACKDROP) {
                    BuiltInWallpaperLayer(
                        wallpaperId = personalization.resolvedWallpaper,
                        alpha = personalization.wallpaperOpacity,
                        brightness = personalization.wallpaperBrightness,
                    )
                }
                InteractiveCube3D(
                    cubeState = uiState.cubeState,
                    appearance = appearance,
                    cameraState = uiState.cameraState,
                    onCameraChanged = viewModel::updateCameraState,
                    interactionMode = CubeInteractionMode.ORBIT,
                    activeAnimation = uiState.activeAnimation,
                    showFaceLabels = personalization.arShowOptionalOverlays,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val scale = personalization.arCubeScale.coerceIn(0.65f, 1.45f)
                            scaleX = scale
                            scaleY = scale
                            translationX = personalization.arCubePositionX.coerceIn(-1f, 1f) * 60f
                            translationY = personalization.arCubePositionY.coerceIn(-1f, 1f) * 60f
                        },
                )
            }

            if (personalization.scramblePreviewEnabled &&
                personalization.scramblePreviewPosition == PreviewPositionPreset.BOTTOM
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(personalization.scramblePreviewSize.heightDp.dp)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
                        .background(MaterialTheme.colorScheme.surfaceContainerLow, MaterialTheme.shapes.medium)
                        .padding(4.dp)
                        .testTag("camera_preview_2d_container"),
                ) {
                    ScrambleDiagram2D(cubeState = uiState.cubeState)
                }
            }
        }

        // Primary transport controls
        when (uiState.phase) {
            CameraSolveModePhase.SETUP -> {
                if (uiState.scrambleText.isNotBlank()) {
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
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                ) {
                    if (initialScramble.isNotBlank() && uiState.scrambleText != initialScramble) {
                        OutlinedButton(
                            onClick = { viewModel.loadInitialScramble(initialScramble) },
                            modifier = Modifier.weight(1f).heightIn(min = SwiftCubeSpacing.MinTouchTarget),
                        ) {
                            Text("Sync Scramble")
                        }
                    }
                    OutlinedButton(
                        onClick = viewModel::resetToSolvedStart,
                        modifier = Modifier.weight(1f).heightIn(min = SwiftCubeSpacing.MinTouchTarget),
                    ) {
                        Text("Start Solved")
                    }
                }
            }
            CameraSolveModePhase.SCRAMBLE_CHECK -> {
                HairlinePanel {
                    Column(
                        modifier = Modifier
                            .padding(SwiftCubeSpacing.Base)
                            .testTag("ar_scramble_check_panel"),
                        verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                    ) {
                        Text(
                            text = "SCRAMBLE VERIFICATION · ${uiState.scrambleMatchCount}/9 FRONT STICKERS",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (uiState.scrambleText.isNotBlank()) {
                            Text(
                                text = uiState.scrambleText,
                                style = MonoMetricStyle,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Text(
                            text = uiState.scrambleCheckStatus,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Button(
                    onClick = {
                        viewModel.confirmScrambleAndStartInspection(
                            inspectionEnabled = timerSettings.inspectionEnabled,
                            voiceAlertEnabled = timerSettings.arInspectionVoiceAlert,
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                        .testTag("ar_confirm_scrambled_btn"),
                ) {
                    Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(8.dp))
                    Text(
                        if (timerSettings.inspectionEnabled) {
                            if (uiState.scrambleVerified) "Start ${timerSettings.inspectionDurationSec}s Inspection" else "Confirm Scrambled & Start Inspection"
                        } else {
                            "Confirm Scrambled & Start Solve"
                        },
                    )
                }
                OutlinedButton(
                    onClick = { viewModel.returnToSetup(generateNextScramble = false) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                        .testTag("ar_cancel_check_btn"),
                ) {
                    Text("Back to Setup")
                }
            }
            CameraSolveModePhase.INSPECTION -> {
                val countdownLabel = when (uiState.inspectionPenalty) {
                    SolvePenalty.DNF -> "DNF"
                    SolvePenalty.PLUS_TWO -> "+2"
                    SolvePenalty.NONE -> "${uiState.inspectionSecondsDisplay.coerceAtLeast(0)}s"
                }
                HairlinePanel {
                    Column(
                        modifier = Modifier
                            .padding(SwiftCubeSpacing.Base)
                            .testTag("ar_inspection_panel"),
                        verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
                    ) {
                        Text(
                            text = "WCA INSPECTION · ${if (uiState.inspectionVoiceAlertEnabled) "VOICE AT 8s" else "SILENT"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = countdownLabel,
                            style = MaterialTheme.typography.displayMedium.copy(fontFeatureSettings = "tnum"),
                            color = if (uiState.inspectionPenalty != SolvePenalty.NONE) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            modifier = Modifier.testTag("camera_inspection_countdown"),
                        )
                        Text(
                            text = "Timer starts automatically on your first confirmed cube turn (holding & hand motion are ignored).",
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
                        Spacer(Modifier.size(6.dp))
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
                        Spacer(Modifier.size(6.dp))
                        Text("Stop & Review")
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                ) {
                    OutlinedButton(
                        onClick = { viewModel.setManualMoveSheetVisible(true) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                            .testTag("camera_manual_move_btn"),
                    ) {
                        Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Add / Correct Move")
                    }
                    OutlinedButton(
                        onClick = viewModel::undoLastMove,
                        enabled = uiState.recognizedMoves.isNotEmpty(),
                        modifier = Modifier
                            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                            .testTag("camera_undo_move_btn"),
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = "Undo last move", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(4.dp))
                        Text("Undo")
                    }
                }
            }
            CameraSolveModePhase.REPORT -> Unit
        }

        // Live move strip
        if (uiState.recognizedMoves.isNotEmpty()) {
            HairlinePanel {
                Column(
                    modifier = Modifier.padding(SwiftCubeSpacing.Md),
                    verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
                ) {
                    Text(
                        text = "RECOGNIZED MOVES (${uiState.recognizedMoves.size})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = uiState.recognizedMoves.joinToString(" ") { it.moveToken },
                        style = MonoMetricStyle,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
        Spacer(Modifier.height(SwiftCubeSpacing.Lg))
    }
}

@Composable
private fun StatCell(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MonoMetricStyle, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun DiagRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MonoMetricStyle, color = MaterialTheme.colorScheme.onSurface)
    }
}
