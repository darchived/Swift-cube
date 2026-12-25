package com.example.timer.model

enum class SolvePenalty(val storageKey: String, val label: String) {
    NONE("none", "OK"),
    PLUS_TWO("plus2", "+2"),
    DNF("dnf", "DNF"),
    ;

    companion object {
        fun fromStorageKey(value: String?): SolvePenalty =
            entries.firstOrNull { it.storageKey == value } ?: NONE
    }
}

/**
 * Returns the effective duration in milliseconds for averaging/sorting, or null if DNF.
 * Raw solve time is never modified.
 */
fun effectiveDurationMs(rawTimeMs: Long, penalty: SolvePenalty): Long? = when (penalty) {
    SolvePenalty.NONE -> rawTimeMs
    SolvePenalty.PLUS_TWO -> rawTimeMs + 2_000L
    SolvePenalty.DNF -> null
}
