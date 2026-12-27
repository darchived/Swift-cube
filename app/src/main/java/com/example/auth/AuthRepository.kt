package com.example.auth

/**
 * Backend-agnostic authentication contract for SWIFT CUBE.
 *
 * When Firebase Authentication and Credential Manager (Google Sign-In) are provisioned,
 * replace [UnconfiguredAuthRepository] with the real Firebase-backed implementation.
 * Implementations must never fabricate authentication success or accept arbitrary credentials.
 */
interface AuthRepository {
    val isBackendConfigured: Boolean
    val statusNotice: String

    fun currentUser(): AccountProfile?

    suspend fun signInWithEmail(email: String, password: String): AuthResult

    suspend fun registerWithEmail(
        email: String,
        username: String,
        languageCode: String,
        password: String,
    ): AuthResult

    suspend fun signInWithGoogle(): AuthResult

    suspend fun selectGoogleAccount(): GoogleSelectionResult

    suspend fun completeGoogleRegistration(
        identity: GoogleIdentity,
        displayName: String,
        username: String,
        optionalPassword: String?,
    ): AuthResult

    suspend fun sendPasswordReset(username: String): AuthResult

    suspend fun verifyActivationLink(token: String): AuthResult

    suspend fun resendActivationLink(email: String): AuthResult

    suspend fun signOut()
}

/**
 * Honest default implementation used when Firebase has not been provisioned yet.
 * Rejects every online authentication action transparently instead of faking success.
 */
class UnconfiguredAuthRepository(
    customStatusNotice: String? = null,
) : AuthRepository {
    override val isBackendConfigured: Boolean = false
    override val statusNotice: String =
        customStatusNotice?.takeIf { it.isNotBlank() }
            ?: "Online authentication is not connected yet. Firebase Auth must be configured before sign-in, account creation, email activation links, or Google Sign-In can work. You can continue as a guest to use local features."

    override fun currentUser(): AccountProfile? = null

    override suspend fun signInWithEmail(email: String, password: String): AuthResult =
        AuthResult.BackendUnavailable(
            "Online sign-in is not connected yet. No credentials were verified or saved. Use Continue as Guest for local access.",
        )

    override suspend fun registerWithEmail(
        email: String,
        username: String,
        languageCode: String,
        password: String,
    ): AuthResult =
        AuthResult.BackendUnavailable(
            "Account creation and expiring email activation links require Firebase Authentication, which is not connected in this build. No account was created and your password was not stored.",
        )

    override suspend fun signInWithGoogle(): AuthResult =
        AuthResult.BackendUnavailable(
            "Google Sign-In is not connected yet. Configure Firebase Auth and Credential Manager before using provider sign-in.",
        )

    override suspend fun selectGoogleAccount(): GoogleSelectionResult =
        GoogleSelectionResult.Unavailable(
            "Android Google account selection requires Credential Manager and a configured OAuth client, which are not connected in this build. No Google accounts were read or stored.",
        )

    override suspend fun completeGoogleRegistration(
        identity: GoogleIdentity,
        displayName: String,
        username: String,
        optionalPassword: String?,
    ): AuthResult =
        AuthResult.BackendUnavailable(
            "Creating a Google-linked SWIFT account requires Firebase Authentication, which is not connected in this build. No account or password was saved.",
        )

    override suspend fun sendPasswordReset(username: String): AuthResult =
        AuthResult.BackendUnavailable(
            "Online password recovery is not connected yet. No email was sent, no reset link was generated, and no registered email addresses were accessed or exposed.",
        )

    override suspend fun verifyActivationLink(token: String): AuthResult {
        if (token.isBlank()) {
            return AuthResult.ActivationChecked(
                status = ActivationLinkStatus.INVALID,
                message = "Activation link is missing or invalid.",
            )
        }
        return AuthResult.BackendUnavailable(
            "Email activation link verification requires Firebase Authentication, which is not connected in this build.",
        )
    }

    override suspend fun resendActivationLink(email: String): AuthResult =
        AuthResult.BackendUnavailable(
            "Activation links cannot be sent until Firebase Authentication is connected.",
        )

    override suspend fun signOut() {
        // No active backend session to clear.
    }
}
