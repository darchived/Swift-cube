package com.example.cameratimer

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Layer A — Pure-Kotlin, zero-allocation, color-independent physical Rubik's Cube
 * detector, continuous object tracker, pose/orientation estimator, occlusion recovery
 * manager, and movement classifier.
 *
 * Operates exclusively on a downsampled luminance buffer (`cols x rows`, default `72x48`):
 * 1. Sobel horizontal/vertical gradients & structure-tensor corner response detect
 *    orthogonal 3x3 cube grid geometry even when sticker colors are completely unreadable
 *    (pure grayscale, dim lighting, monochrome backlighting, glare).
 * 2. Constant-velocity motion prediction + zero-mean unit-variance Normalized Cross-Correlation
 *    (NCC) luminance template tracking maintains continuous frame-to-frame object identity
 *    across translation, rotation, scale changes, and distractors.
 * 3. Background corner block-matching consensus separates camera shake from cube motion.
 * 4. Folded 0°..90° gradient-orientation histogram tracks continuous in-plane cube rotation.
 * 5. Differential internal rotational curl vs. border hand energy separates face-turn
 *    impulses from hand-only motion, repositioning, and whole-cube rotations.
 * 6. Frozen pre-occlusion template enables same-identity reacquisition after partial or
 *    full temporary hand occlusion without inventing cube moves.
 */
class PhysicalCubeTracker(
    val cols: Int = 72,
    val rows: Int = 48,
    private val blockCols: Int = 18,
    private val blockRows: Int = 12,
    private val maxOcclusionHoldFrames: Int = 20,
    private val minAcquireGeometryScore: Float = 0.40f,
    private val reacquireNccThreshold: Float = 0.42f,
) {
    private val totalPx = cols * rows
    private val totalBlocks = blockCols * blockRows
    private val bw = cols / blockCols
    private val bh = rows / blockRows

    // Reusable buffers (zero GC allocations during live 30 Hz camera analysis)
    private val prevLuma = FloatArray(totalPx)
    private val gx = FloatArray(totalPx)
    private val gy = FloatArray(totalPx)
    private val gradMag = FloatArray(totalPx)
    private val cornerResp = FloatArray(totalPx)

    private val blockScore = FloatArray(totalBlocks)
    private val blockEdge = FloatArray(totalBlocks)
    private val blockGx = FloatArray(totalBlocks)
    private val blockGy = FloatArray(totalBlocks)
    private val blockCorner = FloatArray(totalBlocks)
    private val blockOrtho = FloatArray(totalBlocks)
    private val activeMask = BooleanArray(totalBlocks)
    private val visited = BooleanArray(totalBlocks)
    private val bfsQueue = IntArray(totalBlocks)

    // Appearance template (12x12 zero-mean unit-variance luminance patch)
    private val tplSide = 12
    private val tplLen = tplSide * tplSide
    private val activeTemplate = FloatArray(tplLen)
    private val frozenTemplate = FloatArray(tplLen)
    private val probeTemplate = FloatArray(tplLen)
    private var hasTemplate = false
    private var hasFrozenTemplate = false

    // Orientation histogram across [0, 90) degrees folded mod 90° for cube-grid symmetry
    private val histBins = 18
    private val orientHist = FloatArray(histBins)

    // Candidate proposal storage
    private data class Candidate(
        val left: Float,
        val top: Float,
        val right: Float,
        val bottom: Float,
        val score: Float,
        val cellHits: Int,
        val aspect: Float,
    ) {
        val cx: Float get() = (left + right) * 0.5f
        val cy: Float get() = (top + bottom) * 0.5f
        val w: Float get() = (right - left).coerceAtLeast(0.01f)
        val h: Float get() = (bottom - top).coerceAtLeast(0.01f)
    }

    // Persistent track state
    private var hasPrevFrame = false
    private var nextObjectId = 1
    private var currentObjectId = 0
    private var state = PhysicalTrackingState.SEARCHING
    private var acquireStreak = 0
    private var framesTracked = 0
    private var occlusionFrames = 0
    private var reacquireBannerFrames = 0

    private var trackLeft = 0.25f
    private var trackTop = 0.22f
    private var trackRight = 0.75f
    private var trackBottom = 0.78f
    private var prevCenterX = 0.5f
    private var prevCenterY = 0.5f
    private var velX = 0f
    private var velY = 0f
    private var trackAngleDeg = 0f
    private var prevAngleDeg = 0f
    private var angularVelDegPerSec = 0f
    private var prevAspectRatio = 1f
    private var trackConfidence = 0f
    private var lastGoodGeometry = 0f
    private var lastGoodEdgeMean = 0f
    private var lastTimestampMs = -1L

    fun reset() {
        hasPrevFrame = false
        currentObjectId = 0
        state = PhysicalTrackingState.SEARCHING
        acquireStreak = 0
        framesTracked = 0
        occlusionFrames = 0
        reacquireBannerFrames = 0
        hasTemplate = false
        hasFrozenTemplate = false
        velX = 0f
        velY = 0f
        trackAngleDeg = 0f
        prevAngleDeg = 0f
        angularVelDegPerSec = 0f
        trackConfidence = 0f
        lastGoodGeometry = 0f
        lastGoodEdgeMean = 0f
        lastTimestampMs = -1L
    }

    /**
     * Tracks the physical Rubik's Cube on one downsampled luminance frame.
     *
     * @param luma Downsampled grayscale luminance buffer (`cols * rows`, values `0f..1f`).
     * @param logicalAspect Upright frame width / height (e.g. `16/9` or `4/3`).
     * @param timestampMs Monotonic timestamp in milliseconds.
     * @param optionalChromaHint Optional `blockCols * blockRows` weak chromaticity hint (`0f..1f`).
     *                           Never required — tracker remains fully functional if `null` or all zeros.
     * @param optionalOcclusionHint Optional weak foreground occlusion prior (`0f..1f`).
     */
    fun update(
        luma: FloatArray,
        logicalAspect: Float = 16f / 9f,
        timestampMs: Long = 0L,
        optionalChromaHint: FloatArray? = null,
        optionalOcclusionHint: Float = 0f,
    ): PhysicalTrackSnapshot {
        val startNs = System.nanoTime()
        if (luma.size < totalPx) {
            return PhysicalTrackSnapshot(
                trackingState = PhysicalTrackingState.LOST,
                motionKind = PhysicalMotionKind.STATIONARY,
                frameAspect = logicalAspect,
                timestampMs = timestampMs,
            )
        }

        val dtSec = if (lastTimestampMs >= 0L && timestampMs > lastTimestampMs) {
            ((timestampMs - lastTimestampMs) / 1_000f).coerceIn(0.016f, 0.25f)
        } else {
            0.05f
        }
        lastTimestampMs = timestampMs

        // 1) Compute Sobel gradients & structure-tensor corner response across entire luminance plane.
        computeGradientsAndCorners(luma)

        // 2) Estimate global camera translation / shake from background corner patches (excluding cube).
        val camShift = if (hasPrevFrame) estimateGlobalCameraShift(luma) else Triple(0f, 0f, 0f)
        val camShiftX = camShift.first
        val camShiftY = camShift.second
        val camShakeScore = camShift.third

        // 3) Aggregate pure geometric cube-grid structure scores into blockCols x blockRows map.
        val candidates = detectGeometricCandidates(logicalAspect, optionalChromaHint)

        // 4) Run persistent track state machine (acquire -> track -> occlude/coast -> reacquire -> lost).
        var nccScore = 0f
        var geomScore = 0f
        var internalFlow = 0f
        var borderEnergy = 0f
        var curlSign = 0f
        var occlusionRatio = optionalOcclusionHint.coerceIn(0f, 1f)
        var motionKind = PhysicalMotionKind.STATIONARY

        val isLocked = state == PhysicalTrackingState.TRACKING ||
            state == PhysicalTrackingState.REACQUIRED ||
            state == PhysicalTrackingState.PREDICTED_OCCLUDED ||
            state == PhysicalTrackingState.UNCERTAIN

        if (!isLocked) {
            // Pick best structural candidate to acquire a new object identity.
            val best = candidates.firstOrNull()
            if (best != null && best.score >= minAcquireGeometryScore) {
                geomScore = best.score
                if (state == PhysicalTrackingState.ACQUIRING) {
                    val prevCx = (trackLeft + trackRight) * 0.5f
                    val prevCy = (trackTop + trackBottom) * 0.5f
                    val dist = hypot(best.cx - prevCx, best.cy - prevCy)
                    if (dist < 0.22f) {
                        acquireStreak++
                    } else {
                        acquireStreak = 1
                    }
                } else {
                    acquireStreak = 1
                }
                trackLeft = best.left
                trackTop = best.top
                trackRight = best.right
                trackBottom = best.bottom
                prevCenterX = best.cx
                prevCenterY = best.cy
                velX = 0f
                velY = 0f
                trackAngleDeg = estimateOrientationDeg(trackLeft, trackTop, trackRight, trackBottom)
                prevAngleDeg = trackAngleDeg
                prevAspectRatio = (best.w * logicalAspect) / best.h
                lastGoodGeometry = best.score
                lastGoodEdgeMean = measureRegionEdgeMean(trackLeft, trackTop, trackRight, trackBottom)
                extractNormalizedTemplate(luma, trackLeft, trackTop, trackRight, trackBottom, activeTemplate)
                System.arraycopy(activeTemplate, 0, frozenTemplate, 0, tplLen)
                hasTemplate = true
                hasFrozenTemplate = true
                nccScore = 1f

                if (acquireStreak >= 2 || best.score >= 0.68f) {
                    currentObjectId = nextObjectId++
                    state = PhysicalTrackingState.TRACKING
                    framesTracked = 1
                    occlusionFrames = 0
                    trackConfidence = best.score.coerceIn(0.45f, 0.96f)
                } else {
                    state = PhysicalTrackingState.ACQUIRING
                    trackConfidence = (best.score * 0.7f).coerceIn(0.20f, 0.65f)
                }
            } else {
                acquireStreak = 0
                state = if (state == PhysicalTrackingState.LOST || currentObjectId > 0) {
                    PhysicalTrackingState.LOST
                } else {
                    PhysicalTrackingState.SEARCHING
                }
                trackConfidence *= 0.6f
            }
        } else {
            // Predict position using damped constant velocity + camera motion compensation.
            val predCx = ((trackLeft + trackRight) * 0.5f + velX * dtSec + camShiftX).coerceIn(0.08f, 0.92f)
            val predCy = ((trackTop + trackBottom) * 0.5f + velY * dtSec + camShiftY).coerceIn(0.08f, 0.92f)
            val halfW = ((trackRight - trackLeft) * 0.5f).coerceIn(0.08f, 0.44f)
            val halfH = ((trackBottom - trackTop) * 0.5f).coerceIn(0.10f, 0.44f)

            // Search NCC appearance match against frozenTemplate when recovering, else activeTemplate.
            val refTpl = if (state == PhysicalTrackingState.PREDICTED_OCCLUDED && hasFrozenTemplate) {
                frozenTemplate
            } else {
                activeTemplate
            }
            val searchRadius = if (state == PhysicalTrackingState.PREDICTED_OCCLUDED) 0.28f else 0.14f
            val nccMatch = if (hasTemplate) {
                searchTemplateNcc(luma, refTpl, predCx, predCy, halfW, halfH, searchRadius)
            } else {
                Triple(predCx, predCy, 0f)
            }
            val nccCx = nccMatch.first
            val nccCy = nccMatch.second
            nccScore = nccMatch.third

            // Match structural candidates strictly against predicted location + appearance to reject distractors.
            val matchedCandidate = matchBestCandidateForTrack(
                candidates = candidates,
                luma = luma,
                refTpl = refTpl,
                predCx = predCx,
                predCy = predCy,
                curW = halfW * 2f,
                curH = halfH * 2f,
                maxDist = if (state == PhysicalTrackingState.PREDICTED_OCCLUDED) 0.42f else 0.24f,
            )

            geomScore = matchedCandidate?.first?.score ?: 0f
            val candNcc = matchedCandidate?.second ?: nccScore
            if (candNcc > nccScore) nccScore = candNcc

            val currentEdgeMean = measureRegionEdgeMean(
                (predCx - halfW).coerceIn(0.01f, 0.99f),
                (predCy - halfH).coerceIn(0.01f, 0.99f),
                (predCx + halfW).coerceIn(0.01f, 0.99f),
                (predCy + halfH).coerceIn(0.01f, 0.99f),
            )
            val edgeDropRatio = if (lastGoodEdgeMean > 0.02f) {
                (1f - currentEdgeMean / lastGoodEdgeMean).coerceIn(0f, 1f)
            } else {
                0f
            }

            val candObj = matchedCandidate?.first
            val strongTemplateTrack = nccScore >= 0.48f && edgeDropRatio < 0.60f
            val strongGeomTrack = candObj != null && geomScore >= 0.34f && (nccScore >= 0.20f || edgeDropRatio < 0.55f)
            val canReacquire = state == PhysicalTrackingState.PREDICTED_OCCLUDED &&
                candObj != null && geomScore >= 0.36f && candNcc >= reacquireNccThreshold

            val visibleAndMatched = if (state == PhysicalTrackingState.PREDICTED_OCCLUDED) {
                canReacquire || (nccScore >= 0.56f && edgeDropRatio < 0.48f)
            } else {
                strongTemplateTrack || strongGeomTrack
            }

            if (visibleAndMatched && edgeDropRatio < 0.72f) {
                val wasOccluded = state == PhysicalTrackingState.PREDICTED_OCCLUDED
                occlusionFrames = 0

                val targetL: Float
                val targetT: Float
                val targetR: Float
                val targetB: Float
                val candArea = candObj?.let { it.w * it.h } ?: 0f
                val prevArea = (halfW * 2f) * (halfH * 2f)
                val bloatedByHand = candObj != null && prevArea > 0.01f && candArea > prevArea * 1.24f && nccScore >= 0.72f
                if (candObj != null && geomScore >= 0.36f && !bloatedByHand) {
                    // Blend geometric detector box + NCC peak so size and center track smoothly.
                    val fusedCx = if (nccScore >= 0.55f) candObj.cx * 0.6f + nccCx * 0.4f else candObj.cx
                    val fusedCy = if (nccScore >= 0.55f) candObj.cy * 0.6f + nccCy * 0.4f else candObj.cy
                    targetL = (fusedCx - candObj.w * 0.5f).coerceIn(0.01f, 0.96f)
                    targetT = (fusedCy - candObj.h * 0.5f).coerceIn(0.01f, 0.96f)
                    targetR = (targetL + candObj.w).coerceIn(targetL + 0.08f, 0.99f)
                    targetB = (targetT + candObj.h).coerceIn(targetT + 0.10f, 0.99f)
                } else {
                    // Pure appearance/template tracking (resists hand-border bloat & unreadable colors!).
                    targetL = (nccCx - halfW).coerceIn(0.01f, 0.96f)
                    targetT = (nccCy - halfH).coerceIn(0.01f, 0.96f)
                    targetR = (targetL + halfW * 2f).coerceIn(targetL + 0.08f, 0.99f)
                    targetB = (targetT + halfH * 2f).coerceIn(targetT + 0.10f, 0.99f)
                }

                val alpha = if (wasOccluded) 0.75f else 0.46f
                trackLeft += (targetL - trackLeft) * alpha
                trackTop += (targetT - trackTop) * alpha
                trackRight += (targetR - trackRight) * alpha
                trackBottom += (targetB - trackBottom) * alpha

                val newCx = (trackLeft + trackRight) * 0.5f
                val newCy = (trackTop + trackBottom) * 0.5f
                val instVx = (newCx - prevCenterX) / dtSec
                val instVy = (newCy - prevCenterY) / dtSec
                velX = velX * 0.45f + instVx * 0.55f
                velY = velY * 0.45f + instVy * 0.55f
                prevCenterX = newCx
                prevCenterY = newCy

                // Estimate continuous in-plane orientation from folded Sobel edge histogram.
                val measuredAngle = estimateOrientationDeg(trackLeft, trackTop, trackRight, trackBottom)
                val angleDelta = wrapHalfAngleDelta(trackAngleDeg, measuredAngle)
                trackAngleDeg = wrapQuarterAngle(trackAngleDeg + angleDelta * 0.48f)
                val instAngVel = wrapHalfAngleDelta(prevAngleDeg, trackAngleDeg) / dtSec
                angularVelDegPerSec = angularVelDegPerSec * 0.45f + instAngVel * 0.55f
                prevAngleDeg = trackAngleDeg

                // Measure differential internal flow vs outer border hand energy (after shift compensation).
                val flowStats = measureInternalVsBorderFlow(luma, trackLeft, trackTop, trackRight, trackBottom)
                internalFlow = flowStats.first
                borderEnergy = flowStats.second
                curlSign = flowStats.third

                val curAspect = (((trackRight - trackLeft) * logicalAspect) / (trackBottom - trackTop).coerceAtLeast(0.05f))
                val aspectDelta = abs(curAspect - prevAspectRatio)
                prevAspectRatio = prevAspectRatio * 0.65f + curAspect * 0.35f

                // Slowly update appearance template when match is clean and unoccluded.
                occlusionRatio = max(occlusionRatio, (edgeDropRatio * 0.65f).coerceIn(0f, 1f))
                if (nccScore >= 0.58f && occlusionRatio < 0.25f) {
                    extractNormalizedTemplate(luma, trackLeft, trackTop, trackRight, trackBottom, probeTemplate)
                    for (i in 0 until tplLen) {
                        activeTemplate[i] = activeTemplate[i] * 0.85f + probeTemplate[i] * 0.15f
                    }
                    renormalize(activeTemplate)
                    // Keep frozen pre-occlusion reference fresh only during rock-solid steady frames.
                    if (internalFlow < 0.08f && camShakeScore < 0.25f) {
                        System.arraycopy(activeTemplate, 0, frozenTemplate, 0, tplLen)
                        hasFrozenTemplate = true
                    }
                    lastGoodEdgeMean = lastGoodEdgeMean * 0.7f + currentEdgeMean * 0.3f
                    lastGoodGeometry = max(lastGoodGeometry * 0.8f, geomScore)
                }

                // Confidence blends structural geometry + frame-to-frame appearance NCC.
                val rawConf = (geomScore.coerceAtLeast(lastGoodGeometry * 0.65f) * 0.46f + nccScore.coerceIn(0f, 1f) * 0.54f)
                    .coerceIn(0.25f, 0.99f)
                trackConfidence = trackConfidence * 0.45f + rawConf * 0.55f
                framesTracked++

                if (wasOccluded) {
                    state = PhysicalTrackingState.REACQUIRED
                    reacquireBannerFrames = 6
                } else if (reacquireBannerFrames > 0) {
                    reacquireBannerFrames--
                    state = PhysicalTrackingState.REACQUIRED
                } else {
                    state = if (trackConfidence >= 0.36f) PhysicalTrackingState.TRACKING else PhysicalTrackingState.UNCERTAIN
                }

                // Classify physical movement strictly from Layer A geometry & motion!
                val relSpeed = hypot(velX - camShiftX / dtSec, velY - camShiftY / dtSec)
                motionKind = classifyPhysicalMotion(
                    relSpeed = relSpeed,
                    angVelDegPerSec = angularVelDegPerSec,
                    aspectDelta = aspectDelta,
                    internalFlow = internalFlow,
                    borderEnergy = borderEnergy,
                    curlSign = curlSign,
                    camShakeScore = camShakeScore,
                    nccScore = nccScore,
                )
            } else {
                // Occluded / temporarily unreadable — preserve objectId, frozen template & coast with damped velocity!
                occlusionFrames++
                occlusionRatio = max(occlusionRatio, max(edgeDropRatio, 0.55f)).coerceIn(0f, 1f)
                velX *= 0.75f
                velY *= 0.75f
                angularVelDegPerSec *= 0.6f
                trackLeft = (trackLeft + velX * dtSec * 0.4f).coerceIn(0.01f, 0.88f)
                trackTop = (trackTop + velY * dtSec * 0.4f).coerceIn(0.01f, 0.86f)
                trackRight = (trackLeft + halfW * 2f).coerceIn(0.10f, 0.99f)
                trackBottom = (trackTop + halfH * 2f).coerceIn(0.12f, 0.99f)
                trackConfidence *= 0.86f

                if (occlusionFrames <= maxOcclusionHoldFrames) {
                    state = PhysicalTrackingState.PREDICTED_OCCLUDED
                    motionKind = PhysicalMotionKind.TEMPORARILY_OCCLUDED
                } else {
                    state = PhysicalTrackingState.LOST
                    motionKind = PhysicalMotionKind.STATIONARY
                    currentObjectId = 0
                    hasTemplate = false
                    hasFrozenTemplate = false
                    trackConfidence = 0f
                }
            }
        }

        // 5) Save current luminance for next frame's optical-flow / differential comparison.
        System.arraycopy(luma, 0, prevLuma, 0, totalPx)
        hasPrevFrame = true

        val isBoxActive = state == PhysicalTrackingState.TRACKING ||
            state == PhysicalTrackingState.REACQUIRED ||
            state == PhysicalTrackingState.PREDICTED_OCCLUDED ||
            state == PhysicalTrackingState.UNCERTAIN

        val cx = (trackLeft + trackRight) * 0.5f
        val cy = (trackTop + trackBottom) * 0.5f
        val span = max((trackRight - trackLeft) * logicalAspect, trackBottom - trackTop).coerceIn(0f, 1f)
        val quad = if (isBoxActive) {
            buildOrientedQuad(cx, cy, trackRight - trackLeft, trackBottom - trackTop, trackAngleDeg, logicalAspect)
        } else {
            emptyList()
        }

        val elapsedMs = (System.nanoTime() - startNs) / 1_000_000f
        return PhysicalTrackSnapshot(
            objectId = if (isBoxActive) currentObjectId else 0,
            trackingState = state,
            motionKind = motionKind,
            bounds = DetectedCubeRegion(
                left = trackLeft,
                top = trackTop,
                right = trackRight,
                bottom = trackBottom,
                detectionScore = trackConfidence.coerceIn(0f, 1f),
                isDetected = isBoxActive,
                cellHits = if (isBoxActive) 9 else 0,
            ),
            quadCorners = quad,
            centerX = cx,
            centerY = cy,
            spanFraction = if (isBoxActive) span else 0f,
            velocityX = velX,
            velocityY = velY,
            speed = hypot(velX, velY),
            orientationDeg = trackAngleDeg,
            angularVelocityDegPerSec = angularVelDegPerSec,
            trackingConfidence = trackConfidence.coerceIn(0f, 1f),
            geometryScore = geomScore.coerceIn(0f, 1f),
            templateNccScore = nccScore.coerceIn(-1f, 1f),
            internalFlowEnergy = internalFlow,
            borderHandEnergy = borderEnergy,
            globalCameraShiftX = camShiftX,
            globalCameraShiftY = camShiftY,
            cameraShakeScore = camShakeScore,
            occlusionRatio = occlusionRatio,
            colorsReadable = false, // Updated strictly by Layer B handshake without blocking Layer A
            candidateCount = candidates.size,
            framesTracked = framesTracked,
            processingMs = elapsedMs,
            frameAspect = logicalAspect,
            timestampMs = timestampMs,
        )
    }

    private fun computeGradientsAndCorners(luma: FloatArray) {
        for (y in 0 until rows) {
            val rowOff = y * cols
            for (x in 0 until cols) {
                val idx = rowOff + x
                if (x == 0 || x == cols - 1 || y == 0 || y == rows - 1) {
                    gx[idx] = 0f
                    gy[idx] = 0f
                    gradMag[idx] = 0f
                    cornerResp[idx] = 0f
                    continue
                }
                val tl = luma[idx - cols - 1]
                val tc = luma[idx - cols]
                val tr = luma[idx - cols + 1]
                val ml = luma[idx - 1]
                val mr = luma[idx + 1]
                val bl = luma[idx + cols - 1]
                val bc = luma[idx + cols]
                val br = luma[idx + cols + 1]

                val dx = (tr + 2f * mr + br) - (tl + 2f * ml + bl)
                val dy = (bl + 2f * bc + br) - (tl + 2f * tc + tr)
                gx[idx] = dx
                gy[idx] = dy
                gradMag[idx] = sqrt(dx * dx + dy * dy)
            }
        }
        // Lightweight 3x3 Harris-style corner energy (strong on Rubik's cube 3x3 sticker intersections).
        for (y in 1 until rows - 1) {
            val rowOff = y * cols
            for (x in 1 until cols - 1) {
                var ixx = 0f
                var iyy = 0f
                var ixy = 0f
                for (wy in -1..1) {
                    val wOff = (y + wy) * cols
                    for (wx in -1..1) {
                        val j = wOff + (x + wx)
                        val vx = gx[j]
                        val vy = gy[j]
                        ixx += vx * vx
                        iyy += vy * vy
                        ixy += vx * vy
                    }
                }
                val det = ixx * iyy - ixy * ixy
                val trace = ixx + iyy
                val r = det - 0.04f * trace * trace
                cornerResp[rowOff + x] = if (r > 0f) sqrt(r) else 0f
            }
        }
    }

    /**
     * Block-matching shift consensus on the 4 corner regions of the frame (avoiding the active cube)
     * to distinguish true cube translation from camera panning / handheld shake.
     */
    private fun estimateGlobalCameraShift(luma: FloatArray): Triple<Float, Float, Float> {
        val patchW = 8
        val patchH = 6
        val origins = arrayOf(
            2 to 2,
            cols - patchW - 2 to 2,
            2 to rows - patchH - 2,
            cols - patchW - 2 to rows - patchH - 2,
        )
        var sumDx = 0f
        var sumDy = 0f
        var used = 0
        var residualEnergy = 0f

        for ((ox, oy) in origins) {
            val ncx = (ox + patchW * 0.5f) / cols
            val ncy = (oy + patchH * 0.5f) / rows
            // Skip corners overlapping the tracked cube so cube motion never contaminates camera estimate.
            if (ncx in trackLeft..trackRight && ncy in trackTop..trackBottom) continue

            var bestDx = 0
            var bestDy = 0
            var bestSad = Float.MAX_VALUE
            var zeroSad = 0f
            for (dy in -2..2) {
                for (dx in -2..2) {
                    var sad = 0f
                    for (py in 0 until patchH) {
                        val y1 = oy + py
                        val y0 = (y1 - dy).coerceIn(0, rows - 1)
                        for (px in 0 until patchW) {
                            val x1 = ox + px
                            val x0 = (x1 - dx).coerceIn(0, cols - 1)
                            sad += abs(luma[y1 * cols + x1] - prevLuma[y0 * cols + x0])
                        }
                    }
                    if (dx == 0 && dy == 0) zeroSad = sad
                    if (sad < bestSad) {
                        bestSad = sad
                        bestDx = dx
                        bestDy = dy
                    }
                }
            }
            val avgZeroDiff = zeroSad / (patchW * patchH)
            residualEnergy += avgZeroDiff
            // Only trust displacement when patch actually shifted meaningfully vs zero offset.
            if (avgZeroDiff > 0.025f && bestSad < zeroSad * 0.85f) {
                sumDx += bestDx.toFloat() / cols
                sumDy += bestDy.toFloat() / rows
            }
            used++
        }
        if (used == 0) return Triple(0f, 0f, 0f)
        val dxNorm = sumDx / used
        val dyNorm = sumDy / used
        val meanBgDiff = residualEnergy / used
        val shiftMag = hypot(dxNorm, dyNorm)
        val shake = ((shiftMag * 8f) + (meanBgDiff * 3.5f - 0.14f).coerceAtLeast(0f)).coerceIn(0f, 1f)
        return Triple(dxNorm, dyNorm, shake)
    }

    private fun detectGeometricCandidates(
        logicalAspect: Float,
        optionalChromaHint: FloatArray?,
    ): List<Candidate> {
        for (by in 0 until blockRows) {
            for (bx in 0 until blockCols) {
                val bIdx = by * blockCols + bx
                var sumEdge = 0f
                var sumGx = 0f
                var sumGy = 0f
                var sumCorner = 0f
                val x0 = bx * bw
                val y0 = by * bh
                val count = bw * bh
                for (y in y0 until y0 + bh) {
                    val off = y * cols
                    for (x in x0 until x0 + bw) {
                        val idx = off + x
                        sumEdge += gradMag[idx]
                        sumGx += abs(gx[idx])
                        sumGy += abs(gy[idx])
                        sumCorner += cornerResp[idx]
                    }
                }
                val meanEdge = sumEdge / count
                val meanCorner = sumCorner / count
                val gMax = max(sumGx, sumGy)
                val ortho = if (gMax > 0.05f) (min(sumGx, sumGy) / gMax).coerceIn(0f, 1f) else 0f
                val chroma = if (optionalChromaHint != null && bIdx < optionalChromaHint.size) {
                    optionalChromaHint[bIdx].coerceIn(0f, 1f)
                } else {
                    0f
                }

                val edgeTerm = (meanEdge / 0.55f).coerceIn(0f, 1f)
                val cornerTerm = (meanCorner / 0.42f).coerceIn(0f, 1f)
                val structural = (edgeTerm * 0.44f + cornerTerm * 0.36f + ortho * 0.20f)
                val totalScore = (structural + chroma * 0.14f).coerceIn(0f, 1f)

                blockEdge[bIdx] = meanEdge
                blockGx[bIdx] = sumGx / count
                blockGy[bIdx] = sumGy / count
                blockCorner[bIdx] = meanCorner
                blockOrtho[bIdx] = ortho
                blockScore[bIdx] = totalScore
                // Do not drop single-axis bezel blocks (cube edges may fall on block borders);
                // enforce orthogonality across the full connected component below.
                activeMask[bIdx] = totalScore >= 0.28f && edgeTerm >= 0.20f
                visited[bIdx] = false
            }
        }

        val results = ArrayList<Candidate>(8)
        for (start in 0 until totalBlocks) {
            if (!activeMask[start] || visited[start]) continue
            var head = 0
            var tail = 0
            bfsQueue[tail++] = start
            visited[start] = true

            var minX = start % blockCols
            var maxX = minX
            var minY = start / blockCols
            var maxY = minY
            var count = 0
            var weight = 0f
            var cornerSum = 0f
            var clusterGx = 0f
            var clusterGy = 0f

            while (head < tail) {
                val cur = bfsQueue[head++]
                val cx = cur % blockCols
                val cy = cur / blockCols
                count++
                weight += blockScore[cur]
                cornerSum += blockCorner[cur]
                clusterGx += blockGx[cur]
                clusterGy += blockGy[cur]
                if (cx < minX) minX = cx
                if (cx > maxX) maxX = cx
                if (cy < minY) minY = cy
                if (cy > maxY) maxY = cy

                for (dy in -1..1) {
                    val ny = cy + dy
                    if (ny !in 0 until blockRows) continue
                    for (dx in -1..1) {
                        if (dx == 0 && dy == 0) continue
                        val nx = cx + dx
                        if (nx !in 0 until blockCols) continue
                        val nIdx = ny * blockCols + nx
                        if (activeMask[nIdx] && !visited[nIdx]) {
                            visited[nIdx] = true
                            bfsQueue[tail++] = nIdx
                        }
                    }
                }
            }

            if (count < 4) continue
            val gClusterMax = max(clusterGx, clusterGy)
            val clusterOrtho = if (gClusterMax > 0.05f) (min(clusterGx, clusterGy) / gClusterMax).coerceIn(0f, 1f) else 0f
            // Reject single-axis lines (shelves, doorframes, window edges) while accepting cubes anywhere in frame.
            if (clusterOrtho < 0.30f) continue

            val wBlocks = maxX - minX + 1
            val hBlocks = maxY - minY + 1
            val normW = wBlocks.toFloat() / blockCols
            val normH = hBlocks.toFloat() / blockRows
            // Ignore huge room/wall/background blobs.
            if (normW > 0.85f && normH > 0.85f) continue

            val physW = normW * logicalAspect
            val physH = normH
            val boxAspect = if (physH > 0f) physW / physH else 1f
            // Cube silhouette stays roughly compact/square even at steep 3/4 tilt.
            val aspectWeight = when {
                boxAspect in 0.58f..1.72f -> 1.0f
                boxAspect in 0.38f..2.35f -> 0.72f
                else -> 0.32f
            }
            val fillDensity = count.toFloat() / (wBlocks * hBlocks).toFloat()
            val meanCorner = (cornerSum / count / 0.40f).coerceIn(0f, 1f)
            val meanWeight = (weight / count).coerceIn(0f, 1f)

            val score = (meanWeight * 0.45f + meanCorner * 0.25f + clusterOrtho * 0.30f) *
                aspectWeight * (0.58f + 0.42f * fillDensity)

            if (score >= 0.28f) {
                results.add(
                    Candidate(
                        left = (minX.toFloat() / blockCols).coerceIn(0.01f, 0.96f),
                        top = (minY.toFloat() / blockRows).coerceIn(0.01f, 0.96f),
                        right = ((maxX + 1).toFloat() / blockCols).coerceIn(0.04f, 0.99f),
                        bottom = ((maxY + 1).toFloat() / blockRows).coerceIn(0.04f, 0.99f),
                        score = score.coerceIn(0f, 1f),
                        cellHits = count,
                        aspect = boxAspect,
                    ),
                )
            }
        }
        return results.sortedByDescending { it.score }
    }

    private fun matchBestCandidateForTrack(
        candidates: List<Candidate>,
        luma: FloatArray,
        refTpl: FloatArray,
        predCx: Float,
        predCy: Float,
        curW: Float,
        curH: Float,
        maxDist: Float,
    ): Pair<Candidate, Float>? {
        var bestCand: Candidate? = null
        var bestNcc = -1f
        var bestMatchScore = 0f

        for (c in candidates) {
            val dist = hypot(c.cx - predCx, c.cy - predCy)
            if (dist > maxDist) continue
            extractNormalizedTemplate(luma, c.left, c.top, c.right, c.bottom, probeTemplate)
            val ncc = dot(refTpl, probeTemplate)
            val scaleRatio = min(c.w / curW, curW / c.w).coerceIn(0f, 1f)
            val proxWeight = (1f - dist / maxDist).coerceIn(0f, 1f)
            val match = c.score * 0.35f + ncc.coerceAtLeast(0f) * 0.40f + proxWeight * 0.15f + scaleRatio * 0.10f
            if (match > bestMatchScore) {
                bestMatchScore = match
                bestCand = c
                bestNcc = ncc
            }
        }
        return bestCand?.let { it to bestNcc }
    }

    private fun searchTemplateNcc(
        luma: FloatArray,
        refTpl: FloatArray,
        predCx: Float,
        predCy: Float,
        halfW: Float,
        halfH: Float,
        searchRadius: Float,
    ): Triple<Float, Float, Float> {
        var bestCx = predCx
        var bestCy = predCy
        var bestNcc = -1f
        val step = searchRadius / 3f

        // Coarse pass (7x7 grid around prediction)
        for (oy in -3..3) {
            val cy = (predCy + oy * step).coerceIn(halfH, 1f - halfH)
            for (ox in -3..3) {
                val cx = (predCx + ox * step).coerceIn(halfW, 1f - halfW)
                extractNormalizedTemplate(luma, cx - halfW, cy - halfH, cx + halfW, cy + halfH, probeTemplate)
                val ncc = dot(refTpl, probeTemplate)
                if (ncc > bestNcc) {
                    bestNcc = ncc
                    bestCx = cx
                    bestCy = cy
                }
            }
        }
        // Fine refinement pass around coarse peak
        val fineStep = step * 0.35f
        val baseCx = bestCx
        val baseCy = bestCy
        for (oy in -1..1) {
            val cy = (baseCy + oy * fineStep).coerceIn(halfH, 1f - halfH)
            for (ox in -1..1) {
                if (ox == 0 && oy == 0) continue
                val cx = (baseCx + ox * fineStep).coerceIn(halfW, 1f - halfW)
                extractNormalizedTemplate(luma, cx - halfW, cy - halfH, cx + halfW, cy + halfH, probeTemplate)
                val ncc = dot(refTpl, probeTemplate)
                if (ncc > bestNcc) {
                    bestNcc = ncc
                    bestCx = cx
                    bestCy = cy
                }
            }
        }
        return Triple(bestCx, bestCy, bestNcc)
    }

    private fun extractNormalizedTemplate(
        luma: FloatArray,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        out: FloatArray,
    ) {
        val w = (right - left).coerceAtLeast(0.02f)
        val h = (bottom - top).coerceAtLeast(0.02f)
        var mean = 0f
        for (ty in 0 until tplSide) {
            val ny = top + (ty + 0.5f) / tplSide * h
            val py = (ny * (rows - 1)).toInt().coerceIn(0, rows - 1)
            for (tx in 0 until tplSide) {
                val nx = left + (tx + 0.5f) / tplSide * w
                val px = (nx * (cols - 1)).toInt().coerceIn(0, cols - 1)
                val v = luma[py * cols + px]
                out[ty * tplSide + tx] = v
                mean += v
            }
        }
        mean /= tplLen
        var normSq = 0f
        for (i in 0 until tplLen) {
            val d = out[i] - mean
            out[i] = d
            normSq += d * d
        }
        val invNorm = if (normSq > 1e-5f) 1f / sqrt(normSq) else 0f
        for (i in 0 until tplLen) out[i] *= invNorm
    }

    private fun renormalize(tpl: FloatArray) {
        var mean = 0f
        for (v in tpl) mean += v
        mean /= tpl.size
        var normSq = 0f
        for (i in tpl.indices) {
            val d = tpl[i] - mean
            tpl[i] = d
            normSq += d * d
        }
        val invNorm = if (normSq > 1e-5f) 1f / sqrt(normSq) else 0f
        for (i in tpl.indices) tpl[i] *= invNorm
    }

    private fun dot(a: FloatArray, b: FloatArray): Float {
        var s = 0f
        for (i in a.indices) s += a[i] * b[i]
        return s.coerceIn(-1f, 1f)
    }

    private fun measureRegionEdgeMean(left: Float, top: Float, right: Float, bottom: Float): Float {
        val x0 = (left * (cols - 1)).toInt().coerceIn(0, cols - 1)
        val x1 = (right * (cols - 1)).toInt().coerceIn(x0, cols - 1)
        val y0 = (top * (rows - 1)).toInt().coerceIn(0, rows - 1)
        val y1 = (bottom * (rows - 1)).toInt().coerceIn(y0, rows - 1)
        var sum = 0f
        var cnt = 0
        for (y in y0..y1) {
            val off = y * cols
            for (x in x0..x1) {
                sum += gradMag[off + x]
                cnt++
            }
        }
        return if (cnt > 0) sum / cnt else 0f
    }

    /**
     * Estimates cube in-plane orientation in `[-45°, +45°]` from the folded 0°..90° Sobel
     * gradient histogram inside the tracked cube box (immune to sticker color).
     */
    private fun estimateOrientationDeg(left: Float, top: Float, right: Float, bottom: Float): Float {
        orientHist.fill(0f)
        val x0 = (left * (cols - 1)).toInt().coerceIn(1, cols - 2)
        val x1 = (right * (cols - 1)).toInt().coerceIn(x0, cols - 2)
        val y0 = (top * (rows - 1)).toInt().coerceIn(1, rows - 2)
        val y1 = (bottom * (rows - 1)).toInt().coerceIn(y0, rows - 2)
        val binWidth = 90f / histBins

        for (y in y0..y1) {
            val off = y * cols
            for (x in x0..x1) {
                val idx = off + x
                val mag = gradMag[idx]
                if (mag < 0.14f) continue
                var deg = Math.toDegrees(atan2(gy[idx].toDouble(), gx[idx].toDouble())).toFloat()
                deg = ((deg % 90f) + 90f) % 90f
                val bin = (deg / binWidth).toInt().coerceIn(0, histBins - 1)
                orientHist[bin] += mag
            }
        }
        var bestBin = 0
        var bestVal = 0f
        for (i in 0 until histBins) {
            if (orientHist[i] > bestVal) {
                bestVal = orientHist[i]
                bestBin = i
            }
        }
        if (bestVal <= 0f) return trackAngleDeg
        // Circular parabolic interpolation for smooth sub-bin angle tracking.
        val prevVal = orientHist[(bestBin - 1 + histBins) % histBins]
        val nextVal = orientHist[(bestBin + 1) % histBins]
        val denom = prevVal - 2f * bestVal + nextVal
        val delta = if (abs(denom) > 1e-4f) (0.5f * (prevVal - nextVal) / denom).coerceIn(-0.5f, 0.5f) else 0f
        val peakDeg = (bestBin + delta) * binWidth
        return wrapQuarterAngle(peakDeg)
    }

    /**
     * Separates internal differential luminance flow (face turns!) from motion in the
     * outer border ring just around the cube (hand-only movement / background clutter!).
     */
    private fun measureInternalVsBorderFlow(
        luma: FloatArray,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
    ): Triple<Float, Float, Float> {
        if (!hasPrevFrame) return Triple(0f, 0f, 0f)
        val x0 = (left * (cols - 1)).toInt().coerceIn(1, cols - 2)
        val x1 = (right * (cols - 1)).toInt().coerceIn(x0, cols - 2)
        val y0 = (top * (rows - 1)).toInt().coerceIn(1, rows - 2)
        val y1 = (bottom * (rows - 1)).toInt().coerceIn(y0, rows - 2)
        val cx = (x0 + x1) * 0.5f
        val cy = (y0 + y1) * 0.5f

        val boxW = x1 - x0
        val boxH = y1 - y0
        val insetX = (boxW * 0.16f).toInt().coerceIn(1, (boxW / 3).coerceAtLeast(1))
        val insetY = (boxH * 0.16f).toInt().coerceIn(1, (boxH / 3).coerceAtLeast(1))
        val ix0 = (x0 + insetX).coerceAtMost(x1)
        val ix1 = (x1 - insetX).coerceAtLeast(ix0)
        val iy0 = (y0 + insetY).coerceAtMost(y1)
        val iy1 = (y1 - insetY).coerceAtLeast(iy0)

        var innerSum = 0f
        var innerCnt = 0
        var curlSum = 0f

        for (y in iy0..iy1) {
            val off = y * cols
            for (x in ix0..ix1) {
                val idx = off + x
                val dt = luma[idx] - prevLuma[idx]
                innerSum += abs(dt)
                // Cross-product curl proxy from temporal derivative & spatial gradient
                val rx = x - cx
                val ry = y - cy
                curlSum += (rx * gy[idx] - ry * gx[idx]) * dt
                innerCnt++
            }
        }

        val padX = (boxW * 0.35f).toInt().coerceIn(2, 10)
        val padY = (boxH * 0.35f).toInt().coerceIn(2, 8)
        val ox0 = (x0 - padX).coerceAtLeast(0)
        val ox1 = (x1 + padX).coerceAtMost(cols - 1)
        val oy0 = (y0 - padY).coerceAtLeast(0)
        val oy1 = (y1 + padY).coerceAtMost(rows - 1)

        var borderSum = 0f
        var borderCnt = 0
        for (y in oy0..oy1) {
            val off = y * cols
            for (x in ox0..ox1) {
                if (x in ix0..ix1 && y in iy0..iy1) continue
                val idx = off + x
                borderSum += abs(luma[idx] - prevLuma[idx])
                borderCnt++
            }
        }

        val innerAvg = if (innerCnt > 0) innerSum / innerCnt else 0f
        val borderAvg = if (borderCnt > 0) borderSum / borderCnt else 0f
        return Triple(innerAvg, borderAvg, curlSum)
    }

    private fun classifyPhysicalMotion(
        relSpeed: Float,
        angVelDegPerSec: Float,
        aspectDelta: Float,
        internalFlow: Float,
        borderEnergy: Float,
        curlSign: Float,
        camShakeScore: Float,
        nccScore: Float,
    ): PhysicalMotionKind {
        return when {
            camShakeScore >= 0.42f -> PhysicalMotionKind.CAMERA_SHAKE
            relSpeed >= 0.28f && internalFlow < 0.14f -> PhysicalMotionKind.TRANSLATION
            abs(angVelDegPerSec) >= 28f -> PhysicalMotionKind.WHOLE_CUBE_ROTATION
            borderEnergy >= 0.085f && internalFlow < 0.075f && nccScore >= 0.60f ->
                PhysicalMotionKind.HAND_MOTION_NO_TURN
            internalFlow >= 0.19f && nccScore < 0.68f -> PhysicalMotionKind.FACE_TURN_HALF
            internalFlow >= 0.075f && internalFlow >= borderEnergy * 1.1f -> {
                if (curlSign >= 0f) PhysicalMotionKind.FACE_TURN_CLOCKWISE else PhysicalMotionKind.FACE_TURN_CCW
            }
            abs(angVelDegPerSec) in 12f..28f || aspectDelta >= 0.14f -> PhysicalMotionKind.TILTING
            relSpeed >= 0.14f -> PhysicalMotionKind.TRANSLATION
            else -> PhysicalMotionKind.STATIONARY
        }
    }

    private fun buildOrientedQuad(
        cx: Float,
        cy: Float,
        widthNorm: Float,
        heightNorm: Float,
        angleDeg: Float,
        logicalAspect: Float,
    ): List<Pair<Float, Float>> {
        val rad = Math.toRadians(angleDeg.toDouble())
        val ca = cos(rad).toFloat()
        val sa = sin(rad).toFloat()
        val hw = widthNorm * 0.5f * logicalAspect
        val hh = heightNorm * 0.5f
        val local = arrayOf(-hw to -hh, hw to -hh, hw to hh, -hw to hh)
        return local.map { (lx, ly) ->
            val rx = (lx * ca - ly * sa) / logicalAspect
            val ry = lx * sa + ly * ca
            (cx + rx).coerceIn(0f, 1f) to (cy + ry).coerceIn(0f, 1f)
        }
    }

    private fun wrapQuarterAngle(deg: Float): Float {
        var v = deg % 90f
        if (v > 45f) v -= 90f
        if (v < -45f) v += 90f
        return v
    }

    private fun wrapHalfAngleDelta(fromDeg: Float, toDeg: Float): Float {
        var d = (toDeg - fromDeg) % 90f
        if (d > 45f) d -= 90f
        if (d < -45f) d += 90f
        return d
    }
}
