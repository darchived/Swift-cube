package com.example.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import com.example.archive.ConfigArchiveViewModel
import com.example.assistant.AssistantViewModel
import com.example.auth.AppFlowState
import com.example.cameratimer.CameraTimerViewModel
import com.example.externaltimer.ExternalTimerViewModel
import com.example.methodbook.MethodBookViewModel
import com.example.music.MusicPlayerViewModel
import com.example.personalization.ThemeViewModel
import com.example.playground.PlaygroundViewModel
import com.example.smartcube.SmartCubeViewModel
import com.example.social.CommunityProfileViewModel
import com.example.solver.SolverViewModel
import com.example.timer.ui.TimerViewModel
import com.example.training.TrainingViewModel
import com.example.ui.AppUiState
import com.example.ui.AppViewModel
import com.example.ui.onboarding.OnboardingScreen
import com.example.ui.onboarding.WelcomeScreen

/**
 * Top-level state-driven router for V1.0.0 local-first experience:
 * FirstLaunch (Welcome) -> Onboarding (5-step V1.0.0 tour) -> Local Dashboard (with spotlight tour).
 * Zero accounts, profiles, passwords, or Google Sign-In.
 */
@Composable
fun SwiftCubeRootRouter(
    uiState: AppUiState,
    viewModel: AppViewModel,
    timerViewModel: TimerViewModel? = null,
    themeViewModel: ThemeViewModel? = null,
    assistantViewModel: AssistantViewModel? = null,
    playgroundViewModel: PlaygroundViewModel? = null,
    solverViewModel: SolverViewModel? = null,
    methodBookViewModel: MethodBookViewModel? = null,
    trainingViewModel: TrainingViewModel? = null,
    cameraTimerViewModel: CameraTimerViewModel? = null,
    externalTimerViewModel: ExternalTimerViewModel? = null,
    smartCubeViewModel: SmartCubeViewModel? = null,
    musicPlayerViewModel: MusicPlayerViewModel? = null,
    configArchiveViewModel: ConfigArchiveViewModel? = null,
    communityViewModel: CommunityProfileViewModel? = null,
    onImmersiveArChanged: (Boolean) -> Unit = {},
) {
    when (val flow = uiState.flowState) {
        AppFlowState.Loading -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
            )
        }

        AppFlowState.FirstLaunch -> {
            WelcomeScreen(
                onContinue = viewModel::continueFromWelcome,
                onSkip = viewModel::skipOnboarding,
            )
        }

        is AppFlowState.Onboarding -> {
            OnboardingScreen(
                initialThemeMode = uiState.themeMode,
                initialEvent = uiState.preferredEvent,
                initialMethod = uiState.preferredMethod,
                onPreviewThemeMode = viewModel::setThemeMode,
                onComplete = viewModel::completeOnboarding,
                onSkip = viewModel::skipOnboarding,
                onBackFromFirstStep = if (!flow.isReplay) viewModel::returnToWelcome else null,
            )
        }

        else -> {
            key("local_workspace") {
                SwiftCubeAppShell(
                    uiState = uiState,
                    timerViewModel = timerViewModel,
                    themeViewModel = themeViewModel,
                    assistantViewModel = assistantViewModel,
                    playgroundViewModel = playgroundViewModel,
                    solverViewModel = solverViewModel,
                    methodBookViewModel = methodBookViewModel,
                    trainingViewModel = trainingViewModel,
                    cameraTimerViewModel = cameraTimerViewModel,
                    externalTimerViewModel = externalTimerViewModel,
                    smartCubeViewModel = smartCubeViewModel,
                    musicPlayerViewModel = musicPlayerViewModel,
                    configArchiveViewModel = configArchiveViewModel,
                    communityViewModel = communityViewModel,
                    onSelectThemeMode = viewModel::setThemeMode,
                    onSelectPreferredEvent = viewModel::setPreferredEvent,
                    onSelectPreferredMethod = viewModel::setPreferredMethod,
                    onReplayOnboarding = viewModel::openOnboardingReplay,
                    onToggleNotifications = viewModel::toggleNotifications,
                    onCompleteHomeTour = viewModel::completeHomeTour,
                    onDeclineHomeTour = viewModel::declineHomeTour,
                    onReplayHomeTour = viewModel::requestReplayHomeTour,
                    onToggleOfflineOnlyAi = viewModel::setOfflineOnlyAssistant,
                    onImmersiveArChanged = onImmersiveArChanged,
                )
            }
        }
    }
}
