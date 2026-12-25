package com.example.training

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material3.HorizontalDivider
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
import kotlin.math.roundToInt

@Composable
internal fun ExecutionTrainerTab(
    uiState: TrainingUiState,
    appearance: CubeAppearanceConfig,
    viewModel: TrainingViewModel,
    modifier: Modifier = Modifier,
) {
    val exec = uiState.execution
    val drill = exec.selectedDrill
    val distinctTokens = (exec.targetMoves.map { it.raw } + listOf("R", "R'", "U", "U'", "U2", "F", "F'", "M", "M'", "M2"))
        .distinct()
        .take(12)

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(SwiftCubeSpacing.Base),
        verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
    ) {
        SectionHeader(
            title = "Algorithm Execution & Rhythm",
            trailing = drill.sourceLabel,
        )

        // Algorithm selector
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
        ) {
            exec.availableDrills.forEach { item ->
                val selected = item.id == drill.id
                Surface(
                    onClick = { viewModel.selectExecutionDrill(item.id) },
                    shape = MaterialTheme.shapes.small,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                        .testTag("exec_drill_${item.id}"),
                ) {
                    Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = item.title,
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
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(drill.title, style = MaterialTheme.typography.titleMedium)
                Text(drill.targetAlgorithm, style = MonoMetricStyle)
                Text(
                    text = "Ergonomic note: ${drill.ergonomicNote}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        val activeCube = if (exec.isRoundActive) exec.roundCubeState else exec.demoCubeState
        val execGuideMove = if (!exec.isRoundActive) exec.targetMoves.getOrNull(exec.demoStepIndex) else null
        TrainingCubeViewport(
            cubeState = activeCube,
            appearance = appearance,
            cameraState = uiState.cameraState,
            interactionMode = uiState.interactionMode,
            show2DNet = uiState.show2DNet,
            allowTurnMode = exec.isRoundActive,
            activeAnimation = exec.activeAnimation,
            showFaceLabels = uiState.showFaceLabels,
            guideMove = execGuideMove,
            onToggleFaceLabels = viewModel::toggleFaceLabels,
            onCameraChanged = viewModel::updateCamera,
            onResetCamera = viewModel::resetCamera,
            onInteractionModeChange = viewModel::setInteractionMode,
            onToggle2DNet = viewModel::toggle2DNet,
            onGestureMove = viewModel::applyExecutionParsedMove,
            height = 205.dp,
        )

        if (!exec.isRoundActive) {
            DemoPlaybackControls(
                stepIndex = exec.demoStepIndex,
                totalSteps = exec.targetMoves.size,
                isPlaying = exec.isDemoPlaying,
                solutionText = drill.targetAlgorithm,
                onPlayPause = viewModel::execPlayPauseDemo,
                onStepBack = {},
                onStepForward = viewModel::execStepForwardDemo,
                onReplay = viewModel::execReplayDemo,
            )
            Button(
                onClick = viewModel::startExecutionRound,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                    .testTag("exec_start_round_button"),
            ) {
                Text("Start Timed Execution Round #${exec.rounds.size + 1}")
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
            ) {
                KpiStatTile(
                    label = "Entered",
                    value = "${exec.roundMoves.size} / ${exec.targetMoves.size}",
                    sublabel = exec.roundMoves.takeLast(4).joinToString(" ") { it.raw }.ifBlank { "Tap moves" },
                    modifier = Modifier.weight(1f),
                )
                KpiStatTile(
                    label = "Elapsed",
                    value = TrainingViewModel.formatMs(exec.roundElapsedMs),
                    sublabel = "Monotonic clock",
                    modifier = Modifier.weight(1f),
                )
            }
            TrainingMovePad(
                tokens = distinctTokens,
                enabled = true,
                canUndo = exec.roundMoves.isNotEmpty(),
                onMove = viewModel::applyExecutionMove,
                onUndo = viewModel::undoExecutionMove,
                onReset = viewModel::startExecutionRound,
            )
            OutlinedButton(
                onClick = viewModel::finishExecutionRoundManually,
                enabled = exec.roundMoves.isNotEmpty(),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                    .testTag("exec_finish_round_button"),
            ) {
                Text("Finish & Check Round")
            }
        }

        if (exec.lastRoundFeedback != null) {
            HairlinePanel {
                Text(
                    text = exec.lastRoundFeedback,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(SwiftCubeSpacing.Base),
                )
            }
        }

        // Side-by-side rounds summary
        if (exec.rounds.isNotEmpty()) {
            val bestMs = exec.rounds.minOf { it.durationMs }
            val avgMs = exec.rounds.map { it.durationMs }.average().toLong()
            val spreadMs = exec.rounds.maxOf { it.durationMs } - bestMs
            val exactCount = exec.rounds.count { it.exactNotationMatch }
            val accuracy = ((exactCount * 100f) / exec.rounds.size).roundToInt()

            SectionHeader(
                title = "Session Rounds (${exec.rounds.size})",
                trailing = "Exact $accuracy% · Best ${TrainingViewModel.formatMs(bestMs)}",
            )
            HairlinePanel {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = SwiftCubeSpacing.Base, vertical = SwiftCubeSpacing.Sm),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Mean ${TrainingViewModel.formatMs(avgMs)} · Spread ${TrainingViewModel.formatMs(spreadMs)}",
                            style = MaterialTheme.typography.labelMedium,
                        )
                        OutlinedButton(
                            onClick = viewModel::clearExecutionRounds,
                            modifier = Modifier.heightIn(min = SwiftCubeSpacing.MinTouchTarget),
                        ) {
                            Text("Clear")
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    exec.rounds.forEachIndexed { idx, r ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = SwiftCubeSpacing.Base, vertical = SwiftCubeSpacing.Sm),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Round #${r.roundNumber}", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "${r.moveCount}/${r.targetMoveCount} moves · ${if (r.exactNotationMatch) "Exact" else if (r.goalReached) "Goal Solved" else "Mismatch"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = TrainingViewModel.formatMs(r.durationMs),
                                style = MonoMetricStyle,
                            )
                        }
                        if (idx < exec.rounds.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(SwiftCubeSpacing.Sm))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun InspectionTrainerTab(
    uiState: TrainingUiState,
    appearance: CubeAppearanceConfig,
    viewModel: TrainingViewModel,
    modifier: Modifier = Modifier,
) {
    val insp = uiState.inspection

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(SwiftCubeSpacing.Base),
        verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
    ) {
        SectionHeader(
            title = "Inspection & Planning Lab",
            trailing = "Isolated from Timer DB",
        )

        // Mode & Limit selectors
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
            verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
        ) {
            InspectionDrillMode.entries.forEach { m ->
                val selected = insp.mode == m
                Surface(
                    onClick = { viewModel.setInspectionMode(m) },
                    shape = MaterialTheme.shapes.small,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                        .testTag("insp_mode_${m.name.lowercase()}"),
                ) {
                    Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = m.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
            listOf(15, 10, 8).forEach { sec ->
                val selected = insp.limitSeconds == sec
                Surface(
                    onClick = { viewModel.setInspectionLimitSeconds(sec) },
                    shape = MaterialTheme.shapes.small,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                        .testTag("insp_limit_${sec}s"),
                ) {
                    Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = "${sec}s",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        // Countdown & Status Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
        ) {
            KpiStatTile(
                label = "Inspection Left",
                value = TrainingViewModel.formatMs(insp.remainingInspectionMs),
                sublabel = when {
                    insp.timedOut -> "Expired"
                    insp.isInspecting -> "Active countdown"
                    insp.isExecuting -> "Locked in"
                    else -> "Ready"
                },
                modifier = Modifier.weight(1f),
            )
            KpiStatTile(
                label = if (insp.mode == InspectionDrillMode.CROSS_PLAN) "Execution" else "Limit",
                value = if (insp.mode == InspectionDrillMode.CROSS_PLAN) {
                    TrainingViewModel.formatMs(insp.executionElapsedMs)
                } else {
                    "${insp.limitSeconds}s"
                },
                sublabel = if (insp.mode == InspectionDrillMode.CROSS_PLAN) {
                    "${insp.userMoves.size} moves"
                } else {
                    "Zero Timer DB impact"
                },
                modifier = Modifier.weight(1f),
            )
        }

        TrainingCubeViewport(
            cubeState = insp.cubeState,
            appearance = appearance,
            cameraState = uiState.cameraState,
            interactionMode = uiState.interactionMode,
            show2DNet = uiState.show2DNet,
            allowTurnMode = insp.mode == InspectionDrillMode.CROSS_PLAN && !insp.isCompleted,
            activeAnimation = insp.activeAnimation,
            showFaceLabels = uiState.showFaceLabels,
            onToggleFaceLabels = viewModel::toggleFaceLabels,
            onCameraChanged = viewModel::updateCamera,
            onResetCamera = viewModel::resetCamera,
            onInteractionModeChange = viewModel::setInteractionMode,
            onToggle2DNet = viewModel::toggle2DNet,
            onGestureMove = viewModel::applyInspectionParsedMove,
            height = 215.dp,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
        ) {
            if (!insp.isInspecting && !insp.isExecuting && !insp.isCompleted) {
                Button(
                    onClick = viewModel::startInspectionCountdown,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                        .testTag("insp_start_countdown_button"),
                ) {
                    Text("Start ${insp.limitSeconds}s Countdown")
                }
            }
            OutlinedButton(
                onClick = { viewModel.startNewInspectionDrill(startCountdown = true) },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                    .testTag("insp_new_drill_button"),
            ) {
                Text("New Drill")
            }
        }

        if (insp.mode == InspectionDrillMode.CROSS_PLAN) {
            if (!insp.isExecuting && !insp.isCompleted) {
                HairlinePanel {
                    Column(
                        modifier = Modifier.padding(SwiftCubeSpacing.Base),
                        verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                    ) {
                        Text("Lock Opening Move Plan", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "Pick your planned first cross move before execution:",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
                            verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
                        ) {
                            listOf("R", "R'", "F", "F'", "L", "L'", "D", "D'", "U", "U'").forEach { tok ->
                                OutlinedButton(
                                    onClick = { viewModel.lockPlanAndStartCrossExecution(tok) },
                                    modifier = Modifier
                                        .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                        .testTag("insp_plan_move_$tok"),
                                ) {
                                    Text(tok, style = MonoMetricStyle)
                                }
                            }
                        }
                    }
                }
            } else if (!insp.isCompleted) {
                TrainingMovePad(
                    tokens = listOf("U", "U'", "U2", "D", "D'", "D2", "R", "R'", "R2", "L", "L'", "F", "F'", "B", "B'"),
                    enabled = true,
                    canUndo = false,
                    onMove = viewModel::applyInspectionMove,
                    onUndo = {},
                    onReset = { viewModel.startNewInspectionDrill(startCountdown = false) },
                )
            }
        } else if (!insp.isCompleted) {
            RecognitionQuizPanel(
                prompt = "Spot the OLL/PLL case before the countdown reaches 0:",
                options = insp.llOptions,
                selectedIndex = insp.selectedLlOption,
                submitted = insp.isCompleted,
                isCorrect = insp.resultSummary?.startsWith("Spotted") == true,
                explanation = insp.resultSummary.orEmpty(),
                onSelectOption = viewModel::submitInspectionRecognitionAnswer,
            )
        }

        if (insp.resultSummary != null) {
            HairlinePanel {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(SwiftCubeSpacing.Base),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = insp.resultSummary,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    StatusTag(label = if (insp.timedOut) "Timeout" else "Logged", active = !insp.timedOut)
                }
            }
        }
        Spacer(modifier = Modifier.height(SwiftCubeSpacing.Sm))
    }
}
