package com.example.cloud

/**
 * Explicit 6-state backend connectivity and authentication status for SWIFT CUBE.
 * Guarantees the UI never falsely claims "Connected" before verified sign-in,
 * and never reports "Not configured" when Firebase IS configured.
 */
enum class BackendStatus(val label: String) {
    CONNECTED("Connected"),
    CONNECTING("Connecting"),
    OFFLINE("Offline"),
    CONFIGURATION_MISSING("Configuration missing"),
    AUTHENTICATION_REQUIRED("Authentication required"),
    AUTHENTICATION_FAILED("Authentication failed"),
}

data class BackendDiagnostics(
    val status: BackendStatus,
    val detailMessage: String,
    val isDiagnosticPackage: Boolean = false,
    val firebaseAppInitialized: Boolean = false,
    val firestoreAvailable: Boolean = false,
    val authAvailable: Boolean = false,
    val isOnline: Boolean = false,
    val isAuthenticated: Boolean = false,
    val isConnecting: Boolean = false,
    val lastAuthFailure: String? = null,
) {
    val shortLabel: String get() = status.label

    val badgeTitle: String
        get() = when (status) {
            BackendStatus.CONNECTED -> "BACKEND CONNECTED"
            BackendStatus.CONNECTING -> "CONNECTING TO BACKEND"
            BackendStatus.OFFLINE -> "BACKEND OFFLINE"
            BackendStatus.CONFIGURATION_MISSING -> "CONFIGURATION MISSING"
            BackendStatus.AUTHENTICATION_REQUIRED -> "AUTHENTICATION REQUIRED"
            BackendStatus.AUTHENTICATION_FAILED -> "AUTHENTICATION FAILED"
        }
}

fun resolveBackendDiagnostics(
    packageName: String,
    firebaseAppInitialized: Boolean,
    firestoreAvailable: Boolean,
    authAvailable: Boolean,
    isOnline: Boolean,
    isAuthenticated: Boolean = false,
    isConnecting: Boolean = false,
    lastAuthFailure: String? = null,
    availabilityReason: String? = null,
): BackendDiagnostics {
    val isDiagnostic = packageName.endsWith(".diagnostic")
    val cleanAuthFailure = lastAuthFailure?.takeIf { it.isNotBlank() }

    val status = when {
        !firebaseAppInitialized -> BackendStatus.CONFIGURATION_MISSING
        !authAvailable -> BackendStatus.AUTHENTICATION_FAILED
        cleanAuthFailure != null && !isAuthenticated -> BackendStatus.AUTHENTICATION_FAILED
        isConnecting -> BackendStatus.CONNECTING
        !isOnline -> BackendStatus.OFFLINE
        !isAuthenticated -> BackendStatus.AUTHENTICATION_REQUIRED
        else -> BackendStatus.CONNECTED
    }

    val detail = when (status) {
        BackendStatus.CONNECTED -> {
            if (firestoreAvailable) {
                "Signed in with Google. Cloud Firestore sync and online backup are active."
            } else {
                "Signed in with Google. Firestore local cache active; cloud sync unavailable."
            }
        }
        BackendStatus.CONNECTING -> {
            "Connecting to Google Sign-In and Firebase backend…"
        }
        BackendStatus.OFFLINE -> {
            if (isAuthenticated) {
                "Offline. Your signed-in Google session and local solves stay queued until connection returns."
            } else {
                "Offline. Firebase is configured; local Guest Mode and offline timer/tools remain available."
            }
        }
        BackendStatus.CONFIGURATION_MISSING -> {
            availabilityReason?.takeIf { it.isNotBlank() }
                ?: if (isDiagnostic) {
                    "Side-by-side diagnostic package ($packageName) has no matching Firebase app configuration; local Guest Mode is active."
                } else {
                    "Firebase configuration is missing for $packageName (verify google-services.json and default_web_client_id). Local Guest Mode works offline."
                }
        }
        BackendStatus.AUTHENTICATION_REQUIRED -> {
            "Firebase is configured and online. Sign in with Google to enable Cloud Firestore sync, or continue in Guest Mode."
        }
        BackendStatus.AUTHENTICATION_FAILED -> {
            cleanAuthFailure
                ?: availabilityReason?.takeIf { it.isNotBlank() }
                ?: "Google Sign-In / Firebase Authentication failed. Retry Google Sign-In or continue in Guest Mode."
        }
    }

    return BackendDiagnostics(
        status = status,
        detailMessage = detail,
        isDiagnosticPackage = isDiagnostic,
        firebaseAppInitialized = firebaseAppInitialized,
        firestoreAvailable = firestoreAvailable,
        authAvailable = authAvailable,
        isOnline = isOnline,
        isAuthenticated = isAuthenticated,
        isConnecting = isConnecting,
        lastAuthFailure = cleanAuthFailure,
    )
}
