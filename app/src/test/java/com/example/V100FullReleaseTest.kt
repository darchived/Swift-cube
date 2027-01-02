package com.example

import com.example.archive.ArchiveSchema
import com.example.archive.ArchiveSelection
import com.example.auth.AppFlowState
import com.example.auth.SessionMode
import com.example.changelog.ChangelogCatalog
import com.example.core.AppVersion
import com.example.core.PreferencesRepository
import com.example.model.PlatformModules
import com.example.music.MusicPlayerSettings
import com.example.music.MusicTrack
import com.example.personalization.AppThemeConfig
import com.example.smartcube.SmartCubeConnectionState
import com.example.smartcube.SmartCubeUiState
import com.example.timer.model.TimerBehaviorSettings
import com.example.ui.AppViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class V100FullReleaseTest {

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
    fun versionIsV100FullRelease() {
        assertEquals("v1.0.0", AppVersion.RELEASE_VERSION)
    }

    @Test
    fun archiveSchemaRoundTripsAllSectionsAndStripsPrivatePaths() {
        val theme = AppThemeConfig(
            useDefaultPalette = false,
            primaryColorHex = 0xFF7C3AED,
            backgroundImagePath = "/data/user/0/secret/bg.png",
            backgroundVideoPath = "/data/user/0/secret/live.mp4",
        )
        val timerSettings = TimerBehaviorSettings(
            inspectionEnabled = true,
            inspectionDurationSec = 15,
        )
        val musicSettings = MusicPlayerSettings(
            volume = 0.45f,
            loopEnabled = false,
            tracks = listOf(
                MusicTrack(
                    id = "trk_1",
                    title = "Focus Beat",
                    localPath = "/data/user/0/secret/music/focus.mp3",
                ),
            ),
            activeTrackId = "trk_1",
        )
        val timesJson = JSONObject()
            .put("sessions", org.json.JSONArray().put(JSONObject().put("id", "s1").put("name", "Main")))
            .put("solves", org.json.JSONArray().put(JSONObject().put("id", "v1").put("rawTimeMs", 12340L)))
            .toString()

        val payload = ArchiveSchema.buildPayloadJson(
            selection = ArchiveSelection().withAll(true),
            appVersion = "v1.0.0",
            themeConfig = theme,
            timesBackupJson = timesJson,
            timerSettings = timerSettings,
            musicSettings = musicSettings,
            exportedAtMs = 1_700_000_000_000L,
        )

        // Ensure no private filesystem paths leak into exported/shareable JSON.
        assertFalse(payload.contains("/data/user/0/secret/bg.png"))
        assertFalse(payload.contains("/data/user/0/secret/live.mp4"))
        assertFalse(payload.contains("/data/user/0/secret/music/focus.mp3"))

        val preview = ArchiveSchema.inspectPayload(payload).getOrThrow()
        assertTrue(preview.hasPersonalization)
        assertTrue(preview.hasTimes)
        assertTrue(preview.hasTimerSettings)
        assertTrue(preview.hasMusicSettings)
        assertEquals(1, preview.sessionCount)
        assertEquals(1, preview.solveCount)
    }

    @Test
    fun archiveSchemaSupportsSelectiveSectionExport() {
        val themeOnly = ArchiveSelection(
            personalization = true,
            times = false,
            timerSettings = false,
            musicSettings = false,
        )
        assertFalse(themeOnly.all)
        assertTrue(themeOnly.hasAnySelected)

        val payload = ArchiveSchema.buildPayloadJson(
            selection = themeOnly,
            appVersion = "v1.0.0",
            themeConfig = AppThemeConfig(useDefaultPalette = false),
            timesBackupJson = """{"sessions":[],"solves":[]}""",
            timerSettings = TimerBehaviorSettings(),
            musicSettings = MusicPlayerSettings(),
        )
        val preview = ArchiveSchema.inspectPayload(payload).getOrThrow()
        assertTrue(preview.hasPersonalization)
        assertFalse(preview.hasTimes)
        assertFalse(preview.hasTimerSettings)
        assertFalse(preview.hasMusicSettings)
    }

    @Test
    fun archiveSchemaRejectsMalformedOrWrongSchemaJson() {
        assertTrue(ArchiveSchema.inspectPayload("").isFailure)
        assertTrue(ArchiveSchema.inspectPayload("{not json").isFailure)
        assertTrue(ArchiveSchema.inspectPayload("""{"schema":"other.v1","sections":{}}""").isFailure)
        assertTrue(ArchiveSchema.inspectPayload("""{"schema":"swiftcube.archive.v1"}""").isFailure)
    }

    @Test
    fun musicPlayerSettingsClampsAndStepsVolumeIndependently() {
        val start = MusicPlayerSettings(volume = 0.50f)
        assertEquals(0.55f, start.stepVolume(MusicPlayerSettings.VOLUME_STEP).volume, 0.001f)
        assertEquals(0.45f, start.stepVolume(-MusicPlayerSettings.VOLUME_STEP).volume, 0.001f)
        assertEquals(1f, MusicPlayerSettings(volume = 0.98f).stepVolume(0.10f).volume, 0.001f)
        assertEquals(0f, MusicPlayerSettings(volume = 0.02f).stepVolume(-0.10f).volume, 0.001f)
        assertEquals(0f, MusicPlayerSettings(volume = -2f).clampedVolume(), 0.001f)
        assertEquals(1f, MusicPlayerSettings(volume = 5f).clampedVolume(), 0.001f)
    }

    @Test
    fun smartCubeContinueAnywayKeepsVirtualCubeHidden() {
        val noCubeState = SmartCubeUiState(
            connectionState = SmartCubeConnectionState.Disconnected,
            continueWithoutCube = true,
            noCubeTimerRunning = true,
            noCubeElapsedMs = 4_250L,
        )
        assertFalse(noCubeState.isVirtualCubeVisible)
        assertTrue(noCubeState.continueWithoutCube)
        assertTrue(noCubeState.noCubeTimerRunning)
    }

    @Test
    fun changelogReleasesHaveDirectItemsAndValidRoutes() {
        val validRoutes = setOf(
            PlatformModules.ROUTE_HOME,
            PlatformModules.ROUTE_TIMER,
            PlatformModules.ROUTE_TIMER_HISTORY,
            PlatformModules.ROUTE_PLAY,
            PlatformModules.ROUTE_LEARNING_BOOK,
            PlatformModules.ROUTE_TRAINING,
            PlatformModules.ROUTE_SETTINGS,
            PlatformModules.ROUTE_SMART_CUBE,
            PlatformModules.ROUTE_MUSIC_PLAYER,
            PlatformModules.ROUTE_CONFIG_ARCHIVE,
            PlatformModules.ROUTE_CHANGELOG,
            PlatformModules.ROUTE_THEME_EDITOR,
            PlatformModules.ROUTE_ASSISTANT,
        )
        assertTrue(ChangelogCatalog.releases.isNotEmpty())
        val v100 = ChangelogCatalog.releases.first { it.version == "V1.0.0" }
        assertEquals("V1.0.0", v100.version)
        assertTrue(v100.description.isNotBlank())
        assertTrue(v100.additions.isNotEmpty())
        assertTrue(v100.fixes.isNotEmpty())
        ChangelogCatalog.releases.forEach { release ->
            (release.additions + release.fixes).forEach { item ->
                assertTrue(item.text.isNotBlank())
                assertEquals("Check it out", item.checkLabel)
                assertTrue("Invalid changelog route: ${item.targetRoute}", item.targetRoute in validRoutes)
            }
        }
    }

    @Test
    fun appViewModelRoutesDirectlyToLocalWorkspaceWithoutLoginGate() = runTest {
        val repo = InMemoryPrefsRepo()
        val vm = AppViewModel(preferencesRepository = repo)
        val collectJob = launch { vm.uiState.collect {} }
        advanceUntilIdle()
        assertEquals(AppFlowState.FirstLaunch, vm.uiState.value.flowState)

        vm.continueFromWelcome()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.flowState is AppFlowState.Onboarding)

        vm.completeOnboarding(
            themeMode = com.example.model.ThemeMode.DARK,
            preferredEvent = "3×3",
            preferredMethod = "CFOP",
        )
        advanceUntilIdle()
        assertEquals(AppFlowState.Guest, vm.uiState.value.flowState)
        assertEquals(SessionMode.GUEST, vm.uiState.value.sessionMode)
        collectJob.cancel()
    }

    private class InMemoryPrefsRepo : PreferencesRepository {
        private val state = MutableStateFlow(com.example.core.UserPreferences())
        override val preferences: Flow<com.example.core.UserPreferences> = state

        override suspend fun setThemeMode(themeMode: com.example.model.ThemeMode) {
            state.value = state.value.copy(themeMode = themeMode)
        }

        override suspend fun setOnboardingCompleted(completed: Boolean) {
            state.value = state.value.copy(onboardingCompleted = completed)
        }

        override suspend fun setSessionMode(sessionMode: SessionMode) {
            state.value = state.value.copy(sessionMode = sessionMode)
        }

        override suspend fun setPreferredLanguage(languageCode: String) {
            state.value = state.value.copy(preferredLanguage = languageCode)
        }

        override suspend fun setPreferredEvent(event: String) {
            state.value = state.value.copy(preferredEvent = event)
        }

        override suspend fun setPreferredMethod(method: String) {
            state.value = state.value.copy(preferredMethod = method)
        }

        override suspend fun completeOnboarding(
            themeMode: com.example.model.ThemeMode,
            preferredEvent: String,
            preferredMethod: String,
        ) {
            state.value = state.value.copy(
                themeMode = themeMode,
                preferredEvent = preferredEvent,
                preferredMethod = preferredMethod,
                onboardingCompleted = true,
            )
        }
    }
}
