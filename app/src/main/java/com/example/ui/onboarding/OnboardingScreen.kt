package com.example.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.ViewInAr
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CubingDefaults
import com.example.model.ThemeMode
import com.example.ui.components.ArchitecturalWireframe
import com.example.ui.components.HairlinePanel
import com.example.ui.components.StatusTag
import com.example.ui.components.SwiftCubeBrandMark
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.MonoMetricStyle
import com.example.ui.theme.SwiftCubeSpacing

data class TourHighlightItem(
    val icon: ImageVector,
    val title: String,
    val description: String,
)

data class TourSectionSpec(
    val id: String,
    val indexLabel: String,
    val sectionName: String,
    val title: String,
    val body: String,
    val previewHeader: String,
    val previewMetric: String,
    val previewNote: String,
    val items: List<TourHighlightItem>,
)

/**
 * Unified 5-section product tour covering exactly:
 * Dashboard, Timer, Play, Learn, Settings.
 */
object SwiftTourSections {
    val all: List<TourSectionSpec> = listOf(
        TourSectionSpec(
            id = "dashboard",
            indexLabel = "01 / DASHBOARD",
            sectionName = "Dashboard",
            title = "Dashboard",
            body = "Your monochrome command center tracks real session metrics, quick launchers, and recent recorded solves.",
            previewHeader = "WORKSPACE OVERVIEW",
            previewMetric = "Ao5",
            previewNote = "Best single, averages, active event, and recent solves",
            items = listOf(
                TourHighlightItem(
                    icon = Icons.Outlined.Home,
                    title = "Live Metrics & Quick Launch",
                    description = "Jump straight into Timer, 3D Playground, Solver, Method Book, Training Lab, and SWIFT AI Assistant with zero fabricated numbers.",
                ),
            ),
        ),
        TourSectionSpec(
            id = "timer",
            indexLabel = "02 / TIMER",
            sectionName = "Timer",
            title = "Timer",
            body = "Competition-ready monotonic timing with WCA TNoodle scrambles, 2D/3D preview, penalties, sessions, and statistics.",
            previewHeader = "WCA TIMING",
            previewMetric = "0.00",
            previewNote = "1-finger or 2-finger hold-to-start, inspection, +2 / DNF",
            items = listOf(
                TourHighlightItem(
                    icon = Icons.Outlined.Timer,
                    title = "Precision Timing & Analytics",
                    description = "Optional WCA inspection, 1-finger or 2-finger activation, 2D default scramble preview, Camera Solve mode, external BLE timers, and Ao5/Ao12/Ao100 charts.",
                ),
            ),
        ),
        TourSectionSpec(
            id = "play",
            indexLabel = "03 / PLAY",
            sectionName = "Play",
            title = "Play",
            body = "Hands-on 3D cube manipulation and mathematical solving tools ready for every WCA cube size.",
            previewHeader = "3D PLAYGROUND & SOLVER",
            previewMetric = "2×2–7×7",
            previewNote = "Interactive orbit/turns, optimal 2×2 BFS & 3×3 Kociemba",
            items = listOf(
                TourHighlightItem(
                    icon = Icons.Outlined.ViewInAr,
                    title = "3D Playground & Cube Solver",
                    description = "Turn 2×2–7×7 cubes with undo/redo, algorithm playback, and presets — or scan/edit states and solve 2×2 and 3×3 cubes step by step.",
                ),
            ),
        ),
        TourSectionSpec(
            id = "learn",
            indexLabel = "04 / LEARN",
            sectionName = "Learn",
            title = "Learn",
            body = "Structured interactive lessons across Beginner LBL, CFOP, Roux, ZZ, Petrus, and Ortega paired with focused drills.",
            previewHeader = "METHOD BOOK & LAB",
            previewMetric = "6 TRACKS",
            previewNote = "Real scrambled starts, Ludo voice coach, and targeted drills",
            items = listOf(
                TourHighlightItem(
                    icon = Icons.AutoMirrored.Outlined.MenuBook,
                    title = "Method Book & Training Lab",
                    description = "Learn on a large interactive 3D cube with accurate piece highlighting, sequential Ludo voice guidance, Cross/F2L/OLL/PLL trainers, and mastery tracking.",
                ),
            ),
        ),
        TourSectionSpec(
            id = "settings",
            indexLabel = "05 / SETTINGS",
            sectionName = "Settings",
            title = "Settings",
            body = "Personalize your theme, defaults, timer controls, Firebase account sync, privacy, and backup preferences.",
            previewHeader = "ACCOUNT & PREFERENCES",
            previewMetric = "SYNC",
            previewNote = "Google Sign-In, Cloud Firestore, Global Theme Editor, backups",
            items = listOf(
                TourHighlightItem(
                    icon = Icons.Outlined.Settings,
                    title = "Workspace Controls & Cloud Account",
                    description = "Manage light/dark monochrome themes, Google Sign-In, Cloud Firestore sync, AI Assistant privacy mode, JSON export/import, and tour replay.",
                ),
            ),
        ),
    )
}

private const val TOTAL_TOUR_STEPS = 5

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    initialThemeMode: ThemeMode,
    initialEvent: String,
    initialMethod: String,
    onPreviewThemeMode: (ThemeMode) -> Unit,
    onComplete: (ThemeMode, String, String) -> Unit,
    onSkip: () -> Unit,
    onBackFromFirstStep: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    var step by rememberSaveable { mutableIntStateOf(0) }
    var selectedEvent by rememberSaveable { mutableStateOf(initialEvent) }
    var selectedMethod by rememberSaveable { mutableStateOf(initialMethod) }
    var selectedTheme by rememberSaveable { mutableStateOf(initialThemeMode) }
    val scrollState = rememberScrollState()

    LaunchedEffect(step) {
        scrollState.scrollTo(0)
    }

    BackHandler(enabled = step > 0 || onBackFromFirstStep != null) {
        if (step > 0) {
            step -= 1
        } else {
            onBackFromFirstStep?.invoke()
        }
    }

    val sections = SwiftTourSections.all
    val safeStep = step.coerceIn(0, sections.lastIndex)

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 560.dp)
                    .padding(horizontal = SwiftCubeSpacing.Xl, vertical = SwiftCubeSpacing.Base),
            ) {
                // Top bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                    ) {
                        SwiftCubeBrandMark(
                            contentDescription = stringResource(R.string.cd_brand_mark),
                            size = 24.dp,
                        )
                        Text(
                            text = "${(safeStep + 1).toString().padStart(2, '0')} / ${TOTAL_TOUR_STEPS.toString().padStart(2, '0')}",
                            style = MonoCodeStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("onboarding_step_counter"),
                        )
                    }
                    TextButton(
                        onClick = onSkip,
                        modifier = Modifier
                            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                            .testTag("onboarding_skip_button"),
                    ) {
                        Text(
                            text = stringResource(R.string.action_skip_tour),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // Minimal progress indicator bars (exactly 5 sections)
                Spacer(modifier = Modifier.height(SwiftCubeSpacing.Sm))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
                ) {
                    repeat(TOTAL_TOUR_STEPS) { index ->
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(2.dp),
                            color = if (index <= safeStep) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            },
                            content = {},
                        )
                    }
                }

                Spacer(modifier = Modifier.height(SwiftCubeSpacing.Xl))

                // Main content area
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(scrollState),
                ) {
                    AnimatedContent(
                        targetState = safeStep,
                        transitionSpec = {
                            fadeIn(animationSpec = tween(180)) togetherWith fadeOut(animationSpec = tween(120))
                        },
                        label = "onboarding_step",
                    ) { currentIndex ->
                        val spec = sections[currentIndex]
                        Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Base)) {
                            OnboardingTourSectionCard(spec = spec)

                            if (spec.id == "settings") {
                                InlineDefaultsPanel(
                                    selectedEvent = selectedEvent,
                                    selectedMethod = selectedMethod,
                                    selectedTheme = selectedTheme,
                                    onSelectEvent = { selectedEvent = it },
                                    onSelectMethod = { selectedMethod = it },
                                    onSelectTheme = { mode ->
                                        selectedTheme = mode
                                        onPreviewThemeMode(mode)
                                    },
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(SwiftCubeSpacing.Base))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(modifier = Modifier.height(SwiftCubeSpacing.Base))

                // Navigation controls (Previous / Next / Finish)
                val isLastStep = safeStep == TOTAL_TOUR_STEPS - 1
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (safeStep > 0 || onBackFromFirstStep != null) {
                        OutlinedButton(
                            onClick = {
                                if (safeStep > 0) step -= 1 else onBackFromFirstStep?.invoke()
                            },
                            shape = MaterialTheme.shapes.small,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                .testTag("onboarding_back_button"),
                        ) {
                            Text(
                                text = stringResource(R.string.action_previous),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                    Button(
                        onClick = {
                            if (!isLastStep) {
                                step += 1
                            } else {
                                onComplete(selectedTheme, selectedEvent, selectedMethod)
                            }
                        },
                        shape = MaterialTheme.shapes.small,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                            .testTag(if (!isLastStep) "onboarding_continue_button" else "onboarding_finish_button"),
                    ) {
                        Text(
                            text = stringResource(
                                if (!isLastStep) R.string.action_next else R.string.action_finish,
                            ),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OnboardingTourSectionCard(spec: TourSectionSpec) {
    Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Base)) {
        Text(
            text = spec.indexLabel,
            style = MonoCodeStyle,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = spec.title,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.testTag("onboarding_section_title_${spec.id}"),
        )
        Text(
            text = spec.body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        // Restrained architectural preview frame
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(112.dp)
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
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .padding(horizontal = SwiftCubeSpacing.Base, vertical = SwiftCubeSpacing.Xs),
            ) {
                Text(
                    text = spec.previewHeader,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = spec.previewMetric,
                    style = MonoMetricStyle,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = spec.previewNote,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        HairlinePanel {
            spec.items.forEachIndexed { idx, item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(SwiftCubeSpacing.Base),
                    horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
                    verticalAlignment = Alignment.Top,
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .background(
                                MaterialTheme.colorScheme.surfaceContainer,
                                shape = MaterialTheme.shapes.small,
                            )
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.outlineVariant,
                                shape = MaterialTheme.shapes.small,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            StatusTag(label = "Active", active = true)
                        }
                        Text(
                            text = item.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (idx < spec.items.lastIndex) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InlineDefaultsPanel(
    selectedEvent: String,
    selectedMethod: String,
    selectedTheme: ThemeMode,
    onSelectEvent: (String) -> Unit,
    onSelectMethod: (String) -> Unit,
    onSelectTheme: (ThemeMode) -> Unit,
) {
    HairlinePanel {
        Column(
            modifier = Modifier.padding(SwiftCubeSpacing.Base),
            verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
        ) {
            Text(
                text = "QUICK PREFERENCES",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Text(
                text = stringResource(R.string.onboarding_theme_mode),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
            ) {
                ThemeMode.entries.forEach { mode ->
                    SelectionChip(
                        label = mode.label,
                        selected = selectedTheme == mode,
                        onClick = { onSelectTheme(mode) },
                        modifier = Modifier.weight(1f),
                        testTag = "onboarding_theme_${mode.storageKey}",
                    )
                }
            }

            Text(
                text = stringResource(R.string.onboarding_preferred_event),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
            ) {
                CubingDefaults.supportedEvents.forEach { event ->
                    SelectionChip(
                        label = event,
                        selected = selectedEvent == event,
                        onClick = { onSelectEvent(event) },
                        testTag = "onboarding_event_${event.replace(" ", "_")}",
                    )
                }
            }

            Text(
                text = stringResource(R.string.onboarding_preferred_method),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
            ) {
                CubingDefaults.supportedMethods.forEach { method ->
                    SelectionChip(
                        label = method,
                        selected = selectedMethod == method,
                        onClick = { onSelectMethod(method) },
                        testTag = "onboarding_method_$method",
                    )
                }
            }
        }
    }
}

@Composable
fun SelectionChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null,
) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.small,
        color = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant
            },
        ),
        modifier = modifier
            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
            .let { if (testTag != null) it.testTag(testTag) else it },
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = SwiftCubeSpacing.Base, vertical = SwiftCubeSpacing.Sm),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                maxLines = 1,
            )
        }
    }
}
