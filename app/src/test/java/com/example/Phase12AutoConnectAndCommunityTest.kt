package com.example

import com.example.auth.AuthValidators
import com.example.cameratimer.CameraSolveModePhase
import com.example.cameratimer.CameraSolveRecord
import com.example.cameratimer.CameraSolveReport
import com.example.cameratimer.CameraSolveRepository
import com.example.cameratimer.CameraTimerViewModel
import com.example.cameratimer.HandMotionSnapshot
import com.example.cameratimer.LiveSolveAnalyzer
import com.example.cameratimer.ObservedFaceSnapshot
import com.example.cameratimer.ScanFaceStep
import com.example.cameratimer.SolvingStyle
import com.example.personalization.AppBackgroundType
import com.example.personalization.AppThemeConfig
import com.example.personalization.GlassType
import com.example.personalization.LiveWallpaperFitMode
import com.example.personalization.UiStyleLayer
import com.example.personalization.UiStyleMixPresets
import com.example.social.CommunityCooldowns
import com.example.social.CommunityTab
import com.example.social.DisplayRole
import com.example.social.FounderRegistry
import com.example.social.LocalCommunityProfile
import com.example.solver.ClassifiedSticker
import com.example.timer.cube.CubeColor
import com.example.timer.cube.CubeState
import com.example.timer.data.SessionEntity
import com.example.timer.data.SolveEntity
import com.example.timer.data.SolveRepository
import com.example.timer.data.TimerDao
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase12AutoConnectAndCommunityTest {

    @Test
    fun founderRegistry_locksAllowlistAndBlocksSpoofedRoles() {
        assertTrue(FounderRegistry.isMainFounder("goiled112@gmail.com"))
        assertTrue(FounderRegistry.isFounderEmail("GOILED112@GMAIL.COM"))
        assertTrue(FounderRegistry.isSubFounder("flidestar5@gmail.com"))
        assertTrue(FounderRegistry.isSubFounder("phaethon5090@gmail.com"))
        assertFalse(FounderRegistry.isFounderEmail("random@gmail.com"))
        assertFalse(FounderRegistry.isMainFounder("flidestar5@gmail.com"))

        // Non-founder requesting privileged roles gets completely stripped
        val spoofed = FounderRegistry.sanitizeRolesForUser(
            requestedKeys = listOf("founder", "admin", "mod", "staff", "owner", "swift_ai", "sub_12"),
            verifiedEmail = "random@gmail.com",
        )
        assertEquals(listOf("sub_12"), spoofed)

        // Verified founder always receives founder role
        val founderRoles = FounderRegistry.sanitizeRolesForUser(
            requestedKeys = listOf("sub_10"),
            verifiedEmail = "goiled112@gmail.com",
        )
        assertTrue(founderRoles.contains("founder"))
        assertTrue(founderRoles.contains("sub_10"))
    }

    @Test
    fun subDrawerRoles_excludePrivilegedBadgesAndExposeSubTiers() {
        val publicRoles = DisplayRole.publicSubDrawerRoles
        assertFalse(publicRoles.any { it.key == "founder" || it.isPrivileged })
        assertTrue(publicRoles.contains(DisplayRole.SUB_8))
        assertTrue(publicRoles.contains(DisplayRole.SUB_15))
        assertTrue(publicRoles.contains(DisplayRole.SUB_60))
        assertTrue(publicRoles.contains(DisplayRole.AUTO_TRACK_PRO))
        assertTrue(publicRoles.contains(DisplayRole.FRONT_CAM_SPECIALIST))
        assertTrue(CommunityTab.entries.contains(CommunityTab.WORLD_CHAT))
    }

    @Test
    fun communityCooldowns_enforce30DayUsername7DayDisplayNameAndPermanentHeader() {
        val now = 100L * 86_400_000L
        val profile = LocalCommunityProfile(
            userId = "u1",
            handle = "speedy",
            displayName = "Speedy",
            headerTag = "SUB-12 · CFOP",
            usernameChangedAtMs = now - (5L * 86_400_000L), // 5d ago -> 25d left
            displayNameChangedAtMs = now - (2L * 86_400_000L), // 2d ago -> 5d left
        )
        assertEquals(25, profile.usernameCooldownDaysLeft(now))
        assertEquals(5, profile.displayNameCooldownDaysLeft(now))
        assertTrue(profile.isHeaderLocked)

        val expired = profile.copy(
            usernameChangedAtMs = now - CommunityCooldowns.USERNAME_COOLDOWN_MS,
            displayNameChangedAtMs = now - CommunityCooldowns.DISPLAY_NAME_COOLDOWN_MS,
        )
        assertEquals(0, expired.usernameCooldownDaysLeft(now))
        assertEquals(0, expired.displayNameCooldownDaysLeft(now))

        val restored = LocalCommunityProfile.fromJson(profile.toJson())
        assertEquals("SUB-12 · CFOP", restored.headerTag)
        assertEquals(profile.usernameChangedAtMs, restored.usernameChangedAtMs)
        assertEquals(profile.displayNameChangedAtMs, restored.displayNameChangedAtMs)
    }

    @Test
    fun liveSolveAnalyzer_classifiesAllTpsAndLookaheadStyles() {
        val analyzer = LiveSolveAnalyzer()
        val aggressive = analyzer.classifySolvingStyle(
            faceTurnCount = 45,
            avgTps = 6.2f,
            peakRollingTps = 8.4f,
            totalPauseMs = 1_800L,
            elapsedMs = 7_200L,
        )
        assertEquals(SolvingStyle.AGGRESSIVE, aggressive)

        val highTps = analyzer.classifySolvingStyle(
            faceTurnCount = 50,
            avgTps = 5.2f,
            peakRollingTps = 6.5f,
            totalPauseMs = 1_200L,
            elapsedMs = 9_600L,
        )
        assertEquals(SolvingStyle.HIGH_TPS_BURST, highTps)

        val lookahead = analyzer.classifySolvingStyle(
            faceTurnCount = 48,
            avgTps = 3.9f,
            peakRollingTps = 4.6f,
            totalPauseMs = 1_500L,
            elapsedMs = 12_300L,
        )
        assertEquals(SolvingStyle.LOOKAHEAD_SMOOTH, lookahead)

        val chill = analyzer.classifySolvingStyle(
            faceTurnCount = 42,
            avgTps = 1.9f,
            peakRollingTps = 2.6f,
            totalPauseMs = 4_000L,
            elapsedMs = 22_000L,
        )
        assertEquals(SolvingStyle.CHILL_RELAXED, chill)

        val tooShort = analyzer.classifySolvingStyle(
            faceTurnCount = 2,
            avgTps = 5.0f,
            peakRollingTps = 5.0f,
            totalPauseMs = 0L,
            elapsedMs = 400L,
        )
        assertEquals(SolvingStyle.BALANCED, tooShort)

        // Ensure enum values round-trip cleanly via CameraSolveReport JSON
        val report = CameraSolveReport(
            isVerifiedSolved = true,
            startingStateValid = true,
            finalTimeMs = 8_200L,
            totalRecognizedEvents = 45,
            faceTurnCount = 45,
            rotationCount = 0,
            averageTps = 5.5f,
            peakRollingTps = 8.1f,
            meanRecognitionConfidence = 0.92f,
            correctionCount = 0,
            skippedUncertainCount = 0,
            trackingInterruptions = 0,
            totalPauseMs = 900L,
            longestPauseMs = 450L,
            stageSplits = emptyList(),
            pauses = emptyList(),
            moveTimeline = emptyList(),
            efficiencyNote = "Clean burst",
            trainingSuggestions = emptyList(),
            scramble = "R U R' U'",
            turningStyle = SolvingStyle.HIGH_TPS_BURST,
        )
        val restored = CameraSolveReport.fromJson(report.toJson())
        assertEquals(SolvingStyle.HIGH_TPS_BURST, restored?.turningStyle)
    }

    @Test
    fun authValidators_acceptsSt3rlightNineCharFounderUsername() {
        assertNull(AuthValidators.validateUsername("st3rlight"))
        assertNull(AuthValidators.validateUsername("ST3RLIGHT"))
        assertNotNull(AuthValidators.validateUsername("a".repeat(17)))
    }

    @Test
    fun cameraTimer_loadInitialScrambleKeepsLiveCubeSolvedWhileSavingTargetSeparately() {
        val vm = CameraTimerViewModel(
            cameraSolveRepository = EmptyCameraRepo(),
            solveRepository = SolveRepository(EmptyTimerDao()),
        )
        val solved = CubeState.solved(3).toFaceletStringURFDLB()
        val expectedScrambled = CubeState.solved(3).applyScramble("R U R' U'").toFaceletStringURFDLB()

        vm.loadInitialScramble("R U R' U'")
        assertEquals(solved, vm.uiState.value.cubeState.toFaceletStringURFDLB())
        assertEquals(expectedScrambled, vm.uiState.value.targetScrambleState?.toFaceletStringURFDLB())
        vm.returnToSetup()
    }

    @Test
    fun cameraTimer_sixFaceScanCapturesAllFacesAndValidatesRealCubeState() {
        var clockMs = 1_000L
        val vm = CameraTimerViewModel(
            cameraSolveRepository = EmptyCameraRepo(),
            solveRepository = SolveRepository(EmptyTimerDao()),
            monotonicClockMs = { clockMs },
        )
        val physicalCube = CubeState.solved(3).applyScramble("R U F'")

        vm.startSixFaceScan()
        assertTrue(vm.uiState.value.sixFaceScan.active)
        assertEquals(CameraSolveModePhase.SCRAMBLE_CHECK, vm.uiState.value.phase)

        ScanFaceStep.entries.forEach { step ->
            val faceColors = physicalCube.getFaceStickers(step.face)
            clockMs += 900L // past cooldown
            repeat(3) {
                clockMs += 80L
                val snap = ObservedFaceSnapshot(
                    stickers = faceColors.map { ClassifiedSticker(it, 0.94f, 0xFFFFFFFF.toInt(), false) },
                    meanBrightness = 0.7f,
                    meanConfidence = 0.94f,
                    cubePresent = true,
                    faceSharpness = 0.95f,
                    timestampMs = clockMs,
                )
                vm.processAnalyzedObservation(snap, HandMotionSnapshot())
            }
        }

        val state = vm.uiState.value
        assertFalse(state.sixFaceScan.active)
        assertTrue(state.sixFaceScan.completedAndValid)
        assertEquals(6, state.sixFaceScan.capturedFaces.size)
        assertEquals(CameraSolveModePhase.SETUP, state.phase)
        assertEquals(physicalCube.toFaceletStringURFDLB(), state.cubeState.toFaceletStringURFDLB())
        vm.returnToSetup()
    }

    @Test
    fun cameraTimer_sixFaceScanRejectsFlatWhiteWallAndWrongCenterColor() {
        var clockMs = 1_000L
        val vm = CameraTimerViewModel(
            cameraSolveRepository = EmptyCameraRepo(),
            solveRepository = SolveRepository(EmptyTimerDao()),
            monotonicClockMs = { clockMs },
        )
        vm.startSixFaceScan()
        assertEquals(ScanFaceStep.WHITE, vm.uiState.value.sixFaceScan.currentStep)

        // Flat blank white wall (hasGridContrast = false) must NOT auto-capture step 1
        repeat(6) {
            clockMs += 80L
            vm.processAnalyzedObservation(
                ObservedFaceSnapshot(
                    stickers = List(9) { ClassifiedSticker(CubeColor.WHITE, 0.92f, 0xFFECECEC.toInt(), false) },
                    meanBrightness = 0.85f,
                    meanConfidence = 0.92f,
                    cubePresent = true,
                    faceSharpness = 0.98f,
                    timestampMs = clockMs,
                    hasGridContrast = false,
                ),
                HandMotionSnapshot(),
            )
        }
        assertEquals(0, vm.uiState.value.sixFaceScan.capturedCount)
        assertEquals(0, vm.uiState.value.sixFaceScan.currentStepIndex)

        // Real WHITE cube face (hasGridContrast = true) auto-captures step 1 and advances to GREEN (step 2)
        repeat(3) {
            clockMs += 80L
            vm.processAnalyzedObservation(
                ObservedFaceSnapshot(
                    stickers = List(9) { idx ->
                        val c = if (idx == 4 || idx < 6) CubeColor.WHITE else CubeColor.GREEN
                        ClassifiedSticker(c, 0.90f, 0xFFFFFFFF.toInt(), false)
                    },
                    meanBrightness = 0.72f,
                    meanConfidence = 0.90f,
                    cubePresent = true,
                    faceSharpness = 0.92f,
                    timestampMs = clockMs,
                    hasGridContrast = true,
                ),
                HandMotionSnapshot(),
            )
        }
        assertEquals(1, vm.uiState.value.sixFaceScan.capturedCount)
        assertEquals(ScanFaceStep.GREEN, vm.uiState.value.sixFaceScan.currentStep)

        // Showing WHITE center on GREEN step must NOT auto-capture
        clockMs += 1_000L
        repeat(5) {
            clockMs += 80L
            vm.processAnalyzedObservation(
                ObservedFaceSnapshot(
                    stickers = List(9) { idx ->
                        val c = if (idx == 4) CubeColor.WHITE else CubeColor.RED
                        ClassifiedSticker(c, 0.90f, 0xFFFFFFFF.toInt(), false)
                    },
                    meanBrightness = 0.72f,
                    meanConfidence = 0.90f,
                    cubePresent = true,
                    faceSharpness = 0.92f,
                    timestampMs = clockMs,
                    hasGridContrast = true,
                ),
                HandMotionSnapshot(),
            )
        }
        assertEquals(1, vm.uiState.value.sixFaceScan.capturedCount)
        assertEquals(ScanFaceStep.GREEN, vm.uiState.value.sixFaceScan.currentStep)
        assertTrue(vm.uiState.value.sixFaceScan.statusMessage.contains("GREEN"))
        vm.returnToSetup()
    }

    @Test
    fun v106_uiStyleBlender_mergesGlassAndGradientAndRoundTripsLiveWallpaperSettings() {
        var cfg = AppThemeConfig()
        cfg = cfg.toggleStyleLayer(UiStyleLayer.GLASS)
            .toggleStyleLayer(UiStyleLayer.GRADIENT)
            .toggleStyleLayer(UiStyleLayer.PILL)
            .copy(
                glassType = GlassType.CRYSTAL,
                glassFrostIntensity = 0.84f,
                backgroundType = AppBackgroundType.LIVE_VIDEO,
                backgroundVideoPath = "/data/user/0/com.stardevs.swiftcube/files/theme_backgrounds/clip.mp4",
                liveWallpaperFitMode = LiveWallpaperFitMode.FIT_PERFECT,
                liveWallpaperMuted = false,
            )

        assertTrue(cfg.hasStyleLayer(UiStyleLayer.GLASS))
        assertTrue(cfg.hasStyleLayer(UiStyleLayer.GRADIENT))
        assertTrue(cfg.hasStyleLayer(UiStyleLayer.PILL))
        assertTrue(cfg.isUsingLiveWallpaper)

        // Switching to SHARP cleanly removes mutually exclusive PILL while preserving GLASS + GRADIENT
        val sharpMix = cfg.toggleStyleLayer(UiStyleLayer.SHARP)
        assertFalse(sharpMix.hasStyleLayer(UiStyleLayer.PILL))
        assertTrue(sharpMix.hasStyleLayer(UiStyleLayer.SHARP))
        assertTrue(sharpMix.hasStyleLayer(UiStyleLayer.GLASS))
        assertTrue(sharpMix.hasStyleLayer(UiStyleLayer.GRADIENT))

        val restored = AppThemeConfig.fromJson(cfg.toJson())
        assertEquals(setOf(UiStyleLayer.GLASS, UiStyleLayer.GRADIENT, UiStyleLayer.PILL), restored.activeStyleLayers)
        assertEquals(GlassType.CRYSTAL, restored.glassType)
        assertEquals(0.84f, restored.glassFrostIntensity, 0.001f)
        assertEquals(AppBackgroundType.LIVE_VIDEO, restored.backgroundType)
        assertEquals(LiveWallpaperFitMode.FIT_PERFECT, restored.liveWallpaperFitMode)
        assertFalse(restored.liveWallpaperMuted)

        // All curated style mix presets apply cleanly
        UiStyleMixPresets.all.forEach { preset ->
            val applied = UiStyleMixPresets.applyTo(AppThemeConfig(), preset)
            assertEquals(preset.layers.toSet(), applied.activeStyleLayers)
            assertEquals(preset.glassType, applied.glassType)
        }
    }

    private class EmptyCameraRepo : CameraSolveRepository {
        private val flow = MutableStateFlow<List<CameraSolveRecord>>(emptyList())
        override val records: Flow<List<CameraSolveRecord>> = flow
        override suspend fun saveRecord(record: CameraSolveRecord) {}
        override suspend fun deleteRecord(id: String) {}
        override suspend fun clearAll() {}
        override suspend fun getSnapshot(): List<CameraSolveRecord> = emptyList()
    }

    private class EmptyTimerDao : TimerDao {
        private val sessions = MutableStateFlow<List<SessionEntity>>(emptyList())
        private val solves = MutableStateFlow<List<SolveEntity>>(emptyList())
        override fun observeAllSessions(): Flow<List<SessionEntity>> = sessions
        override fun observeSessionsForEvent(eventId: String): Flow<List<SessionEntity>> =
            sessions.map { it.filter { s -> s.eventId == eventId } }
        override suspend fun getAllSessionsSnapshot(): List<SessionEntity> = emptyList()
        override suspend fun getSessionById(sessionId: Long): SessionEntity? = null
        override suspend fun insertSession(session: SessionEntity): Long = 1L
        override suspend fun updateSession(session: SessionEntity) {}
        override suspend fun deleteSessionById(sessionId: Long) {}
        override fun observeSolvesForSession(sessionId: Long): Flow<List<SolveEntity>> = solves
        override fun observeSolvesForEvent(eventId: String): Flow<List<SolveEntity>> = solves
        override suspend fun getAllSolvesSnapshot(): List<SolveEntity> = emptyList()
        override suspend fun insertSolve(solve: SolveEntity): Long = 1L
        override suspend fun updateSolve(solve: SolveEntity) {}
        override suspend fun getSolveById(solveId: Long): SolveEntity? = null
        override suspend fun updatePenalty(solveId: Long, penalty: String) {}
        override suspend fun updateNote(solveId: Long, note: String) {}
        override suspend fun updateLocked(solveId: Long, isLocked: Boolean) {}
        override suspend fun deleteSolveById(solveId: Long) {}
        override suspend fun deleteUnlockedSolvesByIds(solveIds: List<Long>): Int = 0
        override suspend fun clearUnlockedSolvesForSession(sessionId: Long): Int = 0
        override suspend fun countDuplicateSolve(sessionId: Long, timestampMs: Long, rawTimeMs: Long, scramble: String): Int = 0
        override suspend fun clearDefaultForEvent(eventId: String) {}
        override suspend fun setDefaultSession(sessionId: Long) {}
    }
}
