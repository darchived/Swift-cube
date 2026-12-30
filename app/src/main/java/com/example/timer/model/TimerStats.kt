package com.example.timer.model

data class DistributionBucket(
    val label: String,
    val count: Int,
)

data class ChartPoint(
    val index: Int,
    val effectiveMs: Long,
    val ao5Ms: Long?,
)

data class TimerStats(
    val totalCount: Int = 0,
    val validCount: Int = 0,
    val plusTwoCount: Int = 0,
    val dnfCount: Int = 0,
    val currentSingleMs: Long? = null,
    val currentSinglePenalty: SolvePenalty = SolvePenalty.NONE,
    val bestSingleMs: Long? = null,
    val bestSingleSolveId: Long? = null,
    val bestSingleIsLocked: Boolean = false,
    val worstSingleMs: Long? = null,
    val meanOf3Ms: Long? = null,
    val currentAo5Ms: Long? = null,
    val bestAo5Ms: Long? = null,
    val currentAo12Ms: Long? = null,
    val bestAo12Ms: Long? = null,
    val currentAo50Ms: Long? = null,
    val bestAo50Ms: Long? = null,
    val currentAo100Ms: Long? = null,
    val bestAo100Ms: Long? = null,
    val sessionAverageMs: Long? = null,
    val sessionMeanMs: Long? = null,
    val averageTenPlusMs: Long? = null,
    val subTierLabel: String? = null,
    val improvementMs: Long? = null, // negative means faster (first window avg vs latest window avg)
    val distribution: List<DistributionBucket> = emptyList(),
    val chartPoints: List<ChartPoint> = emptyList(),
)

data class SolveRecord(
    val id: Long,
    val eventId: String,
    val sessionId: Long,
    val rawTimeMs: Long,
    val penalty: SolvePenalty,
    val scramble: String,
    val timestampMs: Long,
    val note: String,
    val isLocked: Boolean = false,
) {
    val effectiveMs: Long?
        get() = effectiveDurationMs(rawTimeMs, penalty)

    fun formattedResult(precision: TimePrecision): String =
        TimeFormatter.format(rawTimeMs, precision, penalty)
}

object SubTierCalculator {
    private val MILESTONES_MS = longArrayOf(
        5_000L,
        8_000L,
        10_000L,
        12_000L,
        15_000L,
        20_000L,
        25_000L,
        30_000L,
        40_000L,
        45_000L,
        60_000L,
        90_000L,
        120_000L,
    )

    /**
     * Standard speedcubing "Sub-X": strictly under X seconds/minutes.
     * For example: 13.72s -> Sub-15, 15.32s -> Sub-20, 28.24s -> Sub-30, 54.10s -> Sub-1min.
     */
    fun labelFor(averageMs: Long?): String? {
        if (averageMs == null || averageMs <= 0L) return null
        val match = MILESTONES_MS.firstOrNull { averageMs < it }
        return when (match) {
            60_000L -> "Sub-1min"
            90_000L -> "Sub-1:30"
            120_000L -> "Sub-2min"
            null -> {
                val mins = kotlin.math.ceil(averageMs / 60_000.0).toInt().coerceAtLeast(2)
                "Sub-${mins}min"
            }
            else -> "Sub-${(match / 1_000L)}"
        }
    }
}

/**
 * Pure, unit-tested competition-style statistics engine.
 *
 * Rules:
 * - Raw solve time is never altered. Penalties apply at calculation time (+2 = +2000ms, DNF = null).
 * - Mean of 3 (Mo3): arithmetic mean of 3 solves. Any DNF makes Mo3 = DNF (represented as null).
 * - Trimmed Average of N (Ao5, Ao12, Session Average when N >= 3):
 *   Drop ceil(N * 0.05) best and ceil(N * 0.05) worst solves (1 each for N = 5, 12, 20; etc.).
 *   Wait: for standard WCA N = 5 and N = 12, trim = 1 from each end.
 *   DNFs are treated as +infinity (worst). If DNF count > trim count, result is DNF (null).
 */
object StatisticsCalculator {

    fun calculate(solvesNewestFirst: List<SolveRecord>): TimerStats {
        if (solvesNewestFirst.isEmpty()) return TimerStats()

        val chronological = solvesNewestFirst.asReversed()
        val total = chronological.size
        val plusTwoCount = chronological.count { it.penalty == SolvePenalty.PLUS_TWO }
        val dnfCount = chronological.count { it.penalty == SolvePenalty.DNF }
        val validTimes = chronological.mapNotNull { it.effectiveMs }

        val currentSolve = solvesNewestFirst.first()
        val bestSolveRecord = chronological
            .filter { it.effectiveMs != null }
            .minByOrNull { it.effectiveMs ?: Long.MAX_VALUE }
        val bestSingle = bestSolveRecord?.effectiveMs
        val bestSingleIsLocked = bestSingle != null &&
            chronological.any { it.effectiveMs == bestSingle && it.isLocked }
        val worstSingle = validTimes.maxOrNull()

        val mo3 = if (chronological.size >= 3) {
            computeMean(chronological.takeLast(3))
        } else {
            null
        }

        val currentAo5 = computeTrimmedAverageWindow(chronological, 5)
        val bestAo5 = bestRollingTrimmedAverage(chronological, 5)

        val currentAo12 = computeTrimmedAverageWindow(chronological, 12)
        val bestAo12 = bestRollingTrimmedAverage(chronological, 12)

        val currentAo50 = computeTrimmedAverageWindow(chronological, 50)
        val bestAo50 = bestRollingTrimmedAverage(chronological, 50)

        val currentAo100 = computeTrimmedAverageWindow(chronological, 100)
        val bestAo100 = bestRollingTrimmedAverage(chronological, 100)

        val sessionAvg = when {
            chronological.size >= 3 -> computeTrimmedAverage(chronological)
            else -> null
        }
        val sessionMean = if (validTimes.isNotEmpty()) validTimes.average().toLong() else null
        val averageTenPlusMs = if (chronological.size >= 10) {
            sessionAvg ?: sessionMean
        } else {
            null
        }
        val subTierLabel = SubTierCalculator.labelFor(averageTenPlusMs)

        val improvement = if (chronological.size >= 10) {
            val firstWindow = chronological.take(5).mapNotNull { it.effectiveMs }
            val lastWindow = chronological.takeLast(5).mapNotNull { it.effectiveMs }
            if (firstWindow.isNotEmpty() && lastWindow.isNotEmpty()) {
                lastWindow.average().toLong() - firstWindow.average().toLong()
            } else {
                null
            }
        } else {
            null
        }

        val points = chronological.mapIndexedNotNull { idx, solve ->
            val eff = solve.effectiveMs ?: return@mapIndexedNotNull null
            val ao5 = if (idx >= 4) {
                computeTrimmedAverage(chronological.subList(idx - 4, idx + 1))
            } else {
                null
            }
            ChartPoint(index = idx + 1, effectiveMs = eff, ao5Ms = ao5)
        }

        return TimerStats(
            totalCount = total,
            validCount = validTimes.size,
            plusTwoCount = plusTwoCount,
            dnfCount = dnfCount,
            currentSingleMs = currentSolve.rawTimeMs,
            currentSinglePenalty = currentSolve.penalty,
            bestSingleMs = bestSingle,
            bestSingleSolveId = bestSolveRecord?.id,
            bestSingleIsLocked = bestSingleIsLocked,
            worstSingleMs = worstSingle,
            meanOf3Ms = mo3,
            currentAo5Ms = currentAo5,
            bestAo5Ms = bestAo5,
            currentAo12Ms = currentAo12,
            bestAo12Ms = bestAo12,
            currentAo50Ms = currentAo50,
            bestAo50Ms = bestAo50,
            currentAo100Ms = currentAo100,
            bestAo100Ms = bestAo100,
            sessionAverageMs = sessionAvg,
            sessionMeanMs = sessionMean,
            averageTenPlusMs = averageTenPlusMs,
            subTierLabel = subTierLabel,
            improvementMs = improvement,
            distribution = buildDistribution(validTimes),
            chartPoints = points,
        )
    }

    fun computeMean(window: List<SolveRecord>): Long? {
        if (window.isEmpty()) return null
        val values = window.map { it.effectiveMs ?: return null }
        return values.sum() / values.size
    }

    fun computeTrimmedAverageWindow(chronological: List<SolveRecord>, size: Int): Long? {
        if (chronological.size < size) return null
        return computeTrimmedAverage(chronological.takeLast(size))
    }

    fun computeTrimmedAverage(window: List<SolveRecord>): Long? {
        val n = window.size
        if (n < 3) return null
        val trim = trimCountFor(n)
        val dnfCount = window.count { it.penalty == SolvePenalty.DNF }
        if (dnfCount > trim) return null

        val sortedValid = window.mapNotNull { it.effectiveMs }.sorted()
        // Drop `trim` fastest and (`trim - dnfCount`) slowest valid solves (DNFs absorb remaining worst drops).
        val remainingWorstDrops = trim - dnfCount
        val endIndex = sortedValid.size - remainingWorstDrops
        if (endIndex <= trim) return null
        val counting = sortedValid.subList(trim, endIndex)
        return if (counting.isEmpty()) null else counting.sum() / counting.size
    }

    fun trimCountFor(n: Int): Int = when {
        n <= 12 -> 1
        else -> kotlin.math.ceil(n * 0.05).toInt().coerceAtLeast(1)
    }

    private fun bestRollingTrimmedAverage(chronological: List<SolveRecord>, size: Int): Long? {
        if (chronological.size < size) return null
        var best: Long? = null
        for (i in 0..(chronological.size - size)) {
            val avg = computeTrimmedAverage(chronological.subList(i, i + size))
            if (avg != null && (best == null || avg < best)) {
                best = avg
            }
        }
        return best
    }

    private fun buildDistribution(validTimesMs: List<Long>): List<DistributionBucket> {
        if (validTimesMs.isEmpty()) return emptyList()
        val min = validTimesMs.minOrNull() ?: return emptyList()
        val max = validTimesMs.maxOrNull() ?: return emptyList()
        if (min == max) {
            return listOf(DistributionBucket(formatShortSec(min), validTimesMs.size))
        }
        val bucketCount = minOf(6, maxOf(3, validTimesMs.size))
        val span = max - min
        val step = kotlin.math.ceil(span.toDouble() / bucketCount).toLong().coerceAtLeast(1L)
        return (0 until bucketCount).map { idx ->
            val low = min + idx * step
            val high = if (idx == bucketCount - 1) max + 1 else low + step
            val count = validTimesMs.count { it in low until high }
            DistributionBucket(
                label = "${formatShortSec(low)}–${formatShortSec(high)}",
                count = count,
            )
        }
    }

    private fun formatShortSec(ms: Long): String {
        val sec = ms / 1_000.0
        return if (sec >= 60.0) {
            val m = (sec / 60.0).toInt()
            val s = (sec % 60.0).toInt()
            "$m:${s.toString().padStart(2, '0')}"
        } else {
            String.format(java.util.Locale.US, "%.1f", sec)
        }
    }
}
