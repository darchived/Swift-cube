package com.example

import android.app.Application
import com.example.core.AppContainer
import com.example.core.DefaultAppContainer

class SwiftCubeApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = DefaultAppContainer(this)
    }
}
