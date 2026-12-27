package com.example

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.assistant.AssistantHistoryRepository
import com.example.assistant.AssistantMessage
import com.example.assistant.DataStoreAssistantHistoryRepository
import com.example.assistant.configureAppCheck
import com.example.auth.AccountProfile
import com.example.auth.ActivationLinkStatus
import com.example.auth.AppFlowState
import com.example.auth.AuthRepository
import com.example.auth.AuthResult
import com.example.auth.GoogleIdentity
import com.example.auth.GoogleSelectionResult
import com.example.auth.SessionMode
import com.example.auth.UnconfiguredAuthRepository
import com.example.cameratimer.DataStoreCameraSolveRepository
import com.example.cloud.GuestDataMigrationManager
import com.example.cloud.MigrationResult
import com.example.core.DataStorePreferencesRepository
import com.example.core.PreferencesRepository
import com.example.core.UserPreferences
import com.example.externaltimer.DataStoreExternalTimerRepository
import com.example.methodbook.DataStoreMethodBookPreferencesRepository
import com.example.model.ThemeMode
import com.example.playground.DataStorePlaygroundPreferencesRepository
import com.example.solver.DataStoreSolverPreferencesRepository
import com.example.solver.SolverExplanationMode
import com.example.timer.data.DataStoreTimerPreferencesRepository
import com.example.timer.data.SolveRepository
import com.example.timer.data.SwiftCubeDatabase
import com.example.timer.model.SolvePenalty
import com.example.timer.model.TimerBehaviorSettings
import com.example.training.DataStoreTrainingPreferencesRepository
import com.example.ui.AppViewModel
import com.google.firebase.FirebaseApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.IOException

private class ThrowingAuthRepository : AuthRepository {
    override val isBackendConfigured: Boolean = false
    override val statusNotice: String = "Simulated backend init crash."
    override fun currentUser(): AccountProfile? = throw IllegalStateException("FirebaseAuth not initialized")
    override suspend fun signInWithEmail(email: String, password: String): AuthResult =
        AuthResult.BackendUnavailable("Unavailable")
    override suspend fun registerWithEmail(
        email: String,
        username: String,
        languageCode: String,
        password: String,
    ): AuthResult = AuthResult.BackendUnavailable("Unavailable")
    override suspend fun signInWithGoogle(): AuthResult = AuthResult.BackendUnavailable("Unavailable")
    override suspend fun selectGoogleAccount(): GoogleSelectionResult =
        GoogleSelectionResult.Unavailable("Unavailable")
    override suspend fun completeGoogleRegistration(
        identity: GoogleIdentity,
        displayName: String,
        username: String,
        optionalPassword: String?,
    ): AuthResult = AuthResult.BackendUnavailable("Unavailable")
    override suspend fun sendPasswordReset(username: String): AuthResult =
        AuthResult.BackendUnavailable("Unavailable")
    override suspend fun verifyActivationLink(token: String): AuthResult =
        AuthResult.ActivationChecked(ActivationLinkStatus.INVALID, "Unavailable")
    override suspend fun resendActivationLink(email: String): AuthResult =
        AuthResult.BackendUnavailable("Unavailable")
    override suspend fun signOut() {}
}

private class InMemoryPrefsRepo(
    initial: UserPreferences = UserPreferences(),
) : PreferencesRepository {
    private val backing = MutableStateFlow(initial)
    override val preferences: Flow<UserPreferences> = backing

    override suspend fun setThemeMode(themeMode: ThemeMode) {
        backing.value = backing.value.copy(themeMode = themeMode)
    }

    override suspend fun setOnboardingCompleted(completed: Boolean) {
        backing.value = backing.value.copy(onboardingCompleted = completed)
    }

    override suspend fun setSessionMode(sessionMode: SessionMode) {
        val safe = if (sessionMode == SessionMode.AUTHENTICATED) SessionMode.LOGGED_OUT else sessionMode
        backing.value = backing.value.copy(sessionMode = safe)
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
            onboardingCompleted = true,
            themeMode = themeMode,
            preferredEvent = preferredEvent,
            preferredMethod = preferredMethod,
        )
    }
}

private class EmptyAssistantHistoryRepo : AssistantHistoryRepository {
    override val messages: Flow<List<AssistantMessage>> = MutableStateFlow(emptyList())
    override suspend fun saveMessages(messages: List<AssistantMessage>) {}
    override suspend fun clear() {}
}

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StartupStabilityTest {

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
    fun configureAppCheck_withNullIntentAndNoFirebase_returnsGracefullyWithoutCrashing() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val result = configureAppCheck(context, null)
        // Must never throw regardless of whether FirebaseApp initializes in Robolectric.
        assertTrue(result.reason.isNotBlank())
        if (!result.firebaseInitialized) {
            assertFalse(result.appCheckConfigured)
        }
    }

    @Test
    fun preferencesRepository_emitsDefaultsWhenDataStoreThrowsIOException() = runTest {
        val failingDataStore = object : DataStore<Preferences> {
            override val data: Flow<Preferences> = flow {
                throw IOException("Simulated corrupt preferences file")
            }

            override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
                transform(emptyPreferences())
        }
        val repo = DataStorePreferencesRepository(failingDataStore)
        val prefs = repo.preferences.first()
        assertFalse(prefs.onboardingCompleted)
        assertEquals(ThemeMode.SYSTEM, prefs.themeMode)
        assertEquals(SessionMode.LOGGED_OUT, prefs.sessionMode)
    }

    @Test
    fun allFeatureDataStoreRepositories_recoverGracefullyOnIOException() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val failingDataStore = object : DataStore<Preferences> {
            override val data: Flow<Preferences> = flow {
                throw IOException("Simulated corrupt module DataStore file")
            }

            override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
                transform(emptyPreferences())
        }

        val timerRepo = DataStoreTimerPreferencesRepository(context, failingDataStore)
        assertEquals(TimerBehaviorSettings(), timerRepo.settings.first())
        assertTrue(timerRepo.customPresets.first().isEmpty())

        val cameraRepo = DataStoreCameraSolveRepository(failingDataStore)
        assertTrue(cameraRepo.records.first().isEmpty())

        val trainingRepo = DataStoreTrainingPreferencesRepository(failingDataStore)
        assertTrue(trainingRepo.progressState.first().records.isEmpty())

        val solverRepo = DataStoreSolverPreferencesRepository(failingDataStore)
        assertTrue(solverRepo.savedSolutions.first().isEmpty())
        assertEquals(SolverExplanationMode.BEGINNER, solverRepo.explanationMode.first())
        assertEquals(550, solverRepo.playbackSpeedMs.first())

        val assistantRepo = DataStoreAssistantHistoryRepository(failingDataStore)
        assertTrue(assistantRepo.messages.first().isEmpty())

        val methodBookRepo = DataStoreMethodBookPreferencesRepository(failingDataStore)
        assertTrue(methodBookRepo.progressState.first().lessonProgress.isEmpty())

        val externalTimerRepo = DataStoreExternalTimerRepository(failingDataStore)
        assertTrue(externalTimerRepo.preferences.first().mapping.hidEnabled)

        val playgroundRepo = DataStorePlaygroundPreferencesRepository(context, failingDataStore)
        assertEquals(3, playgroundRepo.selectedCubeSize.first())
        assertEquals(380, playgroundRepo.playbackSpeedMs.first())
        assertTrue(playgroundRepo.savedAlgorithms.first().isEmpty())
    }

    @Test
    fun unconfiguredAuthRepository_preservesHonestCustomFallbackReason() {
        val custom = "Firebase is not configured for package com.stardevs.swiftcube.diagnostic."
        val repo = UnconfiguredAuthRepository(customStatusNotice = custom)
        assertFalse(repo.isBackendConfigured)
        assertEquals(custom, repo.statusNotice)
    }

    @Test
    fun guestDataMigrationManager_withoutCloudRepository_failsHonestlyAndKeepsLocalData() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, SwiftCubeDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val solveRepo = SolveRepository(db.timerDao())
            val session = solveRepo.ensureDefaultSessionForEvent("333")
            solveRepo.saveSolve("333", session.id, 12_345L, SolvePenalty.NONE, "R U R' U'")

            val manager = GuestDataMigrationManager(
                solveRepository = solveRepo,
                assistantHistoryRepository = EmptyAssistantHistoryRepo(),
                preferencesRepository = InMemoryPrefsRepo(UserPreferences(onboardingCompleted = true)),
                cloudRepository = null,
            )

            val summary = manager.inspectLocalGuestData()
            assertEquals(1, summary.sessionCount)
            assertEquals(1, summary.solveCount)

            val result = manager.syncAndMigrate(pullFromCloud = true)
            assertTrue(result is MigrationResult.Failure)
            assertTrue((result as MigrationResult.Failure).message.contains("local data is safe", ignoreCase = true))

            // Local data must remain completely intact.
            assertEquals(1, solveRepo.getAllSolvesSnapshot().size)
        } finally {
            db.close()
        }
    }

    @Test
    fun appViewModel_withThrowingAuthRepository_doesNotCrashAndStartsSafely() = runTest {
        val prefs = InMemoryPrefsRepo(
            UserPreferences(onboardingCompleted = false, sessionMode = SessionMode.LOGGED_OUT),
        )
        val vm = AppViewModel(
            preferencesRepository = prefs,
            authRepository = ThrowingAuthRepository(),
            guestDataMigrationManager = null,
            connectivityObserver = null,
        )
        advanceUntilIdle()
        val state = vm.uiState.first { it.isLoaded }
        assertEquals(AppFlowState.FirstLaunch, state.flowState)
        assertFalse(state.isAuthBackendConfigured)
    }

    @Test
    fun appViewModel_returningUserAndGuestRestore_routeCorrectly() = runTest {
        val authEntryPrefs = InMemoryPrefsRepo(
            UserPreferences(onboardingCompleted = true, sessionMode = SessionMode.LOGGED_OUT),
        )
        val authVm = AppViewModel(authEntryPrefs, UnconfiguredAuthRepository())
        advanceUntilIdle()
        assertEquals(AppFlowState.AuthenticationEntry, authVm.uiState.first { it.isLoaded }.flowState)

        val guestPrefs = InMemoryPrefsRepo(
            UserPreferences(onboardingCompleted = true, sessionMode = SessionMode.GUEST),
        )
        val guestVm = AppViewModel(guestPrefs, UnconfiguredAuthRepository())
        advanceUntilIdle()
        assertEquals(AppFlowState.Guest, guestVm.uiState.first { it.isLoaded }.flowState)
    }

    @Test
    fun swiftCubeApplication_and_mainActivity_initializeWithoutCrash() {
        val app = ApplicationProvider.getApplicationContext<SwiftCubeApplication>()
        assertNotNull("SwiftCubeApplication container must initialize", app.container)

        val controller = Robolectric.buildActivity(MainActivity::class.java)
        val activity = controller.create().start().resume().get()
        assertNotNull(activity)
        controller.pause().stop().destroy()

        // Confirm Firebase absence never prevents Activity creation.
        val hasApps = runCatching { FirebaseApp.getApps(app).isNotEmpty() }.getOrDefault(false)
        if (!hasApps) {
            assertEquals(null, app.container?.cloudRepository)
            assertFalse(app.container?.authRepository?.isBackendConfigured ?: true)
        }
    }

    @Test
    fun projectBuildConfig_keepsDiagnosticVariantAndStableCiDebugKeystore() {
        val projectRoot = findProjectRoot()
        val gradleText = File(projectRoot, "app/build.gradle.kts").readText()
        assertTrue(gradleText.contains("""applicationId = "com.stardevs.swiftcube""""))
        assertTrue(gradleText.contains("""create("diagnostic")"""))
        assertTrue(gradleText.contains("""applicationIdSuffix = ".diagnostic""""))
        assertTrue(gradleText.contains("""versionNameSuffix = "-diag""""))

        val diagStrings = File(projectRoot, "app/src/diagnostic/res/values/strings.xml").readText()
        assertTrue(diagStrings.contains("Swift Cube Diag"))

        val workflow = File(projectRoot, ".github/workflows/android.yml").readText()
        assertTrue(workflow.contains("actions/cache@v4"))
        assertTrue(workflow.contains("swift-cube-ci-debug-keystore-v1"))
        assertTrue(workflow.contains(":app:assembleDiagnostic"))
        assertTrue(workflow.contains("com.stardevs.swiftcube.diagnostic"))
    }

    private fun findProjectRoot(): File {
        var dir: File? = File(System.getProperty("user.dir") ?: ".")
        while (dir != null) {
            if (File(dir, "settings.gradle.kts").exists()) return dir
            dir = dir.parentFile
        }
        error("Could not locate project root containing settings.gradle.kts")
    }
}
