package com.example.cameratimer

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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

private fun cubeColorToCompose(color: CubeColor): Color = when (color) {
    CubeColor.WHITE -> Color(0xFFF8FAFC)
    CubeColor.YELLOW -> Color(0xFFFACC15)
    CubeColor.GREEN -> Color(0xFF16A34A)
    CubeColor.BLUE -> Color(0xFF2563EB)
    CubeColor.RED -> Color(0xFFDC2626)
    CubeColor.ORANGE -> Color(0xFFF97316)
}

/**
 * Compact landscape overlay for the real 6-face cube scanner (F -> R -> B -> L -> U -> D).
 * Auto-locks each face as soon as it stabilizes, updates the live 3D AR cube immediately,
 * and allows one-tap manual capture or redo for any face if lighting causes a misread.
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
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.Black.copy(alpha = 0.80f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("six_face_scanner_overlay"),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "6-Face Cube Scan (${scan.capturedCount}/6)",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                    )
                    Text(
                        text = scan.statusMessage,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.85f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                // Live 3x3 preview of what the camera sees right now
                if (scan.liveFaceColors.size == 9) {
                    Spacer(Modifier.width(10.dp))
                    MiniStickerGrid(colors = scan.liveFaceColors, sizeDp = 42)
                }
            }

            // Progress bar for auto-capture stability lock
            LinearProgressIndicator(
                progress = { scan.stabilityProgress.coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = MaterialTheme.colorScheme.secondary,
                trackColor = Color.White.copy(alpha = 0.16f),
            )

            // 6 face chips (F, R, B, L, U, D) — tap any chip to re-scan that face
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ScanFaceStep.entries.forEachIndexed { idx, step ->
                    val captured = scan.capturedFaces[step.face]
                    val isCurrent = scan.currentStepIndex == idx
                    val borderColor = when {
                        isCurrent -> MaterialTheme.colorScheme.secondary
                        captured != null -> Color(0xFF22C55E)
                        else -> Color.White.copy(alpha = 0.25f)
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = when {
                            isCurrent -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.22f)
                            captured != null -> Color(0xFF22C55E).copy(alpha = 0.18f)
                            else -> Color.White.copy(alpha = 0.08f)
                        },
                        border = BorderStroke(1.dp, borderColor),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .heightIn(min = 48.dp)
                            .clickable { onRedoFace(idx) }
                            .testTag("scan_face_chip_${step.face.notationChar}"),
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 4.dp, horizontal = 2.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = step.face.notationChar.toString(),
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White,
                                )
                                if (captured != null) {
                                    Icon(
                                        imageVector = Icons.Outlined.CheckCircle,
                                        contentDescription = "Captured",
                                        tint = Color(0xFF22C55E),
                                        modifier = Modifier.size(12.dp),
                                    )
                                }
                            }
                            if (captured != null && captured.size == 9) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(cubeColorToCompose(captured[4]))
                                        .border(0.5.dp, Color.Black.copy(alpha = 0.5f), RoundedCornerShape(2.dp)),
                                )
                            } else {
                                Text(
                                    text = if (isCurrent) "NOW" else "TAP",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.65f),
                                )
                            }
                        }
                    }
                }
            }

            if (scan.validationIssues.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.90f))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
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
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(
                    onClick = onCancel,
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                        .testTag("six_face_scan_cancel_btn"),
                ) {
                    Icon(Icons.Outlined.Close, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Cancel", color = Color.White)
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
                    Text("Use Solved", color = Color.White)
                }
                Spacer(Modifier.weight(1f))
                Button(
                    onClick = onCaptureNow,
                    enabled = scan.liveFaceColors.size == 9,
                    modifier = Modifier
                        .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                        .testTag("six_face_scan_capture_btn"),
                ) {
                    Icon(Icons.Outlined.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Capture")
                }
            }
        }
    }
}

@Composable
private fun MiniStickerGrid(colors: List<CubeColor>, sizeDp: Int) {
    Column(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(Color.Black)
            .padding(2.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        for (r in 0..2) {
            Row(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                for (c in 0..2) {
                    val col = colors.getOrNull(r * 3 + c) ?: CubeColor.WHITE
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(2.dp))
                            .background(cubeColorToCompose(col))
                            .border(0.5.dp, Color.Black.copy(alpha = 0.45f), RoundedCornerShape(2.dp))
                            .height(12.dp),
                    )
                }
            }
        }
    }
}
