package com.example.cloud

/**
 * Explicit 4-state backend connectivity and configuration status for SWIFT CUBE.
 * Eliminates ambiguous "Not connected yet" / "BACKEND NOT CONNECTED" copy.
 */
enum class BackendStatus(val label: String) {
    CONNECTED("Connected"),
    OFFLINE("Offline"),
    NOT_CONFIGURED("Not configured"),
    AUTH_UNAVAILABLE("Authentication unavailable"),
}

data class BackendDiagnostics(
    val status: BackendStatus,
    val detailMessage: String,
    val isDiagnosticPackage: Boolean = false,
    val firebaseAppInitialized: Boolean = false,
    val firestoreAvailable: Boolean = false,
    val authAvailable: Boolean = false,
    val isOnline: Boolean = false,
) {
    val shortLabel: String get() = status.label

    val badgeTitle: String
        get() = when (status) {
            BackendStatus.CONNECTED -> "BACKEND CONNECTED"
            BackendStatus.OFFLINE -> "BACKEND OFFLINE"
            BackendStatus.NOT_CONFIGURED -> "FIREBASE NOT CONFIGURED"
            BackendStatus.AUTH_UNAVAILABLE -> "AUTHENTICATION UNAVAILABLE"
        }
}

fun resolveBackendDiagnostics(
    packageName: String,
    firebaseAppInitialized: Boolean,
    firestoreAvailable: Boolean,
    authAvailable: Boolean,
    isOnline: Boolean,
    availabilityReason: String? = null,
): BackendDiagnostics {
    val isDiagnostic = packageName.endsWith(".diagnostic")
    val status = when {
        !firebaseAppInitialized -> BackendStatus.NOT_CONFIGURED
        !authAvailable -> BackendStatus.AUTH_UNAVAILABLE
        !isOnline -> BackendStatus.OFFLINE
        else -> BackendStatus.CONNECTED
    }

    val detail = when (status) {
        BackendStatus.CONNECTED -> {
            if (firestoreAvailable) {
                "Google Sign-In and Cloud Firestore are connected and online."
            } else {
                "Google Sign-In is connected and online. Firestore cache is active locally."
            }
        }
        BackendStatus.OFFLINE -> {
            "No internet connection detected. Local timer, cube tools, and offline Firestore cache remain available."
        }
        BackendStatus.NOT_CONFIGURED -> {
            availabilityReason?.takeIf { it.isNotBlank() }
                ?: if (isDiagnostic) {
                    "Side-by-side diagnostic package ($packageName) has no matching Firebase app configuration; local Guest Mode is active."
                } else {
                    "Firebase is not configured for $packageName. Local Guest Mode works fully offline."
                }
        }
        BackendStatus.AUTH_UNAVAILABLE -> {
            availabilityReason?.takeIf { it.isNotBlank() }
                ?: "Firebase initialized, but Google Sign-In / Authentication is unavailable in this build. Local Guest Mode remains active."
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
    )
}
