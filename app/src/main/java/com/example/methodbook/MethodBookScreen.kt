package com.example.methodbook

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import com.example.playground.CubeAppearanceConfig
import com.example.timer.cube.CubeState
import com.example.ui.theme.SwiftCubeSpacing

@Composable
fun MethodBookScreen(
    uiState: MethodBookUiState,
    viewModel: MethodBookViewModel,
    appearance: CubeAppearanceConfig,
    onSendStateToPlayground: (CubeState) -> Unit,
    onOpenAssistant: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Active sub-workspaces take full screen cleanly with their own BackHandler
    val activeLesson = uiState.activeLesson
    if (activeLesson != null) {
        MethodBookLessonWorkspace(
            lesson = activeLesson,
            uiState = uiState,
            viewModel = viewModel,
            appearance = appearance,
            onSendStateToPlayground = onSendStateToPlayground,
            onOpenAssistant = onOpenAssistant,
            modifier = modifier,
        )
        return
    }

    val activeAlg = uiState.activeAlgorithm
    if (activeAlg != null) {
        AlgorithmDetailWorkspace(
            alg = activeAlg,
            uiState = uiState,
            viewModel = viewModel,
            appearance = appearance,
            modifier = modifier,
        )
        return
    }

    val activeMixed = uiState.activeMixedChallenge
    if (activeMixed != null) {
        MixedChallengeWorkspace(
            spec = activeMixed,
            uiState = uiState,
            viewModel = viewModel,
            appearance = appearance,
            modifier = modifier,
        )
        return
    }

    val masteredTotal = uiState.progress.lessonProgress.values.count {
        it.computeMasteryStatus() == MasteryStatus.MASTERED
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
                onClick = onBack,
                modifier = Modifier.testTag("method_book_back_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onBackground,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Method Book",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "$masteredTotal / ${MethodBookCatalog.lessons.size} lessons mastered · Understand, practice & prove",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(
                onClick = { viewModel.setNotationGuideVisible(true) },
                modifier = Modifier.testTag("method_book_open_notation_guide"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.CompassCalibration,
                    contentDescription = "Open 3D Notation & Direction Guide",
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(20.dp),
                )
            }
            IconButton(
                onClick = onOpenAssistant,
                modifier = Modifier.testTag("method_book_open_assistant"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.AutoAwesome,
                    contentDescription = "Open SWIFT Learning Coach",
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(20.dp),
                )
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

        // Hub Tab Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface),
        ) {
            MethodBookTab.entries.forEach { tab ->
                val selected = tab == uiState.selectedTab
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                        .testTag("method_book_tab_${tab.name.lowercase()}"),
                ) {
                    Surface(
                        onClick = { viewModel.selectTab(tab) },
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = SwiftCubeSpacing.MinTouchTarget),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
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
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (uiState.selectedTab) {
                MethodBookTab.METHODS -> MethodBookMethodsTab(uiState = uiState, viewModel = viewModel)
                MethodBookTab.ALGORITHMS -> MethodBookAlgorithmsTab(uiState = uiState, viewModel = viewModel)
                MethodBookTab.CHALLENGES -> MethodBookChallengesStatsTab(uiState = uiState, viewModel = viewModel)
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
