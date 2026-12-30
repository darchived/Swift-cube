package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.example.auth.AuthRepository
import com.example.auth.AuthResult
import com.example.auth.AccountProfile
import com.example.auth.GoogleIdentity
import com.example.auth.GoogleSelectionResult
import com.example.auth.UnconfiguredAuthRepository
import com.example.cloud.BackendStatus
import com.example.cloud.resolveBackendDiagnostics
import com.example.core.PreferencesRepository
import com.example.core.UserPreferences
import com.example.model.ThemeMode
import com.example.ui.AppUiState
import com.example.ui.AppViewModel
import com.example.ui.auth.AuthEntryScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.SwiftCubeTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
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
class BackendStatusTest {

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
    fun resolveBackendDiagnostics_coversAllSixStatesAccurately() {
        val connected = resolveBackendDiagnostics(
            packageName = "com.stardevs.swiftcube",
            firebaseAppInitialized = true,
            firestoreAvailable = true,
            authAvailable = true,
            isOnline = true,
            isAuthenticated = true,
        )
        assertEquals(BackendStatus.CONNECTED, connected.status)
        assertEquals("Connected", connected.shortLabel)
        assertEquals("BACKEND CONNECTED", connected.badgeTitle)
        assertFalse(connected.isDiagnosticPackage)

        val connecting = resolveBackendDiagnostics(
            packageName = "com.stardevs.swiftcube",
            firebaseAppInitialized = true,
            firestoreAvailable = true,
            authAvailable = true,
            isOnline = true,
            isAuthenticated = false,
            isConnecting = true,
        )
        assertEquals(BackendStatus.CONNECTING, connecting.status)
        assertEquals("Connecting", connecting.shortLabel)
        assertEquals("CONNECTING TO BACKEND", connecting.badgeTitle)

        val offline = resolveBackendDiagnostics(
            packageName = "com.stardevs.swiftcube",
            firebaseAppInitialized = true,
            firestoreAvailable = true,
            authAvailable = true,
            isOnline = false,
        )
        assertEquals(BackendStatus.OFFLINE, offline.status)
        assertEquals("Offline", offline.shortLabel)
        assertEquals("BACKEND OFFLINE", offline.badgeTitle)

        val configMissing = resolveBackendDiagnostics(
            packageName = "com.stardevs.swiftcube.diagnostic",
            firebaseAppInitialized = false,
            firestoreAvailable = false,
            authAvailable = false,
            isOnline = true,
        )
        assertEquals(BackendStatus.CONFIGURATION_MISSING, configMissing.status)
        assertEquals("Configuration missing", configMissing.shortLabel)
        assertEquals("CONFIGURATION MISSING", configMissing.badgeTitle)
        assertTrue(configMissing.isDiagnosticPackage)

        val authRequired = resolveBackendDiagnostics(
            packageName = "com.stardevs.swiftcube",
            firebaseAppInitialized = true,
            firestoreAvailable = true,
            authAvailable = true,
            isOnline = true,
            isAuthenticated = false,
        )
        assertEquals(BackendStatus.AUTHENTICATION_REQUIRED, authRequired.status)
        assertEquals("Authentication required", authRequired.shortLabel)
        assertEquals("AUTHENTICATION REQUIRED", authRequired.badgeTitle)

        val authFailed = resolveBackendDiagnostics(
            packageName = "com.stardevs.swiftcube",
            firebaseAppInitialized = true,
            firestoreAvailable = true,
            authAvailable = false,
            isOnline = true,
        )
        assertEquals(BackendStatus.AUTHENTICATION_FAILED, authFailed.status)
        assertEquals("Authentication failed", authFailed.shortLabel)
        assertEquals("AUTHENTICATION FAILED", authFailed.badgeTitle)
    }

    @Test
    fun appViewModel_derivesDistinctConfigurationMissingAuthFailedAndOfflineStates() = runTest {
        val prefs = FakePreferencesRepo(UserPreferences(onboardingCompleted = true))

        val unconfiguredVm = AppViewModel(
            preferencesRepository = prefs,
            authRepository = UnconfiguredAuthRepository(),
            firebaseInitialized = false,
            firestoreAvailable = false,
        )
        assertEquals(BackendStatus.CONFIGURATION_MISSING, unconfiguredVm.uiState.value.backendStatus)

        val authFailedVm = AppViewModel(
            preferencesRepository = prefs,
            authRepository = UnconfiguredAuthRepository("Google Auth init failed on device."),
            firebaseInitialized = true,
            firestoreAvailable = true,
        )
        assertEquals(BackendStatus.AUTHENTICATION_FAILED, authFailedVm.uiState.value.backendStatus)
        assertTrue(authFailedVm.uiState.value.backendStatusDetail.contains("Google Auth init failed"))

        val offlineConnectedVm = AppViewModel(
            preferencesRepository = prefs,
            authRepository = FakeConfiguredAuthRepository(),
            firebaseInitialized = true,
            firestoreAvailable = true,
        )
        assertEquals(BackendStatus.OFFLINE, offlineConnectedVm.uiState.value.backendStatus)
    }

    @Test
    fun settingsAndAuthEntry_renderClearDiagnosticsInsteadOfAmbiguousCopy() {
        val diagState = AppUiState(
            isLoaded = true,
            onboardingCompleted = true,
            isAuthBackendConfigured = true,
            isCloudOnline = false,
            backendDiagnostics = resolveBackendDiagnostics(
                packageName = "com.stardevs.swiftcube",
                firebaseAppInitialized = true,
                firestoreAvailable = true,
                authAvailable = true,
                isOnline = false,
            ),
        )

        var screenIndex by mutableIntStateOf(0)

        composeRule.setContent {
            SwiftCubeTheme(dynamicColor = false) {
                when (screenIndex) {
                    0 -> SettingsScreen(
                        uiState = diagState,
                        onSelectThemeMode = {},
                        onSelectPreferredEvent = {},
                        onSelectPreferredMethod = {},
                        onReplayOnboarding = {},
                        onNavigate = {},
                    )
                    1 -> AuthEntryScreen(
                        isBackendConfigured = true,
                        backendNotice = diagState.backendStatusDetail,
                        backendStatus = BackendStatus.OFFLINE,
                        onSignIn = {},
                        onCreateAccount = {},
                        onContinueAsGuest = {},
                    )
                    2 -> AuthEntryScreen(
                        isBackendConfigured = false,
                        backendNotice = "Auth disabled in build.",
                        backendStatus = BackendStatus.AUTHENTICATION_FAILED,
                        onSignIn = {},
                        onCreateAccount = {},
                        onContinueAsGuest = {},
                    )
                    else -> AuthEntryScreen(
                        isBackendConfigured = true,
                        backendNotice = "Firebase online; sign in with Google.",
                        backendStatus = BackendStatus.AUTHENTICATION_REQUIRED,
                        onSignIn = {},
                        onCreateAccount = {},
                        onContinueAsGuest = {},
                    )
                }
            }
        }
        composeRule.onNodeWithText("CONFIG SELECTION & LOCAL ARCHIVE").assertIsDisplayed()

        composeRule.runOnIdle { screenIndex = 1 }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("BACKEND OFFLINE").assertIsDisplayed()

        composeRule.runOnIdle { screenIndex = 2 }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("AUTHENTICATION FAILED").assertIsDisplayed()

        composeRule.runOnIdle { screenIndex = 3 }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("AUTHENTICATION REQUIRED").assertIsDisplayed()
    }

    private class FakeConfiguredAuthRepository : AuthRepository {
        override val isBackendConfigured: Boolean = true
        override val statusNotice: String = "Configured"
        override fun currentUser(): AccountProfile? = null
        override suspend fun signInWithEmail(email: String, password: String): AuthResult = AuthResult.BackendUnavailable("")
        override suspend fun registerWithEmail(email: String, username: String, languageCode: String, password: String): AuthResult = AuthResult.BackendUnavailable("")
        override suspend fun signInWithGoogle(): AuthResult = AuthResult.BackendUnavailable("")
        override suspend fun selectGoogleAccount(): GoogleSelectionResult = GoogleSelectionResult.Cancelled
        override suspend fun completeGoogleRegistration(identity: GoogleIdentity, displayName: String, username: String, optionalPassword: String?): AuthResult = AuthResult.BackendUnavailable("")
        override suspend fun sendPasswordReset(username: String): AuthResult = AuthResult.BackendUnavailable("")
        override suspend fun verifyActivationLink(token: String): AuthResult = AuthResult.BackendUnavailable("")
        override suspend fun resendActivationLink(email: String): AuthResult = AuthResult.BackendUnavailable("")
        override suspend fun signOut() {}
    }

    private class FakePreferencesRepo(initial: UserPreferences) : PreferencesRepository {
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
        override suspend fun setSessionMode(sessionMode: com.example.auth.SessionMode) { flow.value = flow.value.copy(sessionMode = sessionMode) }
        override suspend fun setHomeTourState(prompted: Boolean, completed: Boolean) { flow.value = flow.value.copy(homeTourPrompted = prompted, homeTourCompleted = completed) }
        override suspend fun setCloudSyncEnabled(enabled: Boolean) { flow.value = flow.value.copy(cloudSyncEnabled = enabled) }
        override suspend fun setOfflineOnlyAssistant(enabled: Boolean) { flow.value = flow.value.copy(offlineOnlyAssistant = enabled) }
        override suspend fun setLocalNotificationsEnabled(enabled: Boolean) { flow.value = flow.value.copy(localNotificationsEnabled = enabled) }
        override suspend fun copyProfileAvatarFromUri(sourceUri: android.net.Uri): String? = null
        override suspend fun clearProfileAvatar() { flow.value = flow.value.copy(profileAvatarPath = null) }
    }
}
