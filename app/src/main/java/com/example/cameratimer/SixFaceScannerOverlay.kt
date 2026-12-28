package com.example.cameratimer

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.timer.cube.CubeColor
import com.example.ui.theme.SwiftCubeSpacing
import kotlin.math.min

private fun cubeColorToCompose(color: CubeColor): Color = when (color) {
    CubeColor.WHITE -> Color(0xFFF8FAFC)
    CubeColor.YELLOW -> Color(0xFFFACC15)
    CubeColor.GREEN -> Color(0xFF16A34A)
    CubeColor.BLUE -> Color(0xFF2563EB)
    CubeColor.RED -> Color(0xFFDC2626)
    CubeColor.ORANGE -> Color(0xFFF97316)
}

/**
 * Full-screen live camera 6-face cube scanner (F -> R -> B -> L -> U -> D).
 * Renders a centered SQUARE 3x3 alignment grid sized to [CubeFrameAnalyzer.ROI_FRACTION_OF_SHORT_SIDE]
 * so the visual reticle aligns 1-to-1 with the analyzed sensor pixels, with live color dots in each
 * cell, tap-to-fix sticker colors, lighting hint, stability bar, and one-tap Capture/Redo/Cancel.
 */
@Composable
internal fun FullScreenSixFaceScannerHud(
    scan: SixFaceScanState,
    hasCameraPermission: Boolean,
    onRequestPermission: () -> Unit,
    onCycleCellColor: (Int) -> Unit,
    onCaptureNow: () -> Unit,
    onRedoFace: (Int) -> Unit,
    onStartSolvedInstead: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    frameAspect: Float = 16f / 9f,
) {
    val stepColor = scan.currentStep?.expectedCenterColor?.let(::cubeColorToCompose) ?: Color.White
    val activeAccent = when {
        scan.stabilityProgress >= 0.66f -> Color(0xFF22C55E)
        scan.liveMeanConfidence >= 0.56f && scan.liveFaceColors.getOrNull(4) == scan.currentStep?.expectedCenterColor -> Color(0xFF22C55E)
        else -> stepColor
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("six_face_scanner_overlay"),
    ) {
        // Centered square 3x3 alignment reticle matched 1:1 to CubeFrameAnalyzer.ROI_FRACTION_OF_SHORT_SIDE inside the FIT_CENTER video rect
        if (hasCameraPermission) {
            BoxWithConstraints(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                val safeAspect = frameAspect.coerceIn(0.4f, 3.0f)
                val containerW = maxWidth.value
                val containerH = maxHeight.value
                val containerAspect = if (containerH > 0f) containerW / containerH else safeAspect
                val fitVideoW = if (containerAspect > safeAspect) containerH * safeAspect else containerW
                val fitVideoH = if (containerAspect > safeAspect) containerH else containerW / safeAspect
                val shortSide = min(fitVideoW, fitVideoH)
                val gridDp = (shortSide * CubeFrameAnalyzer.ROI_FRACTION_OF_SHORT_SIDE).dp
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color.Black.copy(alpha = 0.72f),
                        border = BorderStroke(1.5.dp, activeAccent.copy(alpha = 0.90f)),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(stepColor)
                                    .border(1.dp, Color.Black.copy(alpha = 0.65f), CircleShape),
                            )
                            Text(
                                text = "${scan.currentStepIndex + 1}/6 · ${scan.currentStep?.title ?: "FACE"}",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                            )
                        }
                    }

                    // Exact square 3x3 capture grid
                    Column(
                        modifier = Modifier
                            .size(gridDp)
                            .border(2.5.dp, activeAccent, RoundedCornerShape(10.dp))
                            .padding(3.dp)
                            .testTag("six_face_scan_reticle_grid"),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        for (r in 0..2) {
                            Row(
                                modifier = Modifier.weight(1f).fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                for (c in 0..2) {
                                    val idx = r * 3 + c
                                    val detected = scan.liveFaceColors.getOrNull(idx)
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .border(1.dp, Color.White.copy(alpha = 0.55f), RoundedCornerShape(6.dp)),
                                    ) {
                                        if (detected != null) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(4.dp)
                                                    .size(12.dp)
                                                    .clip(CircleShape)
                                                    .background(cubeColorToCompose(detected))
                                                    .border(1.dp, Color.Black.copy(alpha = 0.75f), CircleShape),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color.Black.copy(alpha = 0.68f),
                    ) {
                        Text(
                            text = scan.liveLightingHint,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.92f),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        }

        // Right-side compact interactive readout + editable 3x3 sticker grid (stays off the camera center!)
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color.Black.copy(alpha = 0.76f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .displayCutoutPadding()
                .padding(end = 12.dp, top = 56.dp, bottom = 78.dp)
                .width(168.dp),
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Detected (tap to fix)",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.85f),
                )
                EditableStickerGrid(
                    colors = scan.liveFaceColors,
                    onTapCell = onCycleCellColor,
                    modifier = Modifier.size(114.dp),
                )
                Text(
                    text = if (scan.liveFaceColors.size == 9) {
                        "Confidence ${(scan.liveMeanConfidence * 100).toInt()}%"
                    } else {
                        "Point cube at grid"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = activeAccent,
                )
                LinearProgressIndicator(
                    progress = { scan.stabilityProgress.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = activeAccent,
                    trackColor = Color.White.copy(alpha = 0.16f),
                )
            }
        }

        // Bottom dock: face progress chips + validation warning + Cancel / Use Solved / Capture
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color.Black.copy(alpha = 0.82f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .displayCutoutPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = scan.statusMessage,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (!hasCameraPermission) {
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

                if (scan.validationIssues.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.92f))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.WarningAmber,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = scan.validationIssues.first(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ScanFaceStep.entries.forEachIndexed { idx, step ->
                        val captured = scan.capturedFaces[step.face]
                        val isCurrent = scan.currentStepIndex == idx
                        val expectedDotColor = cubeColorToCompose(step.expectedCenterColor)
                        val borderColor = when {
                            isCurrent -> expectedDotColor
                            captured != null -> Color(0xFF22C55E)
                            else -> Color.White.copy(alpha = 0.25f)
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = when {
                                isCurrent -> expectedDotColor.copy(alpha = 0.24f)
                                captured != null -> Color(0xFF22C55E).copy(alpha = 0.18f)
                                else -> Color.White.copy(alpha = 0.08f)
                            },
                            border = BorderStroke(if (isCurrent) 2.dp else 1.dp, borderColor),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .heightIn(min = 48.dp)
                                .clickable { onRedoFace(idx) }
                                .testTag("scan_face_chip_${step.face.notationChar}"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (captured != null && captured.size == 9) {
                                                cubeColorToCompose(captured[4])
                                            } else {
                                                expectedDotColor
                                            },
                                        )
                                        .border(0.75.dp, Color.Black.copy(alpha = 0.65f), CircleShape),
                                )
                                Spacer(Modifier.width(3.dp))
                                Text(
                                    text = step.expectedCenterColor.code.toString(),
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White,
                                )
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = onCancel,
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                            .testTag("six_face_scan_cancel_btn"),
                    ) {
                        Icon(Icons.Outlined.Close, contentDescription = "Cancel scan", tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                    OutlinedButton(
                        onClick = onStartSolvedInstead,
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                            .testTag("six_face_scan_solved_btn"),
                    ) {
                        Icon(Icons.Outlined.Refresh, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Solved", color = Color.White, maxLines = 1)
                    }
                    Button(
                        onClick = onCaptureNow,
                        enabled = scan.liveFaceColors.size == 9,
                        modifier = Modifier
                            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                            .testTag("six_face_scan_capture_btn"),
                    ) {
                        Icon(Icons.Outlined.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Capture", maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun EditableStickerGrid(
    colors: List<CubeColor>,
    onTapCell: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color.Black)
            .padding(3.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        for (r in 0..2) {
            Row(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                for (c in 0..2) {
                    val idx = r * 3 + c
                    val col = colors.getOrNull(idx)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (col != null) cubeColorToCompose(col) else Color.White.copy(alpha = 0.14f))
                            .border(0.75.dp, Color.Black.copy(alpha = 0.55f), RoundedCornerShape(4.dp))
                            .clickable { onTapCell(idx) }
                            .testTag("scan_preview_cell_$idx"),
                    )
                }
            }
        }
    }
}

/**
 * Legacy-compatible compact wrapper used by tests or compact layouts.
 */
@Composable
internal fun SixFaceScannerOverlay(
    scan: SixFaceScanState,
    onCaptureNow: () -> Unit,
    onRedoFace: (Int) -> Unit,
    onStartSolvedInstead: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FullScreenSixFaceScannerHud(
        scan = scan,
        hasCameraPermission = true,
        onRequestPermission = {},
        onCycleCellColor = {},
        onCaptureNow = onCaptureNow,
        onRedoFace = onRedoFace,
        onStartSolvedInstead = onStartSolvedInstead,
        onCancel = onCancel,
        modifier = modifier,
    )
}
