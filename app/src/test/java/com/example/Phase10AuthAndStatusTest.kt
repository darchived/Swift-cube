package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.auth.AccountProfile
import com.example.auth.AppFlowState
import com.example.auth.AuthProviderType
import com.example.auth.AuthRepository
import com.example.auth.AuthResult
import com.example.auth.GoogleIdentity
import com.example.auth.GoogleSelectionResult
import com.example.auth.SessionMode
import com.example.cloud.BackendStatus
import com.example.cloud.resolveBackendDiagnostics
import com.example.core.PreferencesRepository
import com.example.core.UserPreferences
import com.example.model.ThemeMode
import com.example.ui.AppViewModel
import com.example.ui.auth.AuthEntryScreen
import com.example.ui.auth.SignInScreen
import com.example.ui.auth.SignUpScreen
import com.example.ui.theme.SwiftCubeTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase10AuthAndStatusTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun authScreens_doNotPromiseFakeSmtpActivationLinksAndTriggerGoogleSignIn() {
        var googleClicks = 0
        var guestClicks = 0

        composeRule.setContent {
            SwiftCubeTheme(dynamicColor = false) {
                SignUpScreen(
                    initialLanguageCode = "en",
                    isBackendConfigured = true,
                    backendNotice = "Firebase Auth (Google Sign-In) is ready.",
                    isLoading = false,
                    errorMessage = null,
                    infoMessage = null,
                    onCreateAccount = { _, _, _, _, _ -> },
                    onGoogleSignIn = { googleClicks++ },
                    onClearMessages = {},
                    onBack = {},
                    onContinueAsGuest = { guestClicks++ },
                    backendStatus = BackendStatus.AUTHENTICATION_REQUIRED,
                )
            }
        }

        // Honest Google Sign-In identity copy; zero misleading expiring single-use activation link promises
        composeRule.onNodeWithText("Create your account with Google.").assertIsDisplayed()
        assertEquals(
            0,
            composeRule.onAllNodesWithText("single-use activation link", substring = true, ignoreCase = true)
                .fetchSemanticsNodes().size,
        )
        composeRule.onNodeWithTag("sign_up_google_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("sign_up_guest_button").performScrollTo().performClick()
        assertEquals(1, googleClicks)
        assertEquals(1, guestClicks)
    }

    @Test
    fun signInScreen_triggersGoogleCredentialManagerCallbackAndDisplaysError() {
        var googleClicks = 0
        composeRule.setContent {
            SwiftCubeTheme(dynamicColor = false) {
                SignInScreen(
                    isBackendConfigured = true,
                    backendNotice = "Firebase configured.",
                    isLoading = false,
                    errorMessage = "Google Sign-In failed: Developer error",
                    infoMessage = null,
                    onSignIn = { _, _ -> },
                    onGoogleSignIn = { googleClicks++ },
                    onForgotPassword = {},
                    onNavigateToSignUp = {},
                    onClearMessages = {},
                    onBack = {},
                    backendStatus = BackendStatus.AUTHENTICATION_FAILED,
                )
            }
        }
        composeRule.onNodeWithTag("auth_error_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("sign_in_google_button").performScrollTo().performClick()
        assertEquals(1, googleClicks)
    }

    @Test
    fun resolveBackendDiagnostics_transitionsProperlyAcrossLastFailureAndConnecting() {
        val failedAfterError = resolveBackendDiagnostics(
            packageName = "com.stardevs.swiftcube",
            firebaseAppInitialized = true,
            firestoreAvailable = true,
            authAvailable = true,
            isOnline = true,
            isAuthenticated = false,
            lastAuthFailure = "Developer SHA-1 mismatch",
        )
        assertEquals(BackendStatus.AUTHENTICATION_FAILED, failedAfterError.status)
        assertTrue(failedAfterError.detailMessage.contains("SHA-1"))

        val signedInDespiteOldError = resolveBackendDiagnostics(
            packageName = "com.stardevs.swiftcube",
            firebaseAppInitialized = true,
            firestoreAvailable = true,
            authAvailable = true,
            isOnline = true,
            isAuthenticated = true,
            lastAuthFailure = "stale error",
        )
        assertEquals(BackendStatus.CONNECTED, signedInDespiteOldError.status)

        val offlineSignedIn = resolveBackendDiagnostics(
            packageName = "com.stardevs.swiftcube",
            firebaseAppInitialized = true,
            firestoreAvailable = true,
            authAvailable = true,
            isOnline = false,
            isAuthenticated = true,
        )
        assertEquals(BackendStatus.OFFLINE, offlineSignedIn.status)
        assertTrue(offlineSignedIn.detailMessage.contains("queued", ignoreCase = true))
    }

    @Test
    fun guestModeTransitionsToAuthenticatedAccountCleanlyWithoutDataLoss() = runTest {
        val prefs = InMemoryPrefsRepo(UserPreferences(onboardingCompleted = true, sessionMode = SessionMode.LOGGED_OUT))
        val fakeAuth = SwitchingGoogleAuthRepo()
        val vm = AppViewModel(
            preferencesRepository = prefs,
            authRepository = fakeAuth,
            firebaseInitialized = true,
            firestoreAvailable = true,
        )
        val collector = launch { vm.uiState.collect {} }
        advanceUntilIdle()
        assertEquals(AppFlowState.AuthenticationEntry, vm.uiState.value.flowState)

        vm.continueAsGuest()
        advanceUntilIdle()
        assertEquals(AppFlowState.Guest, vm.uiState.value.flowState)
        assertTrue(vm.uiState.value.isGuest)

        // Complete Google registration flow via repository -> switches to Authenticated
        vm.submitGoogleSignIn(null)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.flowState is AppFlowState.GoogleRegistration)
        vm.submitGoogleRegistration("Speed Cuber", "cuber_10", null, null)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.isAuthenticated)
        assertEquals("cuber_10", vm.uiState.value.accountProfile?.username)
        assertFalse(vm.uiState.value.isGuest)
        assertEquals(SessionMode.AUTHENTICATED, vm.uiState.value.sessionMode)

        collector.cancel()
    }

    private class SwitchingGoogleAuthRepo : AuthRepository {
        override val isBackendConfigured: Boolean = true
        override val statusNotice: String = "Google Sign-In configured."
        private var current: AccountProfile? = null
        override fun currentUser(): AccountProfile? = current
        override suspend fun signInWithEmail(email: String, password: String): AuthResult = AuthResult.BackendUnavailable("")
        override suspend fun registerWithEmail(email: String, username: String, languageCode: String, password: String): AuthResult = AuthResult.BackendUnavailable("")
        override suspend fun signInWithGoogle(): AuthResult = AuthResult.Failure("")
        override suspend fun selectGoogleAccount(): GoogleSelectionResult =
            GoogleSelectionResult.Selected(GoogleIdentity("tok", "cuber10@gmail.com", "Speed Cuber"))
        override suspend fun completeGoogleRegistration(
            identity: GoogleIdentity,
            displayName: String,
            username: String,
            optionalPassword: String?,
        ): AuthResult {
            val profile = AccountProfile("uid_10", identity.email, username, "en", true, AuthProviderType.GOOGLE)
            current = profile
            return AuthResult.Authenticated(profile)
        }
        override suspend fun sendPasswordReset(username: String): AuthResult = AuthResult.BackendUnavailable("")
        override suspend fun verifyActivationLink(token: String): AuthResult = AuthResult.BackendUnavailable("")
        override suspend fun resendActivationLink(email: String): AuthResult = AuthResult.BackendUnavailable("")
        override suspend fun signOut() { current = null }
    }

    private class InMemoryPrefsRepo(initial: UserPreferences) : PreferencesRepository {
        private val flow = MutableStateFlow(initial)
        override val preferences: Flow<UserPreferences> = flow
        override suspend fun setThemeMode(themeMode: ThemeMode) { flow.value = flow.value.copy(themeMode = themeMode) }
        override suspend fun setPreferredEvent(event: String) { flow.value = flow.value.copy(preferredEvent = event) }
        override suspend fun setPreferredMethod(method: String) { flow.value = flow.value.copy(preferredMethod = method) }
        override suspend fun setPreferredLanguage(languageCode: String) { flow.value = flow.value.copy(preferredLanguage = languageCode) }
        override suspend fun setOnboardingCompleted(completed: Boolean) { flow.value = flow.value.copy(onboardingCompleted = completed) }
        override suspend fun completeOnboarding(themeMode: ThemeMode, preferredEvent: String, preferredMethod: String) {
            flow.value = flow.value.copy(themeMode = themeMode, preferredEvent = preferredEvent, preferredMethod = preferredMethod, onboardingCompleted = true)
        }
        override suspend fun setSessionMode(sessionMode: SessionMode) { flow.value = flow.value.copy(sessionMode = sessionMode) }
    }
}
