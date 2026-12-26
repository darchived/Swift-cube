package com.example.cloud

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

/**
 * Structured Firestore error logger matching the zero-trust error reporting contract.
 * Always call this when catching Firestore failures; never swallow rule or network errors silently.
 */
fun handleFirestoreError(
    exception: Throwable,
    operationType: OperationType,
    path: String?,
): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val currentUser = runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull()

    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

/**
 * User-friendly message mapping for Firestore exceptions without exposing raw debug JSON.
 */
fun formatFirestoreUserMessage(exception: Throwable, fallback: String): String {
    val fs = generateSequence(exception) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()
    val msg = fs?.message.orEmpty().lowercase()
    return when {
        "quota exceeded" in msg ->
            "Cloud database daily free-tier quota exceeded. Changes stay saved locally and quota resets tomorrow."
        fs?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED ->
            "Permission denied by cloud security rules. Please sign in again and retry."
        fs?.code == FirebaseFirestoreException.Code.UNAVAILABLE ->
            "Cloud service is currently unreachable. Your local data is safe and will sync when back online."
        fs?.code == FirebaseFirestoreException.Code.UNAUTHENTICATED ->
            "Your session expired. Sign in with Google again to sync."
        fs?.code == FirebaseFirestoreException.Code.ALREADY_EXISTS ->
            "That username or record already exists. Try a different choice."
        else -> fs?.localizedMessage ?: exception.localizedMessage ?: fallback
    }
}
