package com.example

import com.example.cameratimer.DetectedCubeRegion
import com.example.cameratimer.HandMotionSnapshot
import com.example.cameratimer.ObservedFaceSnapshot
import com.example.cameratimer.PhysicalCubeMoveRecognizer
import com.example.cameratimer.PhysicalCubeTracker
import com.example.cameratimer.PhysicalMotionKind
import com.example.cameratimer.PhysicalTrackSnapshot
import com.example.cameratimer.PhysicalTrackingState
import com.example.cameratimer.RecognitionOutput
import com.example.cameratimer.RecognitionState
import com.example.cameratimer.TrackingEventType
import com.example.solver.ClassifiedSticker
import com.example.timer.cube.CubeColor
import com.example.timer.cube.CubeFace
import com.example.timer.cube.CubeState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Deterministic JVM verification suite for Layer A (color-independent physical Rubik's Cube
 * detection, persistent tracking, orientation, occlusion hold & reacquisition, camera-shake
 * rejection, and hand-motion classification) and Layer B separation invariants.
 *
 * NOTE: Synthetic luminance frames prove algorithmic correctness of the tracking state machine
 * and motion classifier; real-device physical camera footage testing remains separately required.
 */
class PhysicalCubeTrackerTest {

    private val cols = 72
    private val rows = 48
    private val aspect = cols.toFloat() / rows.toFloat() // 1.5f square-pixel luminance buffer

    private fun renderScene(
        cubeCx: Float = 0.5f,
        cubeCy: Float = 0.5f,
        cubeSizePx: Float = 24f,
        angleDeg: Float = 0f,
        bgLuma: Float = 0.46f,
        contrastScale: Float = 1.0f,
        lumaBias: Float = 0f,
        drawCube: Boolean = true,
        occludeFull: Boolean = false,
        occludePartialRight: Boolean = false,
        borderHandBarPhase: Int? = null,
        cornerMarkerShiftX: Int = 0,
        cornerMarkerShiftY: Int = 0,
        drawCornerMarkers: Boolean = false,
        distractorCx: Float? = null,
        distractorCy: Float? = null,
    ): FloatArray {
        val buf = FloatArray(cols * rows) { (bgLuma + lumaBias).coerceIn(0f, 1f) }

        if (drawCornerMarkers) {
            drawCornerTexture(buf, 3 + cornerMarkerShiftX, 2 + cornerMarkerShiftY, lumaBias)
            drawCornerTexture(buf, cols - 11 + cornerMarkerShiftX, 2 + cornerMarkerShiftY, lumaBias)
            drawCornerTexture(buf, 3 + cornerMarkerShiftX, rows - 8 + cornerMarkerShiftY, lumaBias)
            drawCornerTexture(buf, cols - 11 + cornerMarkerShiftX, rows - 8 + cornerMarkerShiftY, lumaBias)
        }

        if (distractorCx != null && distractorCy != null) {
            drawGrayscaleCube(
                buf = buf,
                cxPx = distractorCx * (cols - 1),
                cyPx = distractorCy * (rows - 1),
                sizePx = 15f,
                angleDeg = 12f,
                contrastScale = 0.72f * contrastScale,
                lumaBias = lumaBias,
                cellLumas = floatArrayOf(0.32f, 0.58f, 0.35f, 0.60f, 0.30f, 0.58f, 0.36f, 0.55f, 0.33f),
            )
        }

        if (drawCube) {
            drawGrayscaleCube(
                buf = buf,
                cxPx = cubeCx * (cols - 1),
                cyPx = cubeCy * (rows - 1),
                sizePx = cubeSizePx,
                angleDeg = angleDeg,
                contrastScale = contrastScale,
                lumaBias = lumaBias,
            )
        }

        if (occludeFull) {
            val cx = cubeCx * (cols - 1)
            val cy = cubeCy * (rows - 1)
            val half = cubeSizePx * 0.62f
            for (y in (cy - half).toInt().coerceAtLeast(0)..(cy + half).toInt().coerceAtMost(rows - 1)) {
                for (x in (cx - half).toInt().coerceAtLeast(0)..(cx + half).toInt().coerceAtMost(cols - 1)) {
                    buf[y * cols + x] = (0.44f + lumaBias).coerceIn(0f, 1f)
                }
            }
        } else if (occludePartialRight) {
            val cx = cubeCx * (cols - 1)
            val cy = cubeCy * (rows - 1)
            val half = cubeSizePx * 0.55f
            for (y in (cy - half).toInt().coerceAtLeast(0)..(cy + half).toInt().coerceAtMost(rows - 1)) {
                for (x in (cx + 1f).toInt().coerceAtLeast(0)..(cx + half + 2f).toInt().coerceAtMost(cols - 1)) {
                    buf[y * cols + x] = (0.45f + lumaBias).coerceIn(0f, 1f)
                }
            }
        }

        if (borderHandBarPhase != null) {
            val cx = (cubeCx * (cols - 1)).toInt()
            val cy = (cubeCy * (rows - 1)).toInt()
            val innerHalf = (cubeSizePx * 0.5f).toInt() + 1
            val outerHalfX = innerHalf + 7
            val outerHalfY = innerHalf + 5
            val bright = if (borderHandBarPhase % 2 == 0) 0.94f else 0.08f
            for (y in (cy - outerHalfY).coerceAtLeast(0)..(cy + outerHalfY).coerceAtMost(rows - 1)) {
                for (x in (cx - outerHalfX).coerceAtLeast(0)..(cx + outerHalfX).coerceAtMost(cols - 1)) {
                    val insideCube = x in (cx - innerHalf)..(cx + innerHalf) && y in (cy - innerHalf)..(cy + innerHalf)
                    if (!insideCube) {
                        val stripe = ((x + borderHandBarPhase * 2) / 2) % 2 == 0
                        buf[y * cols + x] = if (stripe) bright else 1f - bright
                    }
                }
            }
        }

        return buf
    }

    private fun drawCornerTexture(buf: FloatArray, ox: Int, oy: Int, lumaBias: Float) {
        for (dy in 0 until 6) {
            val y = (oy + dy).coerceIn(0, rows - 1)
            for (dx in 0 until 8) {
                val x = (ox + dx).coerceIn(0, cols - 1)
                val v = if ((dx / 2 + dy / 2) % 2 == 0) 0.92f else 0.12f
                buf[y * cols + x] = (v + lumaBias).coerceIn(0f, 1f)
            }
        }
    }

    private fun drawGrayscaleCube(
        buf: FloatArray,
        cxPx: Float,
        cyPx: Float,
        sizePx: Float,
        angleDeg: Float,
        contrastScale: Float = 1.0f,
        lumaBias: Float = 0f,
        cellLumas: FloatArray = floatArrayOf(0.88f, 0.34f, 0.76f, 0.42f, 0.95f, 0.28f, 0.68f, 0.38f, 0.84f),
    ) {
        val half = sizePx * 0.5f
        val rad = Math.toRadians((-angleDeg).toDouble())
        val ca = cos(rad).toFloat()
        val sa = sin(rad).toFloat()
        val pad = (half * 1.55f).toInt() + 1

        val xMin = (cxPx - pad).toInt().coerceAtLeast(0)
        val xMax = (cxPx + pad).toInt().coerceAtMost(cols - 1)
        val yMin = (cyPx - pad).toInt().coerceAtLeast(0)
        val yMax = (cyPx + pad).toInt().coerceAtMost(rows - 1)

        for (y in yMin..yMax) {
            for (x in xMin..xMax) {
                val dx = x - cxPx
                val dy = y - cyPx
                val lx = dx * ca - dy * sa
                val ly = dx * sa + dy * ca
                if (abs(lx) > half || abs(ly) > half) continue

                val u = (lx + half) / sizePx // 0..1
                val v = (ly + half) / sizePx // 0..1
                val cellX = (u * 3f).toInt().coerceIn(0, 2)
                val cellY = (v * 3f).toInt().coerceIn(0, 2)
                val localU = (u * 3f) - cellX
                val localV = (v * 3f) - cellY

                val isBezel = u < 0.055f || u > 0.945f || v < 0.055f || v > 0.945f ||
                    localU < 0.11f || localU > 0.89f || localV < 0.11f || localV > 0.89f

                val raw = if (isBezel) 0.06f else cellLumas[cellY * 3 + cellX]
                val scaled = 0.5f + (raw - 0.5f) * contrastScale + lumaBias
                buf[y * cols + x] = scaled.coerceIn(0f, 1f)
            }
        }
    }

    private fun acquireLock(
        tracker: PhysicalCubeTracker,
        frames: Int = 3,
        cubeCx: Float = 0.5f,
        cubeCy: Float = 0.5f,
        drawCornerMarkers: Boolean = false,
        contrastScale: Float = 1.0f,
        lumaBias: Float = 0f,
    ): PhysicalTrackSnapshot {
        var last = PhysicalTrackSnapshot()
        for (i in 0 until frames) {
            val frame = renderScene(
                cubeCx = cubeCx,
                cubeCy = cubeCy,
                contrastScale = contrastScale,
                lumaBias = lumaBias,
                drawCornerMarkers = drawCornerMarkers,
            )
            last = tracker.update(
                luma = frame,
                logicalAspect = aspect,
                timestampMs = i * 50L,
                optionalChromaHint = null, // Explicitly NO color information
            )
        }
        return last
    }

    private fun readableObs(
        colors: List<CubeColor>,
        timestampMs: Long,
        track: PhysicalTrackSnapshot?,
        brightness: Float = 0.62f,
    ): ObservedFaceSnapshot {
        return ObservedFaceSnapshot(
            stickers = colors.map { ClassifiedSticker(it, 0.92f, 0xFFFFFFFF.toInt(), false) },
            meanBrightness = brightness,
            meanConfidence = 0.92f,
            cubePresent = true,
            timestampMs = timestampMs,
            detectedBounds = track?.bounds,
            frameAspect = aspect,
            hasGridContrast = true,
            physicalTrack = track,
        )
    }

    @Test
    fun detectsAndTracksPureGrayscaleCubeWithoutChromaHint() {
        val tracker = PhysicalCubeTracker(cols, rows)
        val snap = acquireLock(tracker, frames = 3, cubeCx = 0.50f, cubeCy = 0.50f)

        assertEquals(PhysicalTrackingState.TRACKING, snap.trackingState)
        assertTrue("Expected positive persistent objectId", snap.objectId > 0)
        assertTrue("Center X should lock near 0.50, was ${snap.centerX}", abs(snap.centerX - 0.50f) < 0.08f)
        assertTrue("Center Y should lock near 0.50, was ${snap.centerY}", abs(snap.centerY - 0.50f) < 0.09f)
        assertTrue("Geometry score should be strong, was ${snap.geometryScore}", snap.geometryScore >= 0.35f)
        assertEquals("Oriented quad must have 4 corners", 4, snap.quadCorners.size)
        assertFalse("Layer A must never fabricate colorsReadable=true", snap.colorsReadable)
    }

    @Test
    fun rejectsUniformWallBackgroundWithoutAcquiringObject() {
        val tracker = PhysicalCubeTracker(cols, rows)
        var last = PhysicalTrackSnapshot()
        for (i in 0 until 6) {
            val wall = renderScene(drawCube = false, bgLuma = 0.52f)
            last = tracker.update(wall, logicalAspect = aspect, timestampMs = i * 50L, optionalChromaHint = null)
        }
        assertEquals(PhysicalTrackingState.SEARCHING, last.trackingState)
        assertEquals(0, last.objectId)
        assertFalse(last.isActiveLock)
    }

    @Test
    fun maintainsLockUnderDimAndBrightLightingShifts() {
        val tracker = PhysicalCubeTracker(cols, rows)
        val initial = acquireLock(tracker, frames = 3, contrastScale = 1.0f, lumaBias = 0f)
        val objectId = initial.objectId
        assertTrue(objectId > 0)

        val dim = tracker.update(
            renderScene(contrastScale = 0.58f, lumaBias = -0.22f),
            logicalAspect = aspect,
            timestampMs = 200L,
            optionalChromaHint = null,
        )
        assertTrue("Must remain locked in dim light, state=${dim.trackingState}", dim.isVisibleNow)
        assertEquals(objectId, dim.objectId)

        val bright = tracker.update(
            renderScene(contrastScale = 0.62f, lumaBias = 0.24f),
            logicalAspect = aspect,
            timestampMs = 250L,
            optionalChromaHint = null,
        )
        assertTrue("Must remain locked in bright light, state=${bright.trackingState}", bright.isVisibleNow)
        assertEquals(objectId, bright.objectId)
    }

    @Test
    fun followsTranslationWithSameObjectIdAndNonZeroVelocity() {
        val tracker = PhysicalCubeTracker(cols, rows)
        val start = acquireLock(tracker, frames = 3, cubeCx = 0.36f, cubeCy = 0.50f)
        val id = start.objectId
        assertEquals(PhysicalTrackingState.TRACKING, start.trackingState)

        var last = start
        for (step in 1..6) {
            val cx = 0.36f + step * 0.04f
            last = tracker.update(
                renderScene(cubeCx = cx, cubeCy = 0.50f),
                logicalAspect = aspect,
                timestampMs = 150L + step * 50L,
                optionalChromaHint = null,
            )
            assertEquals("objectId must stay stable across translation step $step", id, last.objectId)
            assertTrue("Should remain actively tracked on step $step, was ${last.trackingState}", last.isVisibleNow)
        }
        assertTrue("Tracked centerX must advance rightward, was ${last.centerX}", last.centerX > start.centerX + 0.14f)
        assertTrue("Horizontal velocity must be positive, was ${last.velocityX}", last.velocityX > 0.10f)
        assertTrue("Speed must be positive, was ${last.speed}", last.speed > 0.10f)
    }

    @Test
    fun tracksInPlaneRotationAndReportsAngularVelocity() {
        val tracker = PhysicalCubeTracker(cols, rows)
        val start = acquireLock(tracker, frames = 3, cubeCx = 0.50f, cubeCy = 0.50f)
        val id = start.objectId

        var last = start
        for (step in 1..5) {
            val angle = step * 5.5f
            last = tracker.update(
                renderScene(cubeCx = 0.50f, cubeCy = 0.50f, angleDeg = angle),
                logicalAspect = aspect,
                timestampMs = 150L + step * 50L,
                optionalChromaHint = null,
            )
        }
        assertEquals(id, last.objectId)
        assertTrue("Cube should stay visible during tilt/rotation, state=${last.trackingState}", last.isVisibleNow)
        assertTrue("Orientation should shift measurably, start=${start.orientationDeg}, end=${last.orientationDeg}",
            abs(last.orientationDeg - start.orientationDeg) > 4f)
        assertTrue("Angular velocity should reflect rotation, was ${last.angularVelocityDegPerSec}",
            abs(last.angularVelocityDegPerSec) > 5f)
    }

    @Test
    fun holdsIdentityThroughOcclusionReacquiresSameIdAndExpiresWhenLost() {
        val tracker = PhysicalCubeTracker(cols, rows, maxOcclusionHoldFrames = 6)
        val locked = acquireLock(tracker, frames = 3, cubeCx = 0.50f, cubeCy = 0.50f)
        val id = locked.objectId
        assertTrue(id > 0)

        // Full temporary occlusion for 3 frames -> PREDICTED_OCCLUDED holding same objectId
        var occluded = locked
        for (i in 0 until 3) {
            occluded = tracker.update(
                renderScene(cubeCx = 0.50f, cubeCy = 0.50f, occludeFull = true),
                logicalAspect = aspect,
                timestampMs = 200L + i * 50L,
                optionalChromaHint = null,
            )
        }
        assertEquals(PhysicalTrackingState.PREDICTED_OCCLUDED, occluded.trackingState)
        assertEquals("Occluded coasting must preserve objectId", id, occluded.objectId)
        assertEquals(PhysicalMotionKind.TEMPORARILY_OCCLUDED, occluded.motionKind)

        // Uncover cube -> REACQUIRED with the exact same objectId
        val recovered = tracker.update(
            renderScene(cubeCx = 0.50f, cubeCy = 0.50f, occludeFull = false),
            logicalAspect = aspect,
            timestampMs = 380L,
            optionalChromaHint = null,
        )
        assertEquals(PhysicalTrackingState.REACQUIRED, recovered.trackingState)
        assertEquals("Reacquired cube must keep same objectId", id, recovered.objectId)

        // Sustained occlusion beyond maxOcclusionHoldFrames -> LOST (no ghost lock forever)
        var expired = recovered
        for (i in 0 until 10) {
            expired = tracker.update(
                renderScene(cubeCx = 0.50f, cubeCy = 0.50f, occludeFull = true),
                logicalAspect = aspect,
                timestampMs = 450L + i * 50L,
                optionalChromaHint = null,
            )
        }
        assertEquals(PhysicalTrackingState.LOST, expired.trackingState)
        assertEquals(0, expired.objectId)
    }

    @Test
    fun detectsCameraShakeFromBackgroundCornerDisplacement() {
        val tracker = PhysicalCubeTracker(cols, rows)
        acquireLock(tracker, frames = 3, cubeCx = 0.50f, cubeCy = 0.50f, drawCornerMarkers = true)

        // Shift the entire background corner texture suddenly -> camera shake!
        val shaken = tracker.update(
            renderScene(cubeCx = 0.50f, cubeCy = 0.50f, drawCornerMarkers = true, cornerMarkerShiftX = 2, cornerMarkerShiftY = 1),
            logicalAspect = aspect,
            timestampMs = 200L,
            optionalChromaHint = null,
        )
        assertTrue("Expected elevated cameraShakeScore, was ${shaken.cameraShakeScore}", shaken.cameraShakeScore >= 0.42f)
        assertEquals(PhysicalMotionKind.CAMERA_SHAKE, shaken.motionKind)
    }

    @Test
    fun classifiesHandMovementAroundSteadyCubeAndEmitsNoFalseMove() {
        val tracker = PhysicalCubeTracker(cols, rows)
        val locked = acquireLock(tracker, frames = 4, cubeCx = 0.50f, cubeCy = 0.50f)
        assertEquals(PhysicalTrackingState.TRACKING, locked.trackingState)

        // High-contrast hand bar waving strictly in the border ring outside the stationary cube.
        val handWave = tracker.update(
            renderScene(cubeCx = 0.50f, cubeCy = 0.50f, borderHandBarPhase = 0),
            logicalAspect = aspect,
            timestampMs = 250L,
            optionalChromaHint = null,
        )
        assertEquals("Expected same objectId during border hand motion", locked.objectId, handWave.objectId)
        assertTrue("Border hand energy should exceed internal flow: border=${handWave.borderHandEnergy}, inner=${handWave.internalFlowEnergy}",
            handWave.borderHandEnergy > handWave.internalFlowEnergy)
        assertEquals(PhysicalMotionKind.HAND_MOTION_NO_TURN, handWave.motionKind)

        // Confirm Layer B recognizer does NOT invent a move from hand motion.
        val recognizer = PhysicalCubeMoveRecognizer()
        val solved = CubeState.solved(3)
        recognizer.startTracking(solved)
        val output = recognizer.processObservation(
            rawObs = readableObs(solved.getFaceStickers(CubeFace.F), 250L, handWave.copy(colorsReadable = true)),
            handMotion = HandMotionSnapshot(handsDetectedEstimate = 1, timestampMs = 250L),
            currentCubeState = solved,
        )
        assertTrue("Hand-only motion must emit StateChanged, not MoveConfirmed, was $output",
            output is RecognitionOutput.StateChanged && output.eventType == TrackingEventType.HAND_MOTION_ONLY)
    }

    @Test
    fun rejectsUnrelatedDistractorObjectAndKeepsLockedIdentity() {
        val tracker = PhysicalCubeTracker(cols, rows)
        val locked = acquireLock(tracker, frames = 3, cubeCx = 0.30f, cubeCy = 0.50f)
        val id = locked.objectId

        // Introduce a smaller distractor on the opposite side of the frame.
        val tracked = tracker.update(
            renderScene(cubeCx = 0.30f, cubeCy = 0.50f, distractorCx = 0.78f, distractorCy = 0.45f),
            logicalAspect = aspect,
            timestampMs = 200L,
            optionalChromaHint = null,
        )
        assertEquals(id, tracked.objectId)
        assertTrue("Distractor must not steal lock centerX, was ${tracked.centerX}", abs(tracked.centerX - 0.30f) < 0.12f)
    }

    @Test
    fun layerBStaysSeparatedWhenColorsUnreadableAndConfirmsRealTransitionAfterRecovery() {
        val recognizer = PhysicalCubeMoveRecognizer(stableFramesRequired = 2, minMoveIntervalMs = 100L)
        val solved = CubeState.solved(3)
        val afterR = solved.copy().apply { applyMove("R") }
        recognizer.startTracking(solved)

        // Unreadable colors while Layer A actively tracks geometry -> zero interruptions, zero fake moves.
        val geoOnlyTrack = PhysicalTrackSnapshot(
            objectId = 7,
            trackingState = PhysicalTrackingState.TRACKING,
            motionKind = PhysicalMotionKind.TRANSLATION,
            bounds = DetectedCubeRegion(0.25f, 0.25f, 0.75f, 0.75f, 0.85f, true, 9),
            trackingConfidence = 0.85f,
            colorsReadable = false,
        )
        val geoOut = recognizer.processObservation(
            rawObs = ObservedFaceSnapshot(
                stickers = List(9) { ClassifiedSticker(CubeColor.WHITE, 0.22f, 0xFF888888.toInt(), true) },
                meanBrightness = 0.35f,
                meanConfidence = 0.22f,
                cubePresent = true,
                timestampMs = 100L,
                physicalTrack = geoOnlyTrack,
            ),
            handMotion = HandMotionSnapshot(timestampMs = 100L),
            currentCubeState = solved,
        )
        assertTrue(geoOut is RecognitionOutput.StateChanged)
        assertEquals(RecognitionState.TRACKING, (geoOut as RecognitionOutput.StateChanged).state)
        assertEquals(0, recognizer.trackingInterruptions)

        // Occluded hold -> OCCLUSION event, zero fake moves.
        val occOut = recognizer.processObservation(
            rawObs = readableObs(
                colors = afterR.getFaceStickers(CubeFace.F),
                timestampMs = 200L,
                track = geoOnlyTrack.copy(
                    trackingState = PhysicalTrackingState.PREDICTED_OCCLUDED,
                    motionKind = PhysicalMotionKind.TEMPORARILY_OCCLUDED,
                    colorsReadable = false,
                ),
            ),
            handMotion = HandMotionSnapshot(timestampMs = 200L),
            currentCubeState = solved,
        )
        assertTrue(occOut is RecognitionOutput.StateChanged && occOut.eventType == TrackingEventType.OCCLUSION)

        // Reacquired with clear readable R face colors (2 stable frames) -> confirms move R!
        val reacquiredTrack = geoOnlyTrack.copy(
            trackingState = PhysicalTrackingState.REACQUIRED,
            motionKind = PhysicalMotionKind.STATIONARY,
            colorsReadable = true,
        )
        val firstConfirm = recognizer.processObservation(
            rawObs = readableObs(afterR.getFaceStickers(CubeFace.F), 320L, reacquiredTrack),
            handMotion = HandMotionSnapshot(timestampMs = 320L),
            currentCubeState = solved,
        )
        // First stable frame may return POSSIBLE_TURN before confirmation
        assertTrue(firstConfirm !is RecognitionOutput.MoveConfirmed || firstConfirm.moveToken == "R")

        val secondConfirm = recognizer.processObservation(
            rawObs = readableObs(afterR.getFaceStickers(CubeFace.F), 400L, reacquiredTrack.copy(trackingState = PhysicalTrackingState.TRACKING)),
            handMotion = HandMotionSnapshot(timestampMs = 400L),
            currentCubeState = solved,
        )
        val confirmed = if (firstConfirm is RecognitionOutput.MoveConfirmed) firstConfirm else secondConfirm
        assertNotNull(confirmed)
        assertTrue("Expected MoveConfirmed(R), got $confirmed", confirmed is RecognitionOutput.MoveConfirmed)
        assertEquals("R", (confirmed as RecognitionOutput.MoveConfirmed).moveToken)
    }

    @Test
    fun processingLatencyStaysLightweightAcrossRepeatedFrames() {
        val tracker = PhysicalCubeTracker(cols, rows)
        // Warm up JIT slightly
        acquireLock(tracker, frames = 5)
        var totalMs = 0f
        val runs = 30
        for (i in 0 until runs) {
            val frame = renderScene(cubeCx = 0.45f + (i % 6) * 0.02f, cubeCy = 0.50f)
            val snap = tracker.update(frame, logicalAspect = aspect, timestampMs = 300L + i * 33L)
            totalMs += snap.processingMs
        }
        val avgMs = totalMs / runs
        assertTrue("Average Layer A frame time should be fast (<50ms on JVM), was ${avgMs}ms", avgMs < 50f)
    }
}
