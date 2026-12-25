package com.example.auth

/**
 * Persisted local session mode, strictly separated from onboarding completion.
 *
 * NOTE: [AUTHENTICATED] is only honored at runtime when [AuthRepository.currentUser]
 * confirms an active verified backend session. Local preferences alone can never
 * fabricate an authenticated session.
 */
enum class SessionMode(val storageKey: String) {
    LOGGED_OUT("logged_out"),
    GUEST("guest"),
    AUTHENTICATED("authenticated"),
    ;

    companion object {
        fun fromStorageKey(key: String?): SessionMode =
            entries.firstOrNull { it.storageKey == key } ?: LOGGED_OUT
    }
}

/**
 * Explicit top-level application flow states separating onboarding, authentication,
 * guest access, and dashboard entry.
 */
sealed class AppFlowState {
    data object Loading : AppFlowState()
    data object FirstLaunch : AppFlowState()
    data class Onboarding(val isReplay: Boolean = false) : AppFlowState()
    data object AuthenticationEntry : AppFlowState()
    data object SigningIn : AppFlowState()
    data object Registering : AppFlowState()
    data object ForgotPassword : AppFlowState()
    data class GoogleRegistration(val identity: GoogleIdentity) : AppFlowState()
    data class EmailVerificationPending(
        val email: String,
        val status: ActivationLinkStatus = ActivationLinkStatus.PENDING,
        val message: String? = null,
    ) : AppFlowState()
    data object Guest : AppFlowState()
    data class Authenticated(val profile: AccountProfile) : AppFlowState()
    data object LoggedOut : AppFlowState()
}

data class GoogleIdentity(
    val providerToken: String,
    val email: String,
    val suggestedDisplayName: String = "",
)

sealed class GoogleSelectionResult {
    data class Selected(val identity: GoogleIdentity) : GoogleSelectionResult()
    data object Cancelled : GoogleSelectionResult()
    data class Unavailable(val message: String) : GoogleSelectionResult()
    data class Error(val message: String) : GoogleSelectionResult()
}

data class AccountProfile(
    val uid: String,
    val email: String,
    val username: String,
    val languageCode: String,
    val emailVerified: Boolean,
    val provider: AuthProviderType,
)

enum class AuthProviderType {
    EMAIL_PASSWORD,
    GOOGLE,
}

enum class ActivationLinkStatus {
    PENDING,
    VERIFIED,
    ALREADY_VERIFIED,
    EXPIRED,
    INVALID,
    ALREADY_USED,
}

data class SupportedLanguage(
    val code: String,
    val displayName: String,
    val nativeName: String,
)

object RegistrationLanguages {
    const val DEFAULT_CODE = "en"

    val all: List<SupportedLanguage> = listOf(
        SupportedLanguage("en", "English", "English"),
        SupportedLanguage("es", "Spanish", "Español"),
        SupportedLanguage("fr", "French", "Français"),
        SupportedLanguage("de", "German", "Deutsch"),
        SupportedLanguage("pt", "Portuguese", "Português"),
        SupportedLanguage("ja", "Japanese", "日本語"),
        SupportedLanguage("ko", "Korean", "한국어"),
        SupportedLanguage("zh", "Chinese (Simplified)", "简体中文"),
        SupportedLanguage("hi", "Hindi", "हिन्दी"),
        SupportedLanguage("id", "Indonesian", "Bahasa Indonesia"),
    )

    fun findByCode(code: String): SupportedLanguage =
        all.firstOrNull { it.code == code } ?: all.first()
}

sealed class AuthResult {
    data class Authenticated(val profile: AccountProfile) : AuthResult()
    data class ActivationLinkSent(val email: String) : AuthResult()
    data class PasswordResetSent(val email: String) : AuthResult()
    data class PasswordResetInstructions(
        val username: String,
        val instructions: String,
    ) : AuthResult()
    data class ActivationChecked(
        val status: ActivationLinkStatus,
        val message: String,
        val profile: AccountProfile? = null,
    ) : AuthResult()
    data class BackendUnavailable(val message: String) : AuthResult()
    data class Failure(val message: String) : AuthResult()
}

/**
 * Contract for migrating local guest solves and settings into an authenticated cloud account
 * once Firebase is provisioned in a later phase. Never overwrites existing cloud records.
 */
interface GuestDataMigrationHook {
    suspend fun hasLocalGuestData(): Boolean
    suspend fun mergeIntoAccount(uid: String)
}
