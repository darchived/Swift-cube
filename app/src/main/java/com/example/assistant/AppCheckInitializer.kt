package com.example.assistant

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory

private const val APP_CHECK_TAG = "AppCheckInit"

private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

/**
 * Structured outcome of optional Firebase + App Check startup initialization.
 */
data class AppCheckInitResult(
    val firebaseInitialized: Boolean,
    val appCheckConfigured: Boolean,
    val reason: String,
)

/**
 * Configures Firebase App Check before any Compose UI, ViewModel, or Firebase call.
 * MUST be invoked from MainActivity.onCreate(savedInstanceState) with the launch intent,
 * NEVER from Application.onCreate().
 *
 * Returns cleanly when Firebase config is missing or unsupported (e.g., side-by-side
 * `.diagnostic` package builds) so local features always remain launchable.
 */
fun configureAppCheck(context: Context, intent: Intent?): AppCheckInitResult {
    return try {
        val firebaseApp: FirebaseApp = FirebaseApp.getApps(context).firstOrNull()
            ?: FirebaseApp.initializeApp(context)
            ?: return AppCheckInitResult(
                firebaseInitialized = false,
                appCheckConfigured = false,
                reason = "Firebase is not configured for package ${context.packageName}. Running in local-only mode.",
            ).also {
                Log.w(APP_CHECK_TAG, it.reason)
            }

        if (BuildConfig.DEBUG) {
            val debugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)
            if (!debugToken.isNullOrEmpty()) {
                val persistenceKey = firebaseApp.persistenceKey
                val prefs = context.getSharedPreferences(
                    "$DEBUG_STORE_PREFIX$persistenceKey",
                    Context.MODE_PRIVATE,
                )
                // Synchronous commit() is required so the secret is persisted before provider init.
                prefs.edit()
                    .putString(DEBUG_SECRET_KEY, debugToken)
                    .commit()
                Log.d(APP_CHECK_TAG, "App Check debug secret configured successfully.")
            } else {
                Log.w(APP_CHECK_TAG, "No debug token found in Intent extra.")
            }

            FirebaseAppCheck.getInstance(firebaseApp).installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance(),
            )
            Log.d(APP_CHECK_TAG, "DebugAppCheckProviderFactory installed.")
            AppCheckInitResult(
                firebaseInitialized = true,
                appCheckConfigured = true,
                reason = "Debug App Check provider installed.",
            )
        } else {
            val resId = context.resources.getIdentifier(RECAPTCHA_SITE_KEY_RES, "string", context.packageName)
            if (resId != 0) {
                val siteKey = context.getString(resId)
                if (siteKey.isNotBlank()) {
                    FirebaseAppCheck.getInstance(firebaseApp).installAppCheckProviderFactory(
                        RecaptchaAppCheckProviderFactory.getInstance(siteKey),
                    )
                    Log.d(APP_CHECK_TAG, "RecaptchaAppCheckProviderFactory installed.")
                    AppCheckInitResult(
                        firebaseInitialized = true,
                        appCheckConfigured = true,
                        reason = "reCAPTCHA App Check provider installed.",
                    )
                } else {
                    Log.e(APP_CHECK_TAG, "recaptcha_site_key resource string is blank.")
                    AppCheckInitResult(
                        firebaseInitialized = true,
                        appCheckConfigured = false,
                        reason = "App Check site key is blank; cloud attestation may reject requests.",
                    )
                }
            } else {
                Log.e(APP_CHECK_TAG, "recaptcha_site_key string resource not found in package.")
                AppCheckInitResult(
                    firebaseInitialized = true,
                    appCheckConfigured = false,
                    reason = "App Check site key resource missing; cloud attestation may reject requests.",
                )
            }
        }
    } catch (t: Throwable) {
        val detail = t.message?.take(120) ?: t::class.simpleName.orEmpty()
        Log.e(APP_CHECK_TAG, "Failed to initialize Firebase App Check safely: $detail", t)
        AppCheckInitResult(
            firebaseInitialized = false,
            appCheckConfigured = false,
            reason = "Firebase initialization unavailable ($detail). Running in local-only mode.",
        )
    }
}
