package com.example.core

import com.example.BuildConfig

object AppVersion {
    val versionCode: Int = BuildConfig.VERSION_CODE
    val versionName: String = BuildConfig.VERSION_NAME
    val displayVersion: String = BuildConfig.DISPLAY_VERSION
    val applicationId: String = BuildConfig.APPLICATION_ID
    const val PUBLISHER = "ST3RLIGHT"
    const val TEAM = "STARDEVS"
    const val RELEASE_VERSION = "v1.0.1 beta"
    const val CURRENT_PHASE = "Phase 9 — Full Audit, Repair & Beta Release"
    const val RELEASE_STATUS = "Debug build verified; production signing & device install pending"
}
