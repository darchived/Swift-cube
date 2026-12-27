package com.example

import android.content.Context
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.assistant.AssistantContextSnapshot
import com.example.assistant.OfflineSpeedcubingAssistantProvider
import com.example.auth.SessionMode
import com.example.core.PreferencesRepository
import com.example.core.UserPreferences
import com.example.methodbook.ChallengeObjective
import com.example.methodbook.CubeGoalEvaluator
import com.example.methodbook.MethodBookPreferencesRepository
import com.example.methodbook.MethodBookProgressState
import com.example.model.ThemeMode
import com.example.playground.Cube3DRenderBenchmark
import com.example.playground.CubeAppearanceCache
import com.example.playground.CubeAppearanceConfig
import com.example.playground.CubeAppearancePreset
import com.example.playground.CubeMeshTemplate
import com.example.playground.CubeRenderFrameBuffer
import com.example.playground.PlaygroundPreferencesRepository
import com.example.playground.SavedAlgorithm
import com.example.timer.cube.CubeState
import com.example.timer.data.SolveRepository
import com.example.timer.data.SwiftCubeDatabase
import com.example.timer.model.CubeEvent
import com.example.timer.model.SolvePenalty
import com.example.timer.model.SolveRecord
import com.example.timer.model.TimePrecision
import com.example.timer.scramble.ScrambleService
import com.example.timer.scramble.TnoodleSecureRandomProvider
import com.example.training.CrossPhase
import com.example.training.CrossSolverEngine
import com.example.training.DrillInteractionMode
import com.example.training.InspectionDrillMode
import com.example.training.TrainingCatalog
import com.example.training.TrainingCategory
import com.example.training.TrainingDifficulty
import com.example.training.TrainingPreferencesRepository
import com.example.training.TrainingProgressState
import com.example.training.TrainingScreen
import com.example.training.TrainingSessionRecord
import com.example.training.TrainingStatsAndPlanEngine
import com.example.training.TrainingTab
import com.example.training.TrainingViewModel
import com.example.ui.AppUiState
import com.example.ui.navigation.SwiftCubeAppShell
import com.example.ui.theme.SwiftCubeTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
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
import java.time.LocalDate
import kotlin.random.Random

private class FakeTrainingPreferencesRepository(
    initial: TrainingProgressState = TrainingProgressState(),
) : TrainingPreferencesRepository {
    private val state = MutableStateFlow(initial)
    override val progressState: Flow<TrainingProgressState> = state.asStateFlow()

    override suspend fun saveProgressState(state: TrainingProgressState) {
        this.state.value = state
    }

    fun snapshot(): TrainingProgressState = state.value
}

private class Phase6FakePreferencesRepository : PreferencesRepository {
    private val state = MutableStateFlow(UserPreferences(preferredMethod = "CFOP"))
    override val preferences: Flow<UserPreferences> = state.asStateFlow()
    override suspend fun setThemeMode(themeMode: ThemeMode) {}
    override suspend fun setOnboardingCompleted(completed: Boolean) {}
    override suspend fun setSessionMode(sessionMode: SessionMode) {}
    override suspend fun setPreferredLanguage(languageCode: String) {}
    override suspend fun setPreferredEvent(event: String) {}
    override suspend fun setPreferredMethod(method: String) {
        state.value = state.value.copy(preferredMethod = method)
    }
    override suspend fun completeOnboarding(themeMode: ThemeMode, preferredEvent: String, preferredMethod: String) {}
}

private class Phase6FakeMethodBookRepo : MethodBookPreferencesRepository {
    private val state = MutableStateFlow(MethodBookProgressState())
    override val progressState: Flow<MethodBookProgressState> = state.asStateFlow()
    override suspend fun saveProgressState(state: MethodBookProgressState) {
        this.state.value = state
    }
}

private class Phase6FakePlaygroundRepo(
    initialSaved: List<SavedAlgorithm> = emptyList(),
) : PlaygroundPreferencesRepository {
    private val size = MutableStateFlow(3)
    private val speed = MutableStateFlow(380)
    private val appearance = MutableStateFlow(CubeAppearanceConfig())
    private val presetId = MutableStateFlow("swift_standard")
    private val customPresetsFlow = MutableStateFlow<List<CubeAppearancePreset>>(emptyList())
    private val savedAlgs = MutableStateFlow(initialSaved)

    override val selectedCubeSize: Flow<Int> = size.asStateFlow()
    override val playbackSpeedMs: Flow<Int> = speed.asStateFlow()
    override val activeAppearance: Flow<CubeAppearanceConfig> = appearance.asStateFlow()
    override val activePresetId: Flow<String> = presetId.asStateFlow()
    override val customPresets: Flow<List<CubeAppearancePreset>> = customPresetsFlow.asStateFlow()
    override val savedAlgorithms: Flow<List<SavedAlgorithm>> = savedAlgs.asStateFlow()

    override suspend fun saveSelectedCubeSize(size: Int) { this.size.value = size }
    override suspend fun savePlaybackSpeedMs(speedMs: Int) { this.speed.value = speedMs }
    override suspend fun saveActiveAppearance(config: CubeAppearanceConfig, presetId: String) {
        this.appearance.value = config
        this.presetId.value = presetId
    }
    override suspend fun saveCustomPresets(presets: List<CubeAppearancePreset>) { this.customPresetsFlow.value = presets }
    override suspend fun saveAlgorithms(algorithms: List<SavedAlgorithm>) { this.savedAlgs.value = algorithms }
    override suspend fun copyBackgroundImage(uri: android.net.Uri): String? = null
    override suspend fun deleteBackgroundImage(path: String?) {}
}

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SwiftCubePhase6Test {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        TnoodleSecureRandomProvider.ensureInstalled()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun trainingCatalog_allF2lOllPllAndExecutionCasesAreMathematicallyValid() {
        assertEquals(8, TrainingCatalog.f2lCases.size)
        assertEquals(78, TrainingCatalog.lastLayerCases.size)
        assertTrue(TrainingCatalog.builtInExecutionDrills().size >= 78)

        TrainingCatalog.f2lCases.forEach { c ->
            assertTrue("F2L ${c.id} needs >= 3 hints", c.progressiveHints.size >= 3)
            assertTrue("F2L ${c.id} needs distractors", c.recognitionDistractors.size >= 2)
            val start = TrainingCatalog.initialState(3, c.setupNotation)
            assertFalse("F2L ${c.id} started already satisfied", CubeGoalEvaluator.evaluate(start, ChallengeObjective.F2L_SOLVED).isSatisfied)
            val end = start.applyScramble(c.solutionNotation)
            val eval = CubeGoalEvaluator.evaluate(end, ChallengeObjective.F2L_SOLVED)
            assertTrue("F2L ${c.id} failed F2L_SOLVED: ${eval.statusLine}", eval.isSatisfied)
        }

        TrainingCatalog.lastLayerCases.forEach { c ->
            assertTrue("LL ${c.id} needs >= 3 hints", c.progressiveHints.size >= 3)
            assertTrue("LL ${c.id} needs distractors", c.distractors.size >= 2)
            val start = TrainingCatalog.initialState(3, c.setupNotation)
            assertFalse("LL ${c.id} started already satisfied", CubeGoalEvaluator.evaluate(start, c.objective).isSatisfied)
            val end = start.applyScramble(c.solutionNotation)
            val eval = CubeGoalEvaluator.evaluate(end, c.objective)
            assertTrue("LL ${c.id} failed ${c.objective}: ${eval.statusLine}", eval.isSatisfied)
        }

        TrainingCatalog.builtInExecutionDrills().forEach { d ->
            val start = TrainingCatalog.initialState(d.cubeSize, d.setupNotation)
            assertFalse("Drill ${d.id} started already satisfied", CubeGoalEvaluator.evaluate(start, d.expectedObjective).isSatisfied)
            val end = start.applyScramble(d.targetAlgorithm)
            val eval = CubeGoalEvaluator.evaluate(end, d.expectedObjective)
            assertTrue("Drill ${d.id} failed ${d.expectedObjective}: ${eval.statusLine}", eval.isSatisfied)
        }
    }

    @Test
    fun crossSolverEngine_solvesDifficultyBanksAndRealTnoodleScramblesWithin8Htm() = runTest {
        val scrambleService = ScrambleService()

        // Easy & Medium preset banks
        for (i in 0 until 6) {
            val easy = CrossSolverEngine.generatePracticeCase(TrainingDifficulty.EASY, scrambleService, i)
            assertTrue("Easy #$i optimal empty", easy.optimalMoves.isNotEmpty())
            assertTrue("Easy #$i optimal > 4: ${easy.optimalMoves.size}", easy.optimalMoves.size <= 4)
            var s = easy.initialState
            easy.optimalMoves.forEach { s = s.applyParsedMoveImmutable(it) }
            assertTrue(CubeGoalEvaluator.evaluate(s, ChallengeObjective.BOTTOM_CROSS_SOLVED).isSatisfied)

            val med = CrossSolverEngine.generatePracticeCase(TrainingDifficulty.MEDIUM, scrambleService, i)
            assertTrue("Medium #$i optimal empty", med.optimalMoves.isNotEmpty())
            assertTrue("Medium #$i optimal > 8", med.optimalMoves.size <= 8)
            var sm = med.initialState
            med.optimalMoves.forEach { sm = sm.applyParsedMoveImmutable(it) }
            assertTrue(CubeGoalEvaluator.evaluate(sm, ChallengeObjective.BOTTOM_CROSS_SOLVED).isSatisfied)
        }

        // Authentic WCA TNoodle 3x3 scrambles + random 25-move states
        val rng = Random(42)
        val tokens = listOf("U", "U'", "U2", "D", "D'", "D2", "R", "R'", "R2", "L", "L'", "L2", "F", "F'", "F2", "B", "B'", "B2")
        repeat(8) { idx ->
            val tnoodleCase = CrossSolverEngine.generatePracticeCase(TrainingDifficulty.FULL_SCRAMBLE, scrambleService, idx)
            assertTrue("TNoodle case #$idx should succeed or fallback cleanly", tnoodleCase.displayScramble.isNotBlank())
            if (!CubeGoalEvaluator.evaluate(tnoodleCase.initialState, ChallengeObjective.BOTTOM_CROSS_SOLVED).isSatisfied) {
                assertTrue("TNoodle #$idx optimal moves <= 8, got ${tnoodleCase.optimalMoves.size}", tnoodleCase.optimalMoves.size in 1..8)
                var verified = tnoodleCase.initialState
                tnoodleCase.optimalMoves.forEach { verified = verified.applyParsedMoveImmutable(it) }
                assertTrue(CubeGoalEvaluator.evaluate(verified, ChallengeObjective.BOTTOM_CROSS_SOLVED).isSatisfied)
            }

            val randScramble = (1..25).joinToString(" ") { tokens[rng.nextInt(tokens.size)] }
            val randState = CubeState.solved(3).applyScramble("z2 $randScramble")
            if (!CubeGoalEvaluator.evaluate(randState, ChallengeObjective.BOTTOM_CROSS_SOLVED).isSatisfied) {
                val opt = CrossSolverEngine.findOptimalCross(randState)
                assertTrue("Random #$idx cross optimal length ${opt.size} must be 1..8", opt.size in 1..8)
                var v = randState
                opt.forEach { v = v.applyParsedMoveImmutable(it) }
                assertTrue(CubeGoalEvaluator.evaluate(v, ChallengeObjective.BOTTOM_CROSS_SOLVED).isSatisfied)
            }
        }
    }

    @Test
    fun trainingStatsAndPlanEngine_isHonestWhenEmptyAndComputesRealMetrics() {
        val today = LocalDate.of(2026, 6, 15)
        val empty = TrainingStatsAndPlanEngine.compute(
            training = TrainingProgressState(),
            timerSolvesNewestFirst = emptyList(),
            methodBook = MethodBookProgressState(),
            preferredMethod = "CFOP",
            today = today,
        )
        assertEquals(0, empty.totalSessions)
        assertNull(empty.timerBestSingleMs)
        assertNull(empty.timerAo5Ms)
        assertNull(empty.timerAo12Ms)
        assertNull(empty.timerConsistencyPct)
        assertNull(empty.bestCrossMoves)
        assertNull(empty.overallAccuracyPct)
        assertTrue(empty.trendAccuracyPoints.isEmpty())
        assertTrue(empty.weakAreas.isEmpty())
        assertEquals(TrainingDifficulty.EASY, empty.adaptiveTier)

        // Feed real Room solves (12 solves) + Training records showing high Cross moves & weak recognition
        val solves = (1..12).map { i ->
            SolveRecord(
                id = i.toLong(),
                eventId = CubeEvent.THREE.id,
                sessionId = 1L,
                rawTimeMs = 11_000L + i * 250L,
                penalty = SolvePenalty.NONE,
                scramble = "R U R' U'",
                timestampMs = 1_700_000_000_000L + i * 1000L,
                note = "",
            )
        }
        val records = listOf(
            TrainingSessionRecord(
                id = "r1",
                category = TrainingCategory.CROSS,
                title = "Cross (Standard)",
                timestampMs = 1_700_000_010_000L,
                dateKey = today.toString(),
                durationMs = 4200L,
                moveCount = 11,
                optimalMoveCount = 5,
                accuracyPct = 55,
                passed = true,
            ),
            TrainingSessionRecord(
                id = "r2",
                category = TrainingCategory.F2L,
                title = "Recognize: F2L 01",
                caseId = "f2l_fr_3move",
                timestampMs = 1_700_000_020_000L,
                dateKey = today.toString(),
                durationMs = 0L,
                accuracyPct = 0,
                passed = false,
            ),
        )
        val populatedState = TrainingProgressState(
            records = records,
            caseStats = mapOf(
                "f2l_fr_3move" to com.example.training.CasePracticeStat(
                    caseId = "f2l_fr_3move",
                    recognitionAttempts = 4,
                    recognitionCorrect = 1,
                ),
            ),
        )

        val computed = TrainingStatsAndPlanEngine.compute(
            training = populatedState,
            timerSolvesNewestFirst = solves,
            methodBook = MethodBookProgressState(),
            preferredMethod = "CFOP",
            today = today,
        )
        assertEquals(2, computed.totalSessions)
        assertEquals(2, computed.todaySessions)
        assertEquals(11_250L, computed.timerBestSingleMs)
        assertNotNull(computed.timerAo5Ms)
        assertNotNull(computed.timerAo12Ms)
        assertNotNull(computed.timerConsistencyPct)
        assertEquals(11, computed.bestCrossMoves)
        assertEquals(25, computed.recognitionAccuracyPct)
        assertTrue(computed.weakAreas.any { it.area.contains("Cross", ignoreCase = true) })
        assertTrue(computed.weakAreas.any { it.area.contains("Recognition", ignoreCase = true) })
        assertTrue(computed.recommendations.isNotEmpty())
    }

    @Test
    fun trainingViewModel_crossExecutionInspectionAreIsolatedFromRoomTimerDatabaseAndPersistToJson() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, SwiftCubeDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val solveRepo = SolveRepository(db.timerDao())
            val trainingRepo = FakeTrainingPreferencesRepository()
            var fakeNanos = 10_000_000_000L
            val vm = TrainingViewModel(
                trainingRepository = trainingRepo,
                solveRepository = solveRepo,
                methodBookRepository = Phase6FakeMethodBookRepo(),
                preferencesRepository = Phase6FakePreferencesRepository(),
                playgroundRepository = Phase6FakePlaygroundRepo(
                    listOf(SavedAlgorithm(id = "custom1", name = "My Sexy Trigger", notation = "R U R' U'", cubeSize = 3)),
                ),
                scrambleService = ScrambleService(),
                animateTurns = false,
                monotonicNanos = {
                    fakeNanos += 450_000_000L // +0.45s per step
                    fakeNanos
                },
            )
            repeat(60) {
                advanceUntilIdle()
                if (vm.uiState.value.isLoaded &&
                    vm.uiState.value.execution.availableDrills.any { it.title == "My Sexy Trigger" }
                ) {
                    return@repeat
                }
                Thread.sleep(15)
            }

            // Verify custom Playground algorithm loaded into Execution drills
            assertTrue(vm.uiState.value.execution.availableDrills.any { it.title == "My Sexy Trigger" })

            // Solve Cross drill using exact optimal moves
            val optCross = vm.uiState.value.cross.optimalMoves
            assertTrue(optCross.isNotEmpty())
            vm.startCrossExecution()
            optCross.forEach { vm.applyCrossParsedMove(it) }
            advanceUntilIdle()
            assertEquals(CrossPhase.COMPLETED, vm.uiState.value.cross.phase)

            // Alternate Cross solution check: apply inverse + solve with a different valid D AUF setup
            vm.generateNewCrossCase(TrainingDifficulty.EASY)
            advanceUntilIdle()
            val secondOpt = vm.uiState.value.cross.optimalMoves
            secondOpt.forEach { vm.applyCrossParsedMove(it) }
            advanceUntilIdle()
            assertEquals(CrossPhase.COMPLETED, vm.uiState.value.cross.phase)

            // Complete Inspection Cross Plan drill
            vm.setInspectionMode(InspectionDrillMode.CROSS_PLAN)
            advanceUntilIdle()
            val inspOpt = vm.uiState.value.inspection.optimalMoves
            vm.lockPlanAndStartCrossExecution(inspOpt.first().raw)
            inspOpt.forEach { vm.applyInspectionParsedMove(it) }
            advanceUntilIdle()
            assertTrue(vm.uiState.value.inspection.isCompleted)
            assertFalse(vm.uiState.value.inspection.timedOut)

            // Critical requirement: ZERO solves inserted into Timer Room DB!
            assertEquals(0, db.timerDao().getAllSolvesSnapshot().size)
            assertEquals(3, vm.uiState.value.progress.records.size)

            // DataStore JSON serialization round-trip
            val serialized = trainingRepo.snapshot().toJsonString()
            assertTrue(serialized.contains(TrainingProgressState.SERIALIZATION_FORMAT))
            val restored = TrainingProgressState.fromJsonString(serialized)
            assertEquals(3, restored.records.size)
            assertEquals(TrainingCategory.INSPECTION, restored.records.first().category)
        } finally {
            db.close()
        }
    }

    @Test
    fun trainingViewModel_f2lLastLayerExecutionConsistencyAndInspectionTimeout() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, SwiftCubeDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val solveRepo = SolveRepository(db.timerDao())
            val trainingRepo = FakeTrainingPreferencesRepository()
            var fakeNanos = 1_000_000_000L
            val vm = TrainingViewModel(
                trainingRepository = trainingRepo,
                solveRepository = solveRepo,
                methodBookRepository = Phase6FakeMethodBookRepo(),
                preferencesRepository = Phase6FakePreferencesRepository(),
                playgroundRepository = Phase6FakePlaygroundRepo(),
                scrambleService = ScrambleService(),
                animateTurns = false,
                monotonicNanos = {
                    fakeNanos += 300_000_000L
                    fakeNanos
                },
            )
            advanceUntilIdle()

            // F2L recognition + favorite + solve
            val f2lCase = vm.uiState.value.f2l.selectedCase
            vm.toggleFavoriteCase(f2lCase.id)
            assertTrue(f2lCase.id in vm.uiState.value.progress.favoriteCaseIds)
            vm.selectF2lMode(DrillInteractionMode.RECOGNIZE)
            val correctF2lIdx = vm.uiState.value.f2l.recognitionOptions.indexOf(f2lCase.name)
            assertTrue(correctF2lIdx >= 0)
            vm.submitF2lRecognitionAnswer(correctF2lIdx)
            assertTrue(vm.uiState.value.f2l.recognitionCorrect)

            vm.selectF2lMode(DrillInteractionMode.PRACTICE)
            f2lCase.solutionNotation.split(" ").forEach { vm.applyF2lMove(it) }
            advanceUntilIdle()
            assertTrue(vm.uiState.value.f2l.isSolved)

            // OLL/PLL recognition + solve
            val llCase = vm.uiState.value.lastLayer.selectedCase
            val llIdx = vm.uiState.value.lastLayer.recognitionOptions.indexOf("${llCase.code} · ${llCase.name}")
            assertTrue(llIdx >= 0)
            vm.submitLastLayerRecognitionAnswer(llIdx)
            assertTrue(vm.uiState.value.lastLayer.recognitionCorrect)

            vm.selectLastLayerMode(DrillInteractionMode.CHALLENGE)
            vm.markLastLayerRecognized()
            assertNotNull(vm.uiState.value.lastLayer.recognitionElapsedMs)
            llCase.solutionNotation.split(" ").forEach { vm.applyLastLayerMove(it) }
            advanceUntilIdle()
            assertTrue(vm.uiState.value.lastLayer.isSolved)
            assertNotNull(vm.uiState.value.lastLayer.executionElapsedMs)
            val savedStat = vm.uiState.value.progress.caseStats[llCase.id]
            assertNotNull(savedStat?.lastRecMs)
            assertNotNull(savedStat?.lastExecMs)

            // Verify Case status, Hidden filter & Queue mode
            vm.setCaseLearningStatus(llCase.id, com.example.training.CaseLearningStatus.FINISHED)
            vm.toggleCaseHidden(llCase.id)
            assertTrue(vm.uiState.value.progress.caseStats[llCase.id]?.isHidden == true)
            vm.setLastLayerPracticeMode(com.example.training.TrainingPracticeMode.REALISTIC)
            vm.nextLastLayerCase()
            assertFalse(vm.uiState.value.lastLayer.selectedCase.id == llCase.id)

            // Execution Lab: run 2 timed rounds -> verify consistency spread computed
            vm.selectExecutionDrill("exec_oll_27")
            repeat(2) {
                vm.startExecutionRound()
                vm.uiState.value.execution.targetMoves.forEach { vm.applyExecutionParsedMove(it) }
                advanceUntilIdle()
            }
            assertEquals(2, vm.uiState.value.execution.rounds.size)
            assertTrue(vm.uiState.value.execution.rounds.all { it.exactNotationMatch && it.goalReached })
            assertNotNull(vm.uiState.value.analytics.bestExecutionMs)

            // Inspection timeout check
            vm.setInspectionLimitSeconds(5)
            vm.startNewInspectionDrill(startCountdown = true)
            fakeNanos += 6_000_000_000L // Exceed 5s inspection
            advanceTimeBy(250L)
            advanceUntilIdle()
            assertTrue(vm.uiState.value.inspection.timedOut)
            assertTrue(vm.uiState.value.inspection.isCompleted)
            assertEquals(0, db.timerDao().getAllSolvesSnapshot().size)
        } finally {
            db.close()
        }
    }

    @Test
    fun offlineAssistant_phase6TrainingCoachAndAntiSpoilerGuard() = runTest {
        val provider = OfflineSpeedcubingAssistantProvider()
        val trainingSnapshot = AssistantContextSnapshot(
            eventLabel = "3×3×3",
            displayVersion = "V1-AP-0.6 Testing",
            trainingTotalSessions = 14,
            trainingTodaySessions = 4,
            trainingDailyGoal = 5,
            trainingWeakAreaTop = "Cross efficiency (avg 10.2 vs 5.4 optimal HTM)",
            trainingActiveTab = "Cross",
            trainingInChallenge = false,
        )

        val coachReply = provider.respond("Give me a training recommendation for my weak areas", trainingSnapshot)
        assertTrue(coachReply.text.contains("14 total", ignoreCase = true))
        assertTrue(coachReply.text.contains("Cross efficiency", ignoreCase = true))
        assertTrue(coachReply.actions.any { it.route == com.example.model.PlatformModules.ROUTE_TRAINING })

        val statusReply = provider.respond("App version and build status", trainingSnapshot)
        assertTrue(statusReply.text.contains("Training & Performance Lab (Phase 6)"))
        assertTrue(statusReply.text.contains("zero-allocation frame buffers"))

        val lockedSnapshot = trainingSnapshot.copy(
            trainingInChallenge = true,
            trainingActiveTab = "F2L Independent Challenge",
        )
        val noSpoilerReply = provider.respond("Tell me the exact moves to solve this", lockedSnapshot)
        assertTrue(noSpoilerReply.text.contains("Zero Spoiler Policy", ignoreCase = true))
        assertTrue(noSpoilerReply.text.contains("NOT reveal the exact move sequence", ignoreCase = true))
        assertTrue(noSpoilerReply.actions.any { it.route == com.example.model.PlatformModules.ROUTE_TRAINING })
    }

    @Test
    fun cube3DRenderBenchmark_showsSubstantialSpeedupAcross2x2To7x7() {
        Cube3DRenderBenchmark.runBenchmarkSuite() // JIT warmup for shared CI runners
        val runs = (1..3).map { Cube3DRenderBenchmark.runBenchmarkSuite() }
        val results = runs.first()
        assertTrue("Expected >= 11 benchmark workloads", results.size >= 11)

        println("=== Phase 6 Cube3DRenderBenchmark (JVM CPU Median of 3 Runs) ===")
        var totalLegacy = 0.0
        var totalOptimized = 0.0
        results.indices.forEach { idx ->
            val name = results[idx].workloadName
            val frames = results[idx].framesMeasured
            val medianLegacy = runs.map { it[idx].legacyAvgFrameMs }.sorted()[1]
            val medianOptimized = runs.map { it[idx].optimizedAvgFrameMs }.sorted()[1]
            val speedup = medianLegacy / medianOptimized.coerceAtLeast(0.0001)
            totalLegacy += runs.map { it[idx].legacyTotalMs }.sorted()[1]
            totalOptimized += runs.map { it[idx].optimizedTotalMs }.sorted()[1]
            println(
                String.format(
                    java.util.Locale.US,
                    "%-32s | legacy=%.3f ms/f | optimized=%.3f ms/f | speedup=%.2fx",
                    name,
                    medianLegacy,
                    medianOptimized,
                    speedup,
                ),
            )
            assertTrue("$name frames must be > 0", frames > 0)
            assertTrue(
                "$name median optimized pipeline (${medianOptimized}ms) should be faster than legacy (${medianLegacy}ms)",
                medianOptimized < medianLegacy,
            )
        }
        val overallSpeedup = totalLegacy / totalOptimized.coerceAtLeast(0.0001)
        println(String.format(java.util.Locale.US, "OVERALL SUITE SPEEDUP: %.2fx (%.2fms -> %.2fms)", overallSpeedup, totalLegacy, totalOptimized))
        assertTrue("Expected overall suite speedup > 1.2x, was $overallSpeedup", overallSpeedup > 1.2)

        // Also validate CubeRenderFrameBuffer & hit buffer correctness across sizes 2..7
        val appCache = CubeAppearanceCache(CubeAppearanceConfig())
        val frameBuffer = CubeRenderFrameBuffer()
        for (n in 2..7) {
            val mesh = CubeMeshTemplate(n, 0.015f)
            val state = CubeState.solved(n)
            val move = CubeState.parseSingleMove("R", n)
            frameBuffer.populateFrame(
                mesh = mesh,
                cubeState = state,
                appearanceCache = appCache,
                yawDeg = -36f,
                pitchDeg = 28f,
                zoom = 1.0f,
                viewportWidth = 800f,
                viewportHeight = 800f,
                animMove = move,
                animProgress = 0.4f,
                recordHits = true,
            )
            assertTrue("Size $n should generate visible quads", frameBuffer.visibleCount > 0)
            assertTrue("Size $n should populate sticker hit targets", frameBuffer.hitCount > 0)
        }
    }

    @Test
    @Config(sdk = [36], qualifiers = "w411dp-h915dp-mdpi")
    fun trainingScreen_navigatesAcrossAllTabsOnPhoneAndExpandedTablet() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, SwiftCubeDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val vm = TrainingViewModel(
                trainingRepository = FakeTrainingPreferencesRepository(),
                solveRepository = SolveRepository(db.timerDao()),
                methodBookRepository = Phase6FakeMethodBookRepo(),
                preferencesRepository = Phase6FakePreferencesRepository(),
                playgroundRepository = Phase6FakePlaygroundRepo(),
                scrambleService = ScrambleService(),
                animateTurns = false,
            )

            composeTestRule.setContent {
                val state = vm.uiState.collectAsState().value
                SwiftCubeTheme(themeMode = ThemeMode.LIGHT) {
                    TrainingScreen(
                        uiState = state,
                        viewModel = vm,
                        appearance = CubeAppearanceConfig(),
                        timerPrecision = TimePrecision.CENTISECONDS,
                        onOpenMethodBook = {},
                        onOpenAssistant = {},
                        onBack = {},
                    )
                }
            }
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithText("Training & Performance Lab").assertIsDisplayed()
            composeTestRule.onNodeWithTag("training_edit_goals_button").performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("training_save_goals_confirm").performClick()
            composeTestRule.waitForIdle()

            // Visit Cross Trainer
            composeTestRule.onNodeWithTag(TrainingTab.CROSS.testTag).performScrollTo().performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithText("White-on-Bottom Cross Trainer", ignoreCase = true).assertIsDisplayed()
            composeTestRule.onNodeWithTag("cross_start_exec_button").performScrollTo().performClick()
            composeTestRule.waitForIdle()

            // Visit F2L Trainer
            composeTestRule.onNodeWithTag(TrainingTab.F2L.testTag).performScrollTo().performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("training_drill_mode_recognize").performScrollTo().performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("training_quiz_opt_0").performScrollTo().performClick()
            composeTestRule.waitForIdle()

            // Visit OLL / PLL Trainer & complete a second drill so Analytics trend chart has >= 2 real points
            composeTestRule.onNodeWithTag(TrainingTab.OLL_PLL.testTag).performScrollTo().performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("ll_filter_pll").performScrollTo().performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("training_drill_mode_recognize").performScrollTo().performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("training_quiz_opt_0").performScrollTo().performClick()
            composeTestRule.waitForIdle()

            // Visit Execution Lab
            composeTestRule.onNodeWithTag(TrainingTab.EXECUTION.testTag).performScrollTo().performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("exec_start_round_button").performScrollTo().performClick()
            composeTestRule.waitForIdle()

            // Visit Inspection Trainer
            composeTestRule.onNodeWithTag(TrainingTab.INSPECTION.testTag).performScrollTo().performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("insp_new_drill_button").performScrollTo().assertIsDisplayed()

            // Visit Analytics & Progress
            composeTestRule.onNodeWithTag(TrainingTab.ANALYTICS.testTag).performScrollTo().performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("training_trend_chart").performScrollTo().assertIsDisplayed()
        } finally {
            db.close()
        }
    }

    @Test
    @Config(sdk = [36], qualifiers = "w1024dp-h768dp-mdpi")
    fun trainingAppShell_opensTrainingLabFromLearnHubOnExpandedTablet() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, SwiftCubeDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val vm = TrainingViewModel(
                trainingRepository = FakeTrainingPreferencesRepository(),
                solveRepository = SolveRepository(db.timerDao()),
                methodBookRepository = Phase6FakeMethodBookRepo(),
                preferencesRepository = Phase6FakePreferencesRepository(),
                playgroundRepository = Phase6FakePlaygroundRepo(),
                scrambleService = ScrambleService(),
                animateTurns = false,
            )
            composeTestRule.setContent {
                SwiftCubeTheme(themeMode = ThemeMode.DARK) {
                    SwiftCubeAppShell(
                        uiState = AppUiState(isLoaded = true, themeMode = ThemeMode.DARK, onboardingCompleted = true),
                        onSelectThemeMode = {},
                        onSelectPreferredEvent = {},
                        onSelectPreferredMethod = {},
                        onReplayOnboarding = {},
                        trainingViewModel = vm,
                    )
                }
            }
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("nav_item_learn").performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("module_row_training").performScrollTo().performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithText("Training & Performance Lab").assertIsDisplayed()
        } finally {
            db.close()
        }
    }
}
