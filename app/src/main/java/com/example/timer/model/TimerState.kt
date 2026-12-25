package com.example.timer.model

import kotlin.math.abs

enum class TimerPhase {
    IDLE,
    READY,
    INSPECTION,
    RUNNING,
    STOPPED,
    SAVING,
}

enum class TimePrecision(val decimals: Int, val label: String, val storageKey: String) {
    CENTISECONDS(2, "0.00 (2 dec)", "2"),
    MILLISECONDS(3, "0.000 (3 dec)", "3"),
    TENTHS(1, "0.0 (1 dec)", "1"),
    ;

    companion object {
        fun fromStorageKey(key: String?): TimePrecision =
            entries.firstOrNull { it.storageKey == key } ?: CENTISECONDS
    }
}

enum class StartMode(val storageKey: String, val label: String) {
    HOLD_TO_START("hold", "Hold to start"),
    TAP_TO_START("tap", "Instant tap"),
    ;

    companion object {
        fun fromStorageKey(key: String?): StartMode =
            entries.firstOrNull { it.storageKey == key } ?: HOLD_TO_START
    }
}

data class TimerSnapshot(
    val phase: TimerPhase = TimerPhase.IDLE,
    val elapsedMs: Long = 0L,
    val elapsedNanos: Long = 0L,
    val inspectionRemainingSec: Int = 15,
    val inspectionElapsedMs: Long = 0L,
    val inspectionPenalty: SolvePenalty = SolvePenalty.NONE,
    val holdProgress: Float = 0f,
    val isHoldSatisfied: Boolean = false,
    val inspectionWarningLevel: Int = 0, // 0=none, 1=8s, 2=12s, 3=+2, 4=DNF
    val lastCompletedRawMs: Long? = null,
    val lastCompletedPenalty: SolvePenalty = SolvePenalty.NONE,
    val activeScramble: String = "",
    val activeEventId: String = CubeEvent.THREE.id,
)

object TimeFormatter {
    fun format(
        durationMs: Long,
        precision: TimePrecision = TimePrecision.CENTISECONDS,
        penalty: SolvePenalty = SolvePenalty.NONE,
        alwaysShowMinutes: Boolean = false,
    ): String {
        if (penalty == SolvePenalty.DNF) return "DNF"
        val effective = if (penalty == SolvePenalty.PLUS_TWO) durationMs + 2_000L else durationMs
        val clamped = maxOf(0L, effective)
        val totalSeconds = clamped / 1_000L
        val millis = clamped % 1_000L
        val hours = totalSeconds / 3_600L
        val minutes = (totalSeconds % 3_600L) / 60L
        val seconds = totalSeconds % 60L

        val frac = when (precision) {
            TimePrecision.TENTHS -> "${millis / 100L}"
            TimePrecision.CENTISECONDS -> (millis / 10L).toString().padStart(2, '0')
            TimePrecision.MILLISECONDS -> millis.toString().padStart(3, '0')
        }

        val core = when {
            hours > 0L -> "$hours:${minutes.toString().padStart(2, '0')}:${seconds.toString().padStart(2, '0')}.$frac"
            minutes > 0L || alwaysShowMinutes -> "${minutes.toString().padStart(2, '0')}:${seconds.toString().padStart(2, '0')}.$frac"
            else -> "$seconds.$frac"
        }
        return if (penalty == SolvePenalty.PLUS_TWO) "$core+" else core
    }

    fun formatNullable(
        durationMs: Long?,
        precision: TimePrecision = TimePrecision.CENTISECONDS,
    ): String = if (durationMs == null) "—" else format(durationMs, precision)

    fun parseManualTimeToMs(input: String): Long? {
        val cleaned = input.trim().replace(",", ".")
        if (cleaned.isEmpty()) return null
        val parts = cleaned.split(":")
        return try {
            val totalSeconds = when (parts.size) {
                1 -> parts[0].toDouble()
                2 -> {
                    val min = parts[0].toLong()
                    val sec = parts[1].toDouble()
                    if (min < 0 || sec < 0 || sec >= 60.0) return null
                    min * 60.0 + sec
                }
                3 -> {
                    val hr = parts[0].toLong()
                    val min = parts[1].toLong()
                    val sec = parts[2].toDouble()
                    if (hr < 0 || min < 0 || min >= 60 || sec < 0 || sec >= 60.0) return null
                    hr * 3_600.0 + min * 60.0 + sec
                }
                else -> return null
            }
            if (totalSeconds <= 0.0 || totalSeconds.isNaN() || totalSeconds.isInfinite()) return null
            val ms = Math.round(totalSeconds * 1_000.0)
            if (ms <= 0L || abs(totalSeconds) > 86_400.0) null else ms
        } catch (_: NumberFormatException) {
            null
        }
    }
}
