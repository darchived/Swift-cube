package com.example.training.trainer

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.components.HairlinePanel
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusTag
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.SwiftCubeSpacing

@Composable
fun TrainerMethodsView(
    workspace: TrainerWorkspaceUiState,
    onSelectMethodTrack: (TrainerMethodTrackId) -> Unit,
    onBackToMethodsList: () -> Unit,
    onOpenLesson: (TrainerLessonSpec, List<TrainerLessonSpec>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val progress = workspace.progress

    if (!workspace.isMethodDetailOpen) {
        // HTML-aligned Methods overview list (each method independent)
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
        ) {
            SectionHeader(
                title = "5 Ordered Speedcubing Methods",
                trailing = "Independent paths",
            )
            TrainerMethodTrackId.entries.forEachIndexed { idx, track ->
                val lessons = remember(track) { TrainerCatalog.methodLessonsByTrack[track].orEmpty() }
                val done = lessons.count { it.id in progress.completedMethodLessonIds }
                HairlinePanel {
                    Surface(
                        onClick = { onSelectMethodTrack(track) },
                        color = androidx.compose.ui.graphics.Color.Transparent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("trainer_method_${track.name.lowercase()}"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(SwiftCubeSpacing.Base),
                            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    StatusTag(label = "Path ${idx + 1}", active = done == lessons.size && lessons.isNotEmpty())
                                    StatusTag(label = "$done/${lessons.size} steps", active = done > 0)
                                }
                                Text(
                                    text = track.title,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = track.tagline,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                contentDescription = "Open ${track.title}",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }
        return
    }

    val activeTrack = workspace.selectedMethodTrack
    val trackLessons = remember(activeTrack) {
        TrainerCatalog.methodLessonsByTrack[activeTrack].orEmpty()
    }
    val completedInTrack = trackLessons.count { it.id in progress.completedMethodLessonIds }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
    ) {
        OutlinedButton(
            onClick = onBackToMethodsList,
            modifier = Modifier
                .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                .testTag("trainer_method_back_list"),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                contentDescription = "Back to methods",
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("Methods")
        }

        // Active track summary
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
                            text = activeTrack.title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = activeTrack.tagline,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    StatusTag(
                        label = "$completedInTrack/${trackLessons.size} Complete",
                        active = completedInTrack == trackLessons.size && trackLessons.isNotEmpty(),
                    )
                }
                LinearProgressIndicator(
                    progress = {
                        if (trackLessons.isEmpty()) 0f else completedInTrack.toFloat() / trackLessons.size.toFloat()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp),
                )
            }
        }

        // Ordered lesson cards
        trackLessons.forEachIndexed { idx, lesson ->
            val isDone = lesson.id in progress.completedMethodLessonIds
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
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            StatusTag(label = lesson.codeBadge, active = isDone)
                            StatusTag(label = lesson.groupLabel, active = false)
                        }
                        if (isDone) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CheckCircle,
                                    contentDescription = "Completed",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = "Done",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }

                    Text(
                        text = lesson.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = lesson.goalSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "Key Moves: ${lesson.solutionNotation}",
                        style = MonoCodeStyle,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Button(
                        onClick = { onOpenLesson(lesson, trackLessons) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                            .testTag("trainer_method_open_${lesson.id}"),
                    ) {
                        Text(if (isDone) "Review Step ${idx + 1}" else "Start 6-Stage Lesson")
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TrainerNotationsView(
    workspace: TrainerWorkspaceUiState,
    onSelectNotationGroup: (TrainerNotationGroupId) -> Unit,
    onOpenLesson: (TrainerLessonSpec, List<TrainerLessonSpec>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeGroup = workspace.selectedNotationGroup
    val lessons = remember(activeGroup) {
        TrainerCatalog.notationLessonsByGroup[activeGroup].orEmpty()
    }
    val progress = workspace.progress
    val doneInGroup = lessons.count { it.id in progress.completedNotationLessonIds }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
    ) {
        SectionHeader(
            title = "Interactive Move Notations",
            trailing = "Independent progress",
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
        ) {
            TrainerNotationGroupId.entries.forEach { group ->
                val selected = group == activeGroup
                val list = remember(group) { TrainerCatalog.notationLessonsByGroup[group].orEmpty() }
                val done = list.count { it.id in progress.completedNotationLessonIds }
                Surface(
                    onClick = { onSelectNotationGroup(group) },
                    shape = MaterialTheme.shapes.small,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(
                        1.dp,
                        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    ),
                    modifier = Modifier
                        .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                        .testTag("trainer_not_group_${group.name.lowercase()}"),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = group.title,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "$done / ${list.size}",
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
                            text = activeGroup.title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = activeGroup.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    StatusTag(label = "$doneInGroup/${lessons.size}", active = doneInGroup > 0)
                }
                LinearProgressIndicator(
                    progress = {
                        if (lessons.isEmpty()) 0f else doneInGroup.toFloat() / lessons.size.toFloat()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp),
                )
            }
        }

        lessons.forEach { lesson ->
            val isDone = lesson.id in progress.completedNotationLessonIds
            HairlinePanel {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(SwiftCubeSpacing.Base),
                    horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = if (isDone) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(48.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = lesson.codeBadge,
                                style = MonoCodeStyle.copy(fontWeight = FontWeight.Bold),
                                color = if (isDone) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = lesson.title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = lesson.recognitionCue,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Button(
                        onClick = { onOpenLesson(lesson, lessons) },
                        modifier = Modifier
                            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                            .testTag("trainer_not_open_${lesson.id}"),
                    ) {
                        Text(if (isDone) "Review" else "Learn")
                    }
                }
            }
        }
    }
}
