package com.example.methodbook

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CompassCalibration
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.components.HairlinePanel
import com.example.ui.components.SectionHeader
import com.example.ui.theme.SwiftCubeSpacing

@Composable
internal fun MethodBookMethodsTab(
    uiState: MethodBookUiState,
    viewModel: MethodBookViewModel,
    modifier: Modifier = Modifier,
) {
    val activeMethod = uiState.selectedMethod
    val activeSubTrack = if (uiState.selectedSubTrack in activeMethod.subTracks) {
        uiState.selectedSubTrack
    } else {
        activeMethod.subTracks.first()
    }
    val allMethodLessons = MethodBookCatalog.lessonsForMethod(activeMethod)
    val subTrackLessons = MethodBookCatalog.lessonsForSubTrack(
        subTrack = activeSubTrack,
        cfopStageFilter = if (activeSubTrack == MethodSubTrack.NORMAL_CFOP) uiState.selectedCfopStage else null,
    )
    val masteredCount = allMethodLessons.count { lesson ->
        uiState.progress.lessonProgress[lesson.id]?.computeMasteryStatus() == MasteryStatus.MASTERED
    }
    val needsReviewLessons = MethodBookCatalog.lessons.filter { lesson ->
        uiState.progress.lessonProgress[lesson.id]?.computeMasteryStatus() == MasteryStatus.NEEDS_REVIEW
    }
    val sections = subTrackLessons.groupBy { it.sectionTitle }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = SwiftCubeSpacing.Base, vertical = SwiftCubeSpacing.Md),
        verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
    ) {
        // 1. Fresh Learn Book Home Header & Structured Method Cards
        val totalMastered = MethodBookCatalog.lessons.count { lesson ->
            uiState.progress.lessonProgress[lesson.id]?.computeMasteryStatus() == MasteryStatus.MASTERED
        }
        HairlinePanel(modifier = Modifier.testTag("learn_book_home_header")) {
            Column(
                modifier = Modifier.padding(SwiftCubeSpacing.Base),
                verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
            ) {
                Text(
                    text = "LEARN BOOK",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "Choose a solving method and learn by doing.",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Every lesson walks through Understand, Explore on 3D cube, Guided turns, Independent challenge, and Concept check — $totalMastered / ${MethodBookCatalog.lessons.size} mastered overall.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Structured Method Selector Row (preserves method_chip_* tags & covers Beginner, CFOP, Roux, ZZ, Petrus/Ortega)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
        ) {
            MethodBookCatalog.orderedMethods.forEach { method ->
                val selected = method == activeMethod
                val methodLessons = MethodBookCatalog.lessonsForMethod(method)
                val methodMastered = methodLessons.count { l ->
                    uiState.progress.lessonProgress[l.id]?.computeMasteryStatus() == MasteryStatus.MASTERED
                }
                val methodFraction = if (methodLessons.isNotEmpty()) {
                    methodMastered.toFloat() / methodLessons.size.toFloat()
                } else {
                    0f
                }
                Surface(
                    onClick = { viewModel.selectMethod(method) },
                    shape = MaterialTheme.shapes.medium,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    ),
                    modifier = Modifier
                        .heightIn(min = 84.dp)
                        .testTag("method_chip_${method.id}"),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "${method.orderIndex}. ${method.title}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                        )
                        Text(
                            text = "${method.difficultyLabel} · $methodMastered/${methodLessons.size}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) {
                                MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                        )
                        LinearProgressIndicator(
                            progress = { methodFraction },
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                            trackColor = if (selected) {
                                MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.25f)
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp),
                        )
                    }
                }
            }
        }

        // Sub-Track Selector inside Chosen Method
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
        ) {
            activeMethod.subTracks.forEach { track ->
                val selected = track == activeSubTrack
                Surface(
                    onClick = { viewModel.selectSubTrack(track) },
                    shape = MaterialTheme.shapes.small,
                    color = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        1.dp,
                        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    ),
                    modifier = Modifier
                        .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                        .testTag("subtrack_chip_${track.id}"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(horizontal = 12.dp),
                    ) {
                        Text(
                            text = track.title,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                        )
                        Text(
                            text = track.badge,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        // Interactive 3D Notation & Face Orientation Guide quick access
        OutlinedButton(
            onClick = { viewModel.setNotationGuideVisible(true) },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                .testTag("open_notation_guide_btn"),
        ) {
            Icon(
                imageVector = Icons.Outlined.CompassCalibration,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.size(8.dp))
            Text("3D Notation & Direction Guide (U/D/F/B/R/L, M/E/S, Groups)")
        }

        // Needs Review Banner (when real evidence triggers review)
        if (needsReviewLessons.isNotEmpty()) {
            val firstReview = needsReviewLessons.first()
            HairlinePanel {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                        .clickable { viewModel.openLesson(firstReview.id, LessonStage.STAGE_C_CHALLENGE) }
                        .testTag("method_needs_review_banner")
                        .padding(SwiftCubeSpacing.Base),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.WarningAmber,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Recommended Review (${needsReviewLessons.size})",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Revisit ${firstReview.title} to strengthen understanding.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Method & Track Overview Card
        HairlinePanel {
            Column(
                modifier = Modifier.padding(SwiftCubeSpacing.Base),
                verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
            ) {
                Text(
                    text = "${activeMethod.title} · ${activeSubTrack.title}",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = activeSubTrack.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
                ) {
                    Text(
                        text = activeMethod.difficultyLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "·",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = activeMethod.supportLevelLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = activeMethod.overview,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Prerequisites: ${activeMethod.prerequisites}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (activeMethod.limitationNote != null) {
                    Text(
                        text = "Scope note: ${activeMethod.limitationNote}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                val fraction = if (allMethodLessons.isNotEmpty()) masteredCount.toFloat() / allMethodLessons.size.toFloat() else 0f
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "${activeMethod.title} Mastery",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "$masteredCount / ${allMethodLessons.size} mastered",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                LinearProgressIndicator(
                    progress = { fraction },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        // Normal CFOP Stage Filter + 2-Look (Default) vs 1-Look Last Layer Switcher
        if (activeSubTrack == MethodSubTrack.NORMAL_CFOP) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
            ) {
                CfopStageChip(
                    label = "All Stages",
                    selected = uiState.selectedCfopStage == null,
                    tag = "cfop_stage_chip_all",
                    onClick = { viewModel.selectCfopStage(null) },
                )
                CfopNormalStage.entries.forEach { stage ->
                    CfopStageChip(
                        label = stage.label,
                        selected = uiState.selectedCfopStage == stage,
                        tag = "cfop_stage_chip_${stage.name.lowercase()}",
                        onClick = { viewModel.selectCfopStage(stage) },
                    )
                }
            }

            if (uiState.selectedCfopStage == CfopNormalStage.OLL ||
                uiState.selectedCfopStage == CfopNormalStage.PLL
            ) {
                val isOll = uiState.selectedCfopStage == CfopNormalStage.OLL
                val activeDepth = if (isOll) uiState.ollCourseDepth else uiState.pllCourseDepth
                val twoLookCount = if (isOll) 10 else 6
                val fullCount = if (isOll) 57 else 21
                val stageTag = if (isOll) "OLL" else "PLL"

                HairlinePanel {
                    Column(
                        modifier = Modifier.padding(SwiftCubeSpacing.Base),
                        verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                    ) {
                        Text(
                            text = if (isOll) {
                                "OLL COURSE PATHWAY (2-LOOK DEFAULT vs FULL 57)"
                            } else {
                                "PLL COURSE PATHWAY (2-LOOK DEFAULT vs FULL 21)"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                        ) {
                            LastLayerCourseDepth.entries.forEach { depth ->
                                val selected = activeDepth == depth
                                val shortLabel = if (depth == LastLayerCourseDepth.TWO_LOOK) {
                                    "2-Look Default ($twoLookCount algs)"
                                } else {
                                    "1-Look Full ($fullCount algs)"
                                }
                                Surface(
                                    onClick = {
                                        if (isOll) viewModel.setOllCourseDepth(depth) else viewModel.setPllCourseDepth(depth)
                                    },
                                    shape = MaterialTheme.shapes.small,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                        .testTag("cfop_ll_depth_${depth.name.lowercase()}"),
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
                                        Text(
                                            text = shortLabel,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }
                        Text(
                            text = if (activeDepth == LastLayerCourseDepth.TWO_LOOK) {
                                if (isOll) {
                                    "Recommended first: orient top edges first (3 cases: dot, line, L), then orient corners with 7 OCLL cases (Sune, Antisune, H, Pi, U, T, L)."
                                } else {
                                    "Recommended first: permute corners (2 cases: Aa/T/Jb & Y/E), then permute edges (4 EPLL cases: Ua, Ub, H, Z)."
                                }
                            } else {
                                "Full 1-Look speedsolving: recognize all $fullCount verified $stageTag patterns directly in one step with probability weights."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Button(
                            onClick = {
                                viewModel.openFilteredAlgorithms(
                                    methodId = LearningMethodId.CFOP,
                                    stageTag = stageTag,
                                    twoLookOnly = activeDepth == LastLayerCourseDepth.TWO_LOOK,
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                .testTag("cfop_open_ll_algs_btn"),
                        ) {
                            Text(
                                if (activeDepth == LastLayerCourseDepth.TWO_LOOK) {
                                    "Open 2-Look $stageTag Algorithms ($twoLookCount)"
                                } else {
                                    "Browse All $fullCount Verified $stageTag Algorithms"
                                },
                            )
                        }
                    }
                }
            }
        }

        // Sections & Lessons
        sections.forEach { (sectionTitle, sectionLessons) ->
            Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                SectionHeader(
                    title = sectionTitle,
                    trailing = "${sectionLessons.size} ${if (activeSubTrack == MethodSubTrack.ADVANCED_CFOP) "module" else "lesson"}${if (sectionLessons.size == 1) "" else "s"}",
                )
                HairlinePanel {
                    sectionLessons.forEachIndexed { idx, lesson ->
                        val rec = uiState.progress.lessonProgress[lesson.id]
                        val status = rec?.computeMasteryStatus() ?: MasteryStatus.NOT_STARTED
                        val isSaved = lesson.id in uiState.progress.savedLessonIds
                        val displayTitle = if (lesson.moduleNumber != null) {
                            "Module ${lesson.moduleNumber}: ${lesson.title}"
                        } else {
                            lesson.title
                        }
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 68.dp)
                                    .clickable { viewModel.openLesson(lesson.id) }
                                    .testTag("lesson_card_${lesson.id}")
                                    .padding(horizontal = SwiftCubeSpacing.Base, vertical = SwiftCubeSpacing.Md),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        if (status == MasteryStatus.MASTERED) {
                                            Icon(
                                                imageVector = Icons.Outlined.CheckCircle,
                                                contentDescription = "Mastered",
                                                modifier = Modifier.size(16.dp),
                                                tint = MaterialTheme.colorScheme.onSurface,
                                            )
                                        }
                                        Text(
                                            text = displayTitle,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                    Text(
                                        text = lesson.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    if (lesson.prerequisiteSummary.isNotBlank()) {
                                        Text(
                                            text = "Req: ${lesson.prerequisiteSummary}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = status.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (status == MasteryStatus.MASTERED) FontWeight.SemiBold else FontWeight.Normal,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = "· ${lesson.cubeSize}×${lesson.cubeSize} · ${lesson.demoAlgorithm}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { viewModel.toggleSavedLesson(lesson.id) },
                                    modifier = Modifier.testTag("lesson_list_save_${lesson.id}"),
                                ) {
                                    Icon(
                                        imageVector = if (isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                        contentDescription = if (isSaved) "Remove saved lesson" else "Save lesson",
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (idx < sectionLessons.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(SwiftCubeSpacing.Lg))
    }
}

@Composable
private fun CfopStageChip(
    label: String,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.small,
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
            .testTag(tag),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
        }
    }
}
