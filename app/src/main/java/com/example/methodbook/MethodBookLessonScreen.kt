package com.example.methodbook

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CompassCalibration
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.ViewInAr
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ludo.LudoGuidanceBar
import com.example.ludo.LudoGuidanceManager
import com.example.playground.CubeAppearanceConfig
import com.example.playground.CubeFocusKind
import com.example.playground.CubeInteractionMode
import com.example.playground.InteractiveCube3D
import com.example.playground.StyledCubeDiagram2D
import com.example.playground.UnrelatedPiecesMode
import com.example.timer.cube.CubeState
import com.example.ui.theme.SwiftCubeSpacing

@Composable
internal fun MethodBookLessonWorkspace(
    lesson: LessonSpec,
    uiState: MethodBookUiState,
    viewModel: MethodBookViewModel,
    appearance: CubeAppearanceConfig,
    onSendStateToPlayground: (CubeState) -> Unit,
    onOpenAssistant: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler { viewModel.closeLesson() }

    val context = LocalContext.current
    val ludoManager = remember(context) { LudoGuidanceManager(context) }
    val ludoState by ludoManager.state.collectAsStateWithLifecycle()

    DisposableEffect(ludoManager) {
        onDispose { ludoManager.dispose() }
    }

    LaunchedEffect(lesson.id, uiState.activeStage, uiState.teachingSubStage) {
        val guidanceText = when (uiState.activeStage) {
            LessonStage.STAGE_A_WATCH -> when (uiState.teachingSubStage) {
                TeachingSubStage.UNDERSTAND -> "${lesson.title}. ${lesson.conceptSummary}"
                TeachingSubStage.OBSERVE -> "Inspect the scrambled starting cube before moving. ${lesson.highlightedPiecesNote}"
                TeachingSubStage.DEMONSTRATE -> "Follow each move step by step and watch how the target pieces line up."
            }
            LessonStage.STAGE_B_GUIDED -> "Your turn. Apply each move shown on the 3D cube using Turn mode."
            LessonStage.STAGE_C_CHALLENGE -> "Challenge started from a valid unsolved state. Use hints if you need help spotting the pieces."
            LessonStage.STAGE_D_CHECK -> "Answer the understanding check to confirm what happens in this step."
        }
        ludoManager.replaceAndSpeak(guidanceText, tag = "${lesson.id}_${uiState.activeStage}_${uiState.teachingSubStage}")
    }

    LaunchedEffect(uiState.activeStage, uiState.teachingSubStage, uiState.demoStepIndex) {
        if (uiState.activeStage == LessonStage.STAGE_A_WATCH &&
            uiState.teachingSubStage == TeachingSubStage.DEMONSTRATE &&
            uiState.beforeAfterMode == BeforeAfterMode.PLAYBACK
        ) {
            val step = lesson.demoSteps.getOrNull(uiState.demoStepIndex)
            if (step != null && uiState.demoStepIndex > 0) {
                ludoManager.enqueue(
                    "Step ${uiState.demoStepIndex + 1}: ${step.moveToken}. ${step.purposeNote}",
                    tag = "demo_step_${uiState.demoStepIndex}",
                )
            }
        }
    }

    val isSaved = lesson.id in uiState.progress.savedLessonIds
    val mastery = uiState.activeLessonRecord?.computeMasteryStatus() ?: MasteryStatus.NOT_STARTED
    val interactiveCubeAllowed = uiState.activeStage == LessonStage.STAGE_B_GUIDED ||
        uiState.activeStage == LessonStage.STAGE_C_CHALLENGE ||
        (uiState.activeStage == LessonStage.STAGE_A_WATCH &&
            uiState.teachingSubStage == TeachingSubStage.OBSERVE &&
            uiState.beforeAfterMode == BeforeAfterMode.BEFORE)
    val cubeMode = if (interactiveCubeAllowed) uiState.interactionMode else CubeInteractionMode.ORBIT

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(horizontal = SwiftCubeSpacing.Xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = viewModel::closeLesson,
                modifier = Modifier.testTag("lesson_back_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "Back to Method Book",
                    tint = MaterialTheme.colorScheme.onBackground,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = lesson.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${lesson.methodId.title} · ${lesson.sectionTitle} · ${mastery.label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(
                onClick = { viewModel.toggleSavedLesson(lesson.id) },
                modifier = Modifier.testTag("lesson_save_bookmark"),
            ) {
                Icon(
                    imageVector = if (isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                    contentDescription = if (isSaved) "Remove saved lesson" else "Save lesson",
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(20.dp),
                )
            }
            IconButton(
                onClick = { onSendStateToPlayground(uiState.currentLessonCubeState) },
                modifier = Modifier.testTag("lesson_send_to_playground"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.OpenInNew,
                    contentDescription = "Open cube state in 3D Playground",
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(20.dp),
                )
            }
            IconButton(
                onClick = onOpenAssistant,
                modifier = Modifier.testTag("lesson_open_assistant"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.AutoAwesome,
                    contentDescription = "Open SWIFT Coach",
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // 6-Stage Teaching Progression Bar (backward-compatible with saved 4-stage LessonStage progress)
        LessonStageStrip(
            selectedStage = uiState.activeStage,
            selectedSubStage = uiState.teachingSubStage,
            onSelectSubStage = viewModel::selectTeachingSubStage,
            onSelectStage = viewModel::selectLessonStage,
        )

        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val isWide = maxWidth >= 680.dp
            val viewportHeight = (maxHeight * 0.45f).coerceIn(250.dp, 380.dp)

            if (isWide) {
                Row(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier
                            .weight(1.1f)
                            .fillMaxHeight()
                            .padding(SwiftCubeSpacing.Md),
                        verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        LessonCubeViewport(
                            cubeState = uiState.currentLessonCubeState,
                            uiState = uiState,
                            cubeMode = cubeMode,
                            interactiveTurnAllowed = interactiveCubeAllowed,
                            appearance = appearance,
                            viewModel = viewModel,
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                        )
                        LudoGuidanceBar(
                            state = ludoState,
                            onToggleMute = ludoManager::toggleMuted,
                            onReplay = ludoManager::replayCurrent,
                            onSkip = ludoManager::skipCurrent,
                            onDismiss = ludoManager::stopAndClear,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(MaterialTheme.colorScheme.outlineVariant),
                    )
                    Column(
                        modifier = Modifier
                            .weight(0.9f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                            .padding(SwiftCubeSpacing.Base),
                    ) {
                        StageBodySwitcher(
                            lesson = lesson,
                            uiState = uiState,
                            viewModel = viewModel,
                            onOpenAssistant = onOpenAssistant,
                        )
                        Spacer(Modifier.height(SwiftCubeSpacing.Lg))
                    }
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    LessonCubeViewport(
                        cubeState = uiState.currentLessonCubeState,
                        uiState = uiState,
                        cubeMode = cubeMode,
                        interactiveTurnAllowed = interactiveCubeAllowed,
                        appearance = appearance,
                        viewModel = viewModel,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(viewportHeight)
                            .padding(horizontal = SwiftCubeSpacing.Md, vertical = SwiftCubeSpacing.Sm),
                    )
                    LudoGuidanceBar(
                        state = ludoState,
                        onToggleMute = ludoManager::toggleMuted,
                        onReplay = ludoManager::replayCurrent,
                        onSkip = ludoManager::skipCurrent,
                        onDismiss = ludoManager::stopAndClear,
                        modifier = Modifier.padding(horizontal = SwiftCubeSpacing.Md, vertical = 2.dp),
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(SwiftCubeSpacing.Base),
                    ) {
                        StageBodySwitcher(
                            lesson = lesson,
                            uiState = uiState,
                            viewModel = viewModel,
                            onOpenAssistant = onOpenAssistant,
                        )
                        Spacer(Modifier.height(SwiftCubeSpacing.Lg))
                    }
                }
            }
        }
    }
}

@Composable
private fun StageBodySwitcher(
    lesson: LessonSpec,
    uiState: MethodBookUiState,
    viewModel: MethodBookViewModel,
    onOpenAssistant: () -> Unit,
) {
    when (uiState.activeStage) {
        LessonStage.STAGE_A_WATCH -> StageAWatchContent(lesson, uiState, viewModel)
        LessonStage.STAGE_B_GUIDED -> StageBGuidedContent(lesson, uiState, viewModel)
        LessonStage.STAGE_C_CHALLENGE -> StageCChallengeContent(lesson, uiState, viewModel)
        LessonStage.STAGE_D_CHECK -> StageDCheckContent(lesson, uiState, viewModel, onOpenAssistant)
    }
}

@Composable
private fun LessonStageStrip(
    selectedStage: LessonStage,
    selectedSubStage: TeachingSubStage,
    onSelectSubStage: (TeachingSubStage) -> Unit,
    onSelectStage: (LessonStage) -> Unit,
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .background(MaterialTheme.colorScheme.surface),
        ) {
            TeachingSubStage.entries.forEach { sub ->
                val selected = selectedStage == LessonStage.STAGE_A_WATCH && selectedSubStage == sub
                StageTabItem(
                    label = if (sub == TeachingSubStage.DEMONSTRATE) "Demo" else sub.label,
                    selected = selected,
                    tag = "lesson_substage_${sub.name.lowercase()}",
                    onClick = { onSelectSubStage(sub) },
                )
            }
            StageTabItem(
                label = "Guided",
                selected = selectedStage == LessonStage.STAGE_B_GUIDED,
                tag = "lesson_stage_1",
                onClick = { onSelectStage(LessonStage.STAGE_B_GUIDED) },
            )
            StageTabItem(
                label = "Challenge",
                selected = selectedStage == LessonStage.STAGE_C_CHALLENGE,
                tag = "lesson_stage_2",
                onClick = { onSelectStage(LessonStage.STAGE_C_CHALLENGE) },
            )
            StageTabItem(
                label = "Check",
                selected = selectedStage == LessonStage.STAGE_D_CHECK,
                tag = "lesson_stage_3",
                onClick = { onSelectStage(LessonStage.STAGE_D_CHECK) },
            )
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun StageTabItem(
    label: String,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .widthIn(min = 76.dp)
            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
            .testTag(tag),
    ) {
        Surface(
            onClick = onClick,
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .heightIn(min = SwiftCubeSpacing.MinTouchTarget),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(horizontal = 12.dp),
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
                .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface),
        )
    }
}

@Composable
internal fun LessonCubeViewport(
    cubeState: CubeState,
    uiState: MethodBookUiState,
    cubeMode: CubeInteractionMode,
    interactiveTurnAllowed: Boolean,
    appearance: CubeAppearanceConfig,
    viewModel: MethodBookViewModel,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceContainerLow, MaterialTheme.shapes.medium),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            if (interactiveTurnAllowed) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CubeInteractionMode.entries.forEach { mode ->
                        val active = cubeMode == mode
                        Surface(
                            onClick = { viewModel.setInteractionMode(mode) },
                            shape = MaterialTheme.shapes.small,
                            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                .testTag("lesson_cube_mode_${mode.name.lowercase()}"),
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
            } else {
                Text(
                    text = uiState.highlightedFace?.let { "Highlight: ${it.notationChar} face" } ?: "Drag to inspect 3D cube",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row {
                IconButton(
                    onClick = viewModel::toggleFaceLabels,
                    modifier = Modifier.testTag("lesson_toggle_face_labels"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CompassCalibration,
                        contentDescription = if (uiState.showFaceLabels) "Hide 3D face labels" else "Show 3D face labels",
                        tint = if (uiState.showFaceLabels) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
                IconButton(
                    onClick = viewModel::toggle2DNet,
                    modifier = Modifier.testTag("lesson_toggle_2d"),
                ) {
                    Icon(
                        imageVector = if (uiState.show2DNet) Icons.Outlined.ViewInAr else Icons.Outlined.GridView,
                        contentDescription = if (uiState.show2DNet) "Show 3D cube" else "Show 2D net",
                        modifier = Modifier.size(18.dp),
                    )
                }
                IconButton(
                    onClick = { viewModel.resetCamera(appearance) },
                    modifier = Modifier.testTag("lesson_reset_camera"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.RestartAlt,
                        contentDescription = "Reset camera",
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        val focusKind = uiState.activeLesson?.let { LessonTeachingGuide.focusKindFor(it) } ?: CubeFocusKind.NONE
        val lessonGuideMove = when (uiState.activeStage) {
            LessonStage.STAGE_A_WATCH -> if (uiState.teachingSubStage == TeachingSubStage.DEMONSTRATE && uiState.beforeAfterMode == BeforeAfterMode.PLAYBACK) {
                uiState.demoMoves.getOrNull(uiState.demoStepIndex)
            } else null
            LessonStage.STAGE_B_GUIDED -> if (!uiState.guidedCompletedThisRun && uiState.guidedWrongMovePendingUndo == null) {
                uiState.demoMoves.getOrNull(uiState.guidedMoveIndex)
            } else null
            else -> null
        }
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (uiState.show2DNet) {
                StyledCubeDiagram2D(
                    cubeState = cubeState,
                    appearance = appearance,
                    highlightedFace = uiState.highlightedFace,
                    unrelatedPiecesMode = uiState.unrelatedPiecesMode,
                    focusKind = focusKind,
                )
            } else {
                InteractiveCube3D(
                    cubeState = cubeState,
                    appearance = appearance,
                    cameraState = uiState.cameraState,
                    onCameraChanged = viewModel::updateCamera,
                    interactionMode = cubeMode,
                    activeAnimation = uiState.activeAnimation,
                    highlightedFace = uiState.highlightedFace,
                    showFaceLabels = uiState.showFaceLabels,
                    guideMove = lessonGuideMove,
                    unrelatedPiecesMode = uiState.unrelatedPiecesMode,
                    focusKind = focusKind,
                    onGestureMove = if (interactiveTurnAllowed) { move ->
                        when (uiState.activeStage) {
                            LessonStage.STAGE_A_WATCH -> viewModel.performObserveSandboxParsedMove(move)
                            LessonStage.STAGE_B_GUIDED -> viewModel.performGuidedParsedMove(move)
                            LessonStage.STAGE_C_CHALLENGE -> viewModel.performChallengeParsedMove(move)
                            else -> Unit
                        }
                    } else null,
                )
            }
        }
        if (focusKind != CubeFocusKind.NONE) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Other cube pieces",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    UnrelatedPiecesMode.entries.forEach { mode ->
                        val active = uiState.unrelatedPiecesMode == mode
                        Surface(
                            onClick = { viewModel.setUnrelatedPiecesMode(mode) },
                            shape = MaterialTheme.shapes.small,
                            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                .testTag("lesson_focus_${mode.name.lowercase()}"),
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
