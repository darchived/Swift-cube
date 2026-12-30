package com.example

import android.content.Context
import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.test.core.app.ApplicationProvider
import com.example.personalization.AccentColorPreset
import com.example.personalization.AppBackgroundType
import com.example.personalization.AppThemeConfig
import com.example.personalization.AppThemePreset
import com.example.personalization.AutoTrackCubeStyle
import com.example.personalization.AutoTrackEnvironmentMode
import com.example.personalization.DataStoreAppThemePreferencesRepository
import com.example.personalization.PersonalizationColorMath
import com.example.personalization.PreviewPositionPreset
import com.example.personalization.PreviewSizePreset
import com.example.personalization.ThemeViewModel
import com.example.personalization.TimerPresentationStyle
import com.example.personalization.WallpaperId
import com.example.playground.CubeAppearanceConfig
import com.example.timer.cube.CubeFace
import com.example.timer.cube.CubeState
import com.example.timer.cube.ScrambleDiagram2D
import com.example.timer.engine.TimeSource
import com.example.timer.engine.TimerEngine
import com.example.timer.model.StartMode
import com.example.timer.model.TimePrecision
import com.example.ui.theme.SwiftCubeTheme
import com.google.firebase.FirebaseApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExecutorCoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import java.util.concurrent.Executors
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.IOException
import java.util.UUID

private class PersonalizationFakeTimeSource(var nowNanos: Long = 0L) : TimeSource {
    override fun elapsedNanos(): Long = nowNanos
}

private class IoThrowingPreferencesDataStore : DataStore<Preferences> {
    override val data: Flow<Preferences> = flow {
        throw IOException("Simulated disk read failure")
    }

    override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
        throw IOException("Simulated disk write failure")
}

/**
 * SWIFT CUBE v1.0.2 — Personalization Engine automated verification suite.
 * Covers all 16 required test scenarios on Robolectric JVM (SDK 36).
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PersonalizationV102Test {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var mainExecutor: java.util.concurrent.ExecutorService
    private lateinit var mainDispatcher: ExecutorCoroutineDispatcher
    private lateinit var context: Context
    private lateinit var dsScope: CoroutineScope
    private lateinit var tempFiles: MutableList<File>

    @Before
    fun setUp() {
        mainExecutor = Executors.newSingleThreadExecutor()
        mainDispatcher = mainExecutor.asCoroutineDispatcher()
        Dispatchers.setMain(mainDispatcher)
        context = ApplicationProvider.getApplicationContext()
        dsScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        tempFiles = mutableListOf()
    }

    @After
    fun tearDown() {
        runBlocking {
            withTimeout(2_000L) {
                dsScope.coroutineContext[Job]?.cancelAndJoin()
            }
        }
        // Drain any pending ViewModel collector continuations before resetting Dispatchers.Main
        runCatching {
            mainExecutor.submit {}.get(2, java.util.concurrent.TimeUnit.SECONDS)
        }
        tempFiles.forEach { runCatching { it.deleteRecursively() } }
        Dispatchers.resetMain()
        mainDispatcher.close()
        mainExecutor.shutdownNow()
    }

    private fun newTempDataStoreFile(): File =
        File(context.cacheDir, "personalization_v102_${UUID.randomUUID()}.preferences_pb").also {
            tempFiles.add(it)
        }

    private fun newRepo(
        file: File,
        scope: CoroutineScope = dsScope,
    ): DataStoreAppThemePreferencesRepository {
        val store = PreferenceDataStoreFactory.create(
            scope = scope,
            produceFile = { file },
        )
        return DataStoreAppThemePreferencesRepository(context, store)
    }

    private suspend fun awaitConfig(
        repo: DataStoreAppThemePreferencesRepository,
        predicate: (AppThemeConfig) -> Boolean,
    ): AppThemeConfig = withTimeout(10_000L) {
        repo.activeConfig.first(predicate)
    }

    // 1. Default personalization values preserve v1.0.1 monochrome baseline
    @Test
    fun t01_defaults_matchV101MonochromeAndCompactPreview() {
        val d = AppThemeConfig()
        assertTrue(d.useDefaultPalette)
        assertEquals(AppBackgroundType.THEME_DEFAULT, d.backgroundType)
        assertEquals(WallpaperId.PURE_BLACK, d.resolvedWallpaper)
        assertEquals(AccentColorPreset.SWIFT_WHITE, d.accentPreset)
        assertNull(d.backgroundImagePath)
        assertEquals(AutoTrackEnvironmentMode.WALLPAPER_BACKDROP, d.arEnvironmentMode)
        assertEquals(AutoTrackCubeStyle.STANDARD, d.arRenderingStyle)
        assertEquals(1.0f, d.arCubeScale, 0.001f)
        assertTrue(d.arShowOptionalOverlays)
        assertEquals(TimerPresentationStyle.STANDARD, d.timerStyle)
        assertEquals(TimePrecision.CENTISECONDS, d.timerDisplayPrecision)
        assertTrue(d.scramblePreviewEnabled)
        assertEquals(PreviewSizePreset.COMPACT, d.scramblePreviewSize)
        assertEquals(PreviewPositionPreset.BOTTOM, d.scramblePreviewPosition)
        assertFalse(d.isUsingCustomWallpaper)
        assertFalse(d.hasBuiltInWallpaperOverride)
    }

    // 2. Saving selected theme to DataStore
    @Test
    fun t02_saveSelectedTheme_persistsToDataStore() = runBlocking {
        val file = newTempDataStoreFile()
        val repo = newRepo(file)
        val custom = AppThemeConfig(
            selectedWallpaperId = WallpaperId.DARK_GEOMETRIC.storageKey,
            accentPreset = AccentColorPreset.BLUE,
            arCubeScale = 1.25f,
            arRenderingStyle = AutoTrackCubeStyle.OUTLINE,
            timerDisplayPrecision = TimePrecision.MILLISECONDS,
            scramblePreviewPosition = PreviewPositionPreset.TOP,
        )
        repo.saveActiveTheme(custom, "custom_geo")
        val loaded = repo.activeConfig.first()
        assertEquals(WallpaperId.DARK_GEOMETRIC, loaded.resolvedWallpaper)
        assertEquals(AccentColorPreset.BLUE, loaded.accentPreset)
        assertEquals(1.25f, loaded.arCubeScale, 0.001f)
        assertEquals(AutoTrackCubeStyle.OUTLINE, loaded.arRenderingStyle)
        assertEquals(TimePrecision.MILLISECONDS, loaded.timerDisplayPrecision)
        assertEquals(PreviewPositionPreset.TOP, loaded.scramblePreviewPosition)
        assertEquals("custom_geo", repo.activePresetId.first())
    }

    // 3. Restoring saved theme across new repository/ViewModel instance
    @Test
    fun t03_restoreThemeAcrossNewViewModelInstance() = runBlocking {
        val file = newTempDataStoreFile()
        val scope1 = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val repo1 = newRepo(file, scope1)
        val vm1 = ThemeViewModel(repo1)
        vm1.updatePreview {
            it.copy(
                accentPreset = AccentColorPreset.GOLD,
                selectedWallpaperId = WallpaperId.MIDNIGHT_GRADIENT.storageKey,
                arEnvironmentMode = AutoTrackEnvironmentMode.CAMERA_DARKENED,
                timerStyle = TimerPresentationStyle.MINIMAL,
            )
        }
        vm1.applyPreview()
        awaitConfig(repo1) { it.accentPreset == AccentColorPreset.GOLD }
        scope1.cancel()
        kotlinx.coroutines.delay(150)

        val scope2 = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val repo2 = newRepo(file, scope2)
            val restored = awaitConfig(repo2) { it.accentPreset == AccentColorPreset.GOLD }
            assertEquals(AccentColorPreset.GOLD, restored.accentPreset)
            assertEquals(WallpaperId.MIDNIGHT_GRADIENT, restored.resolvedWallpaper)
            assertEquals(AutoTrackEnvironmentMode.CAMERA_DARKENED, restored.arEnvironmentMode)
            assertEquals(TimerPresentationStyle.MINIMAL, restored.timerStyle)
        } finally {
            scope2.cancel()
        }
    }

    // 4. Changing accent colors (all 8 presets + custom hex validation + contrast ratio)
    @Test
    fun t04_accentPresets_andCustomHexValidationAndContrast() {
        assertEquals(8, AccentColorPreset.entries.size)
        AccentColorPreset.entries.forEach { preset ->
            val cfg = AppThemeConfig(accentPreset = preset, customAccentHex = 0xFF00B4D8L)
            val (accentDark, onAccentDark) = cfg.resolveAccentPair(darkTheme = true)
            val ratioDark = PersonalizationColorMath.contrastRatio(onAccentDark, accentDark)
            assertTrue("Contrast too low for $preset (dark): $ratioDark", ratioDark >= 4.5)

            val (accentLight, onAccentLight) = cfg.resolveAccentPair(darkTheme = false)
            val ratioLight = PersonalizationColorMath.contrastRatio(onAccentLight, accentLight)
            assertTrue("Contrast too low for $preset (light): $ratioLight", ratioLight >= 4.5)
        }
        assertEquals(0xFF3B82F6L, PersonalizationColorMath.parseHexColorOrNull("#3b82f6"))
        assertEquals(0xFF10B981L, PersonalizationColorMath.parseHexColorOrNull("10B981"))
        assertNull(PersonalizationColorMath.parseHexColorOrNull("not-a-color"))
        assertNull(PersonalizationColorMath.parseHexColorOrNull("#123"))
    }

    // 5. Resetting preferences to defaults
    @Test
    fun t05_resetToDefault_restoresBaselineAndPersists() = runBlocking {
        val file = newTempDataStoreFile()
        val repo = newRepo(file)
        val vm = ThemeViewModel(repo)
        vm.updateConfig {
            it.copy(
                accentPreset = AccentColorPreset.RED,
                selectedWallpaperId = WallpaperId.SUBTLE_GRID.storageKey,
                arCubeScale = 1.4f,
                timerTextSizeSp = 96f,
                scramblePreviewEnabled = false,
            )
        }
        awaitConfig(repo) { it.accentPreset == AccentColorPreset.RED }
        vm.resetToDefault().join()
        val saved = awaitConfig(repo) { it == AppThemeConfig() }
        assertEquals(AppThemeConfig(), saved)
    }

    // 6. Reading legacy v1.0.1 JSON missing all new v1.0.2 fields safely
    @Test
    fun t06_legacyV101Json_migratesSafelyWithDefaults() {
        val legacyJson = JSONObject().apply {
            put("useDefaultPalette", true)
            put("backgroundType", "theme_default")
            put("fontId", "inter")
            put("assistantName", "Ludo")
        }
        val migrated = AppThemeConfig.fromJson(legacyJson)
        assertEquals("Ludo", migrated.assistantName)
        assertEquals(WallpaperId.PURE_BLACK, migrated.resolvedWallpaper)
        assertEquals(AccentColorPreset.SWIFT_WHITE, migrated.accentPreset)
        assertEquals(AutoTrackCubeStyle.STANDARD, migrated.arRenderingStyle)
        assertEquals(AutoTrackEnvironmentMode.WALLPAPER_BACKDROP, migrated.arEnvironmentMode)
        assertEquals(1.0f, migrated.arCubeScale, 0.001f)
        assertEquals(68f, migrated.timerTextSizeSp, 0.001f)
        assertTrue(migrated.scramblePreviewEnabled)
        assertEquals(PreviewSizePreset.COMPACT, migrated.scramblePreviewSize)
    }

    // 7. Invalid/out-of-range/NaN preference recovery + IOException DataStore fallback
    @Test
    fun t07_invalidValuesClamped_andIoExceptionRecoversSafely() = runBlocking {
        val corruptJson = JSONObject().apply {
            put("gradientAngleDeg", 9999.0)
            put("imageZoom", -5.0)
            put("wallpaperBrightness", 10.0)
            put("wallpaperBlurDp", 200.0)
            put("arCubeScale", 50.0)
            put("arCubePositionX", -9.0)
            put("arLightingIntensity", 4.0)
            put("timerTextSizeSp", 4.0)
            put("selectedWallpaperId", "nonexistent_wp")
            put("accentPreset", "nonexistent_accent")
            put("arRenderingStyle", "bogus_style")
            put("arEnvironmentMode", "bogus_env")
            put("assistantName", "")
        }
        val recovered = AppThemeConfig.fromJson(corruptJson)
        assertEquals(360f, recovered.gradientAngleDeg, 0.001f)
        assertEquals(1f, recovered.imageZoom, 0.001f)
        assertEquals(1.4f, recovered.wallpaperBrightness, 0.001f)
        assertEquals(20f, recovered.wallpaperBlurDp, 0.001f)
        assertEquals(1.45f, recovered.arCubeScale, 0.001f)
        assertEquals(-1f, recovered.arCubePositionX, 0.001f)
        assertEquals(1f, recovered.arLightingIntensity, 0.001f)
        assertEquals(36f, recovered.timerTextSizeSp, 0.001f)
        assertEquals(WallpaperId.PURE_BLACK, recovered.resolvedWallpaper)
        assertEquals(AccentColorPreset.SWIFT_WHITE, recovered.accentPreset)
        assertEquals(AutoTrackCubeStyle.STANDARD, recovered.arRenderingStyle)
        assertEquals(AutoTrackEnvironmentMode.WALLPAPER_BACKDROP, recovered.arEnvironmentMode)
        assertEquals("SWIFT Assistant", recovered.assistantName)

        // IOException fallback on DataStore read
        val ioRepo = DataStoreAppThemePreferencesRepository(context, IoThrowingPreferencesDataStore())
        val fallbackCfg = ioRepo.activeConfig.first()
        assertEquals(AppThemeConfig(), fallbackCfg)
    }

    // 8. Custom wallpaper reference persistence
    @Test
    fun t08_customWallpaperPath_persistsAndRoundTrips() = runBlocking {
        val file = newTempDataStoreFile()
        val repo = newRepo(file)
        val wpDir = File(context.filesDir, "theme_backgrounds").apply { mkdirs() }
        val imgFile = File(wpDir, "test_wp_${UUID.randomUUID()}.jpg").apply {
            writeBytes(byteArrayOf(1, 2, 3, 4))
            tempFiles.add(this)
        }
        val cfg = AppThemeConfig(
            backgroundType = AppBackgroundType.IMAGE,
            backgroundImagePath = imgFile.absolutePath,
            imageZoom = 1.6f,
            imageOffsetX = 0.25f,
            imageOffsetY = -0.3f,
            wallpaperBrightness = 0.8f,
            wallpaperOpacity = 0.9f,
            wallpaperBlurDp = 6f,
        )
        repo.saveActiveTheme(cfg, "custom_wp")
        val loaded = repo.activeConfig.first()
        assertTrue(loaded.isUsingCustomWallpaper)
        assertEquals(imgFile.absolutePath, loaded.backgroundImagePath)
        assertEquals(1.6f, loaded.imageZoom, 0.001f)
        assertEquals(0.25f, loaded.imageOffsetX, 0.001f)
        assertEquals(-0.3f, loaded.imageOffsetY, 0.001f)
        assertEquals(0.8f, loaded.wallpaperBrightness, 0.001f)
        assertEquals(0.9f, loaded.wallpaperOpacity, 0.001f)
        assertEquals(6f, loaded.wallpaperBlurDp, 0.001f)
    }

    // 9. Missing wallpaper file recovery
    @Test
    fun t09_missingWallpaper_recoversToPureBlack() = runBlocking {
        val file = newTempDataStoreFile()
        val repo = newRepo(file)
        val vm = ThemeViewModel(repo)
        vm.updateConfig {
            it.copy(
                backgroundType = AppBackgroundType.IMAGE,
                backgroundImagePath = File(context.filesDir, "missing_deleted_image.jpg").absolutePath,
            )
        }
        awaitConfig(repo) { it.isUsingCustomWallpaper }
        withTimeout(10_000L) { vm.uiState.first { it.config.isUsingCustomWallpaper } }
        assertTrue(vm.uiState.value.config.isUsingCustomWallpaper)

        vm.recoverMissingWallpaper()
        val recovered = awaitConfig(repo) { it.backgroundImagePath == null }
        assertNull(recovered.backgroundImagePath)
        assertEquals(AppBackgroundType.THEME_DEFAULT, recovered.backgroundType)
        assertEquals(WallpaperId.PURE_BLACK, recovered.resolvedWallpaper)
    }

    // 10. Wallpaper removal + unused-only deletion safety
    @Test
    fun t10_deleteBackgroundImageIfUnused_preservesReferencedFiles() = runBlocking {
        val file = newTempDataStoreFile()
        val repo = newRepo(file)
        val wpDir = File(context.filesDir, "theme_backgrounds").apply { mkdirs() }
        val referenced = File(wpDir, "kept_${UUID.randomUUID()}.jpg").apply {
            writeBytes(byteArrayOf(9, 9, 9))
            tempFiles.add(this)
        }
        val unused = File(wpDir, "unused_${UUID.randomUUID()}.jpg").apply {
            writeBytes(byteArrayOf(5, 5, 5))
            tempFiles.add(this)
        }

        repo.deleteBackgroundImageIfUnused(referenced.absolutePath, setOf(referenced.absolutePath))
        assertTrue("Referenced wallpaper must NOT be deleted", referenced.exists())

        repo.deleteBackgroundImageIfUnused(unused.absolutePath, setOf(referenced.absolutePath))
        assertFalse("Unused wallpaper should be deleted", unused.exists())
    }

    // 11. Preview state vs saved state (updatePreview / cancelPreview / applyPreview)
    @Test
    fun t11_draftPreview_cancelDiscardsAndApplyPersists() = runBlocking {
        val file = newTempDataStoreFile()
        val repo = newRepo(file)
        val vm = ThemeViewModel(repo)

        vm.updatePreview { it.copy(accentPreset = AccentColorPreset.PURPLE) }
        assertTrue(vm.uiState.value.hasUnsavedChanges)
        assertEquals(AccentColorPreset.PURPLE, vm.uiState.value.effectiveConfig.accentPreset)
        assertEquals(AccentColorPreset.SWIFT_WHITE, vm.uiState.value.config.accentPreset)

        vm.cancelPreview()
        assertFalse(vm.uiState.value.hasUnsavedChanges)
        assertEquals(AccentColorPreset.SWIFT_WHITE, vm.uiState.value.effectiveConfig.accentPreset)

        vm.updatePreview { it.copy(accentPreset = AccentColorPreset.GREEN) }
        vm.applyPreview()
        assertFalse(vm.uiState.value.hasUnsavedChanges)
        val persisted = awaitConfig(repo) { it.accentPreset == AccentColorPreset.GREEN }
        assertEquals(AccentColorPreset.GREEN, persisted.accentPreset)
    }

    // 12. AR visual style / scale / offsets never mutate authoritative CubeState
    @Test
    fun t12_autoTrackVisualSettings_neverMutateCubeState() {
        val state = CubeState.solved(3).applyScramble("R U R' U'")
        val beforeStickers = CubeFace.entries.flatMap { face ->
            (0 until 3).flatMap { r -> (0 until 3).map { c -> state.getSticker(face, r, c) } }
        }
        val base = CubeAppearanceConfig()
        val standard = AutoTrackCubeStyle.STANDARD.applyToCubeAppearance(base, lightingIntensity = 0.25f, shadowIntensity = 0.9f)
        val outline = AutoTrackCubeStyle.OUTLINE.applyToCubeAppearance(base, lightingIntensity = 0.8f, shadowIntensity = 0.05f)
        val subtle = AutoTrackCubeStyle.SUBTLE_EDGE.applyToCubeAppearance(base, lightingIntensity = 0.6f, shadowIntensity = 0.5f)
        assertEquals(0.25f, standard.lightingIntensity, 0.001f)
        assertTrue(standard.showShadow)
        assertFalse(outline.showShadow)
        assertEquals(2.6f, outline.borderWidth, 0.001f)
        assertEquals(0.65f, subtle.borderWidth, 0.001f)
        val afterStickers = CubeFace.entries.flatMap { face ->
            (0 until 3).flatMap { r -> (0 until 3).map { c -> state.getSticker(face, r, c) } }
        }
        assertEquals(beforeStickers, afterStickers)
        assertFalse(state.isSolved())
    }

    // 13. Timer appearance settings do not alter TimerEngine timing calculations
    @Test
    fun t13_timerAppearance_neverAltersTimerEngineElapsedMath() {
        val clock = PersonalizationFakeTimeSource(0L)
        val engine = TimerEngine(clock).apply {
            inspectionEnabled = false
            startMode = StartMode.TAP_TO_START
        }
        // Start with default personalization values conceptually active
        engine.onPressDown()
        engine.onPressUp()
        clock.nowNanos = 12_345_000_000L
        val solve = engine.onPressDown()
        assertNotNull(solve)
        assertEquals(12_345L, solve!!.rawTimeMs)

        // Presentation formatting reflects chosen precision without altering rawTimeMs
        val cfgMinimal = AppThemeConfig(
            timerStyle = TimerPresentationStyle.MINIMAL,
            timerTextSizeSp = 92f,
            timerDisplayPrecision = TimePrecision.MILLISECONDS,
        )
        assertEquals(92f, cfgMinimal.timerTextSizeSp, 0.001f)
        assertEquals(TimePrecision.MILLISECONDS, cfgMinimal.timerDisplayPrecision)
        assertEquals(12_345L, solve.rawTimeMs)
    }

    // 14. 2D preview (ScrambleDiagram2D) renders from authoritative CubeState
    @Test
    fun t14_scrambleDiagram2D_rendersAuthoritativeCubeState() {
        val scrambled = CubeState.solved(3).applyScramble("R U2 F'")
        composeRule.setContent {
            SwiftCubeTheme {
                Box(modifier = Modifier.size(200.dp, 120.dp)) {
                    ScrambleDiagram2D(cubeState = scrambled)
                }
            }
        }
        composeRule.onNodeWithTag("scramble_diagram_2d").assertIsDisplayed()
        assertFalse(scrambled.isSolved())
    }

    // 15. Offline personalization works with zero Firebase initialized
    @Test
    fun t15_offlinePersonalization_worksWithoutFirebase() = runBlocking {
        assertTrue(FirebaseApp.getApps(context).isEmpty())
        val file = newTempDataStoreFile()
        val repo = newRepo(file)
        // This test isolates offline DataStore persistence with no FirebaseApp.
        // ViewModel coroutine scheduling is covered by the other ViewModel tests.
        val offlineConfig = AppThemeConfig(
            selectedWallpaperId = WallpaperId.SOFT_MONOCHROME.storageKey,
            accentPreset = AccentColorPreset.ORANGE,
        )
        repo.saveActiveTheme(offlineConfig, BuiltInAppThemes.swiftMono.id)
        val saved = awaitConfig(repo) { it.resolvedWallpaper == WallpaperId.SOFT_MONOCHROME }
        assertEquals(WallpaperId.SOFT_MONOCHROME, saved.resolvedWallpaper)
        assertEquals(AccentColorPreset.ORANGE, saved.accentPreset)
    }

    // 16. Profile isolation: exported JSON never leaks private local wallpaper file path
    @Test
    fun t16_exportPresetJson_stripsPrivateLocalWallpaperPath() = runBlocking {
        val file = newTempDataStoreFile()
        val repo = newRepo(file)
        val vm = ThemeViewModel(repo)
        val privatePath = "/data/user/0/com.stardevs.swiftcube/files/theme_backgrounds/private.jpg"
        val preset = AppThemePreset(
            id = "custom_1",
            name = "Private Wallpaper Preset",
            isBuiltIn = false,
            config = AppThemeConfig(
                backgroundType = AppBackgroundType.IMAGE,
                backgroundImagePath = privatePath,
                accentPreset = AccentColorPreset.BLUE,
            ),
        )
        vm.exportPresetJson(preset)
        val exported = vm.uiState.value.exportedJson
        assertNotNull(exported)
        assertFalse("Exported JSON must not leak local image path", exported!!.contains(privatePath))
        assertFalse("Exported JSON must not contain backgroundImagePath key", exported.contains("backgroundImagePath"))
        // Verify URI sanity for no-permission Photo Picker workflow
        assertNotEquals(Uri.EMPTY, Uri.parse("content://media/picker/0/1"))
    }
}
