package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.ModuleSpec
import com.example.model.PlatformModules
import com.example.ui.components.ArchitecturalWireframe
import com.example.ui.components.HairlinePanel
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusTag
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.MonoMetricStyle
import com.example.ui.theme.SwiftCubeSpacing

@Composable
fun ModuleStatusScreen(
    module: ModuleSpec,
    onBack: (() -> Unit)?,
    onOpenStatistics: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = SwiftCubeSpacing.MaxContentWidth)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = SwiftCubeSpacing.Base, vertical = SwiftCubeSpacing.Lg),
            verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xl),
        ) {
            if (onBack != null) {
                SubScreenHeader(
                    title = module.title,
                    subtitle = module.shortDescription,
                    onBack = onBack,
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs)) {
                    Text(
                        text = module.title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = module.shortDescription,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Status strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StatusTag(
                    label = if (module.isImplemented) "Active" else stringResource(R.string.status_planned),
                    active = module.isImplemented,
                )
                Text(
                    text = stringResource(R.string.dest_roadmap_note, module.targetPhase),
                    style = MonoCodeStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // Architectural placeholder frame specifically honest about non-functional status
            if (module.id == "timer" || module.id == "playground_3d") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                        .background(
                            MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = MaterialTheme.shapes.medium,
                        )
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant,
                            shape = MaterialTheme.shapes.medium,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    ArchitecturalWireframe(modifier = Modifier.fillMaxSize())
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
                        modifier = Modifier
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .padding(horizontal = SwiftCubeSpacing.Base, vertical = SwiftCubeSpacing.Sm),
                    ) {
                        Text(
                            text = if (module.id == "timer") "—" else "3D",
                            style = MonoMetricStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = if (module.id == "timer") {
                                if (module.isImplemented) "Precision timer active" else "Timer engine scheduled for Phase 2"
                            } else {
                                "3D cube renderer scheduled for Phase 3"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Honest notice
            HairlinePanel {
                Column(
                    modifier = Modifier.padding(SwiftCubeSpacing.Base),
                    verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
                ) {
                    Text(
                        text = stringResource(R.string.dest_module_status_label).uppercase(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = if (module.isImplemented) {
                            "Active in ${module.targetPhase}."
                        } else {
                            stringResource(R.string.dest_not_implemented_notice)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            // Planned capabilities checklist
            Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                SectionHeader(title = stringResource(R.string.dest_planned_header))
                HairlinePanel {
                    module.plannedCapabilities.forEachIndexed { index, item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = SwiftCubeSpacing.Base, vertical = SwiftCubeSpacing.Md),
                            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Text(
                                text = (index + 1).toString().padStart(2, '0'),
                                style = MonoCodeStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = item,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (index < module.plannedCapabilities.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            }

            if (module.id == "timer" && onOpenStatistics != null) {
                OutlinedButton(
                    onClick = onOpenStatistics,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                        .testTag("timer_open_statistics_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.BarChart,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.size(SwiftCubeSpacing.Sm))
                    Text(
                        text = "View Statistics module status (${PlatformModules.findById("statistics")?.targetPhase ?: "Phase 2"})",
                    )
                }
            }

            Spacer(modifier = Modifier.height(SwiftCubeSpacing.Sm))
        }
    }
}
