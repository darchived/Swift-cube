package com.example.solver

import com.example.timer.cube.CubeColor
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

data class ClassifiedSticker(
    val color: CubeColor,
    val confidence: Float, // 0f..1f
    val sampledRgb: Int,
    val isUncertain: Boolean,
)

/**
 * Pure-Kotlin HSV sticker color classifier for CameraX frame sampling.
 * Uses hue/saturation/value distance with explicit uncertainty flagging so users
 * can manually correct glare, warm-light, or low-light misreads before saving a face.
 */
object StickerColorClassifier {

    const val UNCERTAIN_THRESHOLD = 0.62f

    fun classifyRgb(r: Int, g: Int, b: Int): ClassifiedSticker {
        val rf = (r.coerceIn(0, 255)) / 255f
        val gf = (g.coerceIn(0, 255)) / 255f
        val bf = (b.coerceIn(0, 255)) / 255f

        val maxC = max(rf, max(gf, bf))
        val minC = min(rf, min(gf, bf))
        val delta = maxC - minC

        val sat = if (maxC <= 1e-4f) 0f else delta / maxC
        val hue = when {
            delta <= 1e-4f -> 0f
            maxC == rf -> 60f * (((gf - bf) / delta) % 6f)
            maxC == gf -> 60f * (((bf - rf) / delta) + 2f)
            else -> 60f * (((rf - gf) / delta) + 4f)
        }.let { if (it < 0f) it + 360f else it }

        val packedRgb = (0xFF shl 24) or (r.coerceIn(0, 255) shl 16) or (g.coerceIn(0, 255) shl 8) or b.coerceIn(0, 255)

        // Low saturation + bright value -> White
        if (sat < 0.24f && maxC > 0.45f) {
            val conf = (0.95f - sat * 1.4f).coerceIn(0.45f, 0.96f)
            return ClassifiedSticker(CubeColor.WHITE, conf, packedRgb, conf < UNCERTAIN_THRESHOLD)
        }
        // Very dark pixel -> uncertain (likely shadow or body border)
        if (maxC < 0.22f) {
            return ClassifiedSticker(CubeColor.BLUE, 0.25f, packedRgb, isUncertain = true)
        }

        // Rank chromatic cube colors by circular hue distance + gentle sat/val tiebreakers
        val candidates = listOf(
            CubeColor.RED to minHueDist(hue, 0f) + if (maxC > 0.85f && sat > 0.55f) 4f else 0f,
            CubeColor.ORANGE to minHueDist(hue, 26f),
            CubeColor.YELLOW to minHueDist(hue, 56f),
            CubeColor.GREEN to minHueDist(hue, 128f),
            CubeColor.BLUE to minHueDist(hue, 218f),
        )
        val sorted = candidates.sortedBy { it.second }
        val best = sorted[0]
        val second = sorted[1]
        val separation = (second.second - best.second).coerceAtLeast(0f)

        val baseConf = (1f - best.second / 45f).coerceIn(0.25f, 0.95f)
        val sepBonus = (separation / 30f).coerceIn(0f, 0.15f)
        val satFactor = ((sat - 0.15f) / 0.5f).coerceIn(0.45f, 1.0f)
        val conf = ((baseConf * 0.85f + sepBonus) * satFactor).coerceIn(0.25f, 0.97f)

        return ClassifiedSticker(
            color = best.first,
            confidence = conf,
            sampledRgb = packedRgb,
            isUncertain = conf < UNCERTAIN_THRESHOLD,
        )
    }

    /** Returns an honest lighting hint based on sampled sticker brightness. */
    fun lightingHint(samples: List<ClassifiedSticker>): String {
        if (samples.isEmpty()) return "Center the face inside the grid."
        val avgVal = samples.map { s ->
            val r = (s.sampledRgb ushr 16) and 0xFF
            val g = (s.sampledRgb ushr 8) and 0xFF
            val b = s.sampledRgb and 0xFF
            max(r, max(g, b)) / 255f
        }.average()
        val uncertainCount = samples.count { it.isUncertain }
        return when {
            avgVal < 0.30 -> "Too dark — move into brighter, even light."
            uncertainCount >= samples.size / 2 -> "Glare or shadows detected — tilt cube slightly."
            uncertainCount > 0 -> "$uncertainCount sticker(s) uncertain — verify before confirming."
            else -> "Good lighting — tap Capture when aligned."
        }
    }

    private fun minHueDist(a: Float, b: Float): Float {
        val diff = abs(a - b)
        return min(diff, 360f - diff)
    }
}
