package com.example.ui.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.AppVersion
import com.example.model.CubingDefaults
import com.example.model.ThemeMode
import com.example.ui.components.HairlinePanel
import com.example.ui.components.StatusTag
import com.example.ui.components.SwiftCubeBrandMark
import com.example.ui.theme.SwiftCubeSpacing

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    initialThemeMode: ThemeMode,
    initialEvent: String,
    initialMethod: String,
    onPreviewThemeMode: (ThemeMode) -> Unit,
    onComplete: (ThemeMode, String, String) -> Unit,
    onSkip: () -> Unit,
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
                            text = stringResource(R.string.brand_wordmark),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                    TextButton(
                        onClick = onSkip,
                        modifier = Modifier
                            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                            .testTag("onboarding_skip_button"),
                    ) {
                        Text(
                            text = stringResource(R.string.action_skip),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // Minimal progress indicator bars
                Spacer(modifier = Modifier.height(SwiftCubeSpacing.Base))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
                ) {
                    repeat(3) { index ->
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(2.dp),
                            color = if (index <= step) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            },
                            content = {},
                        )
                    }
                }

                Spacer(modifier = Modifier.height(SwiftCubeSpacing.Xxl))

                // Main content area
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(scrollState),
                ) {
                    AnimatedContent(
                        targetState = step,
                        label = "onboarding_step",
                    ) { currentStep ->
                        when (currentStep) {
                            0 -> OnboardingWelcomeStep()
                            1 -> OnboardingPreferencesStep(
                                selectedEvent = selectedEvent,
                                selectedMethod = selectedMethod,
                                onSelectEvent = { selectedEvent = it },
                                onSelectMethod = { selectedMethod = it },
                            )
                            else -> OnboardingAppearanceStep(
                                selectedTheme = selectedTheme,
                                onSelectTheme = { mode ->
                                    selectedTheme = mode
                                    onPreviewThemeMode(mode)
                                },
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(SwiftCubeSpacing.Base))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(modifier = Modifier.height(SwiftCubeSpacing.Base))

                // Navigation controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (step > 0) {
                        OutlinedButton(
                            onClick = { step -= 1 },
                            shape = MaterialTheme.shapes.small,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                .testTag("onboarding_back_button"),
                        ) {
                            Text(
                                text = stringResource(R.string.action_back),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                    Button(
                        onClick = {
                            if (step < 2) {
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
                            .testTag(if (step < 2) "onboarding_continue_button" else "onboarding_finish_button"),
                    ) {
                        Text(
                            text = stringResource(
                                if (step < 2) R.string.action_continue else R.string.action_finish,
                            ),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OnboardingWelcomeStep() {
    Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Base)) {
        StatusTag(label = AppVersion.displayVersion, active = false)
        Text(
            text = stringResource(R.string.onboarding_step_1_label),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = stringResource(R.string.onboarding_step_1_title),
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = stringResource(R.string.onboarding_step_1_body),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(SwiftCubeSpacing.Sm))
        HairlinePanel {
            Column(
                modifier = Modifier.padding(SwiftCubeSpacing.Base),
                verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
            ) {
                Text(
                    text = "PHASE 1 SCOPE",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "Brand identity, monochrome theme system, adaptive navigation, persistent local preferences, and honest module map.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text(
                    text = "Timer, scramble engine, 3D playground, solver, Method Book, training, accounts, and social features arrive in Phases 2–9.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OnboardingPreferencesStep(
    selectedEvent: String,
    selectedMethod: String,
    onSelectEvent: (String) -> Unit,
    onSelectMethod: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Base)) {
        Text(
            text = stringResource(R.string.onboarding_step_2_label),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = stringResource(R.string.onboarding_step_2_title),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = stringResource(R.string.onboarding_step_2_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(modifier = Modifier.height(SwiftCubeSpacing.Sm))
        Text(
            text = stringResource(R.string.onboarding_preferred_event).uppercase(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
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

        Spacer(modifier = Modifier.height(SwiftCubeSpacing.Sm))
        Text(
            text = stringResource(R.string.onboarding_preferred_method).uppercase(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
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

@Composable
private fun OnboardingAppearanceStep(
    selectedTheme: ThemeMode,
    onSelectTheme: (ThemeMode) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Base)) {
        Text(
            text = stringResource(R.string.onboarding_step_3_label),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = stringResource(R.string.onboarding_step_3_title),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = stringResource(R.string.onboarding_step_3_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(SwiftCubeSpacing.Sm))
        Text(
            text = stringResource(R.string.onboarding_theme_mode).uppercase(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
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
        Spacer(modifier = Modifier.height(SwiftCubeSpacing.Sm))
        HairlinePanel {
            Column(
                modifier = Modifier.padding(SwiftCubeSpacing.Base),
                verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
            ) {
                Text(
                    text = "Local preview only",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Selecting a mode updates the interface immediately and saves locally via DataStore.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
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
