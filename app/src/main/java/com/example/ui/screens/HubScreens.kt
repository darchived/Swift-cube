package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.ModuleGroup
import com.example.model.ModuleSpec
import com.example.model.PlatformModules
import com.example.ui.components.HairlinePanel
import com.example.ui.components.ModuleDirectoryRow
import com.example.ui.components.SectionHeader
import com.example.ui.theme.SwiftCubeSpacing

@Composable
fun PlayHubScreen(
    onOpenModule: (ModuleSpec) -> Unit,
    modifier: Modifier = Modifier,
) {
    ModuleHubTemplate(
        title = stringResource(R.string.dest_play_hub_title),
        subtitle = stringResource(R.string.dest_play_hub_subtitle),
        sectionLabel = "Tools · Phases 2–4",
        modules = PlatformModules.playModules,
        onOpenModule = onOpenModule,
        modifier = modifier,
    )
}

@Composable
fun LearnHubScreen(
    onOpenModule: (ModuleSpec) -> Unit,
    modifier: Modifier = Modifier,
) {
    ModuleHubTemplate(
        title = stringResource(R.string.dest_learn_hub_title),
        subtitle = stringResource(R.string.dest_learn_hub_subtitle),
        sectionLabel = "Curriculum · Phases 5–6",
        modules = PlatformModules.learnModules,
        onOpenModule = onOpenModule,
        modifier = modifier,
    )
}

@Composable
fun SocialHubScreen(
    onOpenModule: (ModuleSpec) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ModuleHubTemplate(
        title = stringResource(R.string.dest_social_hub_title),
        subtitle = stringResource(R.string.dest_social_hub_subtitle),
        sectionLabel = "Ecosystem · Phases 7–9",
        modules = PlatformModules.socialModules,
        onOpenModule = onOpenModule,
        onBack = onBack,
        modifier = modifier,
    )
}

@Composable
fun RoadmapScreen(
    onOpenModule: (ModuleSpec) -> Unit,
    onBack: () -> Unit,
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
            SubScreenHeader(
                title = stringResource(R.string.action_view_roadmap),
                subtitle = "Architectural map of all 15 SWIFT CUBE destinations and their target delivery phase.",
                onBack = onBack,
            )

            ModuleGroup.entries.forEach { group ->
                val items = PlatformModules.all.filter { it.group == group }
                if (items.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                        SectionHeader(
                            title = group.label,
                            trailing = "${items.size}",
                        )
                        HairlinePanel {
                            items.forEachIndexed { idx, spec ->
                                ModuleDirectoryRow(
                                    module = spec,
                                    onClick = { onOpenModule(spec) },
                                    showDivider = idx < items.lastIndex,
                                )
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(SwiftCubeSpacing.Sm))
        }
    }
}

@Composable
private fun ModuleHubTemplate(
    title: String,
    subtitle: String,
    sectionLabel: String,
    modules: List<ModuleSpec>,
    onOpenModule: (ModuleSpec) -> Unit,
    onBack: (() -> Unit)? = null,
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
                SubScreenHeader(title = title, subtitle = subtitle, onBack = onBack)
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                SectionHeader(title = sectionLabel)
                HairlinePanel {
                    modules.forEachIndexed { idx, spec ->
                        ModuleDirectoryRow(
                            module = spec,
                            onClick = { onOpenModule(spec) },
                            showDivider = idx < modules.lastIndex,
                        )
                    }
                }
            }

            if (modules.any { !it.isImplemented }) {
                HairlinePanel {
                    Text(
                        text = if (modules.any { it.isImplemented }) {
                            "Planned modules shown above are not implemented yet. No simulated data or mock actions are active."
                        } else {
                            stringResource(R.string.dest_not_implemented_notice)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(SwiftCubeSpacing.Base),
                    )
                }
            }

            Spacer(modifier = Modifier.height(SwiftCubeSpacing.Sm))
        }
    }
}

@Composable
fun SubScreenHeader(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                    .testTag("subscreen_back_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = stringResource(R.string.cd_navigate_back),
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(22.dp),
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
