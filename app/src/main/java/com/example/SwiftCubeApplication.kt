package com.example

import android.app.Application
import com.example.core.AppContainer
import com.example.core.DefaultAppContainer
import com.example.timer.scramble.TnoodleSecureRandomProvider

class SwiftCubeApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        TnoodleSecureRandomProvider.ensureInstalled()
        container = DefaultAppContainer(this)
    }
}
