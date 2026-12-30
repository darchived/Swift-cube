package com.example.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.example.assistant.AssistantViewModel
import com.example.auth.AppFlowState
import com.example.auth.findActivity
import com.example.cameratimer.CameraTimerViewModel
import com.example.externaltimer.ExternalTimerViewModel
import com.example.methodbook.MethodBookViewModel
import com.example.personalization.ThemeViewModel
import com.example.playground.PlaygroundViewModel
import com.example.smartcube.SmartCubeViewModel
import com.example.social.CommunityProfileViewModel
import com.example.solver.SolverViewModel
import com.example.timer.ui.TimerViewModel
import com.example.training.TrainingViewModel
import com.example.ui.AppUiState
import com.example.ui.AppViewModel
import com.example.ui.auth.ActivationLinkScreen
import com.example.ui.auth.AuthEntryScreen
import com.example.ui.auth.ForgotPasswordScreen
import com.example.ui.auth.GoogleRegistrationScreen
import com.example.ui.auth.SignInScreen
import com.example.ui.auth.SignUpScreen
import com.example.ui.onboarding.OnboardingScreen
import com.example.ui.onboarding.WelcomeScreen

/**
 * Top-level state-driven router strictly separating:
 * FirstLaunch (Welcome) -> Onboarding (Tour) -> AuthenticationEntry ->
 * Google Sign-In / Sign In / Create Account / Forgot Password / Activation Link / Guest -> Dashboard.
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
    communityViewModel: CommunityProfileViewModel? = null,
    onImmersiveArChanged: (Boolean) -> Unit = {},
) {
    val context = LocalContext.current
    val activity = context.findActivity()

    when (val flow = uiState.flowState) {
        AppFlowState.Loading -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
            )
        }

        AppFlowState.FirstLaunch -> {
            WelcomeScreen(onContinue = viewModel::continueFromWelcome)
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

        AppFlowState.AuthenticationEntry,
        AppFlowState.LoggedOut,
        -> {
            LaunchedEffect(uiState.isAuthBackendConfigured) {
                if (uiState.isAuthBackendConfigured) {
                    viewModel.attemptSilentSignIn(activity)
                }
            }
            AuthEntryScreen(
                isBackendConfigured = uiState.isAuthBackendConfigured,
                backendNotice = uiState.backendStatusDetail,
                backendStatus = uiState.backendStatus,
                onSignIn = { viewModel.openSignIn(fromDashboard = false) },
                onCreateAccount = { viewModel.openSignUp(fromDashboard = false) },
                onContinueAsGuest = viewModel::continueAsGuest,
                onGoogleSignIn = { host -> viewModel.submitGoogleSignIn(host) },
                isLoading = uiState.isAuthLoading,
                errorMessage = uiState.authError,
                infoMessage = uiState.authInfo,
            )
        }

        AppFlowState.SigningIn -> {
            SignInScreen(
                isBackendConfigured = uiState.isAuthBackendConfigured,
                backendNotice = uiState.backendStatusDetail,
                backendStatus = uiState.backendStatus,
                isLoading = uiState.isAuthLoading,
                errorMessage = uiState.authError,
                infoMessage = uiState.authInfo,
                onSignIn = viewModel::submitSignIn,
                onGoogleSignIn = { viewModel.submitGoogleSignIn(activity) },
                onContinueAsGuest = viewModel::continueAsGuest,
                onForgotPassword = viewModel::openForgotPassword,
                onNavigateToSignUp = { viewModel.openSignUp() },
                onClearMessages = viewModel::clearAuthMessages,
                onBack = viewModel::backFromAuthSubScreen,
            )
        }

        AppFlowState.Registering -> {
            SignUpScreen(
                initialLanguageCode = uiState.preferredLanguage,
                isBackendConfigured = uiState.isAuthBackendConfigured,
                backendNotice = uiState.backendStatusDetail,
                backendStatus = uiState.backendStatus,
                isLoading = uiState.isAuthLoading,
                errorMessage = uiState.authError,
                infoMessage = uiState.authInfo,
                onCreateAccount = viewModel::submitRegistration,
                onSelectLanguage = viewModel::setPreferredLanguage,
                onGoogleSignIn = { viewModel.submitGoogleSignIn(activity) },
                onContinueAsGuest = viewModel::continueAsGuest,
                onClearMessages = viewModel::clearAuthMessages,
                onBack = viewModel::backFromAuthSubScreen,
            )
        }

        AppFlowState.ForgotPassword -> {
            ForgotPasswordScreen(
                isBackendConfigured = uiState.isAuthBackendConfigured,
                backendNotice = uiState.backendStatusDetail,
                backendStatus = uiState.backendStatus,
                isLoading = uiState.isAuthLoading,
                errorMessage = uiState.authError,
                infoMessage = uiState.authInfo,
                recoveryInstructions = uiState.recoveryInstructions,
                submittedUsername = uiState.recoveryUsername,
                onSubmitReset = viewModel::submitPasswordReset,
                onClearInstructions = viewModel::clearRecoveryInstructions,
                onClearMessages = viewModel::clearAuthMessages,
                onBack = viewModel::backFromAuthSubScreen,
            )
        }

        is AppFlowState.GoogleRegistration -> {
            GoogleRegistrationScreen(
                identity = flow.identity,
                isBackendConfigured = uiState.isAuthBackendConfigured,
                backendNotice = uiState.backendStatusDetail,
                backendStatus = uiState.backendStatus,
                isLoading = uiState.isAuthLoading,
                errorMessage = uiState.authError,
                onCompleteRegistration = viewModel::submitGoogleRegistration,
                onClearMessages = viewModel::clearAuthMessages,
                onBack = viewModel::backFromAuthSubScreen,
            )
        }

        is AppFlowState.EmailVerificationPending -> {
            ActivationLinkScreen(
                email = flow.email,
                status = flow.status,
                message = flow.message,
                isLoading = uiState.isAuthLoading,
                onResendLink = viewModel::resendActivationLink,
                onBackToAuthEntry = viewModel::backFromAuthSubScreen,
            )
        }

        AppFlowState.Guest,
        is AppFlowState.Authenticated,
        -> {
            val scopeKey = (flow as? AppFlowState.Authenticated)?.profile?.uid ?: "guest"
            key(scopeKey) {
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
                    communityViewModel = communityViewModel,
                    onSelectThemeMode = viewModel::setThemeMode,
                    onSelectPreferredEvent = viewModel::setPreferredEvent,
                    onSelectPreferredMethod = viewModel::setPreferredMethod,
                    onReplayOnboarding = viewModel::openOnboardingReplay,
                    onOpenSignIn = { viewModel.openSignIn(fromDashboard = true) },
                    onOpenSignUp = { viewModel.openSignUp(fromDashboard = true) },
                    onSignOut = viewModel::signOut,
                    onRefreshGuestSummary = viewModel::refreshGuestDataSummary,
                    onSaveDisplayName = viewModel::updateDisplayName,
                    onChangeUsername = viewModel::changeUsername,
                    onToggleNotifications = viewModel::toggleNotifications,
                    onSyncNow = { viewModel.syncCloudData(pullFromCloud = true) },
                    onMigrateGuestData = { viewModel.syncCloudData(pullFromCloud = false) },
                    onDeleteAccount = viewModel::deleteAccount,
                    onClearAuthMessages = viewModel::clearAuthMessages,
                    onCompleteHomeTour = viewModel::completeHomeTour,
                    onDeclineHomeTour = viewModel::declineHomeTour,
                    onReplayHomeTour = viewModel::requestReplayHomeTour,
                    onPickAvatar = viewModel::updateProfileAvatar,
                    onRemoveAvatar = viewModel::removeProfileAvatar,
                    onToggleCloudSync = viewModel::setCloudSyncEnabled,
                    onToggleOfflineOnlyAi = viewModel::setOfflineOnlyAssistant,
                    onImmersiveArChanged = onImmersiveArChanged,
                )
            }
        }
    }
}
