package com.example.timer.scramble

import java.security.Provider
import java.security.SecureRandom
import java.security.SecureRandomSpi
import java.security.Security

/**
 * Compatibility JCA provider for WCA TNoodle on Android.
 *
 * TNoodle's `Puzzle.getSecureRandom()` explicitly requests `SecureRandom.getInstance("SHA1PRNG", "SUN")`.
 * Desktop JVMs provide `"SUN"`, while Android ART does not—causing TNoodle to throw and log
 * `NoSuchProviderException: no such provider: SUN` at SEVERE level on every puzzle initialization.
 *
 * When `"SUN"` is absent, this registers a lowest-priority fallback provider that only exposes
 * `SecureRandom.SHA1PRNG`, delegating directly to Android's platform CSPRNG (`SecureRandom()`).
 */
object TnoodleSecureRandomProvider {
    const val PROVIDER_NAME = "SUN"
    const val ALGORITHM = "SHA1PRNG"

    @Synchronized
    fun ensureInstalled() {
        if (Security.getProvider(PROVIDER_NAME) == null) {
            Security.addProvider(createProvider())
        }
    }

    internal fun createProvider(): Provider = SunCompatProvider()

    @Suppress("DEPRECATION")
    private class SunCompatProvider : Provider(
        PROVIDER_NAME,
        1.0,
        "Android compatibility SHA1PRNG bridge for WCA TNoodle",
    ) {
        init {
            putService(
                object : Service(
                    this,
                    "SecureRandom",
                    ALGORITHM,
                    PlatformSecureRandomSpi::class.java.name,
                    null,
                    null,
                ) {
                    override fun newInstance(constructorParameter: Any?): Any =
                        PlatformSecureRandomSpi()
                },
            )
        }
    }

    private class PlatformSecureRandomSpi : SecureRandomSpi() {
        private val delegate: SecureRandom by lazy { SecureRandom() }

        override fun engineSetSeed(seed: ByteArray?) {
            if (seed != null) {
                delegate.setSeed(seed)
            }
        }

        override fun engineNextBytes(bytes: ByteArray) {
            delegate.nextBytes(bytes)
        }

        override fun engineGenerateSeed(numBytes: Int): ByteArray =
            delegate.generateSeed(numBytes)
    }
}
