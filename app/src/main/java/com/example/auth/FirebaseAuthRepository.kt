package com.example.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.example.cloud.CloudUserProfile
import com.example.cloud.SwiftCubeCloudRepository
import com.example.cloud.formatFirestoreUserMessage
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.Locale

private const val AUTH_TAG = "Auth"

/**
 * Unwraps Compose ContextThemeWrapper / AlertDialog / ModalBottomSheet wrappers safely
 * to locate the host [Activity] required by Jetpack [CredentialManager].
 */
tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Real Firebase Authentication repository using Jetpack Credential Manager with Google Sign-In
 * exclusively (the authentication method provisioned for this project).
 *
 * Email/Password sign-in, SMTP email verification links, and username-to-email password reset
 * are NOT provisioned by this environment and therefore return transparent
 * [AuthResult.BackendUnavailable] messages rather than faking success.
 */
class FirebaseAuthRepository(
    context: Context,
    private val cloudRepository: SwiftCubeCloudRepository?,
) : AuthRepository {

    private val appContext = context.applicationContext
    private val auth: FirebaseAuth by lazy { Firebase.auth }
    private val credentialManager: CredentialManager by lazy { CredentialManager.create(appContext) }

    @Volatile
    private var cachedCloudProfile: CloudUserProfile? = null

    override val isBackendConfigured: Boolean
        get() = resolveDefaultWebClientId() != null

    override val statusNotice: String
        get() = if (resolveDefaultWebClientId() != null) {
            "Firebase Auth (Google Sign-In) is ready. Continue with Google for cloud sync or use Guest Mode offline."
        } else {
            "Google Sign-In OAuth client (default_web_client_id) is missing in this build."
        }

    fun observeAuthState(onChanged: (AccountProfile?) -> Unit): () -> Unit {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            val user = firebaseAuth.currentUser
            if (user == null) {
                cachedCloudProfile = null
                onChanged(null)
            } else {
                onChanged(buildFallbackAccountProfile(user.uid, user.email, user.displayName, user.isEmailVerified))
            }
        }
        auth.addAuthStateListener(listener)
        return { auth.removeAuthStateListener(listener) }
    }

    override fun currentUser(): AccountProfile? {
        val user = auth.currentUser ?: return null
        val cloud = cachedCloudProfile?.takeIf { it.userId == user.uid }
        return cloud?.toAccountProfile()
            ?: buildFallbackAccountProfile(user.uid, user.email, user.displayName, user.isEmailVerified)
    }

    fun currentCloudProfile(): CloudUserProfile? {
        val uid = auth.currentUser?.uid ?: return null
        return cachedCloudProfile?.takeIf { it.userId == uid }
    }

    /**
     * Refreshes the owner's Firestore profile document from the provisioned named database.
     */
    suspend fun refreshCloudProfile(): CloudUserProfile? {
        val uid = auth.currentUser?.uid ?: return null
        val repo = cloudRepository ?: return null
        val result = repo.fetchUserProfile(uid)
        val profile = result.getOrNull()
        if (profile != null) {
            cachedCloudProfile = profile
        }
        return profile
    }

    /**
     * Silent auto-sign-in attempt on startup using [GetGoogleIdOption] in its own request.
     * Fails quietly without disrupting users who prefer Guest mode.
     */
    suspend fun attemptSilentGoogleSignIn(activity: Activity): AuthResult? {
        if (auth.currentUser != null) {
            val profile = refreshCloudProfile()
            return if (profile != null) {
                AuthResult.Authenticated(profile.toAccountProfile())
            } else {
                currentUser()?.let { AuthResult.Authenticated(it) }
            }
        }
        val clientId = resolveDefaultWebClientId()
            ?: return null
        return try {
            val option = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(true)
                .setServerClientId(clientId)
                .setAutoSelectEnabled(true)
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(option)
                .build()
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val idToken = GoogleIdTokenCredential.createFrom(cred.data).idToken
                auth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await()
                resolveSignedInGoogleProfile()
            } else {
                null
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: NoCredentialException) {
            null
        } catch (e: Exception) {
            Log.d(AUTH_TAG, "Silent Google Sign-In unavailable: ${e.message}")
            null
        }
    }

    /**
     * Interactive Google Sign-In using [GetSignInWithGoogleOption] with exactly one option
     * per [GetCredentialRequest]. Signs into Firebase Auth immediately and either loads the
     * existing Firestore profile or triggers first-time username/profile registration.
     */
    suspend fun signInWithGoogleInteractive(activity: Activity): InteractiveGoogleAuthOutcome {
        val clientId = resolveDefaultWebClientId()
            ?: return InteractiveGoogleAuthOutcome.Failure(
                "Google Sign-In configuration missing: default_web_client_id not found in package ${appContext.packageName}.",
            )
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()
        return try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val googleCred = GoogleIdTokenCredential.createFrom(cred.data)
                val firebaseResult = auth.signInWithCredential(
                    GoogleAuthProvider.getCredential(googleCred.idToken, null),
                ).await()
                val user = firebaseResult.user
                    ?: return InteractiveGoogleAuthOutcome.Failure("Google Sign-In did not return a Firebase user.")

                val repo = cloudRepository
                if (repo == null) {
                    return InteractiveGoogleAuthOutcome.SignedIn(
                        buildFallbackAccountProfile(
                            uid = user.uid,
                            email = user.email,
                            displayName = user.displayName ?: googleCred.displayName,
                            emailVerified = user.isEmailVerified,
                        ),
                    )
                }

                val existingProfile = refreshCloudProfile()
                if (existingProfile != null) {
                    InteractiveGoogleAuthOutcome.SignedIn(existingProfile.toAccountProfile())
                } else {
                    InteractiveGoogleAuthOutcome.NeedsProfileSetup(
                        identity = GoogleIdentity(
                            providerToken = googleCred.idToken,
                            email = user.email.orEmpty(),
                            suggestedDisplayName = user.displayName.orEmpty().ifBlank { googleCred.displayName.orEmpty() },
                        ),
                    )
                }
            } else {
                InteractiveGoogleAuthOutcome.Failure("Unexpected credential type returned by Android.")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w(AUTH_TAG, "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            InteractiveGoogleAuthOutcome.Cancelled
        } catch (e: NoCredentialException) {
            Log.w(AUTH_TAG, "No Google credentials available on device: ${e.message}", e)
            InteractiveGoogleAuthOutcome.Failure(
                "No Google account is signed in on this device or Google Play Services rejected the app signing SHA-1 fingerprint.",
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(AUTH_TAG, "Google Sign-In failed", e)
            val detail = e.localizedMessage?.takeIf { it.isNotBlank() } ?: e::class.simpleName.orEmpty()
            val hint = if (detail.contains("developer error", ignoreCase = true) ||
                detail.contains("10", ignoreCase = true) ||
                detail.contains("28444", ignoreCase = true)
            ) {
                " (Ensure this APK's signing SHA-1 matches Firebase google-services.json)."
            } else {
                ""
            }
            InteractiveGoogleAuthOutcome.Failure("Google Sign-In failed: $detail$hint")
        }
    }

    private suspend fun resolveSignedInGoogleProfile(): AuthResult? {
        val user = auth.currentUser ?: return null
        val existing = refreshCloudProfile()
        return if (existing != null) {
            AuthResult.Authenticated(existing.toAccountProfile())
        } else {
            AuthResult.Authenticated(
                buildFallbackAccountProfile(user.uid, user.email, user.displayName, user.isEmailVerified),
            )
        }
    }

    suspend fun updateDisplayName(newDisplayName: String): Result<String> {
        val clean = newDisplayName.trim().take(40)
        if (clean.length < 2) {
            return Result.failure(IllegalArgumentException("Display name must be at least 2 characters."))
        }
        val repo = cloudRepository
            ?: return Result.failure(IllegalStateException("Cloud Firestore is unavailable on this device."))
        return repo.updateProfileFields(displayName = clean).map {
            cachedCloudProfile = cachedCloudProfile?.copy(displayName = clean)
            clean
        }
    }

    suspend fun changeUsername(newUsername: String): Result<String> {
        val repo = cloudRepository
            ?: return Result.failure(IllegalStateException("Cloud Firestore is unavailable on this device."))
        val oldUsername = cachedCloudProfile?.username ?: currentUser()?.username.orEmpty()
        return repo.changeUsername(oldUsername, newUsername).map { updated ->
            cachedCloudProfile = cachedCloudProfile?.copy(
                username = updated,
                usernameLower = updated.lowercase(Locale.ROOT),
            )
            updated
        }
    }

    suspend fun updateNotificationsEnabled(enabled: Boolean): Result<Boolean> {
        val repo = cloudRepository
            ?: return Result.failure(IllegalStateException("Cloud Firestore is unavailable on this device."))
        return repo.updateProfileFields(notificationsEnabled = enabled).map {
            cachedCloudProfile = cachedCloudProfile?.copy(notificationsEnabled = enabled)
            enabled
        }
    }

    suspend fun deleteCurrentAccount(): AccountDeletionOutcome {
        val user = auth.currentUser ?: return AccountDeletionOutcome.Failure("No signed-in account.")
        val usernameToRelease = cachedCloudProfile?.username
        return try {
            val repo = cloudRepository
            if (repo != null) {
                val cloudDelete = repo.deleteAllUserCloudData(usernameToRelease)
                if (cloudDelete.isFailure) {
                    return AccountDeletionOutcome.Failure(
                        formatFirestoreUserMessage(
                            cloudDelete.exceptionOrNull()!!,
                            "Failed to remove cloud profile data.",
                        ),
                    )
                }
            }
            user.delete().await()
            withContext(NonCancellable) {
                runCatching { credentialManager.clearCredentialState(ClearCredentialStateRequest()) }
                cachedCloudProfile = null
                auth.signOut()
            }
            AccountDeletionOutcome.Deleted
        } catch (_: FirebaseAuthRecentLoginRequiredException) {
            AccountDeletionOutcome.RecentLoginRequired(
                "For security, sign out and sign back in with Google before permanently deleting your account.",
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(AUTH_TAG, "Account deletion failed", e)
            AccountDeletionOutcome.Failure(e.localizedMessage ?: "Account deletion failed.")
        }
    }

    // ---- AuthRepository interface ----

    override suspend fun signInWithEmail(email: String, password: String): AuthResult =
        AuthResult.BackendUnavailable(
            "Email/Password sign-in is not enabled in this environment (Google Sign-In is provisioned). Use Continue with Google, or enable Email/Password inside the Firebase Console.",
        )

    override suspend fun registerWithEmail(
        email: String,
        username: String,
        languageCode: String,
        password: String,
    ): AuthResult =
        AuthResult.BackendUnavailable(
            "Email/Password registration and SMTP activation links are not enabled in this environment. Use Continue with Google for a verified cloud account.",
        )

    override suspend fun signInWithGoogle(): AuthResult =
        AuthResult.Failure("Use the Google Sign-In button so Android Credential Manager can open with an Activity context.")

    override suspend fun selectGoogleAccount(): GoogleSelectionResult =
        GoogleSelectionResult.Unavailable(
            "Use the interactive Continue with Google button to launch Credential Manager.",
        )

    override suspend fun completeGoogleRegistration(
        identity: GoogleIdentity,
        displayName: String,
        username: String,
        optionalPassword: String?,
    ): AuthResult {
        val user = auth.currentUser
            ?: return AuthResult.Failure("Please sign in with Google first.")
        val repo = cloudRepository
            ?: return AuthResult.Failure("Cloud Firestore is unavailable; signed in locally without cloud profile sync.")
        val result = repo.reserveUsernameAndCreateProfile(
            username = username,
            displayName = displayName,
            email = user.email,
            emailVerified = user.isEmailVerified,
            languageCode = "en",
            preferredEvent = "3×3×3",
            preferredMethod = "Beginner",
            themeMode = "system",
        )
        return result.fold(
            onSuccess = { profile ->
                cachedCloudProfile = profile
                AuthResult.Authenticated(profile.toAccountProfile())
            },
            onFailure = { err ->
                AuthResult.Failure(formatFirestoreUserMessage(err, "Could not save your profile."))
            },
        )
    }

    override suspend fun sendPasswordReset(username: String): AuthResult =
        AuthResult.BackendUnavailable(
            "Password reset emails require Email/Password Auth and SMTP delivery, which are not enabled in this environment. Google-linked accounts are managed directly through your Google account settings.",
        )

    override suspend fun verifyActivationLink(token: String): AuthResult =
        AuthResult.BackendUnavailable(
            "Email activation links require SMTP backend provisioning, which is not enabled here. Google Sign-In verifies your email automatically.",
        )

    override suspend fun resendActivationLink(email: String): AuthResult =
        AuthResult.BackendUnavailable(
            "Activation links are not enabled in this environment. Use Continue with Google.",
        )

    override suspend fun signOut() {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(AUTH_TAG, "Failed to clear credential state: ${e.message}")
            } finally {
                cachedCloudProfile = null
                auth.signOut()
            }
        }
    }

    private fun buildFallbackAccountProfile(
        uid: String,
        email: String?,
        displayName: String?,
        emailVerified: Boolean,
    ): AccountProfile {
        val fallbackName = displayName?.filter { it.isLetterOrDigit() || it == '_' }
            ?.take(AuthValidators.USERNAME_MAX_LENGTH)
            ?.ifBlank { null }
            ?: email?.substringBefore('@')?.filter { it.isLetterOrDigit() || it == '_' }
                ?.take(AuthValidators.USERNAME_MAX_LENGTH)
                ?.ifBlank { null }
            ?: "cuber"
        return AccountProfile(
            uid = uid,
            email = email.orEmpty(),
            username = fallbackName,
            languageCode = "en",
            emailVerified = emailVerified,
            provider = AuthProviderType.GOOGLE,
        )
    }

    private fun resolveDefaultWebClientId(): String? {
        val resId = appContext.resources.getIdentifier("default_web_client_id", "string", appContext.packageName)
        if (resId == 0) return null
        return runCatching { appContext.getString(resId) }.getOrNull()?.takeIf { it.isNotBlank() }
    }
}

sealed class InteractiveGoogleAuthOutcome {
    data class SignedIn(val profile: AccountProfile) : InteractiveGoogleAuthOutcome()
    data class NeedsProfileSetup(val identity: GoogleIdentity) : InteractiveGoogleAuthOutcome()
    data object Cancelled : InteractiveGoogleAuthOutcome()
    data class Failure(val message: String) : InteractiveGoogleAuthOutcome()
}

sealed class AccountDeletionOutcome {
    data object Deleted : AccountDeletionOutcome()
    data class RecentLoginRequired(val message: String) : AccountDeletionOutcome()
    data class Failure(val message: String) : AccountDeletionOutcome()
}
