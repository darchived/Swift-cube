package com.example.cameratimer

import android.hardware.camera2.CameraCharacteristics
import android.util.Size
import android.view.Surface
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.timer.cube.CubeColor
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.example.personalization.AppThemeConfig
import com.example.personalization.AutoTrackEnvironmentMode
import com.example.personalization.HudBarFillStyle
import com.example.personalization.HudBarShape
import com.example.personalization.PersonalizationColorMath
import com.example.timer.model.AutoTrackCameraLens
import com.example.timer.model.SolvePenalty
import com.example.ui.components.HairlinePanel
import com.example.ui.theme.MonoMetricStyle
import com.example.ui.theme.SwiftCubeSpacing
import java.util.Locale
import java.util.concurrent.Executors

/**
 * Pure, unobstructed CameraX preview + ImageAnalysis host supporting Front Camera (wide desk mode),
 * Back Camera, and External USB Webcam (with automatic fallback if unplugged).
 * When [hiddenMinimized] is true (e.g., Wallpaper Frame mode with preview drawer collapsed),
 * ONLY ImageAnalysis is bound headlessly (zero tiny 1.dp PreviewView that stalls real hardware!).
 */
@OptIn(ExperimentalCamera2Interop::class)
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
    cameraLens: AutoTrackCameraLens = AutoTrackCameraLens.FRONT,
    hiddenMinimized: Boolean = false,
    useFitCenterScale: Boolean = false,
) {
    val latestOnFrame by rememberUpdatedState(onFrame)
    val latestOnCameraError by rememberUpdatedState(onCameraError)

    val frameModifier = if (hiddenMinimized) {
        modifier.size(0.dp)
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
                val displayRotation = LocalView.current.display?.rotation ?: Surface.ROTATION_0
                val targetScaleType = if (useFitCenterScale) {
                    PreviewView.ScaleType.FIT_CENTER
                } else {
                    PreviewView.ScaleType.FILL_CENTER
                }
                val previewView = remember(context) {
                    PreviewView(context).apply {
                        scaleType = targetScaleType
                        implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                    }
                }

                DisposableEffect(lifecycleOwner, retryNonce, cameraLens, hiddenMinimized, displayRotation) {
                    val analyzerExecutor = Executors.newSingleThreadExecutor()
                    val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
                    var provider: ProcessCameraProvider? = null
                    var disposed = false
                    val listener = Runnable {
                        if (disposed) return@Runnable
                        runCatching {
                            val cp = cameraProviderFuture.get()
                            if (disposed) return@Runnable
                            provider = cp
                            val resolutionSelector = ResolutionSelector.Builder()
                                .setResolutionStrategy(
                                    ResolutionStrategy(
                                        Size(640, 480),
                                        ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER,
                                    ),
                                )
                                .build()
                            val analysis = ImageAnalysis.Builder()
                                .setResolutionSelector(resolutionSelector)
                                .setTargetRotation(displayRotation)
                                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888)
                                .build()
                                .also {
                                    it.setAnalyzer(analyzerExecutor) { image ->
                                        if (!disposed) {
                                            latestOnFrame(image)
                                        } else {
                                            image.close()
                                        }
                                    }
                                }
                            val selector = resolveCameraSelector(cp, cameraLens)
                            cp.unbindAll()
                            if (hiddenMinimized) {
                                // Headless analysis in wallpaper mode: never stall on a 1.dp PreviewView surface.
                                cp.bindToLifecycle(lifecycleOwner, selector, analysis)
                            } else {
                                val preview = Preview.Builder()
                                    .setTargetRotation(displayRotation)
                                    .build()
                                    .also {
                                        it.surfaceProvider = previewView.surfaceProvider
                                    }
                                cp.bindToLifecycle(lifecycleOwner, selector, preview, analysis)
                            }
                        }.onFailure { err ->
                            if (!disposed) {
                                latestOnCameraError(err.localizedMessage ?: "Camera could not start on this device.")
                            }
                        }
                    }
                    cameraProviderFuture.addListener(listener, ContextCompat.getMainExecutor(context))
                    onDispose {
                        disposed = true
                        runCatching { provider?.unbindAll() }
                        analyzerExecutor.shutdown()
                    }
                }

                if (!hiddenMinimized) {
                    AndroidView(
                        factory = { previewView },
                        update = { view -> view.scaleType = targetScaleType },
                        modifier = Modifier.fillMaxSize().testTag("camera_clean_preview"),
                    )
                    if (environmentMode == AutoTrackEnvironmentMode.CAMERA_DARKENED) {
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
}

@OptIn(ExperimentalCamera2Interop::class)
private fun resolveCameraSelector(
    cp: ProcessCameraProvider,
    desired: AutoTrackCameraLens,
): CameraSelector {
    val externalSelector = CameraSelector.Builder()
        .addCameraFilter { cameraInfos ->
            cameraInfos.filter { info ->
                runCatching {
                    Camera2CameraInfo.from(info).getCameraCharacteristic(CameraCharacteristics.LENS_FACING) ==
                        CameraCharacteristics.LENS_FACING_EXTERNAL
                }.getOrDefault(false)
            }
        }
        .build()

    val candidates = when (desired) {
        AutoTrackCameraLens.FRONT -> listOf(CameraSelector.DEFAULT_FRONT_CAMERA, CameraSelector.DEFAULT_BACK_CAMERA)
        AutoTrackCameraLens.BACK -> listOf(CameraSelector.DEFAULT_BACK_CAMERA, CameraSelector.DEFAULT_FRONT_CAMERA)
        AutoTrackCameraLens.EXTERNAL -> listOf(externalSelector, CameraSelector.DEFAULT_FRONT_CAMERA, CameraSelector.DEFAULT_BACK_CAMERA)
    }
    return candidates.firstOrNull { selector ->
        runCatching { cp.hasCamera(selector) }.getOrDefault(false)
    } ?: CameraSelector.DEFAULT_FRONT_CAMERA
}

@Composable
internal fun HudPillButton(
    label: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit,
    accentError: Boolean = false,
    themeConfig: AppThemeConfig = AppThemeConfig(),
) {
    val primaryColor = Color(themeConfig.primaryColorHex or 0xFF000000L)
    val onPrimaryColor = Color(PersonalizationColorMath.computeOnAccentArgb(themeConfig.primaryColorHex))
    val secondaryColor = Color(themeConfig.secondaryColorHex or 0xFF000000L)
    val surfaceColor = Color(themeConfig.navBarColorHex or 0xFF000000L)
    val fillAlpha = when (themeConfig.hudBarFillStyle) {
        HudBarFillStyle.TRANSPARENT -> 0.08f
        HudBarFillStyle.GLASS -> themeConfig.hudFillOpacity.coerceIn(0.18f, 0.78f)
        HudBarFillStyle.FILLED -> themeConfig.hudFillOpacity.coerceIn(0.75f, 0.98f)
    }
    val pillShape = when (themeConfig.hudBarShape) {
        HudBarShape.TILE -> RoundedCornerShape(4.dp)
        HudBarShape.ROUNDED -> RoundedCornerShape(12.dp)
        HudBarShape.BUBBLE -> RoundedCornerShape(999.dp)
    }

    val bgColor = when {
        selected && accentError -> Color(0xFFB91C1C).copy(alpha = 0.92f)
        selected && themeConfig.useDefaultPalette -> Color.White.copy(alpha = 0.94f)
        selected -> primaryColor.copy(alpha = 0.94f)
        themeConfig.hudBarFillStyle == HudBarFillStyle.TRANSPARENT -> Color.Transparent
        themeConfig.useDefaultPalette -> Color.Black.copy(alpha = fillAlpha)
        else -> surfaceColor.copy(alpha = fillAlpha)
    }
    val fgColor = when {
        selected && accentError -> Color.White
        selected && themeConfig.useDefaultPalette -> Color.Black
        selected -> onPrimaryColor
        else -> Color.White.copy(alpha = 0.92f)
    }
    val borderColor = when {
        selected && !themeConfig.useDefaultPalette -> primaryColor
        selected -> Color.White
        !themeConfig.useDefaultPalette -> secondaryColor.copy(alpha = 0.52f)
        else -> Color.White.copy(alpha = 0.26f)
    }

    Box(
        modifier = Modifier.minimumInteractiveComponentSize(),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            onClick = onClick,
            shape = pillShape,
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
    themeConfig: AppThemeConfig = AppThemeConfig(),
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
            themeConfig = themeConfig,
        )
        HudPillButton(
            label = "+2",
            selected = activePenalty == SolvePenalty.PLUS_TWO,
            testTag = "camera_hud_penalty_plus2",
            onClick = { onSelectPenalty(SolvePenalty.PLUS_TWO) },
            accentError = true,
            themeConfig = themeConfig,
        )
        HudPillButton(
            label = "DNF",
            selected = activePenalty == SolvePenalty.DNF,
            testTag = "camera_hud_penalty_dnf",
            onClick = { onSelectPenalty(SolvePenalty.DNF) },
            accentError = true,
            themeConfig = themeConfig,
        )
        HudPillButton(
            label = if (hudDimmed) "SHOW" else "HIDE",
            selected = hudDimmed,
            testTag = "camera_hud_hide_btn",
            onClick = onToggleHideHud,
            themeConfig = themeConfig,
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
                    Text("Skip")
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

@kotlin.OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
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
 * Live AR tracking bracket & 3x3 recognized sticker overlay drawn strictly on top of visible
 * camera previews (full-screen live camera or the optional PIP window) — never over pure wallpaper mode.
 */
internal fun mapFillCenterCoord(
    normX: Float,
    normY: Float,
    frameAspect: Float,
    viewWidth: Float,
    viewHeight: Float,
): Offset {
    if (viewWidth <= 0f || viewHeight <= 0f) return Offset.Zero
    val safeFrameAspect = frameAspect.coerceIn(0.4f, 3.0f)
    val viewAspect = viewWidth / viewHeight
    return if (viewAspect > safeFrameAspect) {
        // Screen is wider than camera frame: FILL_CENTER scales by width and crops top/bottom
        val scaledH = viewWidth / safeFrameAspect
        val offsetY = (viewHeight - scaledH) * 0.5f
        Offset(normX * viewWidth, normY * scaledH + offsetY)
    } else {
        // Screen is taller than camera frame: FILL_CENTER scales by height and crops left/right
        val scaledW = viewHeight * safeFrameAspect
        val offsetX = (viewWidth - scaledW) * 0.5f
        Offset(normX * scaledW + offsetX, normY * viewHeight)
    }
}

@Composable
internal fun ARCubeTrackingOverlay(
    bounds: DetectedCubeRegion?,
    detectedColors: List<CubeColor>,
    cubeLocked: Boolean,
    frameAspect: Float = 16f / 9f,
    modifier: Modifier = Modifier,
) {
    if (bounds == null || !bounds.isDetected) return
    val accent = if (cubeLocked) Color(0xFF22C55E) else Color(0xFFFACC15)

    Canvas(modifier = modifier.fillMaxSize().testTag("camera_ar_tracking_overlay")) {
        val topLeft = mapFillCenterCoord(
            bounds.left.coerceIn(0f, 1f),
            bounds.top.coerceIn(0f, 1f),
            frameAspect,
            size.width,
            size.height,
        )
        val bottomRight = mapFillCenterCoord(
            bounds.right.coerceIn(0f, 1f),
            bounds.bottom.coerceIn(0f, 1f),
            frameAspect,
            size.width,
            size.height,
        )
        val left = topLeft.x
        val top = topLeft.y
        val right = bottomRight.x
        val bottom = bottomRight.y
        val boxW = (right - left).coerceAtLeast(16f)
        val boxH = (bottom - top).coerceAtLeast(16f)
        val cornerLen = (minOf(boxW, boxH) * 0.22f).coerceIn(14f, 44f)
        val strokeW = 3.5.dp.toPx()

        // Crisp subtle frame outline
        drawRoundRect(
            color = accent.copy(alpha = 0.28f),
            topLeft = Offset(left, top),
            size = androidx.compose.ui.geometry.Size(boxW, boxH),
            cornerRadius = CornerRadius(10.dp.toPx()),
            style = Stroke(width = 1.5.dp.toPx()),
        )

        // Four bold corner lock brackets
        drawLine(accent, Offset(left, top), Offset(left + cornerLen, top), strokeW, StrokeCap.Round)
        drawLine(accent, Offset(left, top), Offset(left, top + cornerLen), strokeW, StrokeCap.Round)
        drawLine(accent, Offset(right - cornerLen, top), Offset(right, top), strokeW, StrokeCap.Round)
        drawLine(accent, Offset(right, top), Offset(right, top + cornerLen), strokeW, StrokeCap.Round)
        drawLine(accent, Offset(left, bottom - cornerLen), Offset(left, bottom), strokeW, StrokeCap.Round)
        drawLine(accent, Offset(left, bottom), Offset(left + cornerLen, bottom), strokeW, StrokeCap.Round)
        drawLine(accent, Offset(right - cornerLen, bottom), Offset(right, bottom), strokeW, StrokeCap.Round)
        drawLine(accent, Offset(right, bottom - cornerLen), Offset(right, bottom), strokeW, StrokeCap.Round)

        // Subtle 3x3 sticker grid & live recognized color dots aligned inside the detected physical cube
        if (detectedColors.size == 9) {
            val insetX = boxW * 0.08f
            val insetY = boxH * 0.08f
            val innerLeft = left + insetX
            val innerTop = top + insetY
            val cellW = (boxW - insetX * 2f) / 3f
            val cellH = (boxH - insetY * 2f) / 3f
            val dotR = (minOf(cellW, cellH) * 0.17f).coerceIn(3.dp.toPx(), 10.dp.toPx())

            for (r in 0 until 3) {
                for (c in 0 until 3) {
                    val color = detectedColors[r * 3 + c]
                    val swatch = when (color) {
                        CubeColor.WHITE -> Color(0xFFF8FAFC)
                        CubeColor.YELLOW -> Color(0xFFFFF000)
                        CubeColor.GREEN -> Color(0xFF22C55E)
                        CubeColor.BLUE -> Color(0xFF3B82F6)
                        CubeColor.RED -> Color(0xFFEF4444)
                        CubeColor.ORANGE -> Color(0xFFF97316)
                    }
                    val cx = innerLeft + (c + 0.5f) * cellW
                    val cy = innerTop + (r + 0.5f) * cellH
                    drawCircle(color = Color.Black.copy(alpha = 0.65f), radius = dotR + 1.5.dp.toPx(), center = Offset(cx, cy))
                    drawCircle(color = swatch, radius = dotR, center = Offset(cx, cy))
                }
            }
        }
    }
}

