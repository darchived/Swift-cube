package com.example.methodbook

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.playground.CubeAppearanceConfig
import com.example.playground.CubeInteractionMode
import com.example.playground.InteractiveCube3D
import com.example.ui.components.HairlinePanel
import com.example.ui.components.KeyValueRow
import com.example.ui.components.SectionHeader
import com.example.ui.theme.MonoMetricStyle
import com.example.ui.theme.SwiftCubeSpacing

@Composable
internal fun MethodBookChallengesStatsTab(
    uiState: MethodBookUiState,
    viewModel: MethodBookViewModel,
    modifier: Modifier = Modifier,
) {
    val progress = uiState.progress
    val records = progress.lessonProgress.values
    val masteredCount = records.count { it.computeMasteryStatus() == MasteryStatus.MASTERED }
    val demonstratingCount = records.count { it.computeMasteryStatus() == MasteryStatus.DEMONSTRATING_UNDERSTANDING }
    val practicingCount = records.count { it.computeMasteryStatus() == MasteryStatus.PRACTICING }
    val needsReviewLessons = MethodBookCatalog.lessons.filter {
        progress.lessonProgress[it.id]?.computeMasteryStatus() == MasteryStatus.NEEDS_REVIEW
    }
    val independentTotal = records.sumOf { it.independentCompletions }
    val cleanTotal = records.sumOf { it.cleanChallengeCompletions }
    val dailyDone = uiState.todayDateKey in progress.dailyChallengeCompletedDates

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = SwiftCubeSpacing.Base, vertical = SwiftCubeSpacing.Md),
        verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Lg),
    ) {
        // Optional Daily Challenge
        Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
            SectionHeader(
                title = "Optional Daily Challenge",
                trailing = uiState.todayDateKey,
            )
            val daily = uiState.dailyChallenge
            HairlinePanel {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { viewModel.openMixedChallenge(daily.id, isDaily = true) }
                        .testTag("daily_challenge_card")
                        .padding(SwiftCubeSpacing.Base),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = daily.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = if (dailyDone) "Completed today" else "Tap to start",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Text(
                        text = "${daily.methodId.title} · ${daily.categoryLabel} · ${daily.cubeSize}×${daily.cubeSize}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = daily.prompt,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Personal Learning Statistics
        Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
            SectionHeader(title = "Personal Learning Statistics")
            HairlinePanel {
                KeyValueRow("Lessons Mastered", "$masteredCount / ${MethodBookCatalog.lessons.size}", showDivider = true)
                KeyValueRow("Demonstrating Understanding", "$demonstratingCount", showDivider = true)
                KeyValueRow("Practicing", "$practicingCount", showDivider = true)
                KeyValueRow("Needs Review", "${needsReviewLessons.size}", showDivider = true)
                KeyValueRow("Independent Solves (Total / 0-Hint)", "$independentTotal / $cleanTotal", showDivider = true)
                KeyValueRow("Practiced Algorithms", "${progress.practicedAlgorithmIds.size} / ${MethodBookCatalog.algorithms.size}", showDivider = false)
            }
        }

        // Review Recommendations
        if (needsReviewLessons.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                SectionHeader(title = "Recommended for Review")
                HairlinePanel {
                    needsReviewLessons.forEachIndexed { idx, lesson ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                .clickable { viewModel.openLesson(lesson.id, LessonStage.STAGE_C_CHALLENGE) }
                                .padding(SwiftCubeSpacing.Base),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(lesson.title, style = MaterialTheme.typography.titleSmall)
                                Text(lesson.methodId.title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null)
                        }
                        if (idx < needsReviewLessons.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            }
        }

        // Mixed Recognition & Application Challenges
        Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
            SectionHeader(
                title = "Mixed Practice & Challenges",
                trailing = "${progress.completedChallengeIds.size} / ${MethodBookCatalog.mixedChallenges.size}",
            )
            HairlinePanel {
                MethodBookCatalog.mixedChallenges.forEachIndexed { idx, spec ->
                    val done = spec.id in progress.completedChallengeIds
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 60.dp)
                                .clickable { viewModel.openMixedChallenge(spec.id, isDaily = false) }
                                .testTag("mixed_challenge_${spec.id}")
                                .padding(SwiftCubeSpacing.Base),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
                        ) {
                            Icon(
                                imageVector = if (done) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                contentDescription = if (done) "Completed" else "Pending",
                                modifier = Modifier.size(18.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = spec.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "${spec.categoryLabel} · ${spec.methodId.title} · ${spec.cubeSize}×${spec.cubeSize}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null)
                        }
                        if (idx < MethodBookCatalog.mixedChallenges.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            }
        }

        // Achievements for Demonstrated Skills (never awarded for passive clicks!)
        Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
            SectionHeader(
                title = "Skill Achievements",
                trailing = "${progress.unlockedAchievementIds.size} / ${MethodBookCatalog.achievements.size}",
            )
            HairlinePanel {
                MethodBookCatalog.achievements.forEachIndexed { idx, ach ->
                    val unlocked = ach.id in progress.unlockedAchievementIds
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(SwiftCubeSpacing.Base),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.EmojiEvents,
                                contentDescription = null,
                                tint = if (unlocked) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier.size(20.dp),
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = ach.title + if (unlocked) " · Unlocked" else "",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (unlocked) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = ach.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = "Requirement: ${ach.criterionLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        if (idx < MethodBookCatalog.achievements.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            }
        }

        // Recent Learning History
        Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
            SectionHeader(title = "Learning History")
            HairlinePanel {
                if (progress.history.isEmpty()) {
                    Text(
                        text = "Complete guided drills, independent challenges, or understanding checks to build your learning timeline.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(SwiftCubeSpacing.Base),
                    )
                } else {
                    progress.history.take(10).forEachIndexed { idx, entry ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = SwiftCubeSpacing.Base, vertical = SwiftCubeSpacing.Sm),
                        ) {
                            Text(entry.title, style = MaterialTheme.typography.titleSmall)
                            if (entry.detail.isNotBlank()) {
                                Text(entry.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        if (idx < progress.history.take(10).lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(SwiftCubeSpacing.Lg))
    }
}

@Composable
internal fun MixedChallengeWorkspace(
    spec: MixedChallengeSpec,
    uiState: MethodBookUiState,
    viewModel: MethodBookViewModel,
    appearance: CubeAppearanceConfig,
    modifier: Modifier = Modifier,
) {
    BackHandler { viewModel.closeMixedChallenge() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(horizontal = SwiftCubeSpacing.Xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = viewModel::closeMixedChallenge,
                modifier = Modifier.testTag("mixed_challenge_back"),
            ) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (uiState.activeMixedIsDaily) "Daily Challenge · ${spec.title}" else spec.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${spec.methodId.title} · ${spec.categoryLabel}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val isWide = maxWidth >= 680.dp
            val viewportHeight = (maxHeight * 0.36f).coerceIn(180.dp, 290.dp)

            if (isWide) {
                Row(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .padding(SwiftCubeSpacing.Md)
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium),
                    ) {
                        InteractiveCube3D(
                            cubeState = uiState.mixedCubeState,
                            appearance = appearance,
                            cameraState = uiState.cameraState,
                            onCameraChanged = viewModel::updateCamera,
                            interactionMode = CubeInteractionMode.ORBIT,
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
                            .weight(1f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                            .padding(SwiftCubeSpacing.Base),
                    ) {
                        MixedChallengeBody(spec, uiState, viewModel)
                    }
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(viewportHeight)
                            .padding(horizontal = SwiftCubeSpacing.Md, vertical = SwiftCubeSpacing.Sm)
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium),
                    ) {
                        InteractiveCube3D(
                            cubeState = uiState.mixedCubeState,
                            appearance = appearance,
                            cameraState = uiState.cameraState,
                            onCameraChanged = viewModel::updateCamera,
                            interactionMode = CubeInteractionMode.ORBIT,
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(SwiftCubeSpacing.Base),
                    ) {
                        MixedChallengeBody(spec, uiState, viewModel)
                    }
                }
            }
        }
    }
}

@Composable
private fun MixedChallengeBody(
    spec: MixedChallengeSpec,
    uiState: MethodBookUiState,
    viewModel: MethodBookViewModel,
) {
    Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md)) {
        HairlinePanel {
            Column(
                modifier = Modifier.padding(SwiftCubeSpacing.Base),
                verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
            ) {
                Text(spec.prompt, style = MaterialTheme.typography.bodyMedium)
                if (spec.isRecognitionQuiz) {
                    spec.quizOptions.forEachIndexed { idx, opt ->
                        val chosen = uiState.mixedQuizSelectedIndex == idx
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                .border(
                                    1.dp,
                                    if (chosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                    MaterialTheme.shapes.small,
                                )
                                .clickable { viewModel.selectMixedQuizOption(idx) }
                                .testTag("mixed_quiz_opt_$idx")
                                .padding(SwiftCubeSpacing.Md),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                        ) {
                            Icon(
                                imageVector = if (chosen) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(opt, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        }
                    }
                    if (uiState.mixedQuizSubmitted) {
                        val right = uiState.mixedQuizSelectedIndex == spec.correctOptionIndex
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Icon(
                                imageVector = if (right) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline,
                                contentDescription = null,
                                tint = if (right) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(spec.quizExplanation, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    Button(
                        onClick = viewModel::submitMixedQuiz,
                        enabled = uiState.mixedQuizSelectedIndex != null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                            .testTag("mixed_quiz_submit"),
                    ) {
                        Text(if (uiState.mixedCompleted) "Verified Correct" else "Submit Answer")
                    }
                } else {
                    val eval = uiState.mixedEvaluation
                    if (eval != null) {
                        Text(eval.statusLine, style = MonoMetricStyle)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                    ) {
                        OutlinedButton(
                            onClick = viewModel::undoMixedChallengeMove,
                            enabled = uiState.mixedUndoStack.isNotEmpty() && !uiState.mixedCompleted,
                            modifier = Modifier.heightIn(min = SwiftCubeSpacing.MinTouchTarget),
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = "Undo", modifier = Modifier.size(16.dp))
                        }
                        OutlinedButton(
                            onClick = viewModel::resetMixedChallenge,
                            modifier = Modifier.heightIn(min = SwiftCubeSpacing.MinTouchTarget),
                        ) {
                            Icon(Icons.Outlined.Replay, contentDescription = "Reset", modifier = Modifier.size(16.dp))
                        }
                        OutlinedButton(
                            onClick = viewModel::requestMixedHint,
                            enabled = uiState.mixedHintTier < spec.progressiveHints.size && !uiState.mixedCompleted,
                            modifier = Modifier.weight(1f).heightIn(min = SwiftCubeSpacing.MinTouchTarget),
                        ) {
                            Icon(Icons.Outlined.Lightbulb, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(4.dp))
                            Text("Hint (${uiState.mixedHintTier}/${spec.progressiveHints.size})")
                        }
                    }
                    if (uiState.mixedHintTier > 0) {
                        spec.progressiveHints.take(uiState.mixedHintTier).forEachIndexed { idx, hint ->
                            Text("Hint ${idx + 1}: $hint", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    val tokens = if (spec.cubeSize == 2) {
                        listOf("R", "R'", "R2", "U", "U'", "U2", "F", "F'", "F2", "B2")
                    } else {
                        listOf("R", "R'", "R2", "U", "U'", "U2", "F", "F'", "F2", "L", "L'", "L2", "D", "D'", "D2")
                    }
                    MovePadGrid(
                        tokens = tokens,
                        enabled = !uiState.mixedCompleted,
                        tagPrefix = "mixed_move_",
                        onMove = viewModel::performMixedChallengeMove,
                    )
                }
            }
        }
        Spacer(Modifier.height(SwiftCubeSpacing.Lg))
    }
}
