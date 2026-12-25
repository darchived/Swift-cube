package com.example.cameratimer

import android.Manifest
import android.content.pm.PackageManager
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.playground.CubeAppearanceConfig
import com.example.playground.CubeInteractionMode
import com.example.playground.InteractiveCube3D
import com.example.timer.model.TimeFormatter
import com.example.timer.model.TimePrecision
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
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED,
        )
    }
    var cameraError by remember { mutableStateOf<String?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasCameraPermission = granted
        if (!granted) {
            cameraError = "Camera permission is required for live camera tracking. Your manual timer continues to work normally."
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
                    text = "Camera Solve Mode",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Experimental · Offline · No video saved",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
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
                onNewCameraSolve = viewModel::returnToSetup,
                onExitToTimer = onBack,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
        } else {
            BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                val isWide = maxWidth >= 680.dp
                val previewHeight = (maxHeight * 0.34f).coerceIn(170.dp, 280.dp)

                if (isWide) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        CleanCameraPreviewCard(
                            hasPermission = hasCameraPermission,
                            cameraError = cameraError,
                            onRequestPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                            onCameraError = { cameraError = it },
                            onFrame = viewModel::onCameraFrame,
                            lifecycleOwner = lifecycleOwner,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .padding(SwiftCubeSpacing.Md),
                        )
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .fillMaxHeight()
                                .background(MaterialTheme.colorScheme.outlineVariant),
                        )
                        CameraControlsColumn(
                            uiState = uiState,
                            viewModel = viewModel,
                            initialScramble = initialScramble,
                            appearance = appearance,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        )
                    }
                } else {
                    Column(modifier = Modifier.fillMaxSize()) {
                        CleanCameraPreviewCard(
                            hasPermission = hasCameraPermission,
                            cameraError = cameraError,
                            onRequestPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                            onCameraError = { cameraError = it },
                            onFrame = viewModel::onCameraFrame,
                            lifecycleOwner = lifecycleOwner,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(previewHeight)
                                .padding(horizontal = SwiftCubeSpacing.Md, vertical = SwiftCubeSpacing.Sm),
                        )
                        CameraControlsColumn(
                            uiState = uiState,
                            viewModel = viewModel,
                            initialScramble = initialScramble,
                            appearance = appearance,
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
    onRequestPermission: () -> Unit,
    onCameraError: (String) -> Unit,
    onFrame: (androidx.camera.core.ImageProxy) -> Unit,
    lifecycleOwner: androidx.lifecycle.LifecycleOwner,
    modifier: Modifier = Modifier,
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
                        text = "Rear camera access lets SWIFT CUBE track turns locally on-device.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(
                        onClick = onRequestPermission,
                        modifier = Modifier
                            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                            .testTag("camera_permission_grant_btn"),
                    ) {
                        Text("Allow Camera")
                    }
                }
            }
            cameraError != null -> {
                Column(
                    modifier = Modifier.padding(SwiftCubeSpacing.Base),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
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

                DisposableEffect(lifecycleOwner) {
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

                // 100% clean preview surface — NO overlays drawn above AndroidView!
                AndroidView(
                    factory = { previewView },
                    modifier = Modifier.fillMaxSize().testTag("camera_clean_preview"),
                )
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
) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(SwiftCubeSpacing.Base),
        verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
    ) {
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
                        text = TimeFormatter.format(uiState.elapsedMs, TimePrecision.CENTISECONDS),
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("camera_elapsed_time"),
                    )
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = uiState.currentStage.label.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = uiState.recognitionState.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    StatCell("MOVES", "${uiState.faceTurnCount}")
                    StatCell("ROTATIONS", "${uiState.rotationCount}")
                    StatCell("LIVE TPS", String.format(Locale.US, "%.2f", uiState.liveTps))
                    StatCell("AVG TPS", String.format(Locale.US, "%.2f", uiState.avgTps))
                }
                Text(
                    text = uiState.statusNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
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

        // Synchronized real 3D cube preview
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
                .background(MaterialTheme.colorScheme.surfaceContainerLow, MaterialTheme.shapes.medium),
        ) {
            InteractiveCube3D(
                cubeState = uiState.cubeState,
                appearance = appearance,
                cameraState = uiState.cameraState,
                onCameraChanged = viewModel::updateCameraState,
                interactionMode = CubeInteractionMode.ORBIT,
                activeAnimation = uiState.activeAnimation,
                showFaceLabels = true,
            )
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
                    onClick = viewModel::startCameraSolve,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                        .testTag("camera_start_btn"),
                ) {
                    Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(8.dp))
                    Text("Start Camera Solve")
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
