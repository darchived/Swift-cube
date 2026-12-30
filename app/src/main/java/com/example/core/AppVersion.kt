package com.example.core

import com.example.BuildConfig

object AppVersion {
    val versionCode: Int = BuildConfig.VERSION_CODE
    val versionName: String = BuildConfig.VERSION_NAME
    val displayVersion: String = BuildConfig.DISPLAY_VERSION
    val applicationId: String = BuildConfig.APPLICATION_ID
    const val PUBLISHER = "ST3RLIGHT"
    const val TEAM = "STARDEVS"
    const val RELEASE_VERSION = "v1.0.0"
    const val CURRENT_PHASE = "V1.0.0 Full Release — Local-First, Smart Cube AR, Music Player, Changelog & Selective Archive"
    const val RELEASE_STATUS = "Local-first full release build (debug testing APK staged; upload keystore required for signed Play release)"
}
