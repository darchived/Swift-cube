package com.example.ui

import android.app.Activity
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.auth.AccountDeletionOutcome
import com.example.auth.AccountProfile
import com.example.auth.ActivationLinkStatus
import com.example.auth.AppFlowState
import com.example.auth.AuthRepository
import com.example.auth.AuthResult
import com.example.auth.AuthValidators
import com.example.auth.FirebaseAuthRepository
import com.example.auth.GoogleIdentity
import com.example.auth.GoogleSelectionResult
import com.example.auth.InteractiveGoogleAuthOutcome
import com.example.auth.RegistrationLanguages
import com.example.auth.SessionMode
import com.example.auth.UnconfiguredAuthRepository
import com.example.cloud.BackendDiagnostics
import com.example.cloud.BackendStatus
import com.example.cloud.ConnectivityObserver
import com.example.cloud.GuestDataMigrationManager
import com.example.cloud.GuestDataSummary
import com.example.cloud.MigrationResult
import com.example.cloud.resolveBackendDiagnostics
import com.example.core.AppVersion
import com.example.core.PreferencesRepository
import com.example.core.UserPreferences
import com.example.model.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private enum class AuthScreenStep {
    NONE,
    WELCOME_COMPLETED,
    AUTH_ENTRY,
    SIGN_IN,
    SIGN_UP,
    FORGOT_PASSWORD,
    GOOGLE_REGISTRATION,
    ACTIVATION_PENDING,
}

private data class TransientAuthState(
    val step: AuthScreenStep = AuthScreenStep.NONE,
    val returnToDashboardOnBack: Boolean = false,
    val replayOnboarding: Boolean = false,
    val replayHomeTour: Boolean = false,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val infoMessage: String? = null,
    val lastAuthFailure: String? = null,
    val verifiedProfile: AccountProfile? = null,
    val pendingActivationEmail: String? = null,
    val activationStatus: ActivationLinkStatus = ActivationLinkStatus.PENDING,
    val pendingGoogleIdentity: GoogleIdentity? = null,
    val recoveryInstructions: String? = null,
    val recoveryUsername: String? = null,
    val profileDisplayName: String = "",
    val notificationsEnabled: Boolean = false,
    val isCloudOnline: Boolean = false,
    val isSyncing: Boolean = false,
    val syncStatusMessage: String? = null,
    val guestDataSummary: GuestDataSummary = GuestDataSummary(),
)

data class AppUiState(
    val isLoaded: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val onboardingCompleted: Boolean = false,
    val showOnboardingReplay: Boolean = false,
    val homeTourPrompted: Boolean = false,
    val homeTourCompleted: Boolean = false,
    val replayHomeTourRequested: Boolean = false,
    val profileAvatarPath: String? = null,
    val cloudSyncEnabled: Boolean = true,
    val offlineOnlyAssistant: Boolean = false,
    val sessionMode: SessionMode = SessionMode.LOGGED_OUT,
    val preferredLanguage: String = RegistrationLanguages.DEFAULT_CODE,
    val preferredEvent: String = "3×3×3",
    val preferredMethod: String = "Beginner",
    val isAuthBackendConfigured: Boolean = false,
    val authBackendNotice: String = "",
    val backendDiagnostics: BackendDiagnostics? = null,
    val accountProfile: AccountProfile? = null,
    val flowState: AppFlowState = AppFlowState.Loading,
    val isAuthLoading: Boolean = false,
    val authError: String? = null,
    val authInfo: String? = null,
    val pendingActivationEmail: String? = null,
    val activationStatus: ActivationLinkStatus = ActivationLinkStatus.PENDING,
    val recoveryInstructions: String? = null,
    val recoveryUsername: String? = null,
    val profileDisplayName: String = "",
    val notificationsEnabled: Boolean = false,
    val isCloudOnline: Boolean = false,
    val isSyncing: Boolean = false,
    val syncStatusMessage: String? = null,
    val guestDataSummary: GuestDataSummary = GuestDataSummary(),
) {
    val isGuest: Boolean
        get() = flowState is AppFlowState.Guest

    val isAuthenticated: Boolean
        get() = flowState is AppFlowState.Authenticated

    val shouldShowOnboarding: Boolean
        get() = flowState is AppFlowState.Onboarding

    val resolvedBackendDiagnostics: BackendDiagnostics
        get() = backendDiagnostics ?: resolveBackendDiagnostics(
            packageName = AppVersion.applicationId,
            firebaseAppInitialized = isAuthBackendConfigured,
            firestoreAvailable = isAuthBackendConfigured,
            authAvailable = isAuthBackendConfigured,
            isOnline = isCloudOnline,
            isAuthenticated = accountProfile != null,
            isConnecting = isAuthLoading,
            lastAuthFailure = authError,
            availabilityReason = authBackendNotice.takeIf { it.isNotBlank() && !isAuthBackendConfigured },
        )

    val backendStatus: BackendStatus
        get() = resolvedBackendDiagnostics.status

    val backendStatusDetail: String
        get() = resolvedBackendDiagnostics.detailMessage
}

class AppViewModel(
    private val preferencesRepository: PreferencesRepository,
    private val authRepository: AuthRepository = UnconfiguredAuthRepository(),
    private val guestDataMigrationManager: GuestDataMigrationManager? = null,
    private val connectivityObserver: ConnectivityObserver? = null,
    private val packageName: String = AppVersion.applicationId,
    private val firebaseInitialized: Boolean? = null,
    private val firestoreAvailable: Boolean? = null,
    private val backendAvailabilityReason: String? = null,
) : ViewModel() {

    private fun safeCurrentUser(): AccountProfile? = try {
        authRepository.currentUser()
    } catch (_: Throwable) {
        null
    }

    private fun safeIsOnlineNow(): Boolean = try {
        connectivityObserver?.isOnlineNow() ?: false
    } catch (_: Throwable) {
        false
    }

    private fun buildBackendDiagnostics(
        isOnline: Boolean,
        isAuthenticated: Boolean = safeCurrentUser() != null,
        isConnecting: Boolean = false,
        lastAuthFailure: String? = null,
    ): BackendDiagnostics {
        val fbInit = firebaseInitialized ?: authRepository.isBackendConfigured
        val fsAvail = firestoreAvailable ?: authRepository.isBackendConfigured
        return resolveBackendDiagnostics(
            packageName = packageName,
            firebaseAppInitialized = fbInit,
            firestoreAvailable = fsAvail,
            authAvailable = authRepository.isBackendConfigured,
            isOnline = isOnline,
            isAuthenticated = isAuthenticated,
            isConnecting = isConnecting,
            lastAuthFailure = lastAuthFailure,
            availabilityReason = backendAvailabilityReason ?: authRepository.statusNotice,
        )
    }

    private val initialProfile = safeCurrentUser()

    private val transientState = MutableStateFlow(
        TransientAuthState(
            verifiedProfile = initialProfile,
            profileDisplayName = initialProfile?.username.orEmpty(),
            isCloudOnline = safeIsOnlineNow(),
        ),
    )

    private var removeAuthListener: (() -> Unit)? = null
    private var silentSignInAttempted = false

    init {
        val fbAuth = authRepository as? FirebaseAuthRepository
        if (fbAuth != null) {
            runCatching {
                removeAuthListener = fbAuth.observeAuthState { profile ->
                    transientState.value = transientState.value.copy(
                        verifiedProfile = profile,
                        profileDisplayName = runCatching { fbAuth.currentCloudProfile()?.displayName }.getOrNull()
                            ?: profile?.username.orEmpty(),
                        notificationsEnabled = runCatching { fbAuth.currentCloudProfile()?.notificationsEnabled }.getOrNull()
                            ?: false,
                    )
                }
            }
            if (safeCurrentUser() != null) {
                viewModelScope.launch {
                    val cloud = runCatching { fbAuth.refreshCloudProfile() }.getOrNull()
                    if (cloud != null) {
                        transientState.value = transientState.value.copy(
                            verifiedProfile = cloud.toAccountProfile(),
                            profileDisplayName = cloud.displayName,
                            notificationsEnabled = cloud.notificationsEnabled,
                        )
                    }
                }
            }
        }
        connectivityObserver?.let { observer ->
            viewModelScope.launch {
                try {
                    observer.isOnline.collect { online ->
                        transientState.value = transientState.value.copy(isCloudOnline = online)
                    }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (_: Throwable) {
                    transientState.value = transientState.value.copy(isCloudOnline = false)
                }
            }
        }
    }

    override fun onCleared() {
        runCatching { removeAuthListener?.invoke() }
        removeAuthListener = null
        super.onCleared()
    }

    val uiState: StateFlow<AppUiState> = combine(
        preferencesRepository.preferences,
        transientState,
    ) { prefs: UserPreferences, transient: TransientAuthState ->
        val activeProfile = transient.verifiedProfile ?: safeCurrentUser()
        val effectiveSessionMode = when {
            activeProfile != null -> SessionMode.AUTHENTICATED
            prefs.sessionMode == SessionMode.GUEST -> SessionMode.GUEST
            else -> SessionMode.LOGGED_OUT
        }

        val flowState: AppFlowState = when {
            transient.replayOnboarding -> AppFlowState.Onboarding(isReplay = true)
            !prefs.onboardingCompleted -> {
                if (transient.step == AuthScreenStep.WELCOME_COMPLETED) {
                    AppFlowState.Onboarding(isReplay = false)
                } else {
                    AppFlowState.FirstLaunch
                }
            }
            transient.step == AuthScreenStep.SIGN_IN -> AppFlowState.SigningIn
            transient.step == AuthScreenStep.SIGN_UP -> AppFlowState.Registering
            transient.step == AuthScreenStep.FORGOT_PASSWORD -> AppFlowState.ForgotPassword
            transient.step == AuthScreenStep.GOOGLE_REGISTRATION && transient.pendingGoogleIdentity != null ->
                AppFlowState.GoogleRegistration(transient.pendingGoogleIdentity)
            transient.step == AuthScreenStep.ACTIVATION_PENDING -> AppFlowState.EmailVerificationPending(
                email = transient.pendingActivationEmail.orEmpty(),
                status = transient.activationStatus,
                message = transient.errorMessage ?: transient.infoMessage,
            )
            transient.step == AuthScreenStep.AUTH_ENTRY -> AppFlowState.AuthenticationEntry
            activeProfile != null -> AppFlowState.Authenticated(activeProfile)
            effectiveSessionMode == SessionMode.GUEST -> AppFlowState.Guest
            else -> AppFlowState.AuthenticationEntry
        }

        AppUiState(
            isLoaded = true,
            themeMode = prefs.themeMode,
            onboardingCompleted = prefs.onboardingCompleted,
            showOnboardingReplay = transient.replayOnboarding,
            homeTourPrompted = prefs.homeTourPrompted,
            homeTourCompleted = prefs.homeTourCompleted,
            replayHomeTourRequested = transient.replayHomeTour,
            profileAvatarPath = prefs.profileAvatarPath,
            cloudSyncEnabled = prefs.cloudSyncEnabled,
            offlineOnlyAssistant = prefs.offlineOnlyAssistant,
            sessionMode = effectiveSessionMode,
            preferredLanguage = prefs.preferredLanguage,
            preferredEvent = prefs.preferredEvent,
            preferredMethod = prefs.preferredMethod,
            isAuthBackendConfigured = authRepository.isBackendConfigured,
            authBackendNotice = authRepository.statusNotice,
            backendDiagnostics = buildBackendDiagnostics(
                isOnline = transient.isCloudOnline,
                isAuthenticated = activeProfile != null,
                isConnecting = transient.isLoading || transient.isSyncing,
                lastAuthFailure = transient.lastAuthFailure,
            ),
            accountProfile = activeProfile,
            flowState = flowState,
            isAuthLoading = transient.isLoading,
            authError = transient.errorMessage,
            authInfo = transient.infoMessage,
            pendingActivationEmail = transient.pendingActivationEmail,
            activationStatus = transient.activationStatus,
            recoveryInstructions = transient.recoveryInstructions,
            recoveryUsername = transient.recoveryUsername,
            profileDisplayName = transient.profileDisplayName.ifBlank { activeProfile?.username.orEmpty() },
            notificationsEnabled = if (activeProfile != null) transient.notificationsEnabled else prefs.localNotificationsEnabled,
            isCloudOnline = transient.isCloudOnline,
            isSyncing = transient.isSyncing,
            syncStatusMessage = transient.syncStatusMessage,
            guestDataSummary = transient.guestDataSummary,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = AppUiState(
            isLoaded = false,
            isAuthBackendConfigured = authRepository.isBackendConfigured,
            authBackendNotice = authRepository.statusNotice,
            backendDiagnostics = buildBackendDiagnostics(safeIsOnlineNow()),
        ),
    )

    fun setThemeMode(themeMode: ThemeMode) {
        viewModelScope.launch {
            preferencesRepository.setThemeMode(themeMode)
        }
    }

    fun setPreferredEvent(event: String) {
        viewModelScope.launch {
            preferencesRepository.setPreferredEvent(event)
        }
    }

    fun setPreferredMethod(method: String) {
        viewModelScope.launch {
            preferencesRepository.setPreferredMethod(method)
        }
    }

    fun setPreferredLanguage(languageCode: String) {
        viewModelScope.launch {
            preferencesRepository.setPreferredLanguage(languageCode)
        }
    }

    // ---- Phase 8: First-Time Guided Tour, Avatar, Privacy & Sync Controls ----

    fun completeHomeTour() {
        transientState.value = transientState.value.copy(replayHomeTour = false)
        viewModelScope.launch {
            preferencesRepository.setHomeTourState(prompted = true, completed = true)
        }
    }

    fun declineHomeTour() {
        transientState.value = transientState.value.copy(replayHomeTour = false)
        viewModelScope.launch {
            preferencesRepository.setHomeTourState(prompted = true, completed = true)
        }
    }

    fun requestReplayHomeTour() {
        transientState.value = transientState.value.copy(replayHomeTour = true)
    }

    fun updateProfileAvatar(uri: Uri) {
        viewModelScope.launch {
            val savedPath = preferencesRepository.copyProfileAvatarFromUri(uri)
            transientState.value = if (savedPath != null) {
                transientState.value.copy(infoMessage = "Profile photo updated on this device.", errorMessage = null)
            } else {
                transientState.value.copy(errorMessage = "Could not load selected photo.", infoMessage = null)
            }
        }
    }

    fun removeProfileAvatar() {
        viewModelScope.launch {
            preferencesRepository.clearProfileAvatar()
            transientState.value = transientState.value.copy(infoMessage = "Profile photo removed.", errorMessage = null)
        }
    }

    fun setCloudSyncEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setCloudSyncEnabled(enabled)
            transientState.value = transientState.value.copy(
                syncStatusMessage = if (enabled) "Cloud sync enabled." else "Cloud sync paused (local-only until re-enabled).",
            )
        }
    }

    fun setOfflineOnlyAssistant(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setOfflineOnlyAssistant(enabled)
        }
    }

    // ---- Welcome & Onboarding ----

    fun continueFromWelcome() {
        transientState.value = transientState.value.copy(
            step = AuthScreenStep.WELCOME_COMPLETED,
            errorMessage = null,
            infoMessage = null,
        )
    }

    fun returnToWelcome() {
        transientState.value = transientState.value.copy(
            step = AuthScreenStep.NONE,
            errorMessage = null,
            infoMessage = null,
        )
    }

    fun completeOnboarding(
        themeMode: ThemeMode,
        preferredEvent: String,
        preferredMethod: String,
    ) {
        val wasReplay = transientState.value.replayOnboarding
        viewModelScope.launch {
            preferencesRepository.completeOnboarding(
                themeMode = themeMode,
                preferredEvent = preferredEvent,
                preferredMethod = preferredMethod,
            )
            transientState.value = transientState.value.copy(
                replayOnboarding = false,
                step = if (wasReplay) AuthScreenStep.NONE else AuthScreenStep.AUTH_ENTRY,
                errorMessage = null,
                infoMessage = null,
            )
        }
    }

    fun skipOnboarding() {
        val wasReplay = transientState.value.replayOnboarding
        viewModelScope.launch {
            preferencesRepository.setOnboardingCompleted(true)
            transientState.value = transientState.value.copy(
                replayOnboarding = false,
                step = if (wasReplay) AuthScreenStep.NONE else AuthScreenStep.AUTH_ENTRY,
                errorMessage = null,
                infoMessage = null,
            )
        }
    }

    fun openOnboardingReplay() {
        transientState.value = transientState.value.copy(
            replayOnboarding = true,
            errorMessage = null,
            infoMessage = null,
        )
    }

    // ---- Auth Navigation ----

    fun openAuthEntry() {
        transientState.value = transientState.value.copy(
            step = AuthScreenStep.AUTH_ENTRY,
            returnToDashboardOnBack = false,
            errorMessage = null,
            infoMessage = null,
            isLoading = false,
        )
    }

    fun openSignIn(fromDashboard: Boolean = false) {
        transientState.value = transientState.value.copy(
            step = AuthScreenStep.SIGN_IN,
            returnToDashboardOnBack = fromDashboard || transientState.value.returnToDashboardOnBack,
            errorMessage = null,
            infoMessage = null,
            isLoading = false,
        )
    }

    fun openSignUp(fromDashboard: Boolean = false) {
        transientState.value = transientState.value.copy(
            step = AuthScreenStep.SIGN_UP,
            returnToDashboardOnBack = fromDashboard || transientState.value.returnToDashboardOnBack,
            errorMessage = null,
            infoMessage = null,
            isLoading = false,
        )
    }

    fun openForgotPassword() {
        transientState.value = transientState.value.copy(
            step = AuthScreenStep.FORGOT_PASSWORD,
            errorMessage = null,
            infoMessage = null,
            recoveryInstructions = null,
            recoveryUsername = null,
            isLoading = false,
        )
    }

    fun clearRecoveryInstructions() {
        transientState.value = transientState.value.copy(
            recoveryInstructions = null,
            recoveryUsername = null,
        )
    }

    fun backFromAuthSubScreen() {
        val current = transientState.value
        val nextStep = when (current.step) {
            AuthScreenStep.FORGOT_PASSWORD -> AuthScreenStep.SIGN_IN
            AuthScreenStep.GOOGLE_REGISTRATION -> AuthScreenStep.SIGN_IN
            AuthScreenStep.ACTIVATION_PENDING -> AuthScreenStep.AUTH_ENTRY
            AuthScreenStep.SIGN_IN, AuthScreenStep.SIGN_UP -> {
                if (current.returnToDashboardOnBack) AuthScreenStep.NONE else AuthScreenStep.AUTH_ENTRY
            }
            else -> AuthScreenStep.NONE
        }
        transientState.value = current.copy(
            step = nextStep,
            returnToDashboardOnBack = if (nextStep == AuthScreenStep.NONE) false else current.returnToDashboardOnBack,
            errorMessage = null,
            infoMessage = null,
            recoveryInstructions = null,
            recoveryUsername = null,
            pendingGoogleIdentity = null,
            isLoading = false,
        )
    }

    fun clearAuthMessages() {
        transientState.value = transientState.value.copy(
            errorMessage = null,
            infoMessage = null,
        )
    }

    fun continueAsGuest() {
        viewModelScope.launch {
            preferencesRepository.setSessionMode(SessionMode.GUEST)
            transientState.value = transientState.value.copy(
                step = AuthScreenStep.NONE,
                returnToDashboardOnBack = false,
                errorMessage = null,
                infoMessage = null,
                isLoading = false,
            )
        }
    }

    // ---- Auth Actions (never fabricate success) ----

    fun submitSignIn(email: String, password: String) {
        val emailError = AuthValidators.validateEmail(email)
        val passwordError = AuthValidators.validateSignInPassword(password)
        if (emailError != null || passwordError != null) {
            transientState.value = transientState.value.copy(
                errorMessage = emailError ?: passwordError,
                infoMessage = null,
            )
            return
        }

        viewModelScope.launch {
            transientState.value = transientState.value.copy(
                isLoading = true,
                errorMessage = null,
                infoMessage = null,
            )
            when (val result = authRepository.signInWithEmail(email.trim(), password)) {
                is AuthResult.Authenticated -> {
                    preferencesRepository.setSessionMode(SessionMode.LOGGED_OUT)
                    transientState.value = transientState.value.copy(
                        isLoading = false,
                        verifiedProfile = result.profile,
                        step = AuthScreenStep.NONE,
                        returnToDashboardOnBack = false,
                        errorMessage = null,
                        infoMessage = null,
                    )
                }
                is AuthResult.BackendUnavailable -> {
                    transientState.value = transientState.value.copy(
                        isLoading = false,
                        errorMessage = result.message,
                    )
                }
                is AuthResult.Failure -> {
                    transientState.value = transientState.value.copy(
                        isLoading = false,
                        errorMessage = result.message,
                    )
                }
                else -> {
                    transientState.value = transientState.value.copy(
                        isLoading = false,
                        errorMessage = "Unable to complete sign-in.",
                    )
                }
            }
        }
    }

    fun attemptSilentSignIn(activity: Activity?) {
        if (silentSignInAttempted || activity == null) return
        val fbAuth = authRepository as? FirebaseAuthRepository ?: return
        silentSignInAttempted = true
        viewModelScope.launch {
            val result = fbAuth.attemptSilentGoogleSignIn(activity)
            if (result is AuthResult.Authenticated) {
                val cloud = fbAuth.currentCloudProfile()
                transientState.value = transientState.value.copy(
                    verifiedProfile = result.profile,
                    profileDisplayName = cloud?.displayName ?: result.profile.username,
                    notificationsEnabled = cloud?.notificationsEnabled ?: false,
                )
            }
        }
    }

    fun submitGoogleSignIn(activity: Activity? = null) {
        val fbAuth = authRepository as? FirebaseAuthRepository
        if (fbAuth != null && activity != null) {
            viewModelScope.launch {
                transientState.value = transientState.value.copy(
                    isLoading = true,
                    errorMessage = null,
                    infoMessage = null,
                    lastAuthFailure = null,
                )
                when (val outcome = fbAuth.signInWithGoogleInteractive(activity)) {
                    is InteractiveGoogleAuthOutcome.SignedIn -> {
                        preferencesRepository.setSessionMode(SessionMode.LOGGED_OUT)
                        val cloud = fbAuth.currentCloudProfile()
                        transientState.value = transientState.value.copy(
                            isLoading = false,
                            verifiedProfile = outcome.profile,
                            profileDisplayName = cloud?.displayName ?: outcome.profile.username,
                            notificationsEnabled = cloud?.notificationsEnabled ?: false,
                            step = AuthScreenStep.NONE,
                            returnToDashboardOnBack = false,
                            errorMessage = null,
                            lastAuthFailure = null,
                            infoMessage = "Signed in with Google.",
                        )
                        refreshGuestDataSummary()
                    }
                    is InteractiveGoogleAuthOutcome.NeedsProfileSetup -> {
                        transientState.value = transientState.value.copy(
                            isLoading = false,
                            pendingGoogleIdentity = outcome.identity,
                            step = AuthScreenStep.GOOGLE_REGISTRATION,
                            errorMessage = null,
                            lastAuthFailure = null,
                            infoMessage = null,
                        )
                    }
                    InteractiveGoogleAuthOutcome.Cancelled -> {
                        transientState.value = transientState.value.copy(
                            isLoading = false,
                            lastAuthFailure = null,
                            infoMessage = "Google Sign-In was cancelled.",
                        )
                    }
                    is InteractiveGoogleAuthOutcome.Failure -> {
                        transientState.value = transientState.value.copy(
                            isLoading = false,
                            errorMessage = outcome.message,
                            lastAuthFailure = outcome.message,
                        )
                    }
                }
            }
            return
        }

        if (fbAuth != null && activity == null) {
            transientState.value = transientState.value.copy(
                isLoading = false,
                errorMessage = "Could not open Google Sign-In because no Activity context was available. Please try again.",
                lastAuthFailure = "Missing Activity context for Credential Manager.",
            )
            return
        }

        viewModelScope.launch {
            transientState.value = transientState.value.copy(
                isLoading = true,
                errorMessage = null,
                infoMessage = null,
                lastAuthFailure = null,
            )
            when (val selection = authRepository.selectGoogleAccount()) {
                is GoogleSelectionResult.Selected -> {
                    transientState.value = transientState.value.copy(
                        isLoading = false,
                        pendingGoogleIdentity = selection.identity,
                        step = AuthScreenStep.GOOGLE_REGISTRATION,
                        errorMessage = null,
                        lastAuthFailure = null,
                        infoMessage = null,
                    )
                }
                GoogleSelectionResult.Cancelled -> {
                    transientState.value = transientState.value.copy(
                        isLoading = false,
                        lastAuthFailure = null,
                        infoMessage = "Google account selection was cancelled.",
                    )
                }
                is GoogleSelectionResult.Unavailable -> {
                    transientState.value = transientState.value.copy(
                        isLoading = false,
                        errorMessage = selection.message,
                        lastAuthFailure = selection.message,
                    )
                }
                is GoogleSelectionResult.Error -> {
                    transientState.value = transientState.value.copy(
                        isLoading = false,
                        errorMessage = selection.message,
                        lastAuthFailure = selection.message,
                    )
                }
            }
        }
    }

    fun submitGoogleRegistration(
        displayName: String,
        username: String,
        optionalPassword: String?,
        confirmPassword: String?,
    ) {
        val identity = transientState.value.pendingGoogleIdentity ?: return
        val nameErr = if (displayName.trim().length < 2) "Enter a display name (at least 2 characters)." else null
        val userErr = AuthValidators.validateUsername(username)
        val passErr = if (!optionalPassword.isNullOrEmpty()) {
            AuthValidators.validateRegistrationPassword(optionalPassword)
                ?: AuthValidators.validateConfirmPassword(optionalPassword, confirmPassword.orEmpty())
        } else {
            null
        }
        val err = nameErr ?: userErr ?: passErr
        if (err != null) {
            transientState.value = transientState.value.copy(errorMessage = err, infoMessage = null)
            return
        }

        viewModelScope.launch {
            transientState.value = transientState.value.copy(isLoading = true, errorMessage = null, infoMessage = null)
            when (val result = authRepository.completeGoogleRegistration(
                identity = identity,
                displayName = displayName.trim(),
                username = username.trim(),
                optionalPassword = optionalPassword?.takeIf { it.isNotEmpty() },
            )) {
                is AuthResult.Authenticated -> {
                    transientState.value = transientState.value.copy(
                        isLoading = false,
                        verifiedProfile = result.profile,
                        pendingGoogleIdentity = null,
                        step = AuthScreenStep.NONE,
                        returnToDashboardOnBack = false,
                    )
                }
                is AuthResult.BackendUnavailable -> {
                    transientState.value = transientState.value.copy(isLoading = false, errorMessage = result.message)
                }
                is AuthResult.Failure -> {
                    transientState.value = transientState.value.copy(isLoading = false, errorMessage = result.message)
                }
                else -> {
                    transientState.value = transientState.value.copy(
                        isLoading = false,
                        errorMessage = "Could not complete Google-linked registration.",
                    )
                }
            }
        }
    }

    fun submitRegistration(
        email: String,
        username: String,
        languageCode: String,
        password: String,
        confirmPassword: String,
    ) {
        val error = AuthValidators.validateEmail(email)
            ?: AuthValidators.validateUsername(username)
            ?: AuthValidators.validateRegistrationPassword(password)
            ?: AuthValidators.validateConfirmPassword(password, confirmPassword)
        if (error != null) {
            transientState.value = transientState.value.copy(
                errorMessage = error,
                infoMessage = null,
            )
            return
        }

        viewModelScope.launch {
            preferencesRepository.setPreferredLanguage(languageCode)
            transientState.value = transientState.value.copy(
                isLoading = true,
                errorMessage = null,
                infoMessage = null,
            )
            when (val result = authRepository.registerWithEmail(
                email = email.trim(),
                username = username.trim(),
                languageCode = languageCode,
                password = password,
            )) {
                is AuthResult.ActivationLinkSent -> {
                    transientState.value = transientState.value.copy(
                        isLoading = false,
                        step = AuthScreenStep.ACTIVATION_PENDING,
                        pendingActivationEmail = result.email,
                        activationStatus = ActivationLinkStatus.PENDING,
                        infoMessage = "An expiring, single-use activation link was sent to ${result.email}. Open it to verify your account.",
                    )
                }
                is AuthResult.Authenticated -> {
                    transientState.value = transientState.value.copy(
                        isLoading = false,
                        verifiedProfile = result.profile,
                        step = AuthScreenStep.NONE,
                        returnToDashboardOnBack = false,
                    )
                }
                is AuthResult.BackendUnavailable -> {
                    transientState.value = transientState.value.copy(
                        isLoading = false,
                        errorMessage = result.message,
                    )
                }
                is AuthResult.Failure -> {
                    transientState.value = transientState.value.copy(
                        isLoading = false,
                        errorMessage = result.message,
                    )
                }
                else -> {
                    transientState.value = transientState.value.copy(
                        isLoading = false,
                        errorMessage = "Registration could not be completed.",
                    )
                }
            }
        }
    }

    fun submitPasswordReset(username: String) {
        val clean = username.trim()
        val userErr = AuthValidators.validateUsername(clean)
        if (userErr != null) {
            transientState.value = transientState.value.copy(
                errorMessage = userErr,
                infoMessage = null,
            )
            return
        }

        viewModelScope.launch {
            transientState.value = transientState.value.copy(
                isLoading = true,
                errorMessage = null,
                infoMessage = null,
            )
            when (val result = authRepository.sendPasswordReset(clean)) {
                is AuthResult.PasswordResetInstructions -> {
                    transientState.value = transientState.value.copy(
                        isLoading = false,
                        recoveryUsername = result.username,
                        recoveryInstructions = result.instructions,
                    )
                }
                is AuthResult.PasswordResetSent -> {
                    transientState.value = transientState.value.copy(
                        isLoading = false,
                        recoveryUsername = clean,
                        recoveryInstructions = "Recovery instructions have been queued for the account associated with @$clean, if online recovery is enabled on your account.",
                    )
                }
                is AuthResult.BackendUnavailable -> {
                    transientState.value = transientState.value.copy(
                        isLoading = false,
                        recoveryUsername = clean,
                        recoveryInstructions = result.message,
                    )
                }
                is AuthResult.Failure -> {
                    transientState.value = transientState.value.copy(
                        isLoading = false,
                        errorMessage = result.message,
                    )
                }
                else -> {
                    transientState.value = transientState.value.copy(
                        isLoading = false,
                        errorMessage = "Unable to load recovery instructions.",
                    )
                }
            }
        }
    }

    fun handleActivationLink(token: String) {
        viewModelScope.launch {
            transientState.value = transientState.value.copy(
                isLoading = true,
                errorMessage = null,
                infoMessage = null,
            )
            when (val result = authRepository.verifyActivationLink(token)) {
                is AuthResult.ActivationChecked -> {
                    if (result.status == ActivationLinkStatus.VERIFIED && result.profile != null) {
                        transientState.value = transientState.value.copy(
                            isLoading = false,
                            verifiedProfile = result.profile,
                            activationStatus = ActivationLinkStatus.VERIFIED,
                            step = AuthScreenStep.NONE,
                            returnToDashboardOnBack = false,
                            infoMessage = result.message,
                        )
                    } else {
                        transientState.value = transientState.value.copy(
                            isLoading = false,
                            step = AuthScreenStep.ACTIVATION_PENDING,
                            activationStatus = result.status,
                            errorMessage = if (result.status == ActivationLinkStatus.ALREADY_VERIFIED) null else result.message,
                            infoMessage = if (result.status == ActivationLinkStatus.ALREADY_VERIFIED) result.message else null,
                        )
                    }
                }
                is AuthResult.BackendUnavailable -> {
                    transientState.value = transientState.value.copy(
                        isLoading = false,
                        step = AuthScreenStep.ACTIVATION_PENDING,
                        activationStatus = ActivationLinkStatus.PENDING,
                        errorMessage = result.message,
                    )
                }
                is AuthResult.Failure -> {
                    transientState.value = transientState.value.copy(
                        isLoading = false,
                        step = AuthScreenStep.ACTIVATION_PENDING,
                        activationStatus = ActivationLinkStatus.INVALID,
                        errorMessage = result.message,
                    )
                }
                else -> {
                    transientState.value = transientState.value.copy(
                        isLoading = false,
                        errorMessage = "Unable to verify activation link.",
                    )
                }
            }
        }
    }

    fun resendActivationLink() {
        val email = transientState.value.pendingActivationEmail.orEmpty()
        viewModelScope.launch {
            transientState.value = transientState.value.copy(
                isLoading = true,
                errorMessage = null,
                infoMessage = null,
            )
            when (val result = authRepository.resendActivationLink(email)) {
                is AuthResult.ActivationLinkSent -> {
                    transientState.value = transientState.value.copy(
                        isLoading = false,
                        infoMessage = "A fresh activation link was sent to ${result.email}.",
                    )
                }
                is AuthResult.BackendUnavailable -> {
                    transientState.value = transientState.value.copy(
                        isLoading = false,
                        errorMessage = result.message,
                    )
                }
                is AuthResult.Failure -> {
                    transientState.value = transientState.value.copy(
                        isLoading = false,
                        errorMessage = result.message,
                    )
                }
                else -> {
                    transientState.value = transientState.value.copy(
                        isLoading = false,
                        errorMessage = "Unable to resend activation link.",
                    )
                }
            }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            authRepository.signOut()
            preferencesRepository.setSessionMode(SessionMode.LOGGED_OUT)
            transientState.value = transientState.value.copy(
                verifiedProfile = null,
                profileDisplayName = "",
                notificationsEnabled = false,
                syncStatusMessage = null,
                step = AuthScreenStep.AUTH_ENTRY,
                returnToDashboardOnBack = false,
                errorMessage = null,
                infoMessage = null,
                isLoading = false,
            )
        }
    }

    // ---- Account Management & Cloud Sync ----

    fun updateDisplayName(newName: String) {
        val fbAuth = authRepository as? FirebaseAuthRepository ?: return
        viewModelScope.launch {
            transientState.value = transientState.value.copy(isLoading = true, errorMessage = null, infoMessage = null)
            fbAuth.updateDisplayName(newName).fold(
                onSuccess = { saved ->
                    transientState.value = transientState.value.copy(
                        isLoading = false,
                        profileDisplayName = saved,
                        infoMessage = "Display name updated.",
                    )
                },
                onFailure = { err ->
                    transientState.value = transientState.value.copy(
                        isLoading = false,
                        errorMessage = err.localizedMessage ?: "Failed to update display name.",
                    )
                },
            )
        }
    }

    fun changeUsername(newUsername: String) {
        val fbAuth = authRepository as? FirebaseAuthRepository ?: return
        viewModelScope.launch {
            transientState.value = transientState.value.copy(isLoading = true, errorMessage = null, infoMessage = null)
            fbAuth.changeUsername(newUsername).fold(
                onSuccess = { updated ->
                    transientState.value = transientState.value.copy(
                        isLoading = false,
                        verifiedProfile = fbAuth.currentUser(),
                        infoMessage = "Username changed to @$updated.",
                    )
                },
                onFailure = { err ->
                    transientState.value = transientState.value.copy(
                        isLoading = false,
                        errorMessage = err.localizedMessage ?: "Could not change username.",
                    )
                },
            )
        }
    }

    fun toggleNotifications(enabled: Boolean) {
        transientState.value = transientState.value.copy(notificationsEnabled = enabled)
        viewModelScope.launch {
            preferencesRepository.setLocalNotificationsEnabled(enabled)
            val fbAuth = authRepository as? FirebaseAuthRepository ?: return@launch
            if (fbAuth.currentUser() != null) {
                fbAuth.updateNotificationsEnabled(enabled).onFailure { err ->
                    transientState.value = transientState.value.copy(
                        notificationsEnabled = !enabled,
                        errorMessage = err.localizedMessage ?: "Failed to save notification preference.",
                    )
                    preferencesRepository.setLocalNotificationsEnabled(!enabled)
                }
            }
        }
    }

    fun deleteAccount() {
        val fbAuth = authRepository as? FirebaseAuthRepository ?: return
        viewModelScope.launch {
            transientState.value = transientState.value.copy(isLoading = true, errorMessage = null, infoMessage = null)
            when (val outcome = fbAuth.deleteCurrentAccount()) {
                AccountDeletionOutcome.Deleted -> {
                    preferencesRepository.setSessionMode(SessionMode.LOGGED_OUT)
                    transientState.value = transientState.value.copy(
                        isLoading = false,
                        verifiedProfile = null,
                        profileDisplayName = "",
                        step = AuthScreenStep.AUTH_ENTRY,
                        infoMessage = "Account and cloud data deleted. Local device data preserved.",
                    )
                }
                is AccountDeletionOutcome.RecentLoginRequired -> {
                    transientState.value = transientState.value.copy(
                        isLoading = false,
                        errorMessage = outcome.message,
                    )
                }
                is AccountDeletionOutcome.Failure -> {
                    transientState.value = transientState.value.copy(
                        isLoading = false,
                        errorMessage = outcome.message,
                    )
                }
            }
        }
    }

    fun refreshGuestDataSummary() {
        val mgr = guestDataMigrationManager ?: return
        viewModelScope.launch {
            val summary = mgr.inspectLocalGuestData()
            transientState.value = transientState.value.copy(guestDataSummary = summary)
        }
    }

    fun syncCloudData(pullFromCloud: Boolean = true) {
        val mgr = guestDataMigrationManager ?: return
        if (transientState.value.isSyncing) return
        viewModelScope.launch {
            transientState.value = transientState.value.copy(
                isSyncing = true,
                syncStatusMessage = "Syncing with Cloud Firestore…",
                errorMessage = null,
            )
            when (val result = mgr.syncAndMigrate(pullFromCloud = pullFromCloud)) {
                is MigrationResult.Success -> {
                    val refreshed = mgr.inspectLocalGuestData()
                    transientState.value = transientState.value.copy(
                        isSyncing = false,
                        guestDataSummary = refreshed,
                        syncStatusMessage = result.message,
                    )
                }
                is MigrationResult.Failure -> {
                    transientState.value = transientState.value.copy(
                        isSyncing = false,
                        syncStatusMessage = result.message,
                        errorMessage = result.message,
                    )
                }
            }
        }
    }

    class Factory(
        private val preferencesRepository: PreferencesRepository,
        private val authRepository: AuthRepository = UnconfiguredAuthRepository(),
        private val guestDataMigrationManager: GuestDataMigrationManager? = null,
        private val connectivityObserver: ConnectivityObserver? = null,
        private val packageName: String = AppVersion.applicationId,
        private val firebaseInitialized: Boolean? = null,
        private val firestoreAvailable: Boolean? = null,
        private val backendAvailabilityReason: String? = null,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(AppViewModel::class.java)) {
                "Unknown ViewModel class: ${modelClass.name}"
            }
            return AppViewModel(
                preferencesRepository = preferencesRepository,
                authRepository = authRepository,
                guestDataMigrationManager = guestDataMigrationManager,
                connectivityObserver = connectivityObserver,
                packageName = packageName,
                firebaseInitialized = firebaseInitialized,
                firestoreAvailable = firestoreAvailable,
                backendAvailabilityReason = backendAvailabilityReason,
            ) as T
        }
    }
}
