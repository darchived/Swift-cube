package com.example.timer.scramble

import com.example.timer.model.CubeEvent
import java.security.SecureRandom
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.worldcubeassociation.tnoodle.scrambles.PuzzleRegistry

sealed class ScrambleResult {
    data class Success(val event: CubeEvent, val notation: String) : ScrambleResult()
    data class Unavailable(val event: CubeEvent, val reason: String) : ScrambleResult()
}

/**
 * Generates authentic event-appropriate WCA scrambles using the official
 * World Cube Association TNoodle library (org.worldcubeassociation.tnoodle:lib-scrambles:0.19.2, GPL-3.0).
 *
 * Every event is dynamically checked against PuzzleRegistry at runtime;
 * if an event fails to load on the host runtime, it reports Unavailable honestly
 * instead of fabricating fake scramble strings.
 */
class ScrambleService {
    private val availabilityCache = mutableMapOf<CubeEvent, Boolean>()
    private val secureRandom: SecureRandom by lazy { SecureRandom() }

    init {
        TnoodleSecureRandomProvider.ensureInstalled()
    }

    fun isSupported(event: CubeEvent): Boolean {
        availabilityCache[event]?.let { return it }
        TnoodleSecureRandomProvider.ensureInstalled()
        val ok = runCatching {
            val registry = PuzzleRegistry.valueOf(event.tnoodlePuzzleName)
            registry.scrambler != null
        }.getOrDefault(false)
        availabilityCache[event] = ok
        return ok
    }

    suspend fun generate(event: CubeEvent): ScrambleResult = withContext(Dispatchers.Default) {
        try {
            TnoodleSecureRandomProvider.ensureInstalled()
            val registry = PuzzleRegistry.valueOf(event.tnoodlePuzzleName)
            val scrambler = registry.scrambler
                ?: return@withContext ScrambleResult.Unavailable(
                    event = event,
                    reason = "TNoodle scrambler unavailable for ${event.displayName}.",
                )
            val scramble = scrambler.generateWcaScramble(secureRandom).trim()
            if (scramble.isBlank()) {
                ScrambleResult.Unavailable(
                    event = event,
                    reason = "TNoodle returned an empty scramble for ${event.displayName}.",
                )
            } else {
                availabilityCache[event] = true
                ScrambleResult.Success(event = event, notation = scramble)
            }
        } catch (t: Throwable) {
            availabilityCache[event] = false
            ScrambleResult.Unavailable(
                event = event,
                reason = "Scramble unavailable on this runtime (${t.javaClass.simpleName}).",
            )
        }
    }

    companion object {
        const val LIBRARY_NAME = "WCA TNoodle lib-scrambles 0.19.2"
        const val LIBRARY_LICENSE = "GNU GPL v3.0"
    }
}
