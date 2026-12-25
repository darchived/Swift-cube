package com.example.solver

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.ViewInAr
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.playground.CubeAppearanceConfig
import com.example.timer.cube.CubeColor
import com.example.timer.cube.CubeFace
import com.example.timer.model.CubeEvent
import com.example.ui.components.HairlinePanel
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.SwiftCubeSpacing

@Composable
fun SolverManualInputTab(
    uiState: SolverUiState,
    appearance: CubeAppearanceConfig,
    timerEvent: CubeEvent?,
    timerScramble: String,
    playgroundAvailable: Boolean,
    onSelectFace: (CubeFace) -> Unit,
    onSelectColor: (CubeColor) -> Unit,
    onPaintSticker: (CubeFace, Int, Int) -> Unit,
    onUndoPaint: () -> Unit,
    onResetSolved: () -> Unit,
    onLoadPlayground: () -> Unit,
    onLoadScramble: () -> Unit,
    onSolve: () -> Unit,
) {
    val n = uiState.cubeSize
    val expectedPerColor = n * n

    Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md)) {
        // Validation status strip
        ValidationStatusCard(validation = uiState.validation)

        // Face selector strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
        ) {
            CubeFace.entries.forEach { face ->
                val selected = face == uiState.selectedFace
                Surface(
                    onClick = { onSelectFace(face) },
                    shape = MaterialTheme.shapes.small,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(
                        1.dp,
                        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    ),
                    modifier = Modifier
                        .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                        .testTag("solver_face_tab_${face.notationChar}"),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 14.dp),
                    ) {
                        Text(
                            text = face.notationChar.toString(),
                            style = MaterialTheme.typography.titleSmall,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        // Face orientation guidance
        HairlinePanel {
            Column(
                modifier = Modifier.padding(SwiftCubeSpacing.Md),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "Editing ${uiState.selectedFace.label}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = faceOrientationGuide(uiState.selectedFace),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Interactive sticker grid for active face
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth(0.72f)
                    .aspectRatio(1f)
                    .background(Color(appearance.bodyColorHex.toInt()), shape = MaterialTheme.shapes.medium)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape = MaterialTheme.shapes.medium)
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                for (r in 0 until n) {
                    Row(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        for (c in 0 until n) {
                            val color = uiState.inputState.getSticker(uiState.selectedFace, r, c)
                            val stickerFill = Color(appearance.colorFor(color).toInt())
                            val textInk = if (color == CubeColor.WHITE || color == CubeColor.YELLOW) Color.Black else Color.White
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .background(stickerFill, shape = MaterialTheme.shapes.small)
                                    .border(1.dp, Color.Black.copy(alpha = 0.55f), shape = MaterialTheme.shapes.small)
                                    .clickable { onPaintSticker(uiState.selectedFace, r, c) }
                                    .testTag("solver_sticker_${uiState.selectedFace.notationChar}_${r}_$c"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = color.code.toString(),
                                    style = MonoCodeStyle.copy(fontWeight = FontWeight.Bold),
                                    color = textInk,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Color palette with live sticker count badges
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Tap a color, then tap stickers above",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                CubeColor.entries.forEach { color ->
                    val selected = color == uiState.selectedPaintColor
                    val count = uiState.validation.colorCounts[color] ?: 0
                    val countWrong = count != expectedPerColor
                    val fill = Color(appearance.colorFor(color).toInt())
                    val ink = if (color == CubeColor.WHITE || color == CubeColor.YELLOW) Color.Black else Color.White
                    Surface(
                        onClick = { onSelectColor(color) },
                        shape = MaterialTheme.shapes.small,
                        color = fill,
                        border = BorderStroke(
                            width = if (selected) 3.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.onBackground else Color.Black.copy(alpha = 0.45f),
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 54.dp)
                            .testTag("solver_palette_${color.code}"),
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(vertical = 6.dp),
                        ) {
                            Text(
                                text = color.code.toString(),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = ink,
                            )
                            Text(
                                text = "$count/$expectedPerColor",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (countWrong) Color(0xFFB71C1C) else ink.copy(alpha = 0.85f),
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
        }

        // Quick tools: Undo, Reset, Import from Playground / Timer Scramble
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
        ) {
            OutlinedButton(
                onClick = onUndoPaint,
                enabled = uiState.paintUndoStack.isNotEmpty(),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                    .testTag("solver_undo_paint"),
            ) {
                Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(4.dp))
                Text("Undo", maxLines = 1)
            }
            OutlinedButton(
                onClick = onResetSolved,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                    .testTag("solver_reset_input"),
            ) {
                Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(4.dp))
                Text("Reset", maxLines = 1)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
        ) {
            if (playgroundAvailable) {
                OutlinedButton(
                    onClick = onLoadPlayground,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                        .testTag("solver_import_playground"),
                ) {
                    Icon(Icons.Outlined.ViewInAr, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(4.dp))
                    Text("Playground", maxLines = 1)
                }
            }
            OutlinedButton(
                onClick = onLoadScramble,
                enabled = timerScramble.isNotBlank() && (timerEvent == null || timerEvent == CubeEvent.TWO || timerEvent == CubeEvent.THREE || timerEvent == CubeEvent.THREE_OH || timerEvent == CubeEvent.THREE_BLD),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                    .testTag("solver_import_scramble"),
            ) {
                Icon(Icons.Outlined.Shuffle, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(4.dp))
                Text("Scramble", maxLines = 1)
            }
        }

        // Primary Solve CTA
        Button(
            onClick = onSolve,
            enabled = uiState.validation.isValidForSolver && uiState.status !is SolverStatus.Solving,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .testTag("solver_solve_button"),
        ) {
            Icon(Icons.Outlined.Extension, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(8.dp))
            Text(
                text = when {
                    uiState.status is SolverStatus.Solving -> "Solving..."
                    uiState.validation.isSolved -> "Already Solved"
                    uiState.validation.isValidForSolver -> "Solve ${n}×${n} Cube"
                    else -> "Fix Cube State to Solve"
                },
            )
        }
    }
}

@Composable
fun ValidationStatusCard(
    validation: DetailedValidationResult,
    modifier: Modifier = Modifier,
) {
    val isOk = validation.isValidForSolver
    HairlinePanel(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(SwiftCubeSpacing.Md),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
        ) {
            Icon(
                imageVector = if (isOk) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline,
                contentDescription = if (isOk) "Valid cube state" else "Invalid cube state",
                tint = if (isOk) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error,
                modifier = Modifier.size(20.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = validation.summary,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (isOk) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error,
                )
                validation.issues.forEach { issue ->
                    Text(
                        text = "• ${issue.category.label}: ${issue.fixHint}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

private fun faceOrientationGuide(face: CubeFace): String = when (face) {
    CubeFace.U -> "Top face (White on standard cube). Top edge touches Back (B), bottom touches Front (F), left touches Left (L), right touches Right (R)."
    CubeFace.F -> "Front face (Green on standard cube). Top edge touches Up (U), bottom touches Down (D), left touches Left (L), right touches Right (R)."
    CubeFace.R -> "Right face (Red on standard cube). Top touches Up (U), bottom touches Down (D), left touches Front (F), right touches Back (B)."
    CubeFace.L -> "Left face (Orange on standard cube). Top touches Up (U), bottom touches Down (D), left touches Back (B), right touches Front (F)."
    CubeFace.B -> "Back face (Blue on standard cube). Looking straight at Back: top touches Up (U), bottom touches Down (D), left touches Right (R), right touches Left (L)."
    CubeFace.D -> "Down face (Yellow on standard cube). Top edge touches Front (F), bottom touches Back (B), left touches Left (L), right touches Right (R)."
}
