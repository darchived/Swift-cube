package com.example.timer.engine

import android.os.SystemClock

/**
 * Monotonic high-resolution clock abstraction.
 * Production uses SystemClock.elapsedRealtimeNanos(); tests inject a deterministic fake.
 */
interface TimeSource {
    fun elapsedNanos(): Long
}

class AndroidMonotonicTimeSource : TimeSource {
    override fun elapsedNanos(): Long = SystemClock.elapsedRealtimeNanos()
}
