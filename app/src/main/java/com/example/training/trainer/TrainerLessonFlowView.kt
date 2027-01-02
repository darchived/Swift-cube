package com.example.training.trainer

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.playground.CameraState
import com.example.playground.CubeAppearanceConfig
import com.example.playground.CubeInteractionMode
import com.example.timer.cube.ParsedCubeMove
import com.example.training.TrainingMovePad
import com.example.ui.components.HairlinePanel
import com.example.ui.components.StatusTag
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.SwiftCubeSpacing

@Composable
fun TrainerLessonFlowView(
    lesson: TrainerLessonSpec,
    workspace: TrainerWorkspaceUiState,
    appearance: CubeAppearanceConfig,
    cameraState: CameraState,
    interactionMode: CubeInteractionMode,
    showFaceLabels: Boolean,
    onBack: () -> Unit,
    onSelectStage: (TrainerLessonStage) -> Unit,
    onSelectVisualMode: (TrainerCubeVisualMode) -> Unit,
    onCameraChanged: (CameraState) -> Unit,
    onResetCamera: () -> Unit,
    onToggleFaceLabels: () -> Unit,
    onInteractionModeChange: (CubeInteractionMode) -> Unit,
    onToggleFavorite: (String) -> Unit,
    // Stepper controls (Stage 3)
    onStepperReplay: () -> Unit,
    onStepperReverse: () -> Unit,
    onStepperPlayPause: () -> Unit,
    onStepperForward: () -> Unit,
    onStepperJumpTo: (Int) -> Unit,
    // Practice controls (Stage 4)
    onPracticeMove: (String) -> Unit,
    onPracticeGestureMove: (ParsedCubeMove) -> Unit,
    onPracticeUndo: () -> Unit,
    onPracticeReset: () -> Unit,
    // OLL -> PLL Continuation
    onStartPllContinuation: (Boolean) -> Unit,
    onExitPllContinuation: () -> Unit,
    onSetPllContPracticeMode: (Boolean) -> Unit,
    onPllContReplay: () -> Unit,
    onPllContReverse: () -> Unit,
    onPllContPlayPause: () -> Unit,
    onPllContForward: () -> Unit,
    onPllContJumpTo: (Int) -> Unit,
    onPllContMove: (String) -> Unit,
    onPllContGestureMove: (ParsedCubeMove) -> Unit,
    onPllContUndo: () -> Unit,
    onPllContReset: () -> Unit,
    // Quiz gating (Stage 5)
    onSubmitQuizOption: (Int) -> Unit,
    onRetryQuiz: () -> Unit,
    // Completion navigation (Stage 6 & Header)
    onPreviousLesson: () -> Unit,
    onNextLesson: () -> Unit,
    onDoneTrack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isCompleted = workspace.progress.isLessonCompleted(lesson)
    val trackIndex = workspace.activeTrackLessons.indexOfFirst { it.id == lesson.id }
    val trackSize = workspace.activeTrackLessons.size.coerceAtLeast(1)
    val hasPrevInTrack = trackIndex > 0
    val hasNextInTrack = trackIndex >= 0 && trackIndex < workspace.activeTrackLessons.lastIndex
    val counterText = if (trackIndex >= 0) "${trackIndex + 1} of $trackSize" else "1 of 1"
    val pllCont = workspace.pllContinuation
    val isTryMode = if (pllCont != null) {
        pllCont.isPracticeMode
    } else {
        workspace.stage == TrainerLessonStage.STAGE_4_PRACTICE
    }

    val displayCube = when {
        pllCont != null -> if (pllCont.isPracticeMode) pllCont.practiceCubeState else pllCont.stepperCubeState
        isTryMode -> workspace.practiceCubeState
        else -> workspace.stepperCubeState
    }
    val guideMove = when {
        pllCont != null && !pllCont.isPracticeMode -> pllCont.stepperMoves.getOrNull(pllCont.stepperIndex)
        pllCont == null && workspace.stage == TrainerLessonStage.STAGE_3_STEPPER -> workspace.stepperMoves.getOrNull(workspace.stepperIndex)
        else -> null
    }
    val activeDiagramMode = if (pllCont != null) LastLayerDiagramMode.PLL_ARROWS else lesson.lastLayerDiagramMode

    val evalStatus = if (pllCont == null && isTryMode) {
        TrainerCatalog.evaluateLessonGoal(workspace.practiceCubeState, lesson)
    } else null

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("trainer_lesson_flow"),
        verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
    ) {
        // Header bar
        HairlinePanel {
            Column(
                modifier = Modifier.padding(SwiftCubeSpacing.Sm),
                verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = if (pllCont != null) onExitPllContinuation else onBack,
                        modifier = Modifier.testTag("trainer_lesson_back"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = if (pllCont != null) "Back to OLL lesson" else "Back to list",
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (pllCont != null) "Matching PLL · ${pllCont.match.pllCase.name}" else lesson.title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = counterText,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.testTag("trainer_lesson_counter"),
                            )
                            Text(
                                text = "· ${lesson.groupLabel} · ${lesson.difficulty}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (lesson.area == TrainerArea.ALGORITHMS && pllCont == null) {
                        val isFav = lesson.id in workspace.progress.favoriteAlgCaseIds
                        IconButton(
                            onClick = { onToggleFavorite(lesson.id) },
                            modifier = Modifier.testTag("trainer_lesson_favorite"),
                        ) {
                            Icon(
                                imageVector = if (isFav) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                                contentDescription = "Toggle favorite",
                                tint = if (isFav) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    StatusTag(
                        label = if (pllCont != null) {
                            if (pllCont.practiceSolved) "Cube Solved" else "PLL Step"
                        } else {
                            if (isCompleted) "Mastered" else "In Progress"
                        },
                        active = if (pllCont != null) pllCont.practiceSolved else isCompleted,
                        modifier = Modifier.testTag("trainer_lesson_mastery_badge"),
                    )
                }

                // 6-Stage Pedagogical Stepper Pills (hidden during active PLL continuation sub-view)
                if (pllCont == null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
                    ) {
                        TrainerLessonStage.entries.forEach { st ->
                            val unlocked = st != TrainerLessonStage.STAGE_6_SUMMARY || isCompleted || workspace.quizPassed
                            val selected = st == workspace.stage
                            Surface(
                                onClick = { if (unlocked) onSelectStage(st) },
                                enabled = unlocked,
                                shape = MaterialTheme.shapes.small,
                                color = when {
                                    selected -> MaterialTheme.colorScheme.primary
                                    !unlocked -> MaterialTheme.colorScheme.surface.copy(alpha = 0.45f)
                                    else -> MaterialTheme.colorScheme.surface
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                ),
                                modifier = Modifier
                                    .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                    .testTag("trainer_stage_tab_${st.index}"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    if (!unlocked) {
                                        Icon(
                                            imageVector = Icons.Outlined.Lock,
                                            contentDescription = "Locked until Knowledge Check passed",
                                            modifier = Modifier.size(14.dp),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Text(
                                        text = st.shortLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = when {
                                            selected -> MaterialTheme.colorScheme.onPrimary
                                            !unlocked -> MaterialTheme.colorScheme.onSurfaceVariant
                                            else -> MaterialTheme.colorScheme.onSurface
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Responsive Cube Viewport + Active Stage Panel
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val sideBySide = maxWidth >= 680.dp

            val viewportBlock: @Composable (Modifier) -> Unit = { m ->
                TrainerCubeViewport(
                    cubeState = displayCube,
                    appearance = appearance,
                    cameraState = cameraState,
                    visualMode = workspace.visualMode,
                    onSelectVisualMode = onSelectVisualMode,
                    onCameraChanged = onCameraChanged,
                    onResetCamera = onResetCamera,
                    interactionMode = interactionMode,
                    allowTurnMode = isTryMode,
                    onInteractionModeChange = onInteractionModeChange,
                    onGestureMove = if (pllCont != null) onPllContGestureMove else onPracticeGestureMove,
                    activeAnimation = workspace.activeAnimation,
                    highlightedFace = if (pllCont != null) null else lesson.highlightedFace,
                    showFaceLabels = showFaceLabels,
                    onToggleFaceLabels = onToggleFaceLabels,
                    guideMove = guideMove,
                    unrelatedPiecesMode = if (pllCont != null) com.example.playground.UnrelatedPiecesMode.NORMAL else lesson.unrelatedPiecesMode,
                    focusKind = if (pllCont != null) com.example.playground.CubeFocusKind.NONE else lesson.focusKind,
                    lastLayerDiagramMode = activeDiagramMode,
                    stepperMoves = when {
                        pllCont != null && !pllCont.isPracticeMode -> pllCont.stepperMoves
                        pllCont == null && !isTryMode -> workspace.stepperMoves
                        else -> emptyList()
                    },
                    stepIndex = if (pllCont != null) pllCont.stepperIndex else workspace.stepperIndex,
                    isPlaying = if (pllCont != null) pllCont.isStepperPlaying else workspace.isStepperPlaying,
                    onReplay = if (pllCont != null) onPllContReplay else onStepperReplay,
                    onReverse = if (pllCont != null) onPllContReverse else onStepperReverse,
                    onPlayPause = if (pllCont != null) onPllContPlayPause else onStepperPlayPause,
                    onForward = if (pllCont != null) onPllContForward else onStepperForward,
                    onJumpToStep = if (pllCont != null) onPllContJumpTo else onStepperJumpTo,
                    modifier = m,
                )
            }

            val stageCardBlock: @Composable (Modifier) -> Unit = { m ->
                HairlinePanel(modifier = m) {
                    Column(
                        modifier = Modifier.padding(SwiftCubeSpacing.Base),
                        verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
                    ) {
                        if (pllCont != null) {
                            PllContinuationPanel(
                                cont = pllCont,
                                onSetPracticeMode = onSetPllContPracticeMode,
                                onMove = onPllContMove,
                                onUndo = onPllContUndo,
                                onReset = onPllContReset,
                                onBackToOll = onExitPllContinuation,
                            )
                        } else {
                            Text(
                                text = workspace.stage.title,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary,
                            )

                            when (workspace.stage) {
                                TrainerLessonStage.STAGE_1_GOAL -> {
                                    Text(
                                        text = lesson.goalSummary,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(
                                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                                MaterialTheme.shapes.small,
                                            )
                                            .padding(SwiftCubeSpacing.Md),
                                    ) {
                                        Text(
                                            text = "Why it matters: ${lesson.whyItMatters}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        )
                                    }
                                    StageContinueRow(
                                        primaryLabel = "Next: Spot Visual Cues",
                                        onPrimary = { onSelectStage(TrainerLessonStage.STAGE_2_CUES) },
                                    )
                                }

                                TrainerLessonStage.STAGE_2_CUES -> {
                                    Text(
                                        text = lesson.recognitionCue,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "Pro Tip / Fingertrick: ${lesson.ergonomicNote}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = "Try toggling 2D / 3D above to inspect top stickers and permutation arrows cleanly.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    StageContinueRow(
                                        backLabel = "Back",
                                        onBack = { onSelectStage(TrainerLessonStage.STAGE_1_GOAL) },
                                        primaryLabel = "Next: Animated Stepper",
                                        onPrimary = { onSelectStage(TrainerLessonStage.STAGE_3_STEPPER) },
                                    )
                                }

                                TrainerLessonStage.STAGE_3_STEPPER -> {
                                    Text(
                                        text = "Sequence: ${lesson.solutionNotation}",
                                        style = MonoCodeStyle.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Text(
                                        text = lesson.ergonomicNote,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = if (workspace.visualMode == TrainerCubeVisualMode.VIEW_3D) {
                                            "Use Play, Next, Back (animates reverse!), or tap any move chip under the 3D cube."
                                        } else {
                                            "2D mode hides 3D playback buttons so you can study the top pattern cleanly. Switch back to 3D to animate move-by-move."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    val stepperPll = workspace.stepperMatchedPll
                                    if (stepperPll != null && workspace.stepperIndex >= workspace.stepperMoves.size) {
                                        PostOllContinuationCard(
                                            matched = stepperPll,
                                            onContinue = { onStartPllContinuation(false) },
                                        )
                                    }
                                    StageContinueRow(
                                        backLabel = "Back",
                                        onBack = { onSelectStage(TrainerLessonStage.STAGE_2_CUES) },
                                        primaryLabel = "Next: Try It Yourself",
                                        onPrimary = { onSelectStage(TrainerLessonStage.STAGE_4_PRACTICE) },
                                    )
                                }

                                TrainerLessonStage.STAGE_4_PRACTICE -> {
                                    val solved = workspace.practiceSolved || (evalStatus?.isSatisfied == true)
                                    StatusTag(
                                        label = if (solved) "Goal Reached! (${workspace.practiceMoves.size} moves)" else (evalStatus?.statusLine ?: "Execute moves below"),
                                        active = solved,
                                        modifier = Modifier.testTag("trainer_practice_status"),
                                    )
                                    val practicePll = workspace.practiceMatchedPll
                                    if (solved && practicePll != null) {
                                        PostOllContinuationCard(
                                            matched = practicePll,
                                            onContinue = { onStartPllContinuation(true) },
                                        )
                                    }
                                    Text(
                                        text = if (workspace.practiceMoves.isEmpty()) {
                                            "Tap moves below or switch cube to Turn mode and swipe faces directly."
                                        } else {
                                            "Moves: ${workspace.practiceMoves.joinToString(" ") { it.canonicalToken }}"
                                        },
                                        style = MonoCodeStyle,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    TrainingMovePad(
                                        tokens = lesson.movePadTokens,
                                        enabled = !solved,
                                        canUndo = workspace.practiceMoves.isNotEmpty(),
                                        onMove = onPracticeMove,
                                        onUndo = onPracticeUndo,
                                        onReset = onPracticeReset,
                                    )
                                    StageContinueRow(
                                        backLabel = "Back",
                                        onBack = { onSelectStage(TrainerLessonStage.STAGE_3_STEPPER) },
                                        primaryLabel = "Next: Knowledge Check",
                                        onPrimary = { onSelectStage(TrainerLessonStage.STAGE_5_QUIZ) },
                                    )
                                }

                                TrainerLessonStage.STAGE_5_QUIZ -> {
                                    val quiz = lesson.quiz
                                    Text(
                                        text = quiz.prompt,
                                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    quiz.options.forEachIndexed { idx, option ->
                                        val picked = workspace.quizSelectedOption == idx
                                        val showCorrect = workspace.quizSubmitted && idx == quiz.correctIndex
                                        val showWrong = workspace.quizSubmitted && picked && idx != quiz.correctIndex
                                        Surface(
                                            onClick = { onSubmitQuizOption(idx) },
                                            enabled = !workspace.quizPassed,
                                            shape = MaterialTheme.shapes.small,
                                            color = when {
                                                showCorrect -> MaterialTheme.colorScheme.primary
                                                showWrong -> MaterialTheme.colorScheme.errorContainer
                                                picked -> MaterialTheme.colorScheme.primaryContainer
                                                else -> MaterialTheme.colorScheme.surface
                                            },
                                            border = BorderStroke(
                                                1.dp,
                                                if (showCorrect) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                                .testTag("trainer_quiz_option_$idx"),
                                        ) {
                                            Box(
                                                modifier = Modifier.padding(SwiftCubeSpacing.Md),
                                                contentAlignment = Alignment.CenterStart,
                                            ) {
                                                Text(
                                                    text = option,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = when {
                                                        showCorrect -> MaterialTheme.colorScheme.onPrimary
                                                        showWrong -> MaterialTheme.colorScheme.onErrorContainer
                                                        else -> MaterialTheme.colorScheme.onSurface
                                                    },
                                                )
                                            }
                                        }
                                    }

                                    if (workspace.quizSubmitted) {
                                        Text(
                                            text = if (workspace.quizPassed) {
                                                "Correct! ${quiz.explanation}"
                                            } else {
                                                "Not quite — check why: ${quiz.explanation}"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (workspace.quizPassed) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.error
                                            },
                                            modifier = Modifier.testTag("trainer_quiz_feedback"),
                                        )
                                    }

                                    if (workspace.quizPassed || isCompleted) {
                                        StageContinueRow(
                                            backLabel = "Back",
                                            onBack = { onSelectStage(TrainerLessonStage.STAGE_4_PRACTICE) },
                                            primaryLabel = "View Summary",
                                            onPrimary = { onSelectStage(TrainerLessonStage.STAGE_6_SUMMARY) },
                                        )
                                    } else if (workspace.quizSubmitted) {
                                        OutlinedButton(
                                            onClick = onRetryQuiz,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                                .testTag("trainer_quiz_retry"),
                                        ) {
                                            Text("Try Again")
                                        }
                                    }
                                }

                                TrainerLessonStage.STAGE_6_SUMMARY -> {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.CheckCircle,
                                            contentDescription = "Lesson Completed",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(28.dp),
                                        )
                                        Column {
                                            Text(
                                                text = "Lesson Mastered & Saved ($counterText)",
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                            Text(
                                                text = "Sequence: ${lesson.solutionNotation}",
                                                style = MonoCodeStyle,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                    }
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    Text(
                                        text = "Summary: ${lesson.recognitionCue}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                                    ) {
                                        if (hasPrevInTrack) {
                                            OutlinedButton(
                                                onClick = onPreviousLesson,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                                    .testTag("trainer_lesson_previous"),
                                            ) {
                                                Text("Previous")
                                            }
                                        } else {
                                            OutlinedButton(
                                                onClick = onBack,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                                    .testTag("trainer_summary_back_list"),
                                            ) {
                                                Text("All Items")
                                            }
                                        }
                                        if (hasNextInTrack) {
                                            Button(
                                                onClick = onNextLesson,
                                                modifier = Modifier
                                                    .weight(1.2f)
                                                    .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                                    .testTag("trainer_lesson_next"),
                                            ) {
                                                Text("Next")
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                        } else {
                                            Button(
                                                onClick = onDoneTrack,
                                                modifier = Modifier
                                                    .weight(1.2f)
                                                    .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                                    .testTag("trainer_lesson_done"),
                                            ) {
                                                Text("Done")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (sideBySide) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Base),
                    verticalAlignment = Alignment.Top,
                ) {
                    viewportBlock(Modifier.weight(0.48f))
                    stageCardBlock(Modifier.weight(0.52f))
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md)) {
                    viewportBlock(Modifier.fillMaxWidth())
                    stageCardBlock(Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
private fun PostOllContinuationCard(
    matched: com.example.cubingdata.MatchedPllContinuation,
    onContinue: () -> Unit,
) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("trainer_post_oll_banner"),
    ) {
        Column(
            modifier = Modifier.padding(SwiftCubeSpacing.Md),
            verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
        ) {
            Text(
                text = "OLL is complete — the cube is not solved yet",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Text(
                text = "Yellow top & F2L are solved, but last-layer side pieces still need ${matched.pllCase.code} Perm (${matched.pllCase.name})" +
                    (matched.preAufToken?.let { " with pre-AUF $it." } ?: "."),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Button(
                onClick = onContinue,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                    .testTag("trainer_continue_to_pll"),
            ) {
                Text("Continue to Matching PLL (${matched.pllCase.code})")
            }
        }
    }
}

@Composable
private fun PllContinuationPanel(
    cont: TrainerPllContinuationUiState,
    onSetPracticeMode: (Boolean) -> Unit,
    onMove: (String) -> Unit,
    onUndo: () -> Unit,
    onReset: () -> Unit,
    onBackToOll: () -> Unit,
) {
    val pll = cont.match.pllCase
    val padTokens = (cont.stepperMoves.map { it.canonicalToken } + listOf("U", "U'", "U2", "R", "R'", "F", "F'", "M2", "M", "M'"))
        .distinct()
        .take(12)

    Text(
        text = "PLL Continuation: ${pll.code} Perm (${pll.name})",
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.primary,
    )
    Text(
        text = if (cont.match.preAufToken != null) {
            "Pre-AUF ${cont.match.preAufToken} + ${pll.alg}"
        } else {
            pll.alg
        },
        style = MonoCodeStyle.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onSurface,
    )
    Text(
        text = pll.recognitionCue,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
    ) {
        Surface(
            onClick = { onSetPracticeMode(false) },
            shape = MaterialTheme.shapes.small,
            color = if (!cont.isPracticeMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .weight(1f)
                .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                .testTag("trainer_pll_cont_mode_step"),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    "Step-by-Step",
                    color = if (!cont.isPracticeMode) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
        Surface(
            onClick = { onSetPracticeMode(true) },
            shape = MaterialTheme.shapes.small,
            color = if (cont.isPracticeMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .weight(1f)
                .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                .testTag("trainer_pll_cont_mode_try"),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    "Try PLL",
                    color = if (cont.isPracticeMode) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }

    if (cont.isPracticeMode) {
        StatusTag(
            label = if (cont.practiceSolved) "Cube Solved (OLL + PLL Complete!)" else "Finish ${pll.code} Perm to solve cube",
            active = cont.practiceSolved,
            modifier = Modifier.testTag("trainer_pll_cont_status"),
        )
        TrainingMovePad(
            tokens = padTokens,
            enabled = !cont.practiceSolved,
            canUndo = cont.practiceMoves.isNotEmpty(),
            onMove = onMove,
            onUndo = onUndo,
            onReset = onReset,
        )
    } else {
        Text(
            text = if (cont.stepperIndex >= cont.stepperMoves.size) {
                "PLL complete! The entire cube is now solved (up to final AUF)."
            } else {
                "Use Play, Next, or Back under the cube to walk through the exact ${pll.code} finish from your post-OLL state."
            },
            style = MaterialTheme.typography.bodySmall,
            color = if (cont.stepperIndex >= cont.stepperMoves.size) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    OutlinedButton(
        onClick = onBackToOll,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
            .testTag("trainer_pll_cont_back_oll"),
    ) {
        Text("Return to OLL Lesson")
    }
}

@Composable
private fun StageContinueRow(
    primaryLabel: String,
    onPrimary: () -> Unit,
    backLabel: String? = null,
    onBack: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
    ) {
        if (backLabel != null && onBack != null) {
            OutlinedButton(
                onClick = onBack,
                modifier = Modifier
                    .weight(0.8f)
                    .heightIn(min = SwiftCubeSpacing.MinTouchTarget),
            ) {
                Text(backLabel)
            }
        }
        Button(
            onClick = onPrimary,
            modifier = Modifier
                .weight(1.4f)
                .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                .testTag("trainer_stage_continue"),
        ) {
            Text(primaryLabel)
        }
    }
}
