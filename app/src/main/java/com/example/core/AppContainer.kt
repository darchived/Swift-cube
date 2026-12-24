package com.example.core

import android.content.Context

/**
 * Lightweight manual dependency container for SWIFT CUBE.
 * Prepared to grow with Room solve storage (Phase 2) and Firebase services (Phase 7)
 * without introducing a heavy DI framework before it is needed.
 */
interface AppContainer {
    val preferencesRepository: PreferencesRepository
}

class DefaultAppContainer(context: Context) : AppContainer {
    override val preferencesRepository: PreferencesRepository by lazy {
        DataStorePreferencesRepository.create(context)
    }
}
