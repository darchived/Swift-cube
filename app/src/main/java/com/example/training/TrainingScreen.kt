package com.example.training

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CompassCalibration
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.methodbook.NotationGuideDialog
import com.example.personalization.AppBackgroundType
import com.example.personalization.applyUiStyleBlend
import com.example.playground.CubeAppearanceConfig
import com.example.timer.model.TimePrecision
import com.example.training.trainer.TrainerHubScreen
import com.example.ui.theme.LocalAppThemeConfig
import com.example.ui.theme.SwiftCubeSpacing

@Composable
fun TrainingScreen(
    uiState: TrainingUiState,
    viewModel: TrainingViewModel,
    appearance: CubeAppearanceConfig,
    timerPrecision: TimePrecision,
    onOpenAssistant: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    isTopLevelLearningBook: Boolean = false,
) {
    var showGoalsDialog by remember { mutableStateOf(false) }
    val themeCfg = LocalAppThemeConfig.current
    val hasActiveWallpaper = themeCfg.hasBuiltInWallpaperOverride ||
        themeCfg.isUsingCustomWallpaper ||
        themeCfg.isUsingLiveWallpaper ||
        themeCfg.backgroundType != AppBackgroundType.THEME_DEFAULT
    val screenBackground = if (hasActiveWallpaper) Color.Transparent else MaterialTheme.colorScheme.background

    BackHandler(
        enabled = uiState.activeTab != TrainingTab.TRAINER &&
            !uiState.showNotationGuide &&
            uiState.trainer.activeLesson == null,
    ) {
        viewModel.selectTab(TrainingTab.TRAINER)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(screenBackground)
            .testTag(if (isTopLevelLearningBook) "learning_book_screen" else "training_lab_screen"),
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(horizontal = SwiftCubeSpacing.Xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val showBackAction = !isTopLevelLearningBook ||
                uiState.trainer.activeLesson != null ||
                uiState.activeTab != TrainingTab.TRAINER
            if (showBackAction) {
                IconButton(
                    onClick = {
                        if (uiState.trainer.activeLesson != null) {
                            viewModel.trainerCloseLesson()
                        } else if (uiState.activeTab != TrainingTab.TRAINER) {
                            viewModel.selectTab(TrainingTab.TRAINER)
                        } else {
                            onBack()
                        }
                    },
                    modifier = Modifier.testTag("training_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.MenuBook,
                        contentDescription = "Learning Book",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isTopLevelLearningBook) "Learning Book" else "Training & Performance Lab",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (isTopLevelLearningBook) {
                        "3D & 2D Trainer · CFOP, Roux, BM · ${uiState.analytics.todaySessions}/${uiState.progress.goals.dailySessionTarget} drills"
                    } else {
                        "Today ${uiState.analytics.todaySessions}/${uiState.progress.goals.dailySessionTarget} · ${uiState.analytics.totalSessions} drills logged"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(
                onClick = { showGoalsDialog = true },
                modifier = Modifier.testTag("training_edit_goals_button"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Tune,
                    contentDescription = "Edit training goals",
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(20.dp),
                )
            }
            IconButton(
                onClick = { viewModel.setNotationGuideVisible(true) },
                modifier = Modifier.testTag("training_open_notation_guide"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.CompassCalibration,
                    contentDescription = "3D Notation & Direction Guide",
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(20.dp),
                )
            }
            IconButton(
                onClick = onOpenAssistant,
                modifier = Modifier.testTag("training_open_assistant"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.AutoAwesome,
                    contentDescription = "Open SWIFT Training Coach",
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Horizontal Tab Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = SwiftCubeSpacing.Base, vertical = SwiftCubeSpacing.Sm),
            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
        ) {
            TrainingTab.entries.forEach { tab ->
                val selected = tab == uiState.activeTab
                Surface(
                    onClick = { viewModel.selectTab(tab) },
                    shape = MaterialTheme.shapes.small,
                    color = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else if (hasActiveWallpaper) {
                        MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.72f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    border = BorderStroke(
                        1.dp,
                        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    ),
                    modifier = Modifier
                        .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                        .testTag(tab.testTag),
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                        )
                    }
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        if (uiState.bannerMessage != null) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = SwiftCubeSpacing.Base, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = uiState.bannerMessage,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = viewModel::dismissBanner) { Text("OK") }
                }
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = SwiftCubeSpacing.MaxContentWidth),
            ) {
                when (uiState.activeTab) {
                    TrainingTab.TRAINER -> TrainerHubScreen(
                        workspace = uiState.trainer,
                        appearance = appearance,
                        cameraState = uiState.cameraState,
                        interactionMode = uiState.interactionMode,
                        showFaceLabels = uiState.showFaceLabels,
                        onSelectArea = viewModel::selectTrainerArea,
                        onReplayTour = viewModel::trainerOpenOrReplayTour,
                        onTourBack = viewModel::trainerTourBack,
                        onTourNextOrFinish = viewModel::trainerTourNextOrFinish,
                        onTourSkip = viewModel::trainerTourSkip,
                        onTourReplayDemo = viewModel::trainerTourReplayDemo,
                        onSelectAlgCollection = viewModel::selectTrainerAlgCollection,
                        onBackToAlgCollections = viewModel::backToTrainerAlgCollections,
                        onSelectAlgGroupFilter = viewModel::selectTrainerAlgGroupFilter,
                        onAlgSearchChange = viewModel::setTrainerAlgSearchQuery,
                        onSelectMethodTrack = viewModel::selectTrainerMethodTrack,
                        onBackToMethodsList = viewModel::backToTrainerMethodsList,
                        onSelectNotationGroup = viewModel::selectTrainerNotationGroup,
                        onOpenLesson = viewModel::openTrainerLesson,
                        onCloseLesson = viewModel::trainerCloseLesson,
                        onSelectStage = viewModel::selectTrainerStage,
                        onSelectVisualMode = viewModel::selectTrainerVisualMode,
                        onCameraChanged = viewModel::updateCamera,
                        onResetCamera = viewModel::resetCamera,
                        onToggleFaceLabels = viewModel::toggleFaceLabels,
                        onInteractionModeChange = viewModel::setInteractionMode,
                        onToggleFavorite = viewModel::toggleTrainerFavorite,
                        onStepperReplay = viewModel::trainerStepperReplay,
                        onStepperReverse = viewModel::trainerStepperReverse,
                        onStepperPlayPause = viewModel::trainerStepperPlayPause,
                        onStepperForward = viewModel::trainerStepperForward,
                        onStepperJumpTo = viewModel::trainerStepperJumpTo,
                        onPracticeMove = viewModel::trainerPracticeMove,
                        onPracticeGestureMove = viewModel::trainerPracticeParsedMove,
                        onPracticeUndo = viewModel::trainerPracticeUndo,
                        onPracticeReset = viewModel::trainerPracticeReset,
                        onStartPllContinuation = viewModel::trainerStartPllContinuation,
                        onExitPllContinuation = viewModel::trainerExitPllContinuation,
                        onSetPllContPracticeMode = viewModel::trainerSetPllContPracticeMode,
                        onPllContReplay = viewModel::trainerPllContReplay,
                        onPllContReverse = viewModel::trainerPllContReverse,
                        onPllContPlayPause = viewModel::trainerPllContPlayPause,
                        onPllContForward = viewModel::trainerPllContForward,
                        onPllContJumpTo = viewModel::trainerPllContJumpTo,
                        onPllContMove = viewModel::trainerPllContMove,
                        onPllContGestureMove = viewModel::trainerPllContParsedMove,
                        onPllContUndo = viewModel::trainerPllContUndo,
                        onPllContReset = viewModel::trainerPllContReset,
                        onSubmitQuizOption = viewModel::submitTrainerQuizOption,
                        onRetryQuiz = viewModel::retryTrainerQuiz,
                        onPreviousLesson = viewModel::trainerPreviousLessonInTrack,
                        onNextLesson = viewModel::trainerNextLessonInTrack,
                        onDoneTrack = viewModel::trainerCloseLesson,
                    )
                    TrainingTab.DASHBOARD -> TrainingDashboardTab(
                        uiState = uiState,
                        timerPrecision = timerPrecision,
                        onOpenTab = viewModel::selectTab,
                        onOpenRecommendation = { rec ->
                            viewModel.openRecommendation(rec)
                        },
                        onSaveGoals = viewModel::updateGoals,
                    )
                    TrainingTab.CROSS -> CrossTrainerTab(
                        uiState = uiState,
                        appearance = appearance,
                        viewModel = viewModel,
                    )
                    TrainingTab.F2L -> F2lTrainerTab(
                        uiState = uiState,
                        appearance = appearance,
                        viewModel = viewModel,
                    )
                    TrainingTab.OLL_PLL -> OllPllTrainerTab(
                        uiState = uiState,
                        appearance = appearance,
                        viewModel = viewModel,
                    )
                    TrainingTab.EXECUTION -> ExecutionTrainerTab(
                        uiState = uiState,
                        appearance = appearance,
                        viewModel = viewModel,
                    )
                    TrainingTab.INSPECTION -> InspectionTrainerTab(
                        uiState = uiState,
                        appearance = appearance,
                        viewModel = viewModel,
                    )
                    TrainingTab.ANALYTICS -> TrainingAnalyticsTab(
                        uiState = uiState,
                        timerPrecision = timerPrecision,
                    )
                }
            }
        }
    }

    if (showGoalsDialog) {
        EditTrainingGoalsDialog(
            initial = uiState.progress.goals,
            onDismiss = { showGoalsDialog = false },
            onConfirm = { d, w, c, i ->
                viewModel.updateGoals(d, w, c, i)
                showGoalsDialog = false
            },
        )
    }

    if (uiState.showNotationGuide) {
        NotationGuideDialog(
            appearance = appearance,
            onDismiss = { viewModel.setNotationGuideVisible(false) },
        )
    }
}
