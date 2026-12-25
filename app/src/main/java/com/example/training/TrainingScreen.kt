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
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CompassCalibration
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.methodbook.NotationGuideDialog
import com.example.playground.CubeAppearanceConfig
import com.example.timer.model.TimePrecision
import com.example.ui.theme.SwiftCubeSpacing

@Composable
fun TrainingScreen(
    uiState: TrainingUiState,
    viewModel: TrainingViewModel,
    appearance: CubeAppearanceConfig,
    timerPrecision: TimePrecision,
    onOpenMethodBook: () -> Unit,
    onOpenAssistant: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(enabled = uiState.activeTab != TrainingTab.DASHBOARD && !uiState.showNotationGuide) {
        viewModel.selectTab(TrainingTab.DASHBOARD)
    }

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
                onClick = {
                    if (uiState.activeTab != TrainingTab.DASHBOARD) {
                        viewModel.selectTab(TrainingTab.DASHBOARD)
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
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Training & Performance Lab",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Today ${uiState.analytics.todaySessions}/${uiState.progress.goals.dailySessionTarget} · ${uiState.analytics.totalSessions} drills logged",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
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
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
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
                    TrainingTab.DASHBOARD -> TrainingDashboardTab(
                        uiState = uiState,
                        timerPrecision = timerPrecision,
                        onOpenTab = viewModel::selectTab,
                        onOpenRecommendation = { rec ->
                            if (rec.targetMethodId != null && rec.targetTab == null) {
                                onOpenMethodBook()
                            } else {
                                viewModel.openRecommendation(rec)
                            }
                        },
                        onSaveGoals = viewModel::updateGoals,
                        onOpenMethodBook = onOpenMethodBook,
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
                        onOpenMethodBook = onOpenMethodBook,
                    )
                }
            }
        }
    }

    if (uiState.showNotationGuide) {
        NotationGuideDialog(
            appearance = appearance,
            onDismiss = { viewModel.setNotationGuideVisible(false) },
        )
    }
}
