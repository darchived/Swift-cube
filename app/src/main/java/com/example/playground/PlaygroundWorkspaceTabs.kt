package com.example.playground

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FastForward
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.UploadFile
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.timer.cube.MoveParseResult
import com.example.timer.model.CubeEvent
import com.example.ui.components.HairlinePanel
import com.example.ui.components.SectionHeader
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.SwiftCubeSpacing

@Composable
internal fun MovesWorkspaceTab(
    uiState: PlaygroundUiState,
    onMoveToken: (String) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onReset: () -> Unit,
) {
    var suffix by remember { mutableStateOf("") } // "", "'", "2"

    Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md)) {
        // Status & quick edit bar
        HairlinePanel {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = SwiftCubeSpacing.Sm, vertical = SwiftCubeSpacing.Xs),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f).padding(start = 4.dp),
                ) {
                    Icon(
                        imageVector = if (uiState.isStateValid) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline,
                        contentDescription = null,
                        tint = if (uiState.isStateValid) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = when {
                            !uiState.isStateValid -> uiState.validationIssue ?: "Invalid state"
                            uiState.isSolved -> "${uiState.cubeSize}×${uiState.cubeSize} · Solved"
                            uiState.lastAppliedMove != null -> "Last: ${uiState.lastAppliedMove!!.raw}"
                            else -> "${uiState.cubeSize}×${uiState.cubeSize} · Unsolved"
                        },
                        style = MonoCodeStyle,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row {
                    IconButton(
                        onClick = onUndo,
                        enabled = uiState.canUndo,
                        modifier = Modifier.testTag("playground_undo_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Undo,
                            contentDescription = "Undo move",
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(
                        onClick = onRedo,
                        enabled = uiState.canRedo,
                        modifier = Modifier.testTag("playground_redo_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Redo,
                            contentDescription = "Redo move",
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(
                        onClick = onReset,
                        modifier = Modifier.testTag("playground_reset_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.RestartAlt,
                            contentDescription = "Reset cube to solved",
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }

        // Direction modifier row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
        ) {
            listOf("" to "CW (90°)", "'" to "CCW (')", "2" to "Double (2)").forEach { (mod, label) ->
                val selected = suffix == mod
                Surface(
                    onClick = { suffix = mod },
                    shape = MaterialTheme.shapes.small,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(
                        1.dp,
                        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                        .testTag("move_modifier_${mod.ifEmpty { "cw" }}"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        // Outer face turns
        SectionHeader(title = "Face turns")
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
        ) {
            listOf("U", "D", "R", "L", "F", "B").forEach { face ->
                val token = "$face$suffix"
                MoveKeyButton(
                    label = token,
                    onClick = { onMoveToken(token) },
                    modifier = Modifier.weight(1f),
                    testTag = "move_key_$face",
                )
            }
        }

        // Wide turns (for 3x3+)
        if (uiState.cubeSize >= 3) {
            SectionHeader(title = "Wide & slice turns")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
            ) {
                listOf("Uw", "Rw", "Fw", "M", "E", "S").forEach { base ->
                    val token = "$base$suffix"
                    MoveKeyButton(
                        label = token,
                        onClick = { onMoveToken(token) },
                        modifier = Modifier.weight(1f),
                        testTag = "move_key_$base",
                    )
                }
            }
        }

        if (uiState.cubeSize >= 5) {
            SectionHeader(title = "Deep wide turns (3 layers)")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
            ) {
                listOf("3Uw", "3Rw", "3Fw", "3Lw", "3Dw", "3Bw").forEach { base ->
                    val token = "$base$suffix"
                    MoveKeyButton(
                        label = token,
                        onClick = { onMoveToken(token) },
                        modifier = Modifier.weight(1f),
                        testTag = "move_key_$base",
                    )
                }
            }
        }

        // Whole-cube rotations
        SectionHeader(title = "Whole-cube rotations")
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
        ) {
            listOf("x", "y", "z").forEach { rot ->
                val token = "$rot$suffix"
                MoveKeyButton(
                    label = token,
                    onClick = { onMoveToken(token) },
                    modifier = Modifier.weight(1f),
                    testTag = "move_key_$rot",
                )
            }
        }

        Text(
            text = "Tip: Switch between Orbit and Turn above the cube to rotate the camera safely without triggering accidental face turns.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun MoveKeyButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String,
) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
            .testTag(testTag),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
            Text(
                text = label,
                style = MonoCodeStyle.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
        }
    }
}

@Composable
internal fun ScrambleWorkspaceTab(
    uiState: PlaygroundUiState,
    timerEvent: CubeEvent?,
    timerScramble: String,
    onLoadTimerScramble: (CubeEvent, String) -> Unit,
    onApplyAll: () -> Unit,
    onTogglePlay: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onRestart: () -> Unit,
    onSpeedChanged: (Int) -> Unit,
    onResetCube: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md)) {
        // Real Timer Scramble loader
        HairlinePanel {
            Column(
                modifier = Modifier.padding(SwiftCubeSpacing.Base),
                verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
            ) {
                SectionHeader(
                    title = "Active timer scramble",
                    trailing = timerEvent?.shortLabel ?: "None",
                )
                if (timerEvent != null && timerScramble.isNotBlank()) {
                    Text(
                        text = timerScramble,
                        style = MonoCodeStyle,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Button(
                        onClick = { onLoadTimerScramble(timerEvent, timerScramble) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                            .testTag("playground_load_timer_scramble"),
                    ) {
                        Text("Load Timer Scramble")
                    }
                } else {
                    Text(
                        text = "No active scramble loaded from the Timer yet. Open the Timer tab to generate an authentic TNoodle scramble.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        if (uiState.scrambleNotice != null) {
            HairlinePanel {
                Text(
                    text = uiState.scrambleNotice,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(SwiftCubeSpacing.Base)
                        .testTag("playground_scramble_notice"),
                )
            }
        }

        if (uiState.scrambleMoves.isNotEmpty()) {
            val total = uiState.scrambleMoves.size
            val progress = (uiState.scrambleStepIndex.toFloat() / total.coerceAtLeast(1)).coerceIn(0f, 1f)

            HairlinePanel {
                Column(
                    modifier = Modifier.padding(SwiftCubeSpacing.Base),
                    verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${uiState.loadedScrambleEventLabel} · ${uiState.scrambleStepIndex}/$total",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = uiState.currentScrambleMove?.raw?.let { "Next: $it" } ?: "Complete",
                            style = MonoCodeStyle.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }

                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth(),
                    )

                    // Highlighted move chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        uiState.scrambleMoves.forEachIndexed { idx, move ->
                            val isDone = idx < uiState.scrambleStepIndex
                            val isCurrent = idx == uiState.scrambleStepIndex
                            Box(
                                modifier = Modifier
                                    .background(
                                        color = when {
                                            isCurrent -> MaterialTheme.colorScheme.primary
                                            isDone -> MaterialTheme.colorScheme.surfaceContainerHighest
                                            else -> MaterialTheme.colorScheme.surfaceContainerLow
                                        },
                                        shape = MaterialTheme.shapes.extraSmall,
                                    )
                                    .border(
                                        1.dp,
                                        MaterialTheme.colorScheme.outlineVariant,
                                        shape = MaterialTheme.shapes.extraSmall,
                                    )
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                            ) {
                                Text(
                                    text = move.raw,
                                    style = MonoCodeStyle,
                                    color = if (isCurrent) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }

                    // Playback transport controls
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = onRestart,
                            modifier = Modifier.testTag("scramble_restart_button"),
                        ) {
                            Icon(Icons.Outlined.Replay, contentDescription = "Restart scramble")
                        }
                        IconButton(
                            onClick = onPrev,
                            enabled = uiState.scrambleStepIndex > 0,
                            modifier = Modifier.testTag("scramble_prev_button"),
                        ) {
                            Icon(Icons.Outlined.SkipPrevious, contentDescription = "Previous move")
                        }
                        Button(
                            onClick = onTogglePlay,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                .testTag("scramble_play_pause_button"),
                        ) {
                            Icon(
                                imageVector = if (uiState.isPlayingScramble) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                when {
                                    uiState.isPlayingScramble -> "Pause"
                                    uiState.scrambleStepIndex > 0 && uiState.scrambleStepIndex < total -> "Resume"
                                    else -> "Play"
                                },
                            )
                        }
                        IconButton(
                            onClick = onNext,
                            enabled = uiState.scrambleStepIndex < total,
                            modifier = Modifier.testTag("scramble_next_button"),
                        ) {
                            Icon(Icons.Outlined.SkipNext, contentDescription = "Next move")
                        }
                        IconButton(
                            onClick = onApplyAll,
                            modifier = Modifier.testTag("scramble_apply_all_button"),
                        ) {
                            Icon(Icons.Outlined.FastForward, contentDescription = "Apply full scramble")
                        }
                    }

                    // Speed selector
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Speed",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        listOf(680 to "0.5×", 380 to "1×", 200 to "2×").forEach { (ms, label) ->
                            val selected = uiState.playbackSpeedMs == ms
                            Surface(
                                onClick = { onSpeedChanged(ms) },
                                shape = MaterialTheme.shapes.small,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                    .testTag("playback_speed_$label"),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = onResetCube,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = SwiftCubeSpacing.MinTouchTarget),
                    ) {
                        Text("Reset Cube to Solved")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AlgorithmsWorkspaceTab(
    uiState: PlaygroundUiState,
    onInputChanged: (String) -> Unit,
    onExecuteAll: () -> Unit,
    onTogglePlay: () -> Unit,
    onStepPrev: () -> Unit,
    onStepNext: () -> Unit,
    onReverse: () -> Unit,
    onSave: (String, String) -> Unit,
    onRename: (String, String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onDelete: (String) -> Unit,
    onLoadSaved: (SavedAlgorithm) -> Unit,
    onReplaySaved: (SavedAlgorithm) -> Unit,
) {
    var showSaveDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<SavedAlgorithm?>(null) }
    var deleteTarget by remember { mutableStateOf<SavedAlgorithm?>(null) }
    var showExplanations by remember { mutableStateOf(false) }

    val parse = uiState.algorithmParseResult
    val isValid = parse is MoveParseResult.Valid
    val hasMoves = uiState.algorithmMoves.isNotEmpty()

    Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md)) {
        HairlinePanel {
            Column(
                modifier = Modifier.padding(SwiftCubeSpacing.Base),
                verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
            ) {
                SectionHeader(
                    title = "Notation workspace",
                    trailing = if (hasMoves) "${uiState.algorithmMoves.size} moves" else "${uiState.cubeSize}×${uiState.cubeSize}",
                )
                OutlinedTextField(
                    value = uiState.algorithmInput,
                    onValueChange = onInputChanged,
                    placeholder = { Text("Example: R U R' U' F' U' F") },
                    isError = !isValid,
                    minLines = 2,
                    maxLines = 4,
                    textStyle = MonoCodeStyle,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("algorithm_input_field"),
                )
                if (parse is MoveParseResult.Invalid) {
                    Text(
                        text = parse.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("algorithm_validation_error"),
                    )
                }

                // Transport buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = onStepPrev,
                        enabled = uiState.algorithmStepIndex > 0,
                        modifier = Modifier.testTag("algorithm_prev_button"),
                    ) {
                        Icon(Icons.Outlined.SkipPrevious, contentDescription = "Previous algorithm move")
                    }
                    Button(
                        onClick = onTogglePlay,
                        enabled = isValid && hasMoves,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                            .testTag("algorithm_play_pause_button"),
                    ) {
                        Icon(
                            imageVector = if (uiState.isPlayingAlgorithm) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (uiState.isPlayingAlgorithm) "Pause" else "Play")
                    }
                    IconButton(
                        onClick = onStepNext,
                        enabled = isValid && uiState.algorithmStepIndex < uiState.algorithmMoves.size,
                        modifier = Modifier.testTag("algorithm_next_button"),
                    ) {
                        Icon(Icons.Outlined.SkipNext, contentDescription = "Next algorithm move")
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                    verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                ) {
                    OutlinedButton(
                        onClick = onExecuteAll,
                        enabled = isValid && hasMoves,
                        modifier = Modifier
                            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                            .testTag("algorithm_execute_button"),
                    ) {
                        Text("Run All")
                    }
                    OutlinedButton(
                        onClick = onReverse,
                        enabled = isValid && hasMoves,
                        modifier = Modifier
                            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                            .testTag("algorithm_reverse_button"),
                    ) {
                        Icon(Icons.Outlined.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Reverse")
                    }
                    OutlinedButton(
                        onClick = { showSaveDialog = true },
                        enabled = isValid && hasMoves,
                        modifier = Modifier
                            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                            .testTag("algorithm_save_button"),
                    ) {
                        Icon(Icons.Outlined.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Save")
                    }
                    if (hasMoves) {
                        TextButton(
                            onClick = { showExplanations = !showExplanations },
                            modifier = Modifier.heightIn(min = SwiftCubeSpacing.MinTouchTarget),
                        ) {
                            Text(if (showExplanations) "Hide Guide" else "Explain Moves")
                        }
                    }
                }

                if (showExplanations && hasMoves) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        uiState.algorithmMoves.forEachIndexed { idx, move ->
                            Text(
                                text = "${idx + 1}. ${move.explain()}",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (idx == uiState.algorithmStepIndex) {
                                    MaterialTheme.colorScheme.onBackground
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                    }
                }
            }
        }

        // Saved algorithms (sorted favorites first)
        SectionHeader(
            title = "Saved algorithms",
            trailing = "${uiState.savedAlgorithms.size}",
        )
        val sorted = remember(uiState.savedAlgorithms) {
            uiState.savedAlgorithms.sortedWith(
                compareByDescending<SavedAlgorithm> { it.isFavorite }
                    .thenByDescending { it.updatedAtMs },
            )
        }
        HairlinePanel {
            if (sorted.isEmpty()) {
                Text(
                    text = "No saved algorithms yet. Enter valid notation above and tap Save.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(SwiftCubeSpacing.Base),
                )
            } else {
                sorted.forEachIndexed { idx, algo ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onLoadSaved(algo) }
                            .padding(horizontal = SwiftCubeSpacing.Base, vertical = SwiftCubeSpacing.Sm),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${algo.name} · ${algo.cubeSize}×${algo.cubeSize}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = algo.notation,
                                    style = MonoCodeStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(onClick = { onToggleFavorite(algo.id) }) {
                                Icon(
                                    imageVector = if (algo.isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                    contentDescription = if (algo.isFavorite) "Remove favorite" else "Favorite algorithm",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(onClick = { onReplaySaved(algo) }) {
                                Text("Replay")
                            }
                            TextButton(onClick = { renameTarget = algo }) {
                                Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Rename")
                            }
                            TextButton(onClick = { deleteTarget = algo }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Delete")
                            }
                        }
                    }
                    if (idx < sorted.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
        }
    }

    if (showSaveDialog) {
        var name by remember { mutableStateOf("") }
        var notes by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text("Save Algorithm") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("save_algo_name_input"),
                    )
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Notes (optional)") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSave(name, notes)
                        showSaveDialog = false
                    },
                    modifier = Modifier.testTag("save_algo_confirm_button"),
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) { Text("Cancel") }
            },
        )
    }

    renameTarget?.let { target ->
        var newName by remember(target.id) { mutableStateOf(target.name) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename Algorithm") },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("New name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(onClick = {
                    onRename(target.id, newName)
                    renameTarget = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("Cancel") }
            },
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete Algorithm?") },
            text = { Text("Remove '${target.name}' from saved algorithms?") },
            confirmButton = {
                Button(onClick = {
                    onDelete(target.id)
                    deleteTarget = null
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Cancel") }
            },
        )
    }
}

@Composable
internal fun HistoryWorkspaceTab(
    uiState: PlaygroundUiState,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onJumpTo: (Int) -> Unit,
    onReplayFromStart: () -> Unit,
    onReset: () -> Unit,
    onExportState: () -> Unit,
    onRestoreState: (String) -> Boolean,
) {
    val clipboard = LocalClipboardManager.current
    var showRestoreDialog by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md)) {
        HairlinePanel {
            Column(
                modifier = Modifier.padding(SwiftCubeSpacing.Base),
                verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
            ) {
                SectionHeader(
                    title = "Move history",
                    trailing = "${uiState.historyCursor}/${uiState.historyMoves.size}",
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                ) {
                    OutlinedButton(
                        onClick = onUndo,
                        enabled = uiState.canUndo,
                        modifier = Modifier.weight(1f).heightIn(min = SwiftCubeSpacing.MinTouchTarget),
                    ) {
                        Text("Undo")
                    }
                    OutlinedButton(
                        onClick = onRedo,
                        enabled = uiState.canRedo,
                        modifier = Modifier.weight(1f).heightIn(min = SwiftCubeSpacing.MinTouchTarget),
                    ) {
                        Text("Redo")
                    }
                    OutlinedButton(
                        onClick = onReplayFromStart,
                        enabled = uiState.historyCursor > 0,
                        modifier = Modifier.weight(1f).heightIn(min = SwiftCubeSpacing.MinTouchTarget),
                    ) {
                        Text("Replay")
                    }
                }

                val notation = uiState.historyMoves.take(uiState.historyCursor).joinToString(" ") { it.raw }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                ) {
                    OutlinedButton(
                        onClick = {
                            if (notation.isNotBlank()) clipboard.setText(AnnotatedString(notation))
                        },
                        enabled = notation.isNotBlank(),
                        modifier = Modifier.weight(1f).heightIn(min = SwiftCubeSpacing.MinTouchTarget),
                    ) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Copy Moves")
                    }
                    OutlinedButton(
                        onClick = onReset,
                        modifier = Modifier.weight(1f).heightIn(min = SwiftCubeSpacing.MinTouchTarget),
                    ) {
                        Text("Reset")
                    }
                }
            }
        }

        // Clickable timeline to return to any prior exact state
        HairlinePanel {
            if (uiState.historyMoves.isEmpty()) {
                Text(
                    text = "No moves recorded yet. Make moves or load a scramble to track history.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(SwiftCubeSpacing.Base),
                )
            } else {
                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                    HistoryRow(
                        indexLabel = "0",
                        title = "Starting state",
                        selected = uiState.historyCursor == 0,
                        isFuture = false,
                        onClick = { onJumpTo(0) },
                    )
                    uiState.historyMoves.forEachIndexed { idx, move ->
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        val cursorIndex = idx + 1
                        HistoryRow(
                            indexLabel = cursorIndex.toString(),
                            title = move.raw,
                            selected = uiState.historyCursor == cursorIndex,
                            isFuture = cursorIndex > uiState.historyCursor,
                            onClick = { onJumpTo(cursorIndex) },
                        )
                    }
                }
            }
        }

        // State serialization / restoration
        HairlinePanel {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(SwiftCubeSpacing.Base),
                horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
            ) {
                OutlinedButton(
                    onClick = onExportState,
                    modifier = Modifier.weight(1f).heightIn(min = SwiftCubeSpacing.MinTouchTarget),
                ) {
                    Text("Export State")
                }
                OutlinedButton(
                    onClick = { showRestoreDialog = true },
                    modifier = Modifier.weight(1f).heightIn(min = SwiftCubeSpacing.MinTouchTarget),
                ) {
                    Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Restore State")
                }
            }
        }
    }

    if (showRestoreDialog) {
        var json by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showRestoreDialog = false },
            title = { Text("Restore Cube State JSON") },
            text = {
                OutlinedTextField(
                    value = json,
                    onValueChange = { json = it },
                    placeholder = { Text("Paste swift_cube_state_v1 JSON") },
                    minLines = 4,
                    maxLines = 8,
                    textStyle = MonoCodeStyle,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (onRestoreState(json)) showRestoreDialog = false
                }) { Text("Restore") }
            },
            dismissButton = {
                TextButton(onClick = { showRestoreDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun HistoryRow(
    indexLabel: String,
    title: String,
    selected: Boolean,
    isFuture: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .background(
                if (selected) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.surfaceContainerLow,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = SwiftCubeSpacing.Base),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
    ) {
        Text(
            text = indexLabel.padStart(2, ' '),
            style = MonoCodeStyle,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = title,
            style = MonoCodeStyle.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal),
            color = if (isFuture) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            Text(
                text = "CURRENT",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        } else if (isFuture) {
            Text(
                text = "REDO",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
