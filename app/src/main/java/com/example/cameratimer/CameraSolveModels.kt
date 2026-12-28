package com.example.cameratimer

import com.example.solver.ClassifiedSticker
import com.example.timer.cube.CubeColor
import org.json.JSONArray
import org.json.JSONObject

/**
 * Internal tracking & move-recognition state machine values.
 * Never shown as debug rectangles or overlays on the camera preview.
 */
enum class RecognitionState(val label: String, val isInterruptState: Boolean = false) {
    IDLE("Ready"),
    CALIBRATING("Aligning cube"),
    TRACKING("Tracking"),
    POSSIBLE_TURN("Possible turn"),
    TURN_CONFIRMED("Turn confirmed"),
    WHOLE_CUBE_ROTATION("Cube rotated"),
    TEMPORARILY_OCCLUDED("View obscured", isInterruptState = true),
    UNCERTAIN_MOVE("Uncertain move", isInterruptState = true),
    NEEDS_CORRECTION("Needs correction", isInterruptState = true),
    TRACKING_RECOVERED("Tracking recovered"),
    SOLVED_VERIFIED("Solved & verified"),
}

enum class TrackingEventType(val label: String) {
    FACE_TURN("Face turn"),
    WHOLE_CUBE_ROTATION("Whole-cube rotation"),
    HOLDING("Holding"),
    REPOSITIONING("Repositioning"),
    HAND_MOTION_ONLY("Hand motion only"),
    OCCLUSION("Temporary occlusion"),
    CAMERA_SHAKE("Camera shake"),
    LIGHTING_CHANGE("Lighting change"),
    CUBE_OUT_OF_FRAME("Cube out of frame"),
    MANUAL_CORRECTION("Manual correction"),
    SKIPPED_UNCERTAIN("Skipped uncertain event"),
}

enum class CfopStage(val label: String, val shortLabel: String) {
    UNSTARTED("Pre-solve", "Pre"),
    CROSS("Cross", "Cross"),
    F2L("F2L", "F2L"),
    OLL("OLL", "OLL"),
    PLL("PLL", "PLL"),
    SOLVED("Solved", "Done"),
}

/**
 * Invisible hand & occlusion telemetry extracted locally from camera frames.
 * Used strictly as supporting evidence — NEVER drawn onto the camera preview.
 */
data class HandMotionSnapshot(
    val handsDetectedEstimate: Int = 0, // 0, 1, or 2
    val leftMotionEnergy: Float = 0f, // 0f..1f
    val rightMotionEnergy: Float = 0f, // 0f..1f
    val cubeRegionOcclusion: Float = 0f, // 0f..1f
    val isHoldingOnly: Boolean = false,
    val globalCameraShake: Float = 0f, // 0f..1f
    val sourceLabel: String = "Native optical motion (offline)",
    val timestampMs: Long = 0L,
) {
    val maxHandMotion: Float get() = maxOf(leftMotionEnergy, rightMotionEnergy)
    val isOccluded: Boolean get() = cubeRegionOcclusion >= 0.36f
}

/**
 * Temporally smoothed 3x3 front-face sticker observation sampled from CameraX frames.
 */
data class ObservedFaceSnapshot(
    val stickers: List<ClassifiedSticker>, // 9 entries row-major (0..8)
    val meanBrightness: Float, // 0f..1f
    val meanConfidence: Float, // 0f..1f
    val centroidX: Float = 0.5f, // normalized 0..1
    val centroidY: Float = 0.5f, // normalized 0..1
    val cubePresent: Boolean = false,
    val faceSharpness: Float = 1f, // 0f..1f rough variance metric
    val timestampMs: Long = 0L,
    val detectedBounds: DetectedCubeRegion? = null,
    val frameAspect: Float = 16f / 9f,
    val hasGridContrast: Boolean = true,
    val physicalTrack: PhysicalTrackSnapshot? = null,
) {
    val colors: List<CubeColor> get() = stickers.map { it.color }
    val uncertainCount: Int get() = stickers.count { it.isUncertain }
}

/**
 * Layer A (color-independent physical object tracking) lifecycle states.
 */
enum class PhysicalTrackingState(val label: String) {
    SEARCHING("Searching"),
    ACQUIRING("Acquiring"),
    TRACKING("Tracking"),
    PREDICTED_OCCLUDED("Occluded (holding)"),
    REACQUIRED("Reacquired"),
    UNCERTAIN("Uncertain"),
    LOST("Lost"),
}

/**
 * Physical movement classification produced by Layer A independently of sticker colors.
 */
enum class PhysicalMotionKind(val label: String) {
    STATIONARY("Steady"),
    TRANSLATION("Moving"),
    FACE_TURN_CLOCKWISE("CW Turn Impulse"),
    FACE_TURN_CCW("CCW Turn Impulse"),
    FACE_TURN_HALF("Half-Turn Impulse"),
    WHOLE_CUBE_ROTATION("Whole-Cube Rotation"),
    TILTING("Tilting"),
    HAND_MOTION_NO_TURN("Hand Motion Only"),
    CAMERA_SHAKE("Camera Shake"),
    TEMPORARILY_OCCLUDED("Occluded"),
}

/**
 * Output of Layer A — continuous geometric & appearance-based Rubik's Cube tracking.
 * Operates purely on luminance gradients, corners, orthogonal 3x3 grid structure,
 * NCC template matching, and background camera-motion consensus — independent of sticker color.
 */
data class PhysicalTrackSnapshot(
    val objectId: Int = 0,
    val trackingState: PhysicalTrackingState = PhysicalTrackingState.SEARCHING,
    val motionKind: PhysicalMotionKind = PhysicalMotionKind.STATIONARY,
    val bounds: DetectedCubeRegion = DetectedCubeRegion(0.25f, 0.22f, 0.75f, 0.78f, 0f, false, 0),
    val quadCorners: List<Pair<Float, Float>> = emptyList(),
    val centerX: Float = 0.5f,
    val centerY: Float = 0.5f,
    val spanFraction: Float = 0f,
    val velocityX: Float = 0f,
    val velocityY: Float = 0f,
    val speed: Float = 0f,
    val orientationDeg: Float = 0f,
    val angularVelocityDegPerSec: Float = 0f,
    val trackingConfidence: Float = 0f,
    val geometryScore: Float = 0f,
    val templateNccScore: Float = 0f,
    val internalFlowEnergy: Float = 0f,
    val borderHandEnergy: Float = 0f,
    val globalCameraShiftX: Float = 0f,
    val globalCameraShiftY: Float = 0f,
    val cameraShakeScore: Float = 0f,
    val occlusionRatio: Float = 0f,
    val colorsReadable: Boolean = false,
    val candidateCount: Int = 0,
    val framesTracked: Int = 0,
    val processingMs: Float = 0f,
    val frameAspect: Float = 16f / 9f,
    val timestampMs: Long = 0L,
) {
    val isActiveLock: Boolean
        get() = trackingState == PhysicalTrackingState.TRACKING ||
            trackingState == PhysicalTrackingState.REACQUIRED ||
            trackingState == PhysicalTrackingState.PREDICTED_OCCLUDED
    val isVisibleNow: Boolean
        get() = trackingState == PhysicalTrackingState.TRACKING ||
            trackingState == PhysicalTrackingState.REACQUIRED
}

data class RecognizedMoveEvent(
    val id: Long,
    val moveToken: String,
    val timestampMs: Long, // elapsed solve ms
    val pauseBeforeMs: Long,
    val confidence: Float, // 0f..1f
    val state: RecognitionState,
    val stageAfterMove: CfopStage,
    val wasCorrected: Boolean = false,
    val originalPredictedMove: String? = null,
    val isRotation: Boolean = false,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("moveToken", moveToken)
        put("timestampMs", timestampMs)
        put("pauseBeforeMs", pauseBeforeMs)
        put("confidence", confidence.toDouble())
        put("state", state.name)
        put("stageAfterMove", stageAfterMove.name)
        put("wasCorrected", wasCorrected)
        if (originalPredictedMove != null) put("originalPredictedMove", originalPredictedMove)
        put("isRotation", isRotation)
    }

    companion object {
        fun fromJson(obj: JSONObject): RecognizedMoveEvent? {
            val token = obj.optString("moveToken").takeIf { it.isNotBlank() } ?: return null
            return RecognizedMoveEvent(
                id = obj.optLong("id", 0L),
                moveToken = token,
                timestampMs = obj.optLong("timestampMs", 0L),
                pauseBeforeMs = obj.optLong("pauseBeforeMs", 0L),
                confidence = obj.optDouble("confidence", 0.0).toFloat(),
                state = RecognitionState.entries.firstOrNull { it.name == obj.optString("state") }
                    ?: RecognitionState.TURN_CONFIRMED,
                stageAfterMove = CfopStage.entries.firstOrNull { it.name == obj.optString("stageAfterMove") }
                    ?: CfopStage.UNSTARTED,
                wasCorrected = obj.optBoolean("wasCorrected", false),
                originalPredictedMove = obj.optString("originalPredictedMove").takeIf { it.isNotBlank() },
                isRotation = obj.optBoolean("isRotation", false),
            )
        }
    }
}

/**
 * Non-intrusive recovery prompt emitted when recognition confidence is insufficient.
 * Preserves the last verified CubeState until the user confirms, corrects, or skips.
 */
data class UncertainEventPrompt(
    val id: Long,
    val suggestedMove: String?,
    val alternatives: List<String>,
    val reason: String,
    val confidence: Float,
    val timestampMs: Long,
)

data class StageSplit(
    val stage: CfopStage,
    val startMs: Long,
    val endMs: Long,
    val moveCount: Int,
    val faceTurnCount: Int,
    val tps: Float,
    val verifiedByCubeState: Boolean,
) {
    val durationMs: Long get() = (endMs - startMs).coerceAtLeast(0L)

    fun toJson(): JSONObject = JSONObject().apply {
        put("stage", stage.name)
        put("startMs", startMs)
        put("endMs", endMs)
        put("moveCount", moveCount)
        put("faceTurnCount", faceTurnCount)
        put("tps", tps.toDouble())
        put("verifiedByCubeState", verifiedByCubeState)
    }

    companion object {
        fun fromJson(obj: JSONObject): StageSplit? {
            val stage = CfopStage.entries.firstOrNull { it.name == obj.optString("stage") } ?: return null
            return StageSplit(
                stage = stage,
                startMs = obj.optLong("startMs", 0L),
                endMs = obj.optLong("endMs", 0L),
                moveCount = obj.optInt("moveCount", 0),
                faceTurnCount = obj.optInt("faceTurnCount", 0),
                tps = obj.optDouble("tps", 0.0).toFloat(),
                verifiedByCubeState = obj.optBoolean("verifiedByCubeState", false),
            )
        }
    }
}

data class PauseEvent(
    val afterMoveIndex: Int, // -1 if pause before first move
    val moveToken: String,
    val durationMs: Long,
    val stage: CfopStage,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("afterMoveIndex", afterMoveIndex)
        put("moveToken", moveToken)
        put("durationMs", durationMs)
        put("stage", stage.name)
    }

    companion object {
        fun fromJson(obj: JSONObject): PauseEvent = PauseEvent(
            afterMoveIndex = obj.optInt("afterMoveIndex", -1),
            moveToken = obj.optString("moveToken"),
            durationMs = obj.optLong("durationMs", 0L),
            stage = CfopStage.entries.firstOrNull { it.name == obj.optString("stage") } ?: CfopStage.UNSTARTED,
        )
    }
}

enum class SolvingStyle(val label: String, val shortBadge: String) {
    BALANCED("Balanced", "BALANCED"),
    CHILL_RELAXED("Chill / Relaxed", "CHILL"),
    LOOKAHEAD_SMOOTH("Lookahead / Smooth", "LOOKAHEAD"),
    HIGH_TPS_BURST("High-TPS Burst", "HIGH TPS"),
    AGGRESSIVE("Aggressive TPS", "AGGRESSIVE");

    companion object {
        fun fromName(name: String?): SolvingStyle =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: BALANCED
    }
}

enum class CubeScanStatus(val label: String) {
    IDLE("Ready to scan"),
    WAITING_FOR_CUBE("Show Yellow Top · White Bottom"),
    SOLVED_DETECTED("Solved cube detected"),
    SCRAMBLE_MATCHED("Scramble verified (9/9)"),
    MISMATCH_DETECTED("Cube mismatch detected"),
}

/**
 * Guided 6-face scanning sequence ordered by center color to match CubeStateEngine (U=White, F=Green, R=Red, L=Orange, B=Blue, D=Yellow):
 * White -> Green -> Red -> Orange -> Blue -> Yellow.
 */
enum class ScanFaceStep(
    val face: com.example.timer.cube.CubeFace,
    val expectedCenterColor: CubeColor,
    val title: String,
    val instruction: String,
) {
    WHITE(com.example.timer.cube.CubeFace.U, CubeColor.WHITE, "WHITE (U)", "Show the WHITE center face"),
    GREEN(com.example.timer.cube.CubeFace.F, CubeColor.GREEN, "GREEN (F)", "Show the GREEN center face"),
    RED(com.example.timer.cube.CubeFace.R, CubeColor.RED, "RED (R)", "Show the RED center face"),
    ORANGE(com.example.timer.cube.CubeFace.L, CubeColor.ORANGE, "ORANGE (L)", "Show the ORANGE center face"),
    BLUE(com.example.timer.cube.CubeFace.B, CubeColor.BLUE, "BLUE (B)", "Show the BLUE center face"),
    YELLOW(com.example.timer.cube.CubeFace.D, CubeColor.YELLOW, "YELLOW (D)", "Show the YELLOW center face"),
}

data class SixFaceScanState(
    val active: Boolean = false,
    val currentStepIndex: Int = 0,
    val capturedFaces: Map<com.example.timer.cube.CubeFace, List<com.example.timer.cube.CubeColor>> = emptyMap(),
    val liveFaceColors: List<com.example.timer.cube.CubeColor> = emptyList(),
    val liveRawRgb: List<Int> = emptyList(),
    val liveMeanConfidence: Float = 0f,
    val liveLightingHint: String = "Align the cube face inside the 3×3 grid.",
    val stabilityProgress: Float = 0f,
    val validationIssues: List<String> = emptyList(),
    val completedAndValid: Boolean = false,
    val statusMessage: String = "1/6 WHITE (U) — Show the WHITE center face",
) {
    val currentStep: ScanFaceStep?
        get() = ScanFaceStep.entries.getOrNull(currentStepIndex)

    val capturedCount: Int get() = capturedFaces.size
    val allSixCaptured: Boolean get() = capturedFaces.size == 6
}

data class CameraSolveReport(
    val isVerifiedSolved: Boolean,
    val startingStateValid: Boolean,
    val finalTimeMs: Long,
    val totalRecognizedEvents: Int,
    val faceTurnCount: Int,
    val rotationCount: Int,
    val averageTps: Float,
    val peakRollingTps: Float,
    val meanRecognitionConfidence: Float,
    val correctionCount: Int,
    val skippedUncertainCount: Int,
    val trackingInterruptions: Int,
    val totalPauseMs: Long,
    val longestPauseMs: Long,
    val stageSplits: List<StageSplit>,
    val pauses: List<PauseEvent>,
    val moveTimeline: List<RecognizedMoveEvent>,
    val efficiencyNote: String,
    val trainingSuggestions: List<String>,
    val scramble: String,
    val optimalReferenceMoves: Int? = null,
    val turningStyle: SolvingStyle = SolvingStyle.BALANCED,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("isVerifiedSolved", isVerifiedSolved)
        put("startingStateValid", startingStateValid)
        put("finalTimeMs", finalTimeMs)
        put("totalRecognizedEvents", totalRecognizedEvents)
        put("faceTurnCount", faceTurnCount)
        put("rotationCount", rotationCount)
        put("averageTps", averageTps.toDouble())
        put("peakRollingTps", peakRollingTps.toDouble())
        put("meanRecognitionConfidence", meanRecognitionConfidence.toDouble())
        put("correctionCount", correctionCount)
        put("skippedUncertainCount", skippedUncertainCount)
        put("trackingInterruptions", trackingInterruptions)
        put("totalPauseMs", totalPauseMs)
        put("longestPauseMs", longestPauseMs)
        put("efficiencyNote", efficiencyNote)
        put("scramble", scramble)
        if (optimalReferenceMoves != null) put("optimalReferenceMoves", optimalReferenceMoves)
        put("turningStyle", turningStyle.name)
        put("stageSplits", JSONArray().apply { stageSplits.forEach { put(it.toJson()) } })
        put("pauses", JSONArray().apply { pauses.forEach { put(it.toJson()) } })
        put("moveTimeline", JSONArray().apply { moveTimeline.forEach { put(it.toJson()) } })
        put("trainingSuggestions", JSONArray().apply { trainingSuggestions.forEach { put(it) } })
    }

    companion object {
        fun fromJson(obj: JSONObject): CameraSolveReport {
            val stages = buildList {
                val arr = obj.optJSONArray("stageSplits")
                if (arr != null) {
                    for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { StageSplit.fromJson(it)?.let(::add) }
                }
            }
            val pauses = buildList {
                val arr = obj.optJSONArray("pauses")
                if (arr != null) {
                    for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { add(PauseEvent.fromJson(it)) }
                }
            }
            val moves = buildList {
                val arr = obj.optJSONArray("moveTimeline")
                if (arr != null) {
                    for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { RecognizedMoveEvent.fromJson(it)?.let(::add) }
                }
            }
            val suggestions = buildList {
                val arr = obj.optJSONArray("trainingSuggestions")
                if (arr != null) {
                    for (i in 0 until arr.length()) add(arr.optString(i))
                }
            }
            return CameraSolveReport(
                isVerifiedSolved = obj.optBoolean("isVerifiedSolved", false),
                startingStateValid = obj.optBoolean("startingStateValid", false),
                finalTimeMs = obj.optLong("finalTimeMs", 0L),
                totalRecognizedEvents = obj.optInt("totalRecognizedEvents", 0),
                faceTurnCount = obj.optInt("faceTurnCount", 0),
                rotationCount = obj.optInt("rotationCount", 0),
                averageTps = obj.optDouble("averageTps", 0.0).toFloat(),
                peakRollingTps = obj.optDouble("peakRollingTps", 0.0).toFloat(),
                meanRecognitionConfidence = obj.optDouble("meanRecognitionConfidence", 0.0).toFloat(),
                correctionCount = obj.optInt("correctionCount", 0),
                skippedUncertainCount = obj.optInt("skippedUncertainCount", 0),
                trackingInterruptions = obj.optInt("trackingInterruptions", 0),
                totalPauseMs = obj.optLong("totalPauseMs", 0L),
                longestPauseMs = obj.optLong("longestPauseMs", 0L),
                stageSplits = stages,
                pauses = pauses,
                moveTimeline = moves,
                efficiencyNote = obj.optString("efficiencyNote"),
                trainingSuggestions = suggestions,
                scramble = obj.optString("scramble"),
                optimalReferenceMoves = if (obj.has("optimalReferenceMoves")) obj.optInt("optimalReferenceMoves") else null,
                turningStyle = SolvingStyle.fromName(obj.optString("turningStyle", SolvingStyle.BALANCED.name)),
            )
        }
    }
}

/**
 * Saved camera solve record stored locally in DataStore (metadata & reconstructed moves only —
 * raw camera video is never persisted).
 */
data class CameraSolveRecord(
    val id: String,
    val roomSolveId: Long?,
    val timestampMs: Long,
    val report: CameraSolveReport,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        if (roomSolveId != null) put("roomSolveId", roomSolveId)
        put("timestampMs", timestampMs)
        put("report", report.toJson())
    }

    companion object {
        fun fromJson(obj: JSONObject): CameraSolveRecord? {
            val id = obj.optString("id").takeIf { it.isNotBlank() } ?: return null
            val repObj = obj.optJSONObject("report") ?: return null
            return CameraSolveRecord(
                id = id,
                roomSolveId = if (obj.has("roomSolveId")) obj.optLong("roomSolveId") else null,
                timestampMs = obj.optLong("timestampMs", 0L),
                report = CameraSolveReport.fromJson(repObj),
            )
        }

        fun listToJson(records: List<CameraSolveRecord>): String =
            JSONArray().apply { records.forEach { put(it.toJson()) } }.toString()

        fun listFromJson(raw: String?): List<CameraSolveRecord> {
            if (raw.isNullOrBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        arr.optJSONObject(i)?.let { fromJson(it)?.let(::add) }
                    }
                }
            }.getOrDefault(emptyList())
        }
    }
}

/**
 * Internal performance metrics exposed ONLY in the opt-in developer diagnostics sheet.
 */
data class CameraFrameProfile(
    val framesAnalyzed: Long = 0L,
    val framesSkipped: Long = 0L,
    val lastFrameMs: Float = 0f,
    val avgFrameMs: Float = 0f,
    val delegateMode: String = "CPU (deterministic fallback)",
    val handTrackerMode: String = "Native optical motion (MediaPipe task asset optional)",
    val mediaPipeAssetPresent: Boolean = false,
)
