package com.example.training

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.playground.CubeAppearanceConfig
import com.example.ui.components.HairlinePanel
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusTag
import com.example.ui.theme.MonoMetricStyle
import com.example.ui.theme.SwiftCubeSpacing

private val crossMoveTokens = listOf(
    "U", "U'", "U2",
    "D", "D'", "D2",
    "R", "R'", "R2",
    "L", "L'", "L2",
    "F", "F'", "F2",
    "B", "B'", "B2",
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CrossTrainerTab(
    uiState: TrainingUiState,
    appearance: CubeAppearanceConfig,
    viewModel: TrainingViewModel,
    modifier: Modifier = Modifier,
) {
    val cross = uiState.cross
    val optimalSize = cross.optimalMoves.size

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(SwiftCubeSpacing.Base),
        verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
    ) {
        // Difficulty tier selector + Scramble controls
        SectionHeader(
            title = "White-on-Bottom Cross Trainer",
            trailing = if (cross.isTnoodle) "TNoodle WCA" else cross.difficulty.label,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
            verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
        ) {
            TrainingDifficulty.entries.forEach { diff ->
                val selected = cross.difficulty == diff
                Surface(
                    onClick = { viewModel.selectCrossDifficulty(diff) },
                    shape = MaterialTheme.shapes.small,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                        .testTag("cross_diff_${diff.name.lowercase()}"),
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = diff.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        HairlinePanel {
            Column(
                modifier = Modifier.padding(SwiftCubeSpacing.Base),
                verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
            ) {
                Text(
                    text = "Scramble (White on Down · Green on Front)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = cross.displayScramble.ifBlank { "Generating scramble..." },
                    style = MonoMetricStyle,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                ) {
                    OutlinedButton(
                        onClick = { viewModel.generateNewCrossCase() },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                            .testTag("cross_new_scramble_button"),
                    ) {
                        Text("New Scramble")
                    }
                    OutlinedButton(
                        onClick = viewModel::retryCrossCase,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                            .testTag("cross_retry_button"),
                    ) {
                        Text("Retry Same")
                    }
                }
            }
        }

        // Live Cross KPIs
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
        ) {
            KpiStatTile(
                label = "Cross Edges",
                value = "${cross.solvedEdgesCount} / 4",
                sublabel = cross.phase.name.replace('_', ' '),
                modifier = Modifier.weight(1f),
            )
            KpiStatTile(
                label = "Moves",
                value = "${cross.userMoves.size} HTM",
                sublabel = if (optimalSize > 0) "Optimal: $optimalSize" else "Target <= ${uiState.progress.goals.crossMoveTarget}",
                modifier = Modifier.weight(1f),
            )
            KpiStatTile(
                label = "Time",
                value = TrainingViewModel.formatMs(cross.elapsedMs),
                sublabel = cross.efficiencyDelta?.let { d ->
                    if (d <= 0) "Optimal!" else "+$d vs opt"
                } ?: "Tap or turn",
                modifier = Modifier.weight(1f),
            )
        }

        // Interactive 3D / 2D cube
        TrainingCubeViewport(
            cubeState = cross.currentCubeState,
            appearance = appearance,
            cameraState = uiState.cameraState,
            interactionMode = uiState.interactionMode,
            show2DNet = uiState.show2DNet,
            allowTurnMode = cross.phase != CrossPhase.COMPLETED,
            activeAnimation = cross.activeAnimation,
            showFaceLabels = uiState.showFaceLabels,
            onToggleFaceLabels = viewModel::toggleFaceLabels,
            onCameraChanged = viewModel::updateCamera,
            onResetCamera = viewModel::resetCamera,
            onInteractionModeChange = viewModel::setInteractionMode,
            onToggle2DNet = viewModel::toggle2DNet,
            onGestureMove = viewModel::applyCrossParsedMove,
        )

        if (cross.phase == CrossPhase.INSPECT_PLAN) {
            Button(
                onClick = viewModel::startCrossExecution,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                    .testTag("cross_start_exec_button"),
            ) {
                Text("Plan Ready · Begin Execution (or Turn Any Move)")
            }
        }

        if (cross.phase == CrossPhase.COMPLETED) {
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
                            text = "Cross Complete!",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        StatusTag(
                            label = if ((cross.efficiencyDelta ?: 1) <= 0) "Optimal" else "${cross.userMoves.size} HTM",
                            active = true,
                        )
                    }
                    Text(
                        text = "Your moves: ${cross.userMoves.joinToString(" ") { it.raw }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (cross.optimalMoves.isNotEmpty()) {
                        Text(
                            text = "Optimal reference (${optimalSize} HTM): ${cross.optimalMoves.joinToString(" ") { it.raw }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        // Move pad
        TrainingMovePad(
            tokens = crossMoveTokens,
            enabled = cross.phase != CrossPhase.COMPLETED,
            canUndo = cross.userMoves.isNotEmpty(),
            onMove = viewModel::applyCrossMove,
            onUndo = viewModel::undoCrossMove,
            onReset = viewModel::retryCrossCase,
        )

        // Progressive hints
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
                        text = "Progressive Hints (${cross.hintsRevealed}/3)",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    OutlinedButton(
                        onClick = viewModel::revealNextCrossHint,
                        enabled = cross.hintsRevealed < 3,
                        modifier = Modifier
                            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                            .testTag("cross_hint_button"),
                    ) {
                        Text(if (cross.hintsRevealed == 0) "Show Hint" else "Next Hint")
                    }
                }
                if (cross.hintsRevealed >= 1) {
                    Text(
                        text = "• Hint 1: ${cross.solvedEdgesCount}/4 bottom cross edges currently match their centers. Keep relative order Green -> Red -> Blue -> Orange clockwise.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (cross.hintsRevealed >= 2) {
                    val firstOpt = cross.optimalMoves.firstOrNull()?.raw ?: "D / F / R"
                    Text(
                        text = "• Hint 2: Start by aligning edges in the U/middle layer that can drop into place together; strong opening move: $firstOpt.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (cross.hintsRevealed >= 3) {
                    val fullOpt = if (cross.optimalMoves.isNotEmpty()) {
                        cross.optimalMoves.joinToString(" ") { it.raw }
                    } else {
                        "Already at solved cross."
                    }
                    Text(
                        text = "• Hint 3 (Optimal Cross): $fullOpt",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(SwiftCubeSpacing.Sm))
    }
}
