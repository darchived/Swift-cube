package com.example.solver

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.example.playground.CubeAppearanceConfig
import com.example.playground.StyledCubeDiagram2D
import com.example.timer.cube.CubeState
import com.example.ui.components.EmptyStateBlock
import com.example.ui.components.HairlinePanel
import com.example.ui.components.StatusTag
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.SwiftCubeSpacing

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SolverSolutionTab(
    uiState: SolverUiState,
    onSolve: () -> Unit,
    onTogglePlay: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onRestart: () -> Unit,
    onJumpToStep: (Int) -> Unit,
    onSpeedChanged: (Int) -> Unit,
    onExplanationModeChanged: (SolverExplanationMode) -> Unit,
    onSaveSolution: (String) -> Unit,
    onSendToPlayground: () -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    var showSaveDialog by remember { mutableStateOf(false) }
    var saveName by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md)) {
        // Status header card
        HairlinePanel {
            Column(
                modifier = Modifier.padding(SwiftCubeSpacing.Md),
                verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val statusLabel = when (uiState.status) {
                        is SolverStatus.Idle -> "Ready"
                        is SolverStatus.Solving -> "Solving..."
                        is SolverStatus.AlreadySolved -> "Solved"
                        is SolverStatus.SolvedVerified -> "Verified ✓"
                        is SolverStatus.Invalid -> "Invalid State"
                        is SolverStatus.Unsupported -> "Unsupported"
                        is SolverStatus.Error -> "Error"
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = when (uiState.status) {
                                is SolverStatus.SolvedVerified, is SolverStatus.AlreadySolved -> Icons.Outlined.CheckCircle
                                is SolverStatus.Invalid, is SolverStatus.Error -> Icons.Outlined.ErrorOutline
                                else -> Icons.Outlined.PlayArrow
                            },
                            contentDescription = null,
                            tint = when (uiState.status) {
                                is SolverStatus.Invalid, is SolverStatus.Error -> MaterialTheme.colorScheme.error
                                else -> MaterialTheme.colorScheme.onSurface
                            },
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    if (uiState.solutionVerified && uiState.solutionMoves.isNotEmpty()) {
                        StatusTag(label = "${uiState.solutionMoves.size} moves", active = true)
                    }
                }

                when (val s = uiState.status) {
                    is SolverStatus.SolvedVerified -> {
                        Text(
                            text = "${s.solverName} · ${s.durationMs} ms · Independently verified to solve original cube.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    is SolverStatus.AlreadySolved -> {
                        Text(
                            text = "This ${uiState.cubeSize}×${uiState.cubeSize} cube is already in a solved state (0 moves required).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    is SolverStatus.Invalid -> {
                        Text(
                            text = s.summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    is SolverStatus.Unsupported -> {
                        Text(
                            text = s.reason,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    is SolverStatus.Error -> {
                        Text(
                            text = s.reason,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    is SolverStatus.Solving -> {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    is SolverStatus.Idle -> {
                        Text(
                            text = "Tap Solve to compute and verify a real solution for the current ${uiState.cubeSize}×${uiState.cubeSize} state.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        if (uiState.solutionMoves.isEmpty()) {
            Button(
                onClick = onSolve,
                enabled = uiState.validation.isValidForSolver && uiState.status !is SolverStatus.Solving,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                    .testTag("solver_tab_solve_cta"),
            ) {
                Text(if (uiState.validation.isSolved) "Already Solved" else "Solve Current Cube")
            }
            return@Column
        }

        // Progress metrics row
        val total = uiState.solutionMoves.size
        val step = uiState.currentStepIndex
        val progress = if (total > 0) step.toFloat() / total.toFloat() else 0f

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Step $step / $total",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "Remaining: ${uiState.remainingMoves}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth(),
        )

        // Step-by-step learning explanation card
        HairlinePanel {
            Column(
                modifier = Modifier.padding(SwiftCubeSpacing.Md),
                verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (step >= total) "Solution Complete ✓" else uiState.currentExplanation?.headline ?: "Next Move",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        SolverExplanationMode.entries.forEach { mode ->
                            val selected = uiState.explanationMode == mode
                            Surface(
                                onClick = { onExplanationModeChanged(mode) },
                                shape = MaterialTheme.shapes.small,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                ),
                                modifier = Modifier
                                    .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                    .testTag("solver_mode_${mode.storageKey}"),
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 10.dp),
                                ) {
                                    Text(
                                        text = mode.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }
                }
                Text(
                    text = if (step >= total) {
                        "Every move has been executed and the cube is verified solved. Tap Restart to replay or Save to keep this solution."
                    } else {
                        uiState.currentExplanation?.textFor(uiState.explanationMode).orEmpty()
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Playback transport controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
        ) {
            OutlinedButton(
                onClick = onRestart,
                modifier = Modifier
                    .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                    .testTag("solver_restart"),
            ) {
                Icon(Icons.Outlined.RestartAlt, contentDescription = "Restart", modifier = Modifier.size(18.dp))
            }
            OutlinedButton(
                onClick = onPrev,
                enabled = step > 0,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                    .testTag("solver_prev_move"),
            ) {
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = null, modifier = Modifier.size(18.dp))
                Text("Prev")
            }
            Button(
                onClick = onTogglePlay,
                modifier = Modifier
                    .weight(1.3f)
                    .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                    .testTag("solver_play_pause"),
            ) {
                Icon(
                    imageVector = if (uiState.isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.size(4.dp))
                Text(
                    when {
                        uiState.isPlaying -> "Pause"
                        step in 1 until total -> "Resume"
                        step >= total -> "Replay"
                        else -> "Play"
                    },
                )
            }
            OutlinedButton(
                onClick = onNext,
                enabled = step < total,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                    .testTag("solver_next_move"),
            ) {
                Text("Next")
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, modifier = Modifier.size(18.dp))
            }
        }

        // Animation speed selector
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
        ) {
            Text(
                text = "Speed",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val speeds = listOf("0.5×" to 950, "1×" to 550, "2×" to 260)
            speeds.forEach { (label, ms) ->
                val selected = kotlin.math.abs(uiState.playbackSpeedMs - ms) < 120
                Surface(
                    onClick = { onSpeedChanged(ms) },
                    shape = MaterialTheme.shapes.small,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(
                        1.dp,
                        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    ),
                    modifier = Modifier
                        .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                        .testTag("solver_speed_${label.replace("×", "x")}"),
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        // Complete clickable solution notation chips
        HairlinePanel {
            Column(
                modifier = Modifier.padding(SwiftCubeSpacing.Md),
                verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Solution Notation",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    TextButton(onClick = { clipboard.setText(AnnotatedString(uiState.solutionNotation)) }) {
                        Text("Copy")
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    uiState.solutionMoves.forEachIndexed { idx, move ->
                        val isNext = idx == step
                        val isDone = idx < step
                        Surface(
                            onClick = { onJumpToStep(idx + 1) },
                            shape = MaterialTheme.shapes.small,
                            color = when {
                                isNext -> MaterialTheme.colorScheme.primary
                                isDone -> MaterialTheme.colorScheme.surfaceContainerHigh
                                else -> MaterialTheme.colorScheme.surfaceContainerLow
                            },
                            border = BorderStroke(
                                1.dp,
                                if (isNext) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                            ),
                            modifier = Modifier
                                .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                .testTag("solver_move_chip_$idx"),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 10.dp),
                            ) {
                                Text(
                                    text = move.canonicalToken,
                                    style = MonoCodeStyle,
                                    color = if (isNext) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Save & Playground actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
        ) {
            OutlinedButton(
                onClick = {
                    saveName = "${uiState.cubeSize}×${uiState.cubeSize} · ${uiState.solutionMoves.size} moves"
                    showSaveDialog = true
                },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                    .testTag("solver_save_solution"),
            ) {
                Icon(Icons.Outlined.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(4.dp))
                Text("Save")
            }
            OutlinedButton(
                onClick = onSendToPlayground,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                    .testTag("solver_send_to_playground"),
            ) {
                Text("Open Playground")
            }
        }
    }

    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text("Save Verified Solution") },
            text = {
                OutlinedTextField(
                    value = saveName,
                    onValueChange = { saveName = it },
                    label = { Text("Solution name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("solver_save_name_input"),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onSaveSolution(saveName)
                        showSaveDialog = false
                    },
                    modifier = Modifier.testTag("solver_save_confirm"),
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
fun SolverHistoryTab(
    uiState: SolverUiState,
    appearance: CubeAppearanceConfig,
    onReopen: (SavedSolution) -> Unit,
    onReplay: (SavedSolution) -> Unit,
    onRename: (String, String) -> Unit,
    onDelete: (String) -> Unit,
) {
    var renamingItem by remember { mutableStateOf<SavedSolution?>(null) }
    var renameText by remember { mutableStateOf("") }
    var previewItem by remember { mutableStateOf<SavedSolution?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md)) {
        if (uiState.savedSolutions.isEmpty()) {
            HairlinePanel {
                EmptyStateBlock(
                    icon = Icons.Outlined.History,
                    title = "No saved solutions yet",
                    body = "Solve a 2×2 or 3×3 cube and tap Save to store verified solutions with their original cube state locally on this device.",
                )
            }
            return@Column
        }

        uiState.savedSolutions.forEach { entry ->
            HairlinePanel {
                Column(
                    modifier = Modifier.padding(SwiftCubeSpacing.Md),
                    verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = entry.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "${entry.cubeSize}×${entry.cubeSize} · ${entry.moveCount} moves · ${entry.solverName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (entry.verified) {
                            StatusTag(label = "Verified", active = true)
                        }
                    }

                    Text(
                        text = entry.solutionNotation.ifBlank { "(Already solved — 0 moves)" },
                        style = MonoCodeStyle,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(
                                onClick = { onReopen(entry) },
                                modifier = Modifier.testTag("saved_solution_open_${entry.id}"),
                            ) { Text("Open") }
                            TextButton(
                                onClick = { onReplay(entry) },
                                modifier = Modifier.testTag("saved_solution_replay_${entry.id}"),
                            ) {
                                Icon(Icons.Outlined.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.size(4.dp))
                                Text("Replay")
                            }
                            TextButton(
                                onClick = { previewItem = entry },
                                modifier = Modifier.testTag("saved_solution_state_${entry.id}"),
                            ) { Text("State") }
                        }
                        Row {
                            IconButton(
                                onClick = {
                                    renamingItem = entry
                                    renameText = entry.name
                                },
                                modifier = Modifier.testTag("saved_solution_rename_${entry.id}"),
                            ) {
                                Icon(Icons.Outlined.Edit, contentDescription = "Rename solution", modifier = Modifier.size(18.dp))
                            }
                            IconButton(
                                onClick = { onDelete(entry.id) },
                                modifier = Modifier.testTag("saved_solution_delete_${entry.id}"),
                            ) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete solution", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    renamingItem?.let { target ->
        AlertDialog(
            onDismissRequest = { renamingItem = null },
            title = { Text("Rename Solution") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onRename(target.id, renameText)
                    renamingItem = null
                }) { Text("Rename") }
            },
            dismissButton = {
                TextButton(onClick = { renamingItem = null }) { Text("Cancel") }
            },
        )
    }

    previewItem?.let { target ->
        val restored = remember(target.originalStateJson) { CubeState.deserialize(target.originalStateJson) }
        AlertDialog(
            onDismissRequest = { previewItem = null },
            title = { Text("Original State · ${target.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                    if (restored != null) {
                        Box(modifier = Modifier.fillMaxWidth().height(190.dp)) {
                            StyledCubeDiagram2D(cubeState = restored, appearance = appearance)
                        }
                    } else {
                        Text("Original cube state could not be decoded.", style = MaterialTheme.typography.bodySmall)
                    }
                    Text(
                        text = target.solutionNotation.ifBlank { "Already solved" },
                        style = MonoCodeStyle,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { previewItem = null }) { Text("Close") }
            },
        )
    }
}
