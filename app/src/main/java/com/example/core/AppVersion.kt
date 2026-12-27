package com.example.core

import com.example.BuildConfig

object AppVersion {
    val versionCode: Int = BuildConfig.VERSION_CODE
    val versionName: String = BuildConfig.VERSION_NAME
    val displayVersion: String = BuildConfig.DISPLAY_VERSION
    val applicationId: String = BuildConfig.APPLICATION_ID
    const val PUBLISHER = "ST3RLIGHT"
    const val TEAM = "STARDEVS"
    const val RELEASE_VERSION = "v1.0.4-beta"
    const val CURRENT_PHASE = "v1.0.4-beta — Front-Cam Auto Track, Community & Editable HUD"
    const val RELEASE_STATUS = "Pre-release beta; debug/diagnostic APKs staged pending review"
}
