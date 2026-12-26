package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.AppVersion
import com.example.model.CubingDefaults
import com.example.model.PlatformModules
import com.example.model.ThemeMode
import com.example.ui.AppUiState
import com.example.ui.components.HairlinePanel
import com.example.ui.components.KeyValueRow
import com.example.ui.components.SectionHeader
import com.example.ui.onboarding.SelectionChip
import com.example.ui.theme.SwiftCubeSpacing

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    uiState: AppUiState,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onSelectPreferredEvent: (String) -> Unit,
    onSelectPreferredMethod: (String) -> Unit,
    onReplayOnboarding: () -> Unit,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier,
    onOpenSignIn: () -> Unit = {},
    onOpenSignUp: () -> Unit = {},
    onSignOut: () -> Unit = {},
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
            Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs)) {
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "Local device preferences and build metadata.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // Account status & entry (honest guest vs authenticated state)
            Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                SectionHeader(title = "Account")
                HairlinePanel {
                    val profile = uiState.accountProfile
                    if (profile != null) {
                        KeyValueRow(
                            label = "Status",
                            value = "Signed in",
                            monoValue = false,
                        )
                        KeyValueRow(
                            label = "Username",
                            value = profile.username,
                        )
                        KeyValueRow(
                            label = "Email",
                            value = profile.email,
                            monoValue = false,
                        )
                        SettingsActionRow(
                            title = "Manage Account & Cloud Sync",
                            trailing = "Cloud",
                            onClick = { onNavigate(PlatformModules.ROUTE_ACCOUNT) },
                            testTag = "settings_open_account",
                            showDivider = true,
                        )
                        SettingsActionRow(
                            title = "Sign out",
                            trailing = "Google session",
                            onClick = onSignOut,
                            testTag = "settings_sign_out_button",
                            showDivider = false,
                        )
                    } else {
                        KeyValueRow(
                            label = "Session",
                            value = if (uiState.isGuest) "Guest (local only)" else "Signed out",
                            monoValue = false,
                        )
                        KeyValueRow(
                            label = "Online auth",
                            value = if (uiState.isAuthBackendConfigured) "Google Sign-In · Connected" else "Not connected yet",
                            monoValue = false,
                        )
                        SettingsActionRow(
                            title = "Sign In",
                            trailing = if (uiState.isAuthBackendConfigured) "Account" else "Preview",
                            onClick = onOpenSignIn,
                            testTag = "settings_open_sign_in",
                            showDivider = true,
                        )
                        SettingsActionRow(
                            title = "Create Account",
                            trailing = if (uiState.isAuthBackendConfigured) "Register" else "Preview",
                            onClick = onOpenSignUp,
                            testTag = "settings_open_sign_up",
                            showDivider = false,
                        )
                    }
                }
            }

            // Appearance (REAL DataStore-backed Light / Dark / System switcher)
            Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                SectionHeader(title = stringResource(R.string.settings_section_appearance))
                HairlinePanel {
                    Column(
                        modifier = Modifier.padding(SwiftCubeSpacing.Base),
                        verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
                    ) {
                        Text(
                            text = stringResource(R.string.settings_theme_label),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                        ) {
                            ThemeMode.entries.forEach { mode ->
                                SelectionChip(
                                    label = mode.label,
                                    selected = uiState.themeMode == mode,
                                    onClick = { onSelectThemeMode(mode) },
                                    modifier = Modifier.weight(1f),
                                    testTag = "settings_theme_${mode.storageKey}",
                                )
                            }
                        }
                        Text(
                            text = stringResource(R.string.settings_dynamic_color_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Cubing defaults (REAL DataStore persistence)
            Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                SectionHeader(title = stringResource(R.string.settings_section_preferences))
                HairlinePanel {
                    Column(
                        modifier = Modifier.padding(SwiftCubeSpacing.Base),
                        verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
                    ) {
                        Text(
                            text = stringResource(R.string.onboarding_preferred_event),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                            verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                        ) {
                            CubingDefaults.supportedEvents.forEach { event ->
                                SelectionChip(
                                    label = event,
                                    selected = uiState.preferredEvent == event,
                                    onClick = { onSelectPreferredEvent(event) },
                                    testTag = "settings_event_${event.replace(" ", "_")}",
                                )
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        Text(
                            text = stringResource(R.string.onboarding_preferred_method),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                            verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                        ) {
                            CubingDefaults.supportedMethods.forEach { method ->
                                SelectionChip(
                                    label = method,
                                    selected = uiState.preferredMethod == method,
                                    onClick = { onSelectPreferredMethod(method) },
                                    testTag = "settings_method_$method",
                                )
                            }
                        }
                    }
                }
            }

            // Navigation links
            HairlinePanel {
                SettingsActionRow(
                    title = "Global Theme Editor",
                    trailing = "App-wide",
                    onClick = { onNavigate(PlatformModules.ROUTE_THEME_EDITOR) },
                    testTag = "settings_open_theme_editor",
                    showDivider = true,
                )
                SettingsActionRow(
                    title = "Cube & playground appearance",
                    trailing = "Active",
                    onClick = { onNavigate(PlatformModules.ROUTE_PLAYGROUND_APPEARANCE) },
                    testTag = "settings_open_cube_appearance",
                    showDivider = true,
                )
                SettingsActionRow(
                    title = "Cube Solver",
                    trailing = "2×2 & 3×3",
                    onClick = { onNavigate(PlatformModules.ROUTE_SOLVER) },
                    testTag = "settings_open_solver",
                    showDivider = true,
                )
                SettingsActionRow(
                    title = "Method Book",
                    trailing = "Active",
                    onClick = { onNavigate(PlatformModules.ROUTE_METHOD_BOOK) },
                    testTag = "settings_open_method_book",
                    showDivider = true,
                )
                SettingsActionRow(
                    title = "Training Lab",
                    trailing = "Active",
                    onClick = { onNavigate(PlatformModules.ROUTE_TRAINING) },
                    testTag = "settings_open_training",
                    showDivider = true,
                )
                SettingsActionRow(
                    title = "SWIFT AI Assistant",
                    trailing = "Online + Offline",
                    onClick = { onNavigate(PlatformModules.ROUTE_ASSISTANT) },
                    testTag = "settings_open_assistant",
                    showDivider = true,
                )
                SettingsActionRow(
                    title = "Timer settings",
                    trailing = "Active",
                    onClick = { onNavigate(PlatformModules.ROUTE_TIMER_SETTINGS) },
                    testTag = "settings_open_timer_settings",
                    showDivider = true,
                )
                SettingsActionRow(
                    title = "Timer customization",
                    trailing = "Active",
                    onClick = { onNavigate(PlatformModules.ROUTE_TIMER_CUSTOMIZE) },
                    testTag = "settings_open_timer_customize",
                    showDivider = true,
                )
                SettingsActionRow(
                    title = stringResource(R.string.action_replay_onboarding),
                    trailing = "8 steps",
                    onClick = onReplayOnboarding,
                    testTag = "settings_replay_onboarding",
                    showDivider = true,
                )
                SettingsActionRow(
                    title = stringResource(R.string.dest_social_hub_title),
                    trailing = "Phases 7–9",
                    onClick = { onNavigate(PlatformModules.ROUTE_SOCIAL) },
                    testTag = "settings_open_social",
                    showDivider = true,
                )
                SettingsActionRow(
                    title = stringResource(R.string.action_view_roadmap),
                    trailing = "15 modules",
                    onClick = { onNavigate(PlatformModules.ROUTE_ROADMAP) },
                    testTag = "settings_open_roadmap",
                    showDivider = false,
                )
            }

            // Upcoming settings directory (honest status)
            Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                SectionHeader(title = stringResource(R.string.settings_section_planned))
                HairlinePanel {
                    val planned = listOf(
                        "Notifications" to "Phase 8",
                        "Privacy & security" to "Phase 8",
                        "Cloud backup & account export" to "Phase 8",
                        "Account, log out & Danger Area" to "Phase 7–8",
                    )
                    planned.forEachIndexed { idx, (label, phase) ->
                        KeyValueRow(
                            label = label,
                            value = phase,
                            monoValue = true,
                            showDivider = idx < planned.lastIndex,
                        )
                    }
                }
            }

            // Build metadata (reads real BuildConfig values)
            Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                SectionHeader(title = stringResource(R.string.settings_section_about))
                HairlinePanel {
                    KeyValueRow(
                        label = stringResource(R.string.settings_build_version),
                        value = AppVersion.displayVersion,
                    )
                    KeyValueRow(
                        label = "Gradle version",
                        value = "${AppVersion.versionName} (${AppVersion.versionCode})",
                    )
                    KeyValueRow(
                        label = stringResource(R.string.settings_package_id),
                        value = AppVersion.applicationId,
                    )
                    KeyValueRow(
                        label = stringResource(R.string.settings_phase),
                        value = AppVersion.CURRENT_PHASE,
                        monoValue = false,
                    )
                    Text(
                        text = stringResource(R.string.settings_signing_note),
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
private fun SettingsActionRow(
    title: String,
    trailing: String,
    onClick: () -> Unit,
    testTag: String,
    showDivider: Boolean,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .clickable(onClick = onClick)
                .testTag(testTag)
                .padding(horizontal = SwiftCubeSpacing.Base, vertical = SwiftCubeSpacing.Md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = trailing,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
        if (showDivider) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}
