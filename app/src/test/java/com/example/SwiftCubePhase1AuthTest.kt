package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import com.example.auth.AccountProfile
import com.example.auth.ActivationLinkStatus
import com.example.auth.AppFlowState
import com.example.auth.AuthProviderType
import com.example.auth.AuthRepository
import com.example.auth.AuthResult
import com.example.auth.AuthValidators
import com.example.auth.PasswordStrength
import com.example.auth.RegistrationLanguages
import com.example.auth.SessionMode
import com.example.auth.UnconfiguredAuthRepository
import com.example.core.PreferencesRepository
import com.example.core.UserPreferences
import com.example.model.ThemeMode
import com.example.ui.AppViewModel
import com.example.ui.navigation.SwiftCubeRootRouter
import com.example.ui.theme.SwiftCubeTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private class TestPrefsRepo(
    initial: UserPreferences = UserPreferences(),
) : PreferencesRepository {
    val backing = MutableStateFlow(initial)
    override val preferences: Flow<UserPreferences> = backing.asStateFlow()

    override suspend fun setThemeMode(themeMode: ThemeMode) {
        backing.value = backing.value.copy(themeMode = themeMode)
    }

    override suspend fun setOnboardingCompleted(completed: Boolean) {
        backing.value = backing.value.copy(onboardingCompleted = completed)
    }

    override suspend fun setSessionMode(sessionMode: SessionMode) {
        val safeMode = if (sessionMode == SessionMode.AUTHENTICATED) {
            SessionMode.LOGGED_OUT
        } else {
            sessionMode
        }
        backing.value = backing.value.copy(sessionMode = safeMode)
    }

    override suspend fun setPreferredLanguage(languageCode: String) {
        backing.value = backing.value.copy(preferredLanguage = languageCode)
    }

    override suspend fun setPreferredEvent(event: String) {
        backing.value = backing.value.copy(preferredEvent = event)
    }

    override suspend fun setPreferredMethod(method: String) {
        backing.value = backing.value.copy(preferredMethod = method)
    }

    override suspend fun completeOnboarding(
        themeMode: ThemeMode,
        preferredEvent: String,
        preferredMethod: String,
    ) {
        backing.value = backing.value.copy(
            themeMode = themeMode,
            onboardingCompleted = true,
            preferredEvent = preferredEvent,
            preferredMethod = preferredMethod,
        )
    }
}

private class FakeAuthRepo(
    override val isBackendConfigured: Boolean = true,
    private var activeUser: AccountProfile? = null,
    private var nextActivationResult: AuthResult = AuthResult.ActivationChecked(
        status = ActivationLinkStatus.INVALID,
        message = "Invalid link.",
    ),
) : AuthRepository {
    override val statusNotice: String = "Connected test backend"
    override fun currentUser(): AccountProfile? = activeUser

    override suspend fun signInWithEmail(email: String, password: String): AuthResult {
        return if (email == "cuber@example.com" && password == "ValidPass1!") {
            val profile = AccountProfile("u1", email, "speeder", "en", true, AuthProviderType.EMAIL_PASSWORD)
            activeUser = profile
            AuthResult.Authenticated(profile)
        } else {
            AuthResult.Failure("Invalid email or password.")
        }
    }

    override suspend fun registerWithEmail(
        email: String,
        username: String,
        languageCode: String,
        password: String,
    ): AuthResult = AuthResult.ActivationLinkSent(email)

    override suspend fun signInWithGoogle(): AuthResult {
        val profile = AccountProfile("g1", "google@example.com", "gcuber", "en", true, AuthProviderType.GOOGLE)
        activeUser = profile
        return AuthResult.Authenticated(profile)
    }

    override suspend fun selectGoogleAccount(): com.example.auth.GoogleSelectionResult =
        com.example.auth.GoogleSelectionResult.Selected(
            com.example.auth.GoogleIdentity("tok", "google@example.com", "Google Cuber"),
        )

    override suspend fun completeGoogleRegistration(
        identity: com.example.auth.GoogleIdentity,
        displayName: String,
        username: String,
        optionalPassword: String?,
    ): AuthResult {
        val profile = AccountProfile("g1", identity.email, username, "en", true, AuthProviderType.GOOGLE)
        activeUser = profile
        return AuthResult.Authenticated(profile)
    }

    override suspend fun sendPasswordReset(username: String): AuthResult =
        AuthResult.PasswordResetInstructions(username, "Follow recovery instructions for @$username.")

    override suspend fun verifyActivationLink(token: String): AuthResult = nextActivationResult

    override suspend fun resendActivationLink(email: String): AuthResult =
        AuthResult.ActivationLinkSent(email)

    override suspend fun signOut() {
        activeUser = null
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SwiftCubePhase1AuthTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    // ---- Validation Rules ----

    @Test
    fun validators_enforceEmailUsernameAndPasswordRules() {
        assertNotNull(AuthValidators.validateEmail(""))
        assertNotNull(AuthValidators.validateEmail("bad-email"))
        assertNull(AuthValidators.validateEmail("cuber@example.com"))

        // Username: max 8 chars, allowed chars, reserved, inappropriate
        assertNotNull(AuthValidators.validateUsername(""))
        assertNotNull(AuthValidators.validateUsername("ninechars"))
        assertNotNull(AuthValidators.validateUsername("bad-name"))
        assertNotNull(AuthValidators.validateUsername("admin"))
        assertNotNull(AuthValidators.validateUsername("GUEST"))
        assertNotNull(AuthValidators.validateUsername("porn123"))
        assertNull(AuthValidators.validateUsername("cuber_1"))
        assertNull(AuthValidators.validateUsername("12345678"))

        // Password: 8-16 chars, no spaces, confirmation match, strength meter
        assertNotNull(AuthValidators.validateRegistrationPassword("short"))
        assertNotNull(AuthValidators.validateRegistrationPassword("seventeenchars123"))
        assertNotNull(AuthValidators.validateRegistrationPassword("has space"))
        assertNull(AuthValidators.validateRegistrationPassword("GoodPass1!"))

        assertNotNull(AuthValidators.validateConfirmPassword("GoodPass1!", "Mismatch1!"))
        assertNull(AuthValidators.validateConfirmPassword("GoodPass1!", "GoodPass1!"))

        assertEquals(PasswordStrength.EMPTY, AuthValidators.evaluatePasswordStrength(""))
        assertEquals(PasswordStrength.WEAK, AuthValidators.evaluatePasswordStrength("abc"))
        assertEquals(PasswordStrength.FAIR, AuthValidators.evaluatePasswordStrength("Abcdefg1"))
        assertEquals(PasswordStrength.STRONG, AuthValidators.evaluatePasswordStrength("Abcdefg123"))
        assertEquals(PasswordStrength.VERY_STRONG, AuthValidators.evaluatePasswordStrength("Abcdefg1!2"))
    }

    // ---- First Launch & Returning User Routing ----

    @Test
    fun firstLaunch_neverOpensDashboardDirectly_andSkipOpensAuthEntry() = runTest {
        val prefs = TestPrefsRepo()
        val vm = AppViewModel(prefs, UnconfiguredAuthRepository())
        val job = launch { vm.uiState.collect {} }

        advanceUntilIdle()
        assertEquals(AppFlowState.FirstLaunch, vm.uiState.value.flowState)

        vm.continueFromWelcome()
        advanceUntilIdle()
        assertEquals(AppFlowState.Onboarding(isReplay = false), vm.uiState.value.flowState)

        vm.skipOnboarding()
        advanceUntilIdle()
        assertTrue(prefs.preferences.first().onboardingCompleted)
        assertEquals(AppFlowState.AuthenticationEntry, vm.uiState.value.flowState)
        assertFalse(vm.uiState.value.isGuest)
        assertFalse(vm.uiState.value.isAuthenticated)

        job.cancel()
    }

    @Test
    fun returningUsers_routeCorrectlyAndNeverFalselyAuthenticate() = runTest {
        // Logged-out returning user -> Auth Entry (onboarding NOT repeated)
        val loggedOutVm = AppViewModel(
            TestPrefsRepo(UserPreferences(onboardingCompleted = true, sessionMode = SessionMode.LOGGED_OUT)),
            UnconfiguredAuthRepository(),
        )
        val j1 = launch { loggedOutVm.uiState.collect {} }
        advanceUntilIdle()
        assertEquals(AppFlowState.AuthenticationEntry, loggedOutVm.uiState.value.flowState)
        j1.cancel()

        // Guest returning user -> Guest Dashboard
        val guestVm = AppViewModel(
            TestPrefsRepo(UserPreferences(onboardingCompleted = true, sessionMode = SessionMode.GUEST)),
            UnconfiguredAuthRepository(),
        )
        val j2 = launch { guestVm.uiState.collect {} }
        advanceUntilIdle()
        assertEquals(AppFlowState.Guest, guestVm.uiState.value.flowState)
        j2.cancel()

        // Forged/stale AUTHENTICATED flag with no verified backend user -> MUST fall back to Auth Entry!
        val forgedPrefs = TestPrefsRepo(UserPreferences(onboardingCompleted = true, sessionMode = SessionMode.AUTHENTICATED))
        val unverifiedVm = AppViewModel(forgedPrefs, UnconfiguredAuthRepository())
        val j3 = launch { unverifiedVm.uiState.collect {} }
        advanceUntilIdle()
        assertEquals(AppFlowState.AuthenticationEntry, unverifiedVm.uiState.value.flowState)
        assertFalse(unverifiedVm.uiState.value.isAuthenticated)
        j3.cancel()

        // Persistence guard: setSessionMode(AUTHENTICATED) is never saved verbatim to local preferences
        forgedPrefs.setSessionMode(SessionMode.AUTHENTICATED)
        assertEquals(SessionMode.LOGGED_OUT, forgedPrefs.preferences.first().sessionMode)

        // Real backend user -> Authenticated Dashboard
        val profile = AccountProfile("u1", "a@b.com", "speed", "en", true, AuthProviderType.EMAIL_PASSWORD)
        val authVm = AppViewModel(
            TestPrefsRepo(UserPreferences(onboardingCompleted = true)),
            FakeAuthRepo(activeUser = profile),
        )
        val j4 = launch { authVm.uiState.collect {} }
        advanceUntilIdle()
        assertEquals(AppFlowState.Authenticated(profile), authVm.uiState.value.flowState)
        j4.cancel()
    }

    // ---- Unconnected Backend Honesty & Activation Links ----

    @Test
    fun unconfiguredBackend_rejectsSignInAndRegistrationHonestly() = runTest {
        val prefs = TestPrefsRepo(UserPreferences(onboardingCompleted = true))
        val vm = AppViewModel(prefs, UnconfiguredAuthRepository())
        val job = launch { vm.uiState.collect {} }
        advanceUntilIdle()

        vm.openSignIn()
        vm.submitSignIn("cuber@example.com", "ValidPass1!")
        advanceUntilIdle()
        assertEquals(AppFlowState.SigningIn, vm.uiState.value.flowState)
        assertFalse(vm.uiState.value.isAuthenticated)
        assertNotNull(vm.uiState.value.authError)
        assertTrue(vm.uiState.value.authError!!.contains("not connected", ignoreCase = true))

        vm.openSignUp()
        vm.submitRegistration("cuber@example.com", "speed1", "en", "ValidPass1!", "ValidPass1!")
        advanceUntilIdle()
        assertEquals(AppFlowState.Registering, vm.uiState.value.flowState)
        assertFalse(vm.uiState.value.isAuthenticated)
        assertNotNull(vm.uiState.value.authError)

        job.cancel()
    }

    @Test
    fun connectedBackend_handlesSignInRegistrationActivationAndErrors() = runTest {
        val profile = AccountProfile("u1", "cuber@example.com", "speeder", "en", true, AuthProviderType.EMAIL_PASSWORD)
        val authRepo = FakeAuthRepo(
            nextActivationResult = AuthResult.ActivationChecked(
                status = ActivationLinkStatus.EXPIRED,
                message = "Link expired.",
            ),
        )
        val vm = AppViewModel(TestPrefsRepo(UserPreferences(onboardingCompleted = true)), authRepo)
        val job = launch { vm.uiState.collect {} }
        advanceUntilIdle()

        // Bad credentials -> error message, never authenticated
        vm.openSignIn()
        vm.submitSignIn("cuber@example.com", "WrongPass1!")
        advanceUntilIdle()
        assertEquals("Invalid email or password.", vm.uiState.value.authError)
        assertFalse(vm.uiState.value.isAuthenticated)

        // Registration -> Email activation link pending (NOT manual code)
        vm.openSignUp()
        vm.submitRegistration("cuber@example.com", "speeder", "fr", "ValidPass1!", "ValidPass1!")
        advanceUntilIdle()
        assertTrue(vm.uiState.value.flowState is AppFlowState.EmailVerificationPending)

        // Expired link handled cleanly
        vm.handleActivationLink("expired-tok")
        advanceUntilIdle()
        assertEquals(ActivationLinkStatus.EXPIRED, vm.uiState.value.activationStatus)

        // Verified link auto-continues to dashboard
        val verifiedRepo = FakeAuthRepo(
            nextActivationResult = AuthResult.ActivationChecked(
                status = ActivationLinkStatus.VERIFIED,
                message = "Verified!",
                profile = profile,
            ),
        )
        val verifiedVm = AppViewModel(TestPrefsRepo(UserPreferences(onboardingCompleted = true)), verifiedRepo)
        val j2 = launch { verifiedVm.uiState.collect {} }
        advanceUntilIdle()
        verifiedVm.handleActivationLink("ok-tok")
        advanceUntilIdle()
        assertEquals(AppFlowState.Authenticated(profile), verifiedVm.uiState.value.flowState)

        // Sign out returns to Auth Entry without repeating onboarding
        verifiedVm.signOut()
        advanceUntilIdle()
        assertEquals(AppFlowState.AuthenticationEntry, verifiedVm.uiState.value.flowState)
        assertTrue(verifiedVm.uiState.value.onboardingCompleted)

        j2.cancel()
        job.cancel()
    }

    // ---- End-to-End Compose Navigation UI Tests ----

    @Test
    @Config(sdk = [36], qualifiers = "w411dp-h915dp-mdpi")
    fun uiFlow_welcomeThroughTourToAuthEntryThenGuestDashboard() {
        val prefs = TestPrefsRepo()
        val vm = AppViewModel(prefs, UnconfiguredAuthRepository())

        composeTestRule.setContent {
            val state by vm.uiState.collectAsStateWithLifecycle()
            SwiftCubeTheme(themeMode = state.themeMode) {
                SwiftCubeRootRouter(uiState = state, viewModel = vm)
            }
        }
        testDispatcher.scheduler.advanceUntilIdle()
        composeTestRule.waitForIdle()

        // 1. Welcome screen appears first
        composeTestRule.onNodeWithText("WELCOME TO SWIFT CUBE").assertIsDisplayed()
        composeTestRule.onNodeWithTag("welcome_continue_button").performClick()
        testDispatcher.scheduler.advanceUntilIdle()
        composeTestRule.waitForIdle()

        // 2. Interactive 5-section tour verifies Previous/Next and Skip Tour -> Auth Entry
        composeTestRule.onNodeWithTag("onboarding_section_title_dashboard").assertIsDisplayed()
        composeTestRule.onNodeWithTag("onboarding_continue_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("onboarding_section_title_timer").assertIsDisplayed()
        composeTestRule.onNodeWithTag("onboarding_back_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("onboarding_section_title_dashboard").assertIsDisplayed()

        composeTestRule.onNodeWithTag("onboarding_skip_button").performClick()
        testDispatcher.scheduler.advanceUntilIdle()
        composeTestRule.waitForIdle()

        // 3. Authentication Entry appears (NEVER straight to Dashboard)
        composeTestRule.onNodeWithText("Choose how to enter.").assertIsDisplayed()
        composeTestRule.onNodeWithTag("auth_entry_sign_in_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("auth_entry_create_account_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("auth_entry_guest_button").performScrollTo().assertIsDisplayed()

        // 4. Sign In -> Forgot Password -> Back -> Back to Auth Entry
        composeTestRule.onNodeWithTag("auth_entry_sign_in_button").performScrollTo().performClick()
        testDispatcher.scheduler.advanceUntilIdle()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Welcome back.").assertIsDisplayed()
        composeTestRule.onNodeWithTag("sign_in_forgot_password_button").performScrollTo().performClick()
        testDispatcher.scheduler.advanceUntilIdle()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Reset your password.").assertIsDisplayed()
        composeTestRule.onNodeWithTag("auth_back_button").performClick()
        testDispatcher.scheduler.advanceUntilIdle()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Welcome back.").assertIsDisplayed()
        composeTestRule.onNodeWithTag("auth_back_button").performClick()
        testDispatcher.scheduler.advanceUntilIdle()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Choose how to enter.").assertIsDisplayed()

        // 5. Create Account multi-step flow (Email -> Language -> Username -> Password)
        composeTestRule.onNodeWithTag("auth_entry_create_account_button").performScrollTo().performClick()
        testDispatcher.scheduler.advanceUntilIdle()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("sign_up_email_input").performTextInput("cuber@example.com")
        composeTestRule.onNodeWithTag("sign_up_continue_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Choose your language.").assertIsDisplayed()
        composeTestRule.onNodeWithTag("sign_up_lang_${RegistrationLanguages.DEFAULT_CODE}").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("sign_up_continue_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Pick a username.").assertIsDisplayed()
        composeTestRule.onNodeWithTag("sign_up_username_input").performTextInput("cube1234")
        composeTestRule.onNodeWithTag("sign_up_continue_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Set a password.").assertIsDisplayed()
        composeTestRule.onNodeWithTag("sign_up_password_input").performTextInput("GoodPass1!")
        composeTestRule.onNodeWithTag("sign_up_confirm_password_input").performTextInput("GoodPass1!")
        composeTestRule.onNodeWithTag("sign_up_submit_button").performClick()
        testDispatcher.scheduler.advanceUntilIdle()
        composeTestRule.waitForIdle()
        // Honest backend-unconnected refusal banner appears
        composeTestRule.onNodeWithTag("auth_error_banner").assertIsDisplayed()

        // Return to Auth Entry (4 steps back: Password -> Username -> Language -> Email -> Auth Entry)
        repeat(4) {
            composeTestRule.onNodeWithTag("auth_back_button").performClick()
            testDispatcher.scheduler.advanceUntilIdle()
            composeTestRule.waitForIdle()
        }
        composeTestRule.onNodeWithText("Choose how to enter.").assertIsDisplayed()

        // 6. Continue as Guest opens Dashboard and shows first-time "Want a tour?" prompt
        composeTestRule.onNodeWithTag("auth_entry_guest_button").performScrollTo().performClick()
        testDispatcher.scheduler.advanceUntilIdle()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("tour_prompt_title").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tour_prompt_no_button").performClick()
        testDispatcher.scheduler.advanceUntilIdle()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("SWIFT CUBE").assertIsDisplayed()

        // 7. Settings shows Guest status and Sign In returns cleanly to Dashboard on Back
        composeTestRule.onNodeWithTag("nav_item_settings").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Guest (local only)").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_open_sign_in").performScrollTo().performClick()
        testDispatcher.scheduler.advanceUntilIdle()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Welcome back.").assertIsDisplayed()
        composeTestRule.onNodeWithTag("auth_back_button").performClick()
        testDispatcher.scheduler.advanceUntilIdle()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("nav_item_settings").assertIsDisplayed()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w915dp-h411dp-mdpi")
    fun landscapeLayout_authEntryRendersCleanly() {
        val vm = AppViewModel(
            TestPrefsRepo(UserPreferences(onboardingCompleted = true)),
            UnconfiguredAuthRepository(),
        )
        composeTestRule.setContent {
            val state by vm.uiState.collectAsStateWithLifecycle()
            SwiftCubeTheme(themeMode = ThemeMode.DARK) {
                SwiftCubeRootRouter(uiState = state, viewModel = vm)
            }
        }
        testDispatcher.scheduler.advanceUntilIdle()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Choose how to enter.").assertIsDisplayed()
        composeTestRule.onNodeWithTag("auth_entry_sign_in_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("auth_entry_create_account_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("auth_entry_guest_button").performScrollTo().assertIsDisplayed()
    }
}
