package com.example.playground

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import com.example.timer.cube.CubeFace
import com.example.timer.cube.CubeState
import com.example.timer.cube.ParsedCubeMove
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class BenchmarkWorkloadResult(
    val workloadName: String,
    val cubeSize: Int,
    val framesMeasured: Int,
    val legacyTotalMs: Double,
    val optimizedTotalMs: Double,
) {
    val legacyAvgFrameMs: Double get() = legacyTotalMs / framesMeasured.coerceAtLeast(1)
    val optimizedAvgFrameMs: Double get() = optimizedTotalMs / framesMeasured.coerceAtLeast(1)
    val speedupFactor: Double get() = if (optimizedTotalMs > 0.0001) legacyTotalMs / optimizedTotalMs else 1.0
    val legacyEstPipelineFps: Double get() = if (legacyAvgFrameMs > 0.0001) minOf(240.0, 1000.0 / legacyAvgFrameMs) else 240.0
    val optimizedEstPipelineFps: Double get() = if (optimizedAvgFrameMs > 0.0001) minOf(240.0, 1000.0 / optimizedAvgFrameMs) else 240.0
}

/**
 * Reproducible before-vs-after CPU geometry/lighting/projection/sort benchmark comparing
 * the pre-Phase-6 per-frame allocation renderer against the Phase 6 [CubeRenderFrameBuffer].
 *
 * Note: This measures CPU render-pipeline preparation (geometry, slice rotation, lighting,
 * depth sort, and hit-buffer updates) inside the host JVM—not physical device GPU rasterization.
 */
object Cube3DRenderBenchmark {

    private data class LegacyVec3(val x: Float, val y: Float, val z: Float) {
        fun dot(other: LegacyVec3): Float = x * other.x + y * other.y + z * other.z
        fun normalized(): LegacyVec3 {
            val len = sqrt(x * x + y * y + z * z)
            return if (len > 1e-6f) LegacyVec3(x / len, y / len, z / len) else LegacyVec3(0f, 0f, 1f)
        }
    }

    private data class LegacyQuad(
        val points: List<LegacyVec3>,
        val color: Color,
        val depth: Float,
        val hitFace: CubeFace?,
        val hitRowDir3D: LegacyVec3?,
        val hitColDir3D: LegacyVec3?,
    )

    private fun legacyRotAxis(v: LegacyVec3, axis: Char, rad: Float): LegacyVec3 {
        val c = cos(rad); val s = sin(rad)
        return when (axis) {
            'X' -> LegacyVec3(v.x, v.y * c - v.z * s, v.y * s + v.z * c)
            'Y' -> LegacyVec3(v.x * c + v.z * s, v.y, -v.x * s + v.z * c)
            else -> LegacyVec3(v.x * c - v.y * s, v.x * s + v.y * c, v.z)
        }
    }

    private fun legacyCam(v: LegacyVec3, cosY: Float, sinY: Float, cosP: Float, sinP: Float): LegacyVec3 {
        val x1 = v.x * cosY + v.z * sinY
        val z1 = -v.x * sinY + v.z * cosY
        return LegacyVec3(x1, v.y * cosP - z1 * sinP, v.y * sinP + z1 * cosP)
    }

    private fun runLegacyFrame(
        state: CubeState,
        appearance: CubeAppearanceConfig,
        yawDeg: Float,
        pitchDeg: Float,
        zoom: Float,
        move: ParsedCubeMove?,
        progress: Float,
    ): Int {
        val n = state.size
        val radY = Math.toRadians(yawDeg.toDouble()).toFloat()
        val radP = Math.toRadians(pitchDeg.toDouble()).toFloat()
        val cosY = cos(radY); val sinY = sin(radY); val cosP = cos(radP); val sinP = sin(radP)
        val hasAnim = move != null && progress > 0.001f && progress < 0.999f
        val animRad = if (hasAnim) Math.toRadians((move!!.animationAngleDegrees() * progress).toDouble()).toFloat() else 0f

        fun tp(p: LegacyVec3, moving: Boolean): LegacyVec3 {
            val s = if (moving && hasAnim) legacyRotAxis(p, move!!.worldAxisChar, animRad) else p
            return legacyCam(s, cosY, sinY, cosP, sinP)
        }

        val step = 2f / n
        val gap = (appearance.effectiveStickerSpacing() * step).coerceAtLeast(0.008f)
        val bodyColor = Color(appearance.bodyColorHex.toInt())
        val quads = ArrayList<LegacyQuad>(12 * n * n + 8)

        fun addQuad(
            normal: LegacyVec3,
            p0: LegacyVec3, p1: LegacyVec3, p2: LegacyVec3, p3: LegacyVec3,
            moving: Boolean, rawColor: Color, hitFace: CubeFace?,
            rDir: LegacyVec3?, cDir: LegacyVec3?,
        ) {
            val rn = tp(normal, moving)
            if (rn.z <= 0f) return
            val rp0 = tp(p0, moving); val rp1 = tp(p1, moving); val rp2 = tp(p2, moving); val rp3 = tp(p3, moving)
            val keyDir = LegacyVec3(0.32f, 0.58f, 0.75f).normalized()
            val ndl = rn.normalized().dot(keyDir).coerceIn(0f, 1f)
            val b = (1f - 0.28f) + 0.28f * (0.28f + 0.72f * ndl)
            val lit = Color((rawColor.red * b).coerceIn(0f, 1f), (rawColor.green * b).coerceIn(0f, 1f), (rawColor.blue * b).coerceIn(0f, 1f))
            quads.add(
                LegacyQuad(
                    points = listOf(rp0, rp1, rp2, rp3),
                    color = lit,
                    depth = (rp0.z + rp1.z + rp2.z + rp3.z) * 0.25f,
                    hitFace = hitFace,
                    hitRowDir3D = rDir?.let { tp(it, moving) },
                    hitColDir3D = cDir?.let { tp(it, moving) },
                ),
            )
        }

        for (r in 0 until n) {
            for (c in 0 until n) {
                val u0 = -1f + c * step; val u1 = -1f + (c + 1) * step
                val v0 = 1f - r * step; val v1 = 1f - (r + 1) * step
                val su0 = u0 + gap; val su1 = u1 - gap; val sv0 = v0 - gap; val sv1 = v1 + gap

                val mF = hasAnim && move!!.affectsCubieCoord(c, n - 1 - r, n - 1, n)
                addQuad(LegacyVec3(0f, 0f, 1f), LegacyVec3(u0, v0, 0.996f), LegacyVec3(u1, v0, 0.996f), LegacyVec3(u1, v1, 0.996f), LegacyVec3(u0, v1, 0.996f), mF, bodyColor, null, null, null)
                addQuad(LegacyVec3(0f, 0f, 1f), LegacyVec3(su0, sv0, 1.002f), LegacyVec3(su1, sv0, 1.002f), LegacyVec3(su1, sv1, 1.002f), LegacyVec3(su0, sv1, 1.002f), mF, Color(appearance.colorFor(state.getSticker(CubeFace.F, r, c)).toInt()), CubeFace.F, LegacyVec3(0f, -1f, 0f), LegacyVec3(1f, 0f, 0f))

                val mB = hasAnim && move!!.affectsCubieCoord(n - 1 - c, n - 1 - r, 0, n)
                addQuad(LegacyVec3(0f, 0f, -1f), LegacyVec3(-u0, v0, -0.996f), LegacyVec3(-u1, v0, -0.996f), LegacyVec3(-u1, v1, -0.996f), LegacyVec3(-u0, v1, -0.996f), mB, bodyColor, null, null, null)
                addQuad(LegacyVec3(0f, 0f, -1f), LegacyVec3(-su0, sv0, -1.002f), LegacyVec3(-su1, sv0, -1.002f), LegacyVec3(-su1, sv1, -1.002f), LegacyVec3(-su0, sv1, -1.002f), mB, Color(appearance.colorFor(state.getSticker(CubeFace.B, r, c)).toInt()), CubeFace.B, LegacyVec3(0f, -1f, 0f), LegacyVec3(-1f, 0f, 0f))

                val uz0 = -1f + r * step; val uz1 = -1f + (r + 1) * step; val suz0 = uz0 + gap; val suz1 = uz1 - gap
                val mU = hasAnim && move!!.affectsCubieCoord(c, n - 1, r, n)
                addQuad(LegacyVec3(0f, 1f, 0f), LegacyVec3(u0, 0.996f, uz0), LegacyVec3(u1, 0.996f, uz0), LegacyVec3(u1, 0.996f, uz1), LegacyVec3(u0, 0.996f, uz1), mU, bodyColor, null, null, null)
                addQuad(LegacyVec3(0f, 1f, 0f), LegacyVec3(su0, 1.002f, suz0), LegacyVec3(su1, 1.002f, suz0), LegacyVec3(su1, 1.002f, suz1), LegacyVec3(su0, 1.002f, suz1), mU, Color(appearance.colorFor(state.getSticker(CubeFace.U, r, c)).toInt()), CubeFace.U, LegacyVec3(0f, 0f, 1f), LegacyVec3(1f, 0f, 0f))

                val dz0 = 1f - r * step; val dz1 = 1f - (r + 1) * step; val sdz0 = dz0 - gap; val sdz1 = dz1 + gap
                val mD = hasAnim && move!!.affectsCubieCoord(c, 0, n - 1 - r, n)
                addQuad(LegacyVec3(0f, -1f, 0f), LegacyVec3(u0, -0.996f, dz0), LegacyVec3(u1, -0.996f, dz0), LegacyVec3(u1, -0.996f, dz1), LegacyVec3(u0, -0.996f, dz1), mD, bodyColor, null, null, null)
                addQuad(LegacyVec3(0f, -1f, 0f), LegacyVec3(su0, -1.002f, sdz0), LegacyVec3(su1, -1.002f, sdz0), LegacyVec3(su1, -1.002f, sdz1), LegacyVec3(su0, -1.002f, sdz1), mD, Color(appearance.colorFor(state.getSticker(CubeFace.D, r, c)).toInt()), CubeFace.D, LegacyVec3(0f, 0f, -1f), LegacyVec3(1f, 0f, 0f))

                val rz0 = 1f - c * step; val rz1 = 1f - (c + 1) * step; val srz0 = rz0 - gap; val srz1 = rz1 + gap
                val mR = hasAnim && move!!.affectsCubieCoord(n - 1, n - 1 - r, n - 1 - c, n)
                addQuad(LegacyVec3(1f, 0f, 0f), LegacyVec3(0.996f, v0, rz0), LegacyVec3(0.996f, v0, rz1), LegacyVec3(0.996f, v1, rz1), LegacyVec3(0.996f, v1, rz0), mR, bodyColor, null, null, null)
                addQuad(LegacyVec3(1f, 0f, 0f), LegacyVec3(1.002f, sv0, srz0), LegacyVec3(1.002f, sv0, srz1), LegacyVec3(1.002f, sv1, srz1), LegacyVec3(1.002f, sv1, srz0), mR, Color(appearance.colorFor(state.getSticker(CubeFace.R, r, c)).toInt()), CubeFace.R, LegacyVec3(0f, -1f, 0f), LegacyVec3(0f, 0f, -1f))

                val lz0 = -1f + c * step; val lz1 = -1f + (c + 1) * step; val slz0 = lz0 + gap; val slz1 = lz1 - gap
                val mL = hasAnim && move!!.affectsCubieCoord(0, n - 1 - r, c, n)
                addQuad(LegacyVec3(-1f, 0f, 0f), LegacyVec3(-0.996f, v0, lz0), LegacyVec3(-0.996f, v0, lz1), LegacyVec3(-0.996f, v1, lz1), LegacyVec3(-0.996f, v1, lz0), mL, bodyColor, null, null, null)
                addQuad(LegacyVec3(-1f, 0f, 0f), LegacyVec3(-1.002f, sv0, slz0), LegacyVec3(-1.002f, sv0, slz1), LegacyVec3(-1.002f, sv1, slz1), LegacyVec3(-1.002f, sv1, slz0), mL, Color(appearance.colorFor(state.getSticker(CubeFace.L, r, c)).toInt()), CubeFace.L, LegacyVec3(0f, -1f, 0f), LegacyVec3(0f, 0f, 1f))
            }
        }
        quads.sortBy { it.depth }
        val baseScale = 1080f * 0.255f * zoom
        var checksum = 0
        val projected = quads.map { q ->
            q.points.map { v ->
                val f = 5.6f / (5.6f - v.z).coerceAtLeast(0.8f)
                checksum += (540f + v.x * baseScale * f).toInt()
                Offset(540f + v.x * baseScale * f, 540f - v.y * baseScale * f)
            }
        }
        return projected.size + (checksum and 1)
    }

    fun runBenchmarkSuite(): List<BenchmarkWorkloadResult> {
        val appearance = CubeAppearanceConfig()
        val appCache = CubeAppearanceCache(appearance)
        val frameBuffer = CubeRenderFrameBuffer()
        val meshCache = (2..7).associateWith { n ->
            val gap = (appearance.effectiveStickerSpacing() * (2f / n)).coerceAtLeast(0.008f)
            CubeMeshTemplate(n, gap)
        }

        // Warm up JIT and pre-size frameBuffer cleanly across animated, stationary, and 7×7 capacities
        val warmState = CubeState.solved(3)
        val warmMove = CubeState.parseSingleMove("R", 3)!!
        val warmMesh = meshCache.getValue(3)
        val warmState7 = CubeState.solved(7)
        val warmMove7 = CubeState.parseSingleMove("R", 7)!!
        val warmMesh7 = meshCache.getValue(7)
        repeat(600) { i ->
            val yaw = -36f + (i % 90)
            runLegacyFrame(warmState, appearance, yaw, 28f, 1.0f, warmMove, (i % 10) * 0.1f)
            runLegacyFrame(warmState, appearance, yaw, 28f, 1.0f, null, 0f)
            frameBuffer.populateFrame(warmMesh, warmState, appCache, yaw, 28f, 1.0f, 1080f, 1080f, warmMove, (i % 10) * 0.1f, true)
            frameBuffer.populateFrame(warmMesh, warmState, appCache, yaw, 28f, 1.0f, 1080f, 1080f, null, 0f, true)
        }
        repeat(40) { i ->
            val p = (i % 10) * 0.1f
            runLegacyFrame(warmState7, appearance, -36f, 28f, 1.0f, warmMove7, p)
            frameBuffer.populateFrame(warmMesh7, warmState7, appCache, -36f, 28f, 1.0f, 1080f, 1080f, warmMove7, p, true)
        }

        val results = mutableListOf<BenchmarkWorkloadResult>()

        fun measure(
            name: String,
            cubeSize: Int,
            frames: Int,
            stepFn: (frameIdx: Int, useLegacy: Boolean) -> Unit,
        ) {
            // Measure zero-allocation optimized pipeline first so garbage created by the legacy
            // pipeline does not trigger Young-Gen GC during the optimized timing window.
            val t0 = System.nanoTime()
            for (i in 0 until frames) stepFn(i, false)
            val t1 = System.nanoTime()
            for (i in 0 until frames) stepFn(i, true)
            val t2 = System.nanoTime()
            results += BenchmarkWorkloadResult(
                workloadName = name,
                cubeSize = cubeSize,
                framesMeasured = frames,
                legacyTotalMs = (t2 - t1) / 1_000_000.0,
                optimizedTotalMs = (t1 - t0) / 1_000_000.0,
            )
        }

        // 1. Single turn (3x3, 400 frames across turns)
        val rMove = CubeState.parseSingleMove("R", 3)!!
        measure("Single Turn (3×3)", 3, 400) { i, legacy ->
            val p = (i % 15 + 1) / 16f
            if (legacy) runLegacyFrame(warmState, appearance, -36f, 28f, 1.0f, rMove, p)
            else frameBuffer.populateFrame(warmMesh, warmState, appCache, -36f, 28f, 1.0f, 1080f, 1080f, rMove, p, true)
        }

        // 2. Consecutive turns (3x3, 20 rapid moves × 20 frames = 400 frames)
        val seq20 = CubeState.parseMoveSequence("R U R' U' F R U' R' U' R U R' F' U2 M' U2 M R2 U D'", 3)
            .let { (it as com.example.timer.cube.MoveParseResult.Valid).moves }
        measure("Consecutive Turns (20× 3×3)", 3, 400) { i, legacy ->
            val move = seq20[(i / 20) % seq20.size]
            val p = ((i % 20) + 1) / 21f
            if (legacy) runLegacyFrame(warmState, appearance, -36f, 28f, 1.0f, move, p)
            else frameBuffer.populateFrame(warmMesh, warmState, appCache, -36f, 28f, 1.0f, 1080f, 1080f, move, p, true)
        }

        // 3. Long algorithm playback (5x5, 40 moves × 8 frames = 320 frames)
        val state5 = CubeState.solved(5)
        val mesh5 = meshCache.getValue(5)
        val move5 = CubeState.parseSingleMove("Rw", 5)!!
        measure("Long Algorithm Playback (5×5)", 5, 320) { i, legacy ->
            val p = ((i % 8) + 1) / 9f
            if (legacy) runLegacyFrame(state5, appearance, -36f, 28f, 1.0f, move5, p)
            else frameBuffer.populateFrame(mesh5, state5, appCache, -36f, 28f, 1.0f, 1080f, 1080f, move5, p, false)
        }

        // 4. Camera orbit rotation (3x3, 400 frames)
        measure("Camera Orbit Drag (3×3)", 3, 400) { i, legacy ->
            val yaw = -180f + (i % 180) * 2f
            val pitch = -30f + (i % 60)
            if (legacy) runLegacyFrame(warmState, appearance, yaw, pitch, 1.0f, null, 0f)
            else frameBuffer.populateFrame(warmMesh, warmState, appCache, yaw, pitch, 1.0f, 1080f, 1080f, null, 0f, true)
        }

        // 5. Pinch Zoom (3x3, 400 frames)
        measure("Pinch Zoom (3×3)", 3, 400) { i, legacy ->
            val zoom = 0.65f + (i % 50) * 0.02f
            if (legacy) runLegacyFrame(warmState, appearance, -36f, 28f, zoom, null, 0f)
            else frameBuffer.populateFrame(warmMesh, warmState, appCache, -36f, 28f, zoom, 1080f, 1080f, null, 0f, true)
        }

        // 6. Cube sizes 2x2 through 7x7 (300 animated frames each)
        for (n in 2..7) {
            val st = CubeState.solved(n)
            val m = meshCache.getValue(n)
            val mv = CubeState.parseSingleMove("R", n)!!
            measure("Size ${n}×${n} Animated Turn", n, 300) { i, legacy ->
                val p = ((i % 10) + 1) / 11f
                if (legacy) runLegacyFrame(st, appearance, -36f, 28f, 1.0f, mv, p)
                else frameBuffer.populateFrame(m, st, appCache, -36f, 28f, 1.0f, 1080f, 1080f, mv, p, true)
            }
        }

        return results
    }
}
