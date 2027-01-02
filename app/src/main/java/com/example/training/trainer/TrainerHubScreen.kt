package com.example.training.trainer

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Functions
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.playground.CameraState
import com.example.playground.CubeAppearanceConfig
import com.example.playground.CubeInteractionMode
import com.example.timer.cube.ParsedCubeMove
import com.example.ui.components.HairlinePanel
import com.example.ui.theme.SwiftCubeSpacing

@Composable
fun TrainerHubScreen(
    workspace: TrainerWorkspaceUiState,
    appearance: CubeAppearanceConfig,
    cameraState: CameraState,
    interactionMode: CubeInteractionMode,
    showFaceLabels: Boolean,
    onSelectArea: (TrainerArea) -> Unit,
    onReplayTour: () -> Unit,
    onTourBack: () -> Unit,
    onTourNextOrFinish: () -> Unit,
    onTourSkip: () -> Unit,
    onTourReplayDemo: () -> Unit,
    onSelectAlgCollection: (TrainerAlgCollectionId) -> Unit,
    onBackToAlgCollections: () -> Unit,
    onSelectAlgGroupFilter: (String?) -> Unit,
    onAlgSearchChange: (String) -> Unit,
    onSelectMethodTrack: (TrainerMethodTrackId) -> Unit,
    onBackToMethodsList: () -> Unit,
    onSelectNotationGroup: (TrainerNotationGroupId) -> Unit,
    onOpenLesson: (TrainerLessonSpec, List<TrainerLessonSpec>) -> Unit,
    onCloseLesson: () -> Unit,
    onSelectStage: (TrainerLessonStage) -> Unit,
    onSelectVisualMode: (TrainerCubeVisualMode) -> Unit,
    onCameraChanged: (CameraState) -> Unit,
    onResetCamera: () -> Unit,
    onToggleFaceLabels: () -> Unit,
    onInteractionModeChange: (CubeInteractionMode) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onStepperReplay: () -> Unit,
    onStepperReverse: () -> Unit,
    onStepperPlayPause: () -> Unit,
    onStepperForward: () -> Unit,
    onStepperJumpTo: (Int) -> Unit,
    onPracticeMove: (String) -> Unit,
    onPracticeGestureMove: (ParsedCubeMove) -> Unit,
    onPracticeUndo: () -> Unit,
    onPracticeReset: () -> Unit,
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
    onSubmitQuizOption: (Int) -> Unit,
    onRetryQuiz: () -> Unit,
    onPreviousLesson: () -> Unit,
    onNextLesson: () -> Unit,
    onDoneTrack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(enabled = workspace.pllContinuation != null) {
        onExitPllContinuation()
    }
    BackHandler(enabled = workspace.pllContinuation == null && workspace.activeLesson != null) {
        onCloseLesson()
    }
    BackHandler(
        enabled = workspace.activeLesson == null &&
            ((workspace.area == TrainerArea.ALGORITHMS && workspace.isCollectionDetailOpen) ||
                (workspace.area == TrainerArea.METHODS && workspace.isMethodDetailOpen)),
    ) {
        if (workspace.area == TrainerArea.ALGORITHMS) onBackToAlgCollections() else onBackToMethodsList()
    }

    val algDone = workspace.progress.completedAlgCaseIds.size
    val methodDone = workspace.progress.completedMethodLessonIds.size
    val notDone = workspace.progress.completedNotationLessonIds.size
    val totalMethods = TrainerMethodTrackId.entries.sumOf {
        TrainerCatalog.methodLessonsByTrack[it]?.size ?: 0
    }
    val totalNotations = TrainerNotationGroupId.entries.sumOf {
        TrainerCatalog.notationLessonsByGroup[it]?.size ?: 0
    }

    val scrollState = rememberScrollState()
    LaunchedEffect(
        workspace.area,
        workspace.isCollectionDetailOpen,
        workspace.isMethodDetailOpen,
        workspace.activeLesson?.id,
        workspace.pllContinuation != null,
    ) {
        scrollState.scrollTo(0)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(SwiftCubeSpacing.Base),
        verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
    ) {
        if (workspace.activeLesson != null) {
            TrainerLessonFlowView(
                lesson = workspace.activeLesson,
                workspace = workspace,
                appearance = appearance,
                cameraState = cameraState,
                interactionMode = interactionMode,
                showFaceLabels = showFaceLabels,
                onBack = onCloseLesson,
                onSelectStage = onSelectStage,
                onSelectVisualMode = onSelectVisualMode,
                onCameraChanged = onCameraChanged,
                onResetCamera = onResetCamera,
                onToggleFaceLabels = onToggleFaceLabels,
                onInteractionModeChange = onInteractionModeChange,
                onToggleFavorite = onToggleFavorite,
                onStepperReplay = onStepperReplay,
                onStepperReverse = onStepperReverse,
                onStepperPlayPause = onStepperPlayPause,
                onStepperForward = onStepperForward,
                onStepperJumpTo = onStepperJumpTo,
                onPracticeMove = onPracticeMove,
                onPracticeGestureMove = onPracticeGestureMove,
                onPracticeUndo = onPracticeUndo,
                onPracticeReset = onPracticeReset,
                onStartPllContinuation = onStartPllContinuation,
                onExitPllContinuation = onExitPllContinuation,
                onSetPllContPracticeMode = onSetPllContPracticeMode,
                onPllContReplay = onPllContReplay,
                onPllContReverse = onPllContReverse,
                onPllContPlayPause = onPllContPlayPause,
                onPllContForward = onPllContForward,
                onPllContJumpTo = onPllContJumpTo,
                onPllContMove = onPllContMove,
                onPllContGestureMove = onPllContGestureMove,
                onPllContUndo = onPllContUndo,
                onPllContReset = onPllContReset,
                onSubmitQuizOption = onSubmitQuizOption,
                onRetryQuiz = onRetryQuiz,
                onPreviousLesson = onPreviousLesson,
                onNextLesson = onNextLesson,
                onDoneTrack = onDoneTrack,
            )
        } else {
            // Welcome / Replay Tour Banner + Independent Area Selector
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
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "SWIFT CUBE Trainer",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Interactive 3D & 2D speedcubing academy",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        OutlinedButton(
                            onClick = onReplayTour,
                            modifier = Modifier
                                .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                .testTag("trainer_replay_tour_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = "Replay Trainer Onboarding Tour",
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (workspace.isTourOpen) "Tour Open" else "Replay Tour")
                        }
                    }

                    // 3 Independent Area Tabs: Algorithms | Methods | Notations
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
                    ) {
                        TrainerArea.entries.forEach { area ->
                            val selected = area == workspace.area
                            val icon = when (area) {
                                TrainerArea.ALGORITHMS -> Icons.Outlined.Functions
                                TrainerArea.METHODS -> Icons.Outlined.School
                                TrainerArea.NOTATIONS -> Icons.Outlined.Book
                            }
                            val sub = when (area) {
                                TrainerArea.ALGORITHMS -> "$algDone done"
                                TrainerArea.METHODS -> "$methodDone/$totalMethods"
                                TrainerArea.NOTATIONS -> "$notDone/$totalNotations"
                            }
                            Surface(
                                onClick = { onSelectArea(area) },
                                shape = MaterialTheme.shapes.small,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                    .testTag(area.testTag),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Column {
                                        Text(
                                            text = area.label,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = sub,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (workspace.isTourOpen) {
                TrainerOnboardingTourCard(
                    workspace = workspace,
                    appearance = appearance,
                    cameraState = cameraState,
                    onCameraChanged = onCameraChanged,
                    onReplayDemo = onTourReplayDemo,
                    onBackStep = onTourBack,
                    onNextOrFinish = onTourNextOrFinish,
                    onSkip = onTourSkip,
                )
            }

            when (workspace.area) {
                TrainerArea.ALGORITHMS -> TrainerAlgorithmsView(
                    workspace = workspace,
                    appearance = appearance,
                    onSelectCollection = onSelectAlgCollection,
                    onBackToCollections = onBackToAlgCollections,
                    onSelectGroupFilter = onSelectAlgGroupFilter,
                    onSearchQueryChange = onAlgSearchChange,
                    onOpenCase = onOpenLesson,
                    onToggleFavorite = onToggleFavorite,
                )
                TrainerArea.METHODS -> TrainerMethodsView(
                    workspace = workspace,
                    onSelectMethodTrack = onSelectMethodTrack,
                    onBackToMethodsList = onBackToMethodsList,
                    onOpenLesson = onOpenLesson,
                )
                TrainerArea.NOTATIONS -> TrainerNotationsView(
                    workspace = workspace,
                    onSelectNotationGroup = onSelectNotationGroup,
                    onOpenLesson = onOpenLesson,
                )
            }
        }
    }
}
