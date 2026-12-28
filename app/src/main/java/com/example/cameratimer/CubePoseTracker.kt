package com.example.cameratimer

import com.example.playground.CameraState
import com.example.timer.cube.CubeColor
import kotlin.math.abs
import kotlin.math.exp

/**
 * Output from a single frame update of [CubePoseTracker].
 */
data class CubePoseUpdate(
    val cameraState: CameraState,
    val poseConfidence: Float,
    val cubeLocked: Boolean,
    val dominantCenterColor: CubeColor?,
    val trackingStatusHint: String,
)

/**
 * Lightweight, deterministic front-camera pose & orientation follower.
 *
 * Estimates smooth 3D viewport angles (`yawDeg`, `pitchDeg`) for the floating AR cube by combining:
 * 1. Physical cube centroid offset inside the frame (subtle real-time parallax following).
 * 2. Hysteresis-filtered visible center sticker color mapped to canonical face angles
 *    (Green->F, Red->R, Blue->B, Orange->L, Yellow->U, White->D).
 * 3. Confidence- and occlusion-gated hold/recovery so low-confidence or blurred frames
 *    never cause erratic jumping or false rotation.
 *
 * Honest scope note: A single front-facing phone camera cannot reconstruct full 6-DoF
 * markerless pose or observe the occluded rear (`B`) face simultaneously. This module
 * tracks visible face orientation and 2D translation cleanly on CPU with zero mock motion.
 */
class CubePoseTracker(
    private val defaultCamera: CameraState = CameraState(yawDeg = -34f, pitchDeg = 26f, zoom = 1.0f),
    private val minConfidenceToTrack: Float = 0.42f,
    private val minCenterConfidenceForSnap: Float = 0.52f,
    private val centerConfirmFrames: Int = 3,
    private val manualOrbitCooldownMs: Long = 2_500L,
    private val yawParallaxRangeDeg: Float = 26f,
    private val pitchParallaxRangeDeg: Float = 20f,
) {
    private var currentYaw: Float = defaultCamera.yawDeg
    private var currentPitch: Float = defaultCamera.pitchDeg
    private var currentZoom: Float = defaultCamera.zoom
    private var baseYaw: Float = defaultCamera.yawDeg
    private var basePitch: Float = defaultCamera.pitchDeg
    private var confirmedCenterColor: CubeColor? = null
    private var candidateCenterColor: CubeColor? = null
    private var candidateStreak: Int = 0
    private var lastFrameTimestampMs: Long = -1L
    private var lastManualOrbitMs: Long = Long.MIN_VALUE / 2
    private var smoothedConfidence: Float = 0f
    private var consecutiveLostFrames: Int = 0
    private var cubeLocked: Boolean = false

    fun reset() {
        currentYaw = defaultCamera.yawDeg
        currentPitch = defaultCamera.pitchDeg
        currentZoom = defaultCamera.zoom
        baseYaw = defaultCamera.yawDeg
        basePitch = defaultCamera.pitchDeg
        confirmedCenterColor = null
        candidateCenterColor = null
        candidateStreak = 0
        lastFrameTimestampMs = -1L
        lastManualOrbitMs = Long.MIN_VALUE / 2
        smoothedConfidence = 0f
        consecutiveLostFrames = 0
        cubeLocked = false
    }

    /**
     * Records a manual drag/orbit gesture from the user so auto-pose tracking yields briefly.
     */
    fun notifyManualOrbit(cameraState: CameraState, nowMs: Long) {
        currentYaw = normalizeYaw(cameraState.yawDeg)
        currentPitch = cameraState.pitchDeg.coerceIn(MIN_PITCH_DEG, MAX_PITCH_DEG)
        currentZoom = cameraState.zoom
        baseYaw = currentYaw
        basePitch = currentPitch
        lastManualOrbitMs = nowMs
    }

    /**
     * Processes one analyzed camera observation and returns the smoothly interpolated [CubePoseUpdate].
     */
    fun update(
        observation: ObservedFaceSnapshot,
        handMotion: HandMotionSnapshot,
        nowMs: Long = observation.timestampMs,
        snapToVisibleFace: Boolean = true,
    ): CubePoseUpdate {
        val dtSec = if (lastFrameTimestampMs >= 0L && nowMs > lastFrameTimestampMs) {
            ((nowMs - lastFrameTimestampMs) / 1_000f).coerceIn(0.016f, 0.25f)
        } else {
            0.05f
        }
        lastFrameTimestampMs = nowMs

        val track = observation.physicalTrack
        val inManualCooldown = (nowMs - lastManualOrbitMs) < manualOrbitCooldownMs
        val layerALocked = track != null && track.isVisibleNow && track.trackingConfidence >= 0.35f
        val layerAOccluded = track?.trackingState == PhysicalTrackingState.PREDICTED_OCCLUDED
        val colorUsable = observation.cubePresent &&
            !handMotion.isOccluded &&
            handMotion.globalCameraShake < 0.45f &&
            observation.meanConfidence >= minConfidenceToTrack

        val rawUsable = !layerAOccluded && (layerALocked || colorUsable)

        if (!rawUsable) {
            consecutiveLostFrames++
            smoothedConfidence *= 0.72f
            if (consecutiveLostFrames >= 4 && !layerAOccluded) {
                cubeLocked = false
            }
            val hint = when {
                layerAOccluded -> "Occluded #${track.objectId} — holding pose"
                handMotion.isOccluded -> "Occluded — holding last pose"
                handMotion.globalCameraShake >= 0.45f -> "Camera shake — stabilizing"
                !observation.cubePresent -> "Searching for cube"
                else -> "Low lighting confidence — holding pose"
            }
            return CubePoseUpdate(
                cameraState = CameraState(yawDeg = currentYaw, pitchDeg = currentPitch, zoom = currentZoom),
                poseConfidence = (track?.trackingConfidence ?: smoothedConfidence).coerceIn(0f, 1f),
                cubeLocked = cubeLocked || layerAOccluded,
                dominantCenterColor = confirmedCenterColor,
                trackingStatusHint = hint,
            )
        }

        consecutiveLostFrames = 0
        cubeLocked = true
        val frameConf = if (layerALocked && track != null) {
            track.trackingConfidence
        } else {
            observation.meanConfidence
        }
        smoothedConfidence = smoothedConfidence * 0.55f + frameConf * 0.45f

        // Hysteresis filter on center sticker (index 4) ONLY when Layer B sticker colors are genuinely readable.
        val centerSticker = observation.stickers.getOrNull(4)
        val allowColorSnap = (track?.colorsReadable != false) && colorUsable
        if (allowColorSnap &&
            snapToVisibleFace &&
            !inManualCooldown &&
            centerSticker != null &&
            !centerSticker.isUncertain &&
            centerSticker.confidence >= minCenterConfidenceForSnap
        ) {
            val observedColor = centerSticker.color
            if (observedColor == candidateCenterColor) {
                candidateStreak++
            } else {
                candidateCenterColor = observedColor
                candidateStreak = 1
            }
            if (candidateStreak >= centerConfirmFrames && observedColor != confirmedCenterColor) {
                confirmedCenterColor = observedColor
                val canonical = canonicalAnglesForCenter(observedColor)
                baseYaw = canonical.first
                basePitch = canonical.second
            }
        }

        val targetYaw: Float
        val targetPitch: Float
        val targetZoom: Float
        if (inManualCooldown) {
            targetYaw = currentYaw
            targetPitch = currentPitch
            targetZoom = currentZoom
        } else {
            val cx = if (layerALocked && track != null) track.centerX else observation.centroidX
            val cy = if (layerALocked && track != null) track.centerY else observation.centroidY
            val offsetX = (cx - 0.5f).coerceIn(-0.45f, 0.45f)
            val offsetY = (cy - 0.5f).coerceIn(-0.45f, 0.45f)
            val angleBias = if (layerALocked && track != null) (track.orientationDeg * 0.35f).coerceIn(-16f, 16f) else 0f
            targetYaw = normalizeYaw(baseYaw + offsetX * yawParallaxRangeDeg * 2f + angleBias)
            targetPitch = (basePitch - offsetY * pitchParallaxRangeDeg * 2f).coerceIn(MIN_PITCH_DEG, MAX_PITCH_DEG)
            val span = if (layerALocked && track != null && track.spanFraction > 0.05f) {
                track.spanFraction
            } else {
                observation.detectedBounds?.takeIf { it.isDetected }?.spanFraction
            }
            targetZoom = if (span != null) {
                // Map typical handheld span [0.24..0.72] -> gentle AR scale [0.80..1.25]
                (0.80f + ((span - 0.24f) / 0.48f) * 0.45f).coerceIn(0.80f, 1.25f)
            } else {
                defaultCamera.zoom
            }
        }

        val alpha = (1f - exp(-SMOOTH_RESPONSE_HZ * dtSec)).coerceIn(0.08f, 0.65f)
        currentYaw = normalizeYaw(currentYaw + shortestAngleDelta(currentYaw, targetYaw) * alpha)
        currentPitch = (currentPitch + (targetPitch - currentPitch) * alpha).coerceIn(MIN_PITCH_DEG, MAX_PITCH_DEG)
        currentZoom = (currentZoom + (targetZoom - currentZoom) * (alpha * 0.65f)).coerceIn(0.75f, 1.30f)

        val faceLabel = when {
            layerALocked && track != null && !track.colorsReadable -> "Geometry locked #${track.objectId}"
            confirmedCenterColor != null -> "Locked (${confirmedCenterColor!!.label} front)"
            layerALocked && track != null -> "Cube locked #${track.objectId}"
            else -> "Cube locked"
        }
        return CubePoseUpdate(
            cameraState = CameraState(yawDeg = currentYaw, pitchDeg = currentPitch, zoom = currentZoom),
            poseConfidence = smoothedConfidence.coerceIn(0f, 1f),
            cubeLocked = true,
            dominantCenterColor = confirmedCenterColor,
            trackingStatusHint = if (inManualCooldown) "Manual angle" else faceLabel,
        )
    }

    companion object {
        private const val MIN_PITCH_DEG = -72f
        private const val MAX_PITCH_DEG = 72f
        private const val SMOOTH_RESPONSE_HZ = 7.5f

        /**
         * Maps the visible center sticker color (WCA White-Top / Green-Front default in CubeStateEngine)
         * to matching `InteractiveCube3D` camera angles (slight 3/4 tilt for readability).
         */
        fun canonicalAnglesForCenter(color: CubeColor): Pair<Float, Float> = when (color) {
            CubeColor.GREEN -> -34f to 26f
            CubeColor.RED -> 56f to 24f
            CubeColor.BLUE -> 146f to 26f
            CubeColor.ORANGE -> -124f to 24f
            CubeColor.WHITE -> -28f to 62f
            CubeColor.YELLOW -> -28f to -54f
        }

        fun normalizeYaw(deg: Float): Float {
            var v = deg % 360f
            if (v > 180f) v -= 360f
            if (v < -180f) v += 360f
            return v
        }

        fun shortestAngleDelta(fromDeg: Float, toDeg: Float): Float {
            val diff = normalizeYaw(toDeg - fromDeg)
            return if (abs(diff) < 0.001f) 0f else diff
        }
    }
}
