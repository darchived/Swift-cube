package com.example

import android.app.Application
import android.util.Log
import com.example.core.AppContainer
import com.example.core.DefaultAppContainer
import com.example.timer.scramble.TnoodleSecureRandomProvider

class SwiftCubeApplication : Application() {
    var container: AppContainer? = null
        private set

    var startupError: String? = null
        private set

    override fun onCreate() {
        super.onCreate()
        try {
            TnoodleSecureRandomProvider.ensureInstalled()
        } catch (t: Throwable) {
            Log.w(TAG, "Unable to install TNoodle SHA1PRNG compatibility provider safely", t)
        }
        try {
            container = DefaultAppContainer(this)
        } catch (t: Throwable) {
            startupError = t.message?.take(160) ?: t::class.simpleName.orEmpty()
            Log.e(TAG, "Failed to initialize app container during Application.onCreate", t)
        }
    }

    companion object {
        private const val TAG = "SwiftCubeApp"
    }
}
