package com.example.cameratimer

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.example.personalization.AutoTrackEnvironmentMode
import com.example.timer.model.SolvePenalty
import com.example.ui.components.HairlinePanel
import com.example.ui.theme.MonoMetricStyle
import com.example.ui.theme.SwiftCubeSpacing
import java.util.Locale
import java.util.concurrent.Executors

/**
 * Pure, unobstructed CameraX rear-camera preview + ImageAnalysis host.
 * ZERO skeletons, dots, numbers, lines, rectangles, or confidence overlays are drawn on top.
 * When [hiddenMinimized] is true (e.g., Wallpaper Frame mode with preview drawer collapsed),
 * the PreviewView stays attached at 1.dp so CameraX ImageAnalysis continues running smoothly.
 */
@Composable
internal fun CleanCameraPreviewBox(
    hasPermission: Boolean,
    cameraError: String?,
    retryNonce: Int,
    onRequestPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onRetryCamera: () -> Unit,
    onCameraError: (String) -> Unit,
    onFrame: (androidx.camera.core.ImageProxy) -> Unit,
    lifecycleOwner: LifecycleOwner,
    environmentMode: AutoTrackEnvironmentMode,
    modifier: Modifier = Modifier,
    hiddenMinimized: Boolean = false,
) {
    val frameModifier = if (hiddenMinimized) {
        modifier.size(1.dp).alpha(0.01f)
    } else {
        modifier
    }

    Box(
        modifier = frameModifier,
        contentAlignment = Alignment.Center,
    ) {
        when {
            !hasPermission && !hiddenMinimized -> {
                Column(
                    modifier = Modifier
                        .background(Color.Black.copy(alpha = 0.72f), MaterialTheme.shapes.medium)
                        .border(1.dp, Color.White.copy(alpha = 0.16f), MaterialTheme.shapes.medium)
                        .padding(SwiftCubeSpacing.Base),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Videocam,
                        contentDescription = "Camera access required",
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(30.dp),
                    )
                    Text(
                        text = "Grant camera access to track physical 3×3 turns locally on-device.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.85f),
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
            cameraError != null && !hiddenMinimized -> {
                Column(
                    modifier = Modifier
                        .background(Color.Black.copy(alpha = 0.76f), MaterialTheme.shapes.medium)
                        .border(1.dp, Color.White.copy(alpha = 0.16f), MaterialTheme.shapes.medium)
                        .padding(SwiftCubeSpacing.Base),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                ) {
                    Text(
                        text = "Camera unavailable",
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                    )
                    Text(
                        text = cameraError,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.78f),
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
            hasPermission -> {
                val context = LocalContext.current
                val analyzerExecutor = remember { Executors.newSingleThreadExecutor() }
                val previewView = remember {
                    PreviewView(context).apply {
                        scaleType = PreviewView.ScaleType.FILL_CENTER
                    }
                }

                // Observe ON_PAUSE / ON_RESUME so camera hardware is never held in background.
                DisposableEffect(lifecycleOwner, retryNonce) {
                    var provider: ProcessCameraProvider? = null
                    var bound = false
                    var disposed = false

                    fun bindCamera(cp: ProcessCameraProvider) {
                        if (disposed || bound) return
                        runCatching {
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
                            bound = true
                        }.onFailure { err ->
                            onCameraError(err.localizedMessage ?: "Rear camera could not start on this device.")
                        }
                    }

                    fun unbindCamera() {
                        if (!bound) return
                        runCatching { provider?.unbindAll() }
                        bound = false
                    }

                    val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
                    val listener = Runnable {
                        if (disposed) return@Runnable
                        runCatching {
                            val cp = cameraProviderFuture.get()
                            provider = cp
                            if (lifecycleOwner.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) {
                                bindCamera(cp)
                            }
                        }.onFailure { err ->
                            onCameraError(err.localizedMessage ?: "Rear camera could not start on this device.")
                        }
                    }
                    cameraProviderFuture.addListener(listener, ContextCompat.getMainExecutor(context))

                    val lifecycleObserver = androidx.lifecycle.LifecycleEventObserver { _, event ->
                        when (event) {
                            androidx.lifecycle.Lifecycle.Event.ON_RESUME -> provider?.let(::bindCamera)
                            androidx.lifecycle.Lifecycle.Event.ON_PAUSE,
                            androidx.lifecycle.Lifecycle.Event.ON_STOP,
                            -> unbindCamera()
                            else -> Unit
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(lifecycleObserver)

                    onDispose {
                        disposed = true
                        lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
                        unbindCamera()
                        analyzerExecutor.shutdown()
                    }
                }

                // 100% clean preview surface — ZERO skeletons, dots, numbers, or tracking lines drawn above AndroidView!
                AndroidView(
                    factory = { previewView },
                    modifier = Modifier.fillMaxSize().testTag("camera_clean_preview"),
                )
                if (!hiddenMinimized && environmentMode == AutoTrackEnvironmentMode.CAMERA_DARKENED) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.56f)),
                    )
                }
            }
        }
    }
}

@Composable
internal fun HudPillButton(
    label: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit,
    accentError: Boolean = false,
) {
    val bgColor = when {
        selected && accentError -> Color(0xFFB91C1C).copy(alpha = 0.90f)
        selected -> Color.White.copy(alpha = 0.94f)
        else -> Color.Black.copy(alpha = 0.52f)
    }
    val fgColor = when {
        selected && accentError -> Color.White
        selected -> Color.Black
        else -> Color.White.copy(alpha = 0.90f)
    }
    val borderColor = if (selected) Color.White else Color.White.copy(alpha = 0.24f)

    Box(
        modifier = Modifier.minimumInteractiveComponentSize(),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            onClick = onClick,
            shape = RoundedCornerShape(999.dp),
            color = bgColor,
            border = BorderStroke(1.dp, borderColor),
            modifier = Modifier.testTag(testTag),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = fgColor,
                )
            }
        }
    }
}

@Composable
internal fun HudPenaltyPillBar(
    activePenalty: SolvePenalty,
    hudDimmed: Boolean,
    onSelectPenalty: (SolvePenalty) -> Unit,
    onToggleHideHud: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HudPillButton(
            label = "OK",
            selected = activePenalty == SolvePenalty.NONE,
            testTag = "camera_hud_penalty_ok",
            onClick = { onSelectPenalty(SolvePenalty.NONE) },
        )
        HudPillButton(
            label = "+2",
            selected = activePenalty == SolvePenalty.PLUS_TWO,
            testTag = "camera_hud_penalty_plus2",
            onClick = { onSelectPenalty(SolvePenalty.PLUS_TWO) },
            accentError = true,
        )
        HudPillButton(
            label = "DNF",
            selected = activePenalty == SolvePenalty.DNF,
            testTag = "camera_hud_penalty_dnf",
            onClick = { onSelectPenalty(SolvePenalty.DNF) },
            accentError = true,
        )
        HudPillButton(
            label = if (hudDimmed) "SHOW" else "HIDE",
            selected = hudDimmed,
            testTag = "camera_hud_hide_btn",
            onClick = onToggleHideHud,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun UncertainRecoveryCard(
    prompt: UncertainEventPrompt,
    onConfirmSuggested: () -> Unit,
    onOpenManualSheet: () -> Unit,
    onSkip: () -> Unit,
    onCorrectAlternative: (String) -> Unit,
) {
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
                        onClick = onConfirmSuggested,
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
                    onClick = onOpenManualSheet,
                    modifier = Modifier
                        .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                        .testTag("camera_uncertain_correct"),
                ) {
                    Text("Correct")
                }
                OutlinedButton(
                    onClick = onSkip,
                    modifier = Modifier
                        .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                        .testTag("camera_uncertain_skip"),
                ) {
                    Text("Reacquire")
                }
            }
            if (prompt.alternatives.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    prompt.alternatives.take(4).forEach { alt ->
                        Surface(
                            onClick = { onCorrectAlternative(alt) },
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun CameraTimerDialogsAndSheets(
    uiState: CameraTimerUiState,
    onDismissPrivacy: () -> Unit,
    onDismissDiagnostics: () -> Unit,
    onDismissManualMove: () -> Unit,
    onApplyManualMove: (String) -> Unit,
    onResetCalibration: () -> Unit,
) {
    if (uiState.showPrivacyNotice) {
        AlertDialog(
            onDismissRequest = onDismissPrivacy,
            title = { Text("Camera Privacy & Local Processing") },
            text = {
                Text(
                    "All camera frames are processed strictly on your device in memory. " +
                        "Raw camera video is never recorded, saved, or uploaded. " +
                        "Only solve metadata (time, verified moves, pauses, and stage splits) is saved.",
                )
            },
            confirmButton = {
                TextButton(onClick = onDismissPrivacy) { Text("Got it") }
            },
        )
    }

    if (uiState.showDiagnosticsSheet) {
        ModalBottomSheet(
            onDismissRequest = onDismissDiagnostics,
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
                    text = "Diagnostic metrics stay inside this sheet so the live camera preview remains 100% uncluttered.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                DiagRow("Frames analyzed", "${uiState.frameProfile.framesAnalyzed}")
                DiagRow("Frames skipped (throttle)", "${uiState.frameProfile.framesSkipped}")
                DiagRow("Last frame time", String.format(Locale.US, "%.1f ms", uiState.frameProfile.lastFrameMs))
                DiagRow("Avg frame time", String.format(Locale.US, "%.1f ms", uiState.frameProfile.avgFrameMs))
                DiagRow("White-balance calibration", if (uiState.opticalCalibrationActive) "Adaptive Active" else "Default Neutral")
                DiagRow("Hand tracker", uiState.frameProfile.handTrackerMode)
                DiagRow("MediaPipe task asset", if (uiState.mediaPipeAssetPresent) "Present in assets" else "Not bundled")
                DiagRow("Last hand energy (L/R)", String.format(Locale.US, "%.2f / %.2f", uiState.lastHandSnapshot.leftMotionEnergy, uiState.lastHandSnapshot.rightMotionEnergy))
                DiagRow("Cube occlusion estimate", String.format(Locale.US, "%.2f", uiState.lastHandSnapshot.cubeRegionOcclusion))
                DiagRow("Recognition state", uiState.recognitionState.label)
                DiagRow("Tracking interruptions", "${uiState.trackingInterruptions}")
                OutlinedButton(
                    onClick = onResetCalibration,
                    modifier = Modifier.fillMaxWidth().heightIn(min = SwiftCubeSpacing.MinTouchTarget),
                ) {
                    Text("Reset Optical Lighting Calibration")
                }
                Spacer(Modifier.height(SwiftCubeSpacing.Lg))
            }
        }
    }

    if (uiState.showManualMoveSheet) {
        ModalBottomSheet(
            onDismissRequest = onDismissManualMove,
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
                            onClick = { onApplyManualMove(tok) },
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

/**
 * Slim vertical glass icon dock positioned beside the left-middle 3D cube in Standby/Post-Solve
 * landscape HUD, mirroring the quick-tool rail in the user's reference recordings.
 */
@Composable
internal fun AutoTrackQuickDock(
    showCameraToggle: Boolean,
    cameraDrawerOpen: Boolean,
    onNewScramble: () -> Unit,
    onToggleCameraDrawer: () -> Unit,
    onOpenSettings: (() -> Unit)?,
    onOpenDiagnostics: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = Color.Black.copy(alpha = 0.44f),
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
        modifier = modifier.testTag("camera_hud_quick_dock"),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 4.dp, horizontal = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            androidx.compose.material3.IconButton(
                onClick = onNewScramble,
                modifier = Modifier.size(38.dp).testTag("camera_dock_new_scramble"),
            ) {
                Text(
                    text = "SCR",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                )
            }
            if (showCameraToggle) {
                androidx.compose.material3.IconButton(
                    onClick = onToggleCameraDrawer,
                    modifier = Modifier.size(36.dp).testTag("camera_dock_toggle_preview"),
                ) {
                    Text(
                        text = if (cameraDrawerOpen) "CAM" else "OFF",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (cameraDrawerOpen) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.72f),
                    )
                }
            }
            if (onOpenSettings != null) {
                androidx.compose.material3.IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.size(36.dp).testTag("camera_dock_settings"),
                ) {
                    Text(
                        text = "SET",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.90f),
                    )
                }
            }
            androidx.compose.material3.IconButton(
                onClick = onOpenDiagnostics,
                modifier = Modifier.size(36.dp).testTag("camera_dock_diagnostics"),
            ) {
                Text(
                    text = "LOG",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.90f),
                )
            }
        }
    }
}

/**
 * Compact bottom-right solve statistics readout derived strictly from persisted verified
 * AR solve records. Displays "--" whenever fewer solves exist than required for an average.
 */
@Composable
internal fun AutoTrackStatsSummary(
    savedRecords: List<CameraSolveRecord>,
    precision: com.example.timer.model.TimePrecision,
    modifier: Modifier = Modifier,
) {
    val verifiedTimes = remember(savedRecords) {
        savedRecords
            .sortedByDescending { it.timestampMs }
            .filter { it.report.isVerifiedSolved && it.report.finalTimeMs > 0L }
            .map { it.report.finalTimeMs }
    }
    val count = verifiedTimes.size
    val bestMs = verifiedTimes.minOrNull()
    val avgMs = if (verifiedTimes.isNotEmpty()) verifiedTimes.average().toLong() else null
    val ao5Ms = computeTrimmedAverageMs(verifiedTimes, 5)
    val ao12Ms = computeTrimmedAverageMs(verifiedTimes, 12)

    fun fmt(ms: Long?): String = if (ms == null) "--" else com.example.timer.model.TimeFormatter.format(ms, precision)

    Column(
        modifier = modifier
            .background(Color.Black.copy(alpha = 0.42f), MaterialTheme.shapes.small)
            .border(1.dp, Color.White.copy(alpha = 0.14f), MaterialTheme.shapes.small)
            .padding(horizontal = 8.dp, vertical = 5.dp)
            .testTag("camera_hud_stats_summary"),
        verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        StatHudRow("ROUND", "$count")
        StatHudRow("BEST", fmt(bestMs))
        StatHudRow("AVG", fmt(avgMs))
        StatHudRow("AO5", fmt(ao5Ms))
        StatHudRow("AO12", fmt(ao12Ms))
    }
}

@Composable
private fun StatHudRow(label: String, value: String) {
    Row(
        modifier = Modifier.widthIn(min = 104.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.65f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            color = Color.White,
        )
    }
}

internal fun computeTrimmedAverageMs(latestFirstTimes: List<Long>, n: Int): Long? {
    if (latestFirstTimes.size < n || n < 3) return null
    val slice = latestFirstTimes.take(n).sorted()
    val trimmed = slice.subList(1, slice.size - 1)
    return trimmed.average().toLong()
}

