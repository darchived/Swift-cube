package com.example.training

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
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
import androidx.compose.ui.unit.dp
import com.example.cubingdata.VerifiedCubingRegistry
import com.example.playground.CubeAppearanceConfig
import com.example.ui.components.HairlinePanel
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusTag
import com.example.ui.theme.MonoMetricStyle
import com.example.ui.theme.SwiftCubeSpacing

@Composable
internal fun F2lTrainerTab(
    uiState: TrainingUiState,
    appearance: CubeAppearanceConfig,
    viewModel: TrainingViewModel,
    modifier: Modifier = Modifier,
) {
    val f2l = uiState.f2l
    val spec = f2l.selectedCase
    val isFav = spec.id in uiState.progress.favoriteCaseIds
    val caseStat = uiState.progress.caseStats[spec.id]

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(SwiftCubeSpacing.Base),
        verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
    ) {
        SectionHeader(
            title = "F2L Pair Trainer (${TrainingCatalog.f2lCases.size} Cases)",
            trailing = caseStat?.accuracyPct?.let { "$it% acc" } ?: spec.difficulty,
        )

        // Case picker row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
        ) {
            TrainingCatalog.f2lCases.forEach { item ->
                val selected = item.id == spec.id
                Surface(
                    onClick = { viewModel.selectF2lCase(item.id) },
                    shape = MaterialTheme.shapes.small,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                        .testTag("f2l_case_${item.id}"),
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = item.name.substringAfter("· ").trim(),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        // Case title + favorite toggle (hidden during Recognition Quiz before answer)
        val hideIdentity = f2l.mode == DrillInteractionMode.RECOGNIZE && !f2l.recognitionSubmitted
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (hideIdentity) "Identify this F2L Case" else spec.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Slot: ${spec.slotLabel} · ${spec.difficulty}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(
                onClick = { viewModel.toggleFavoriteCase(spec.id) },
                modifier = Modifier.testTag("f2l_favorite_button"),
            ) {
                Icon(
                    imageVector = if (isFav) Icons.Filled.Star else Icons.Outlined.StarBorder,
                    contentDescription = if (isFav) "Remove favorite" else "Favorite F2L case",
                    tint = MaterialTheme.colorScheme.onBackground,
                )
            }
        }

        TrainingModeSelectorRow(
            selectedMode = f2l.mode,
            onSelectMode = viewModel::selectF2lMode,
        )

        val shownCube = if (f2l.mode == DrillInteractionMode.LEARN_DEMO) f2l.demoCubeState else f2l.practiceCubeState
        val allowTurns = f2l.mode == DrillInteractionMode.PRACTICE || f2l.mode == DrillInteractionMode.CHALLENGE
        val f2lGuideMove = when (f2l.mode) {
            DrillInteractionMode.LEARN_DEMO -> f2l.demoMoves.getOrNull(f2l.demoStepIndex)
            DrillInteractionMode.PRACTICE -> f2l.demoMoves.getOrNull(f2l.practiceMoves.size)
            else -> null
        }

        TrainingCubeViewport(
            cubeState = shownCube,
            appearance = appearance,
            cameraState = uiState.cameraState,
            interactionMode = uiState.interactionMode,
            show2DNet = uiState.show2DNet,
            allowTurnMode = allowTurns && !f2l.isSolved,
            activeAnimation = f2l.activeAnimation,
            showFaceLabels = uiState.showFaceLabels,
            guideMove = f2lGuideMove,
            onToggleFaceLabels = viewModel::toggleFaceLabels,
            onCameraChanged = viewModel::updateCamera,
            onResetCamera = viewModel::resetCamera,
            onInteractionModeChange = viewModel::setInteractionMode,
            onToggle2DNet = viewModel::toggle2DNet,
            onGestureMove = viewModel::applyF2lParsedMove,
        )

        when (f2l.mode) {
            DrillInteractionMode.LEARN_DEMO -> {
                DemoPlaybackControls(
                    stepIndex = f2l.demoStepIndex,
                    totalSteps = f2l.demoMoves.size,
                    isPlaying = f2l.isDemoPlaying,
                    solutionText = spec.solutionNotation,
                    onPlayPause = viewModel::f2lPlayPauseDemo,
                    onStepBack = viewModel::f2lStepBackDemo,
                    onStepForward = viewModel::f2lStepForwardDemo,
                    onReplay = viewModel::f2lReplayDemo,
                )
                HairlinePanel {
                    Column(
                        modifier = Modifier.padding(SwiftCubeSpacing.Base),
                        verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
                    ) {
                        Text("Recognition Cue", style = MaterialTheme.typography.titleSmall)
                        Text(spec.recognitionCue, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("Why It Works", style = MaterialTheme.typography.titleSmall)
                        Text(spec.whyItWorks, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("Variations", style = MaterialTheme.typography.titleSmall)
                        spec.slotVariations.forEach { v ->
                            Text("• $v", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            DrillInteractionMode.RECOGNIZE -> {
                RecognitionQuizPanel(
                    prompt = "Inspect the 3D cube above. Which F2L case is set up?",
                    options = f2l.recognitionOptions,
                    selectedIndex = f2l.selectedRecognitionIndex,
                    submitted = f2l.recognitionSubmitted,
                    isCorrect = f2l.recognitionCorrect,
                    explanation = "${spec.name}: ${spec.recognitionCue}",
                    onSelectOption = viewModel::submitF2lRecognitionAnswer,
                )
            }
            DrillInteractionMode.PRACTICE,
            DrillInteractionMode.CHALLENGE,
            -> {
                if (f2l.mode == DrillInteractionMode.PRACTICE) {
                    HairlinePanel {
                        Text(
                            text = "Reference sequence: ${spec.solutionNotation} · ${spec.recognitionCue}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(SwiftCubeSpacing.Base),
                        )
                    }
                }
                if (f2l.isSolved) {
                    HairlinePanel {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(SwiftCubeSpacing.Base),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("F2L Solved in ${f2l.practiceMoves.size} moves!", style = MaterialTheme.typography.titleMedium)
                            StatusTag(label = TrainingViewModel.formatMs(f2l.elapsedMs), active = true)
                        }
                    }
                }
                TrainingMovePad(
                    tokens = spec.movePadTokens,
                    enabled = !f2l.isSolved,
                    canUndo = f2l.practiceMoves.isNotEmpty(),
                    onMove = viewModel::applyF2lMove,
                    onUndo = viewModel::undoF2lMove,
                    onReset = viewModel::resetF2lAttempt,
                )
                ProgressiveHintBox(
                    hints = spec.progressiveHints,
                    revealed = f2l.hintsRevealed,
                    onRevealNext = viewModel::revealNextF2lHint,
                )
            }
        }
        Spacer(modifier = Modifier.height(SwiftCubeSpacing.Sm))
    }
}

@Composable
internal fun OllPllTrainerTab(
    uiState: TrainingUiState,
    appearance: CubeAppearanceConfig,
    viewModel: TrainingViewModel,
    modifier: Modifier = Modifier,
) {
    val ll = uiState.lastLayer
    val spec = ll.selectedCase
    val isFav = spec.id in uiState.progress.favoriteCaseIds
    val caseStat = uiState.progress.caseStats[spec.id]
    val caseStatus = caseStat?.status ?: CaseLearningStatus.UNLEARNED
    val isHidden = caseStat?.isHidden == true

    val filteredCases = viewModel.filteredLastLayerCases(uiState)
    val availableGroups = when (ll.filter) {
        LastLayerFilter.OLL -> VerifiedCubingRegistry.ollShapeGroups
        LastLayerFilter.PLL -> VerifiedCubingRegistry.pllGroups
        else -> emptyList()
    }
    val llHistory = uiState.progress.records
        .filter { it.category == TrainingCategory.OLL || it.category == TrainingCategory.PLL }
        .take(6)

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(SwiftCubeSpacing.Base),
        verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
    ) {
        SectionHeader(
            title = "OLL (57) & PLL (21) Trainer",
            trailing = "${filteredCases.size} visible · ${spec.probabilityLabel}",
        )

        // Practice Queue Mode + Next Case bar
        HairlinePanel {
            Column(
                modifier = Modifier.padding(SwiftCubeSpacing.Sm),
                verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Queue Mode", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Button(
                        onClick = viewModel::nextLastLayerCase,
                        modifier = Modifier
                            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                            .testTag("ll_next_case_btn"),
                    ) {
                        Text("Next Case", style = MaterialTheme.typography.labelLarge)
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
                ) {
                    TrainingPracticeMode.entries.forEach { mode ->
                        val selected = ll.practiceMode == mode
                        Surface(
                            onClick = { viewModel.setLastLayerPracticeMode(mode) },
                            shape = MaterialTheme.shapes.small,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                .testTag("ll_queue_${mode.name.lowercase()}"),
                        ) {
                            Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
                Text(
                    text = ll.practiceMode.description,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Primary Filter row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
        ) {
            LastLayerFilter.entries.forEach { filter ->
                val selected = ll.filter == filter
                Surface(
                    onClick = { viewModel.setLastLayerFilter(filter) },
                    shape = MaterialTheme.shapes.small,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                        .testTag("ll_filter_${filter.name.lowercase()}"),
                ) {
                    Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = filter.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        // Case Group filter row when OLL or PLL is chosen
        if (availableGroups.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
            ) {
                availableGroups.forEach { group ->
                    val selected = ll.groupFilter == group
                    Surface(
                        onClick = { viewModel.setLastLayerGroupFilter(group) },
                        shape = MaterialTheme.shapes.small,
                        color = if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                            .testTag("ll_group_${group.lowercase().replace(' ', '_')}"),
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
                            Text(
                                text = group,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        }

        // Learning Status filter row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
        ) {
            CaseLearningStatus.entries.forEach { st ->
                val selected = ll.statusFilter == st
                Surface(
                    onClick = { viewModel.setLastLayerStatusFilter(st) },
                    shape = MaterialTheme.shapes.small,
                    color = if (selected) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                        .testTag("ll_status_filter_${st.name.lowercase()}"),
                ) {
                    Box(modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = st.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) MaterialTheme.colorScheme.onTertiary else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        // Case selector row
        if (filteredCases.isEmpty()) {
            HairlinePanel {
                Text(
                    text = "No cases match the selected filter, group, and status.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(SwiftCubeSpacing.Base),
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
            ) {
                filteredCases.forEach { item ->
                    val selected = item.id == spec.id
                    Surface(
                        onClick = { viewModel.selectLastLayerCase(item.id) },
                        shape = MaterialTheme.shapes.small,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                            .testTag("ll_case_${item.id}"),
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
                            Text(
                                text = item.code,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        }

        val hideIdentity = ll.mode == DrillInteractionMode.RECOGNIZE && !ll.recognitionSubmitted
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (hideIdentity) "Identify this ${spec.type.label} Pattern" else "${spec.code} · ${spec.name}",
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = "${spec.type.label} · ${spec.groupLabel} · ${spec.probabilityLabel}" +
                        if (spec.isTwoLook) " · 2-Look Core" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { viewModel.toggleCaseHidden(spec.id) },
                    modifier = Modifier.testTag("ll_hide_button"),
                ) {
                    Icon(
                        imageVector = if (isHidden) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                        contentDescription = if (isHidden) "Unhide case" else "Hide case from queue",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = { viewModel.toggleFavoriteCase(spec.id) },
                    modifier = Modifier.testTag("ll_favorite_button"),
                ) {
                    Icon(
                        imageVector = if (isFav) Icons.Filled.Star else Icons.Outlined.StarBorder,
                        contentDescription = if (isFav) "Remove saved case" else "Save case",
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }
            }
        }

        // Case status selector + live Rec/Exec metrics
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
        ) {
            CaseLearningStatus.entries.forEach { statusOpt ->
                val active = caseStatus == statusOpt
                Surface(
                    onClick = { viewModel.setCaseLearningStatus(spec.id, statusOpt) },
                    shape = MaterialTheme.shapes.small,
                    color = if (active) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                        .testTag("ll_set_status_${statusOpt.name.lowercase()}"),
                ) {
                    Box(modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = statusOpt.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (active) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
        ) {
            KpiStatTile(
                label = "Avg Rec",
                value = caseStat?.avgRecMs?.let { TrainingViewModel.formatMs(it) } ?: "—",
                sublabel = caseStat?.bestRecMs?.let { "Best ${TrainingViewModel.formatMs(it)}" } ?: "Recognition",
                modifier = Modifier.weight(1f),
            )
            KpiStatTile(
                label = "Avg Exec",
                value = caseStat?.avgExecMs?.let { TrainingViewModel.formatMs(it) } ?: "—",
                sublabel = caseStat?.bestExecMs?.let { "Best ${TrainingViewModel.formatMs(it)}" } ?: "Execution",
                modifier = Modifier.weight(1f),
            )
            KpiStatTile(
                label = "Rec Acc",
                value = caseStat?.recognitionPct?.let { "$it%" } ?: "—",
                sublabel = "${caseStat?.attempts ?: 0} solves",
                modifier = Modifier.weight(1f),
            )
        }

        TrainingModeSelectorRow(
            selectedMode = ll.mode,
            onSelectMode = viewModel::selectLastLayerMode,
        )

        val shownCube = if (ll.mode == DrillInteractionMode.LEARN_DEMO) ll.demoCubeState else ll.practiceCubeState
        val allowTurns = ll.mode == DrillInteractionMode.PRACTICE || ll.mode == DrillInteractionMode.CHALLENGE
        val llGuideMove = when (ll.mode) {
            DrillInteractionMode.LEARN_DEMO -> ll.demoMoves.getOrNull(ll.demoStepIndex)
            DrillInteractionMode.PRACTICE -> ll.demoMoves.getOrNull(ll.practiceMoves.size)
            else -> null
        }

        TrainingCubeViewport(
            cubeState = shownCube,
            appearance = appearance,
            cameraState = uiState.cameraState,
            interactionMode = uiState.interactionMode,
            show2DNet = uiState.show2DNet,
            allowTurnMode = allowTurns && !ll.isSolved,
            activeAnimation = ll.activeAnimation,
            showFaceLabels = uiState.showFaceLabels,
            guideMove = llGuideMove,
            onToggleFaceLabels = viewModel::toggleFaceLabels,
            onCameraChanged = viewModel::updateCamera,
            onResetCamera = viewModel::resetCamera,
            onInteractionModeChange = viewModel::setInteractionMode,
            onToggle2DNet = viewModel::toggle2DNet,
            onGestureMove = viewModel::applyLastLayerParsedMove,
        )

        when (ll.mode) {
            DrillInteractionMode.LEARN_DEMO -> {
                DemoPlaybackControls(
                    stepIndex = ll.demoStepIndex,
                    totalSteps = ll.demoMoves.size,
                    isPlaying = ll.isDemoPlaying,
                    solutionText = spec.solutionNotation,
                    onPlayPause = viewModel::llPlayPauseDemo,
                    onStepBack = viewModel::llStepBackDemo,
                    onStepForward = viewModel::llStepForwardDemo,
                    onReplay = viewModel::llReplayDemo,
                )
                HairlinePanel {
                    Column(
                        modifier = Modifier.padding(SwiftCubeSpacing.Base),
                        verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
                    ) {
                        Text("Recognition Cue", style = MaterialTheme.typography.titleSmall)
                        Text(spec.recognitionCue, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("Ergonomic Execution Note", style = MaterialTheme.typography.titleSmall)
                        Text(spec.ergonomicNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            DrillInteractionMode.RECOGNIZE -> {
                RecognitionQuizPanel(
                    prompt = "Orbit the 3D cube and pick the matching ${spec.type.label} case:",
                    options = ll.recognitionOptions,
                    selectedIndex = ll.selectedRecognitionIndex,
                    submitted = ll.recognitionSubmitted,
                    isCorrect = ll.recognitionCorrect,
                    explanation = "${spec.code} · ${spec.name}: ${spec.recognitionCue}",
                    onSelectOption = viewModel::submitLastLayerRecognitionAnswer,
                )
            }
            DrillInteractionMode.PRACTICE,
            DrillInteractionMode.CHALLENGE,
            -> {
                if (ll.mode == DrillInteractionMode.PRACTICE) {
                    HairlinePanel {
                        Text(
                            text = "Algorithm: ${spec.solutionNotation}\nTip: ${spec.ergonomicNote}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(SwiftCubeSpacing.Base),
                        )
                    }
                }
                if (!ll.isSolved && ll.practiceMoves.isEmpty() && ll.recognitionElapsedMs == null) {
                    OutlinedButton(
                        onClick = viewModel::markLastLayerRecognized,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                            .testTag("ll_mark_recognized_btn"),
                    ) {
                        Text("Recognized! Mark Recognition Time & Start Exec", style = MaterialTheme.typography.labelLarge)
                    }
                } else if (ll.recognitionElapsedMs != null && !ll.isSolved) {
                    HairlinePanel {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = SwiftCubeSpacing.Base, vertical = SwiftCubeSpacing.Sm),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Recognition logged", style = MaterialTheme.typography.labelMedium)
                            Text("Rec ${TrainingViewModel.formatMs(ll.recognitionElapsedMs)}", style = MonoMetricStyle)
                        }
                    }
                }
                if (ll.isSolved) {
                    HairlinePanel {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(SwiftCubeSpacing.Base),
                            verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("${spec.code} Solved in ${ll.practiceMoves.size} moves!", style = MaterialTheme.typography.titleMedium)
                                StatusTag(label = TrainingViewModel.formatMs(ll.lastTotalMs ?: ll.elapsedMs), active = true)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
                            ) {
                                Text(
                                    text = "Rec: ${ll.recognitionElapsedMs?.let { TrainingViewModel.formatMs(it) } ?: "—"}",
                                    style = MonoMetricStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = "Exec: ${TrainingViewModel.formatMs(ll.executionElapsedMs ?: ll.elapsedMs)}",
                                    style = MonoMetricStyle,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
                TrainingMovePad(
                    tokens = spec.movePadTokens,
                    enabled = !ll.isSolved,
                    canUndo = ll.practiceMoves.isNotEmpty(),
                    onMove = viewModel::applyLastLayerMove,
                    onUndo = viewModel::undoLastLayerMove,
                    onReset = viewModel::resetLastLayerAttempt,
                )
                ProgressiveHintBox(
                    hints = spec.progressiveHints,
                    revealed = ll.hintsRevealed,
                    onRevealNext = viewModel::revealNextLastLayerHint,
                )
            }
        }

        if (llHistory.isNotEmpty()) {
            SectionHeader(title = "Recent OLL / PLL Practice", trailing = "${llHistory.size} shown")
            HairlinePanel {
                llHistory.forEachIndexed { idx, rec ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = SwiftCubeSpacing.Base, vertical = SwiftCubeSpacing.Sm),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(rec.title, style = MaterialTheme.typography.labelLarge)
                            Text(
                                text = rec.detail.ifBlank { rec.category.label },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = if (rec.durationMs > 0L) TrainingViewModel.formatMs(rec.durationMs) else if (rec.passed) "Pass" else "Retry",
                            style = MonoMetricStyle,
                        )
                    }
                    if (idx < llHistory.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(SwiftCubeSpacing.Sm))
    }
}

@Composable
internal fun DemoPlaybackControls(
    stepIndex: Int,
    totalSteps: Int,
    isPlaying: Boolean,
    solutionText: String,
    onPlayPause: () -> Unit,
    onStepBack: () -> Unit,
    onStepForward: () -> Unit,
    onReplay: () -> Unit,
) {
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
                Text("Step $stepIndex / $totalSteps", style = MaterialTheme.typography.labelMedium)
                Text(solutionText, style = MonoMetricStyle)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
            ) {
                OutlinedButton(
                    onClick = onStepBack,
                    enabled = stepIndex > 0,
                    modifier = Modifier.weight(1f).heightIn(min = SwiftCubeSpacing.MinTouchTarget),
                ) {
                    Icon(Icons.Outlined.SkipPrevious, contentDescription = "Previous step")
                }
                OutlinedButton(
                    onClick = onPlayPause,
                    modifier = Modifier
                        .weight(1.4f)
                        .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                        .testTag("training_demo_play_button"),
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                    )
                    Text(if (isPlaying) " Pause" else " Play")
                }
                OutlinedButton(
                    onClick = onStepForward,
                    enabled = stepIndex < totalSteps,
                    modifier = Modifier.weight(1f).heightIn(min = SwiftCubeSpacing.MinTouchTarget),
                ) {
                    Icon(Icons.Outlined.SkipNext, contentDescription = "Next step")
                }
                OutlinedButton(
                    onClick = onReplay,
                    modifier = Modifier.weight(1f).heightIn(min = SwiftCubeSpacing.MinTouchTarget),
                ) {
                    Icon(Icons.Outlined.Replay, contentDescription = "Replay")
                }
            }
        }
    }
}

@Composable
internal fun RecognitionQuizPanel(
    prompt: String,
    options: List<String>,
    selectedIndex: Int?,
    submitted: Boolean,
    isCorrect: Boolean,
    explanation: String,
    onSelectOption: (Int) -> Unit,
) {
    HairlinePanel {
        Column(
            modifier = Modifier.padding(SwiftCubeSpacing.Base),
            verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
        ) {
            Text(prompt, style = MaterialTheme.typography.titleSmall)
            options.forEachIndexed { idx, opt ->
                val picked = selectedIndex == idx
                Surface(
                    onClick = { if (!submitted) onSelectOption(idx) },
                    shape = MaterialTheme.shapes.small,
                    color = if (picked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                        .testTag("training_quiz_opt_$idx"),
                ) {
                    Text(
                        text = opt,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (picked) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(SwiftCubeSpacing.Md),
                    )
                }
            }
            if (submitted) {
                Text(
                    text = if (isCorrect) "Correct! $explanation" else "Not quite. $explanation",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
internal fun ProgressiveHintBox(
    hints: List<String>,
    revealed: Int,
    onRevealNext: () -> Unit,
) {
    HairlinePanel {
        Column(
            modifier = Modifier.padding(SwiftCubeSpacing.Base),
            verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Hints ($revealed / ${hints.size})", style = MaterialTheme.typography.titleSmall)
                OutlinedButton(
                    onClick = onRevealNext,
                    enabled = revealed < hints.size,
                    modifier = Modifier
                        .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                        .testTag("training_case_hint_button"),
                ) {
                    Text(if (revealed == 0) "Hint" else "Next Hint")
                }
            }
            hints.take(revealed).forEachIndexed { idx, line ->
                Text(
                    text = "• Hint ${idx + 1}: $line",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
