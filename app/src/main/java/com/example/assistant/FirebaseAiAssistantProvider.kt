package com.example.assistant

import android.util.Log
import com.example.cloud.CloudAssistantUsage
import com.example.cloud.CloudSyncKeys
import com.example.cloud.ConnectivityObserver
import com.example.cloud.SwiftCubeCloudRepository
import com.example.model.PlatformModules
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val AI_TAG = "SwiftCubeAI"
private const val PRIMARY_MODEL_NAME = "gemini-4-hydrogen"
private const val FALLBACK_MODEL_NAME = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

/**
 * Classifies server error messages for transient failover eligibility.
 * Failover is strictly restricted to HTTP 429/503/504 and transient overload/quota phrases —
 * NEVER HTTP 400 invalid requests or HTTP 401/403 App Check errors.
 */
fun isTransientServerErrorMessage(rawMessage: String?): Boolean {
    val message = rawMessage.orEmpty().lowercase()
    if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
        return false
    }
    return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
        TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
}

/**
 * Classifies Firebase AI exceptions for transient failover eligibility.
 * Failover is strictly restricted to timeout, HTTP 429/quota, and HTTP 503/504 errors —
 * NEVER HTTP 400 invalid requests, HTTP 401/403 App Check errors, or cancellation.
 */
fun isTransientAiFailure(e: Exception): Boolean {
    if (e is RequestTimeoutException || e is QuotaExceededException) {
        return true
    }
    if (e is ServerException) {
        return isTransientServerErrorMessage(e.message)
    }
    return false
}

/**
 * Streaming-capable reply wrapper reporting which model (or offline fallback) answered.
 */
data class AiStreamOutcome(
    val reply: AssistantReply,
    val modelTag: String,
    val fallbackReason: String? = null,
    val dailyUsed: Long? = null,
    val dailyLimit: Long = CloudAssistantUsage.DEFAULT_DAILY_AI_LIMIT,
)

/**
 * Online AI Assistant powered by Firebase AI Logic (`Firebase.ai`) + App Check.
 * Uses `gemini-4-hydrogen` (`ThinkingLevel.LOW`, 25s timeout) with automatic transient
 * failover to `gemini-3.5-flash-lite` (`ThinkingLevel.MINIMAL`, 35s timeout), plus seamless
 * fallback to [OfflineSpeedcubingAssistantProvider] with honest labeling whenever offline,
 * quota-capped, or encountering an attestation/server error.
 */
class FirebaseAiAssistantProvider(
    private val connectivityObserver: ConnectivityObserver,
    private val cloudRepository: SwiftCubeCloudRepository? = null,
    private val offlineFallback: OfflineSpeedcubingAssistantProvider = OfflineSpeedcubingAssistantProvider(),
) : AssistantProvider {

    override val modeLabel: String = "Online AI (Gemini) + Offline Help fallback"
    override val isCloudConnected: Boolean = true

    val suggestedTopics: List<String> = listOf(
        "What if this edge is flipped?",
        "What if the corner is twisted?",
    ) + offlineFallback.suggestedTopics

    private fun sharedSystemInstruction(): Content = content {
        text(
            "You are SWIFT AI, the speedcubing coach built into SWIFT CUBE. " +
                "Be accurate, concise, encouraging, and honest. " +
                "Never fabricate solve times, averages, or cube states—only reference real values from the provided runtime context. " +
                "When verifying solver results vs general cubing guidance, clearly state what is verified from the solver context versus general intuition. " +
                "ZERO SPOILER POLICY: Whenever `inChallenge=true`, NEVER reveal exact move sequences, complete algorithms, or step-by-step challenge solutions; instead ask guiding conceptual questions about centers, AUF, triggers, or conjugates.",
        )
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = sharedSystemInstruction(),
        )

    // Lazy creation avoids Firebase initialization errors before App Check or in JVM tests.
    private val primaryModel: GenerativeModel by lazy {
        createModel(modelName = PRIMARY_MODEL_NAME, level = ThinkingLevel.LOW)
    }

    private val fallbackModel: GenerativeModel by lazy {
        createModel(modelName = FALLBACK_MODEL_NAME, level = ThinkingLevel.MINIMAL)
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel, String) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel, PRIMARY_MODEL_NAME) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(AI_TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(AI_TAG, "Primary model hit transient error; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel, FALLBACK_MODEL_NAME) }
    }

    override suspend fun respond(
        prompt: String,
        context: AssistantContextSnapshot,
    ): AssistantReply = respondStreaming(
        prompt = prompt,
        context = context,
        history = emptyList(),
        isAuthenticated = false,
        onPartialText = {},
    ).reply

    suspend fun respondStreaming(
        prompt: String,
        context: AssistantContextSnapshot,
        history: List<AssistantMessage>,
        isAuthenticated: Boolean,
        onPartialText: (String) -> Unit,
    ): AiStreamOutcome {
        val trimmed = prompt.trim()
        if (trimmed.isEmpty()) {
            val local = offlineFallback.respond(prompt, context)
            return AiStreamOutcome(reply = local, modelTag = "offline")
        }

        // Check live network connectivity before calling Gemini
        if (!connectivityObserver.isOnlineNow()) {
            val local = offlineFallback.respond(trimmed, context)
            return fallbackOutcome(
                local = local,
                reason = "You appear to be offline. Showing local Offline Help.",
            )
        }

        // Per-user daily quota guard when signed into Firestore
        var currentDailyUsed: Long? = null
        val dailyLimit = CloudAssistantUsage.DEFAULT_DAILY_AI_LIMIT
        if (isAuthenticated && cloudRepository != null) {
            val usage = cloudRepository.getDailyAiUsage(CloudSyncKeys.utcDateKey()).getOrNull()
            if (usage != null) {
                currentDailyUsed = usage.requestCount
                if (usage.requestCount >= usage.maxDailyLimit) {
                    val local = offlineFallback.respond(trimmed, context)
                    return fallbackOutcome(
                        local = local,
                        reason = "Daily online AI limit (${usage.maxDailyLimit}/day) reached. Resets at 00:00 UTC. Showing Offline Help.",
                        dailyUsed = usage.requestCount,
                        dailyLimit = usage.maxDailyLimit,
                    )
                }
            }
        }

        val chatHistory = history.takeLast(12).map { msg ->
            content(if (msg.role == AssistantRole.USER) "user" else "model") {
                text(msg.text.take(4000))
            }
        }
        val contextualPrompt = buildContextualPrompt(trimmed, context)

        return try {
            val (fullText, usedModel) = runWithFallback { model, modelTag ->
                val chat = model.startChat(history = chatHistory)
                val buffer = StringBuilder()
                chat.sendMessageStream(contextualPrompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        onPartialText(buffer.toString())
                    }
                }
                buffer.toString().trim() to modelTag
            }

            if (fullText.isBlank()) {
                val local = offlineFallback.respond(trimmed, context)
                return fallbackOutcome(
                    local = local,
                    reason = "Gemini returned an empty response. Showing Offline Help instead.",
                    dailyUsed = currentDailyUsed,
                    dailyLimit = dailyLimit,
                )
            }

            var updatedUsage = currentDailyUsed
            if (isAuthenticated && cloudRepository != null) {
                updatedUsage = cloudRepository.incrementDailyAiUsage(
                    dateKey = CloudSyncKeys.utcDateKey(),
                    maxDailyLimit = dailyLimit,
                ).getOrNull() ?: currentDailyUsed
            }

            AiStreamOutcome(
                reply = AssistantReply(
                    text = fullText,
                    actions = suggestQuickActions(trimmed, context),
                    isOfflineReply = false,
                ),
                modelTag = usedModel,
                fallbackReason = null,
                dailyUsed = updatedUsage,
                dailyLimit = dailyLimit,
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(AI_TAG, "Gemini request timed out after fallback", e)
            val local = offlineFallback.respond(trimmed, context)
            fallbackOutcome(
                local = local,
                reason = "Online AI timed out. Showing Offline Help — tap Retry Online anytime.",
                dailyUsed = currentDailyUsed,
                dailyLimit = dailyLimit,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(AI_TAG, "Firebase AI generation failed", e)
            val friendlyReason = mapAiErrorReason(e)
            val local = offlineFallback.respond(trimmed, context)
            fallbackOutcome(
                local = local,
                reason = friendlyReason,
                dailyUsed = currentDailyUsed,
                dailyLimit = dailyLimit,
            )
        }
    }

    private fun fallbackOutcome(
        local: AssistantReply,
        reason: String,
        dailyUsed: Long? = null,
        dailyLimit: Long = CloudAssistantUsage.DEFAULT_DAILY_AI_LIMIT,
    ): AiStreamOutcome = AiStreamOutcome(
        reply = local.copy(
            text = "[Offline Help Fallback — $reason]\n\n${local.text}",
            isOfflineReply = true,
        ),
        modelTag = "offline_fallback",
        fallbackReason = reason,
        dailyUsed = dailyUsed,
        dailyLimit = dailyLimit,
    )

    private fun mapAiErrorReason(e: Exception): String {
        val msg = e.message.orEmpty().lowercase()
        return when {
            "app check" in msg || "403" in msg ->
                "Online AI attestation failed (HTTP 403 / App Check). Showing Offline Help."
            e is QuotaExceededException || "429" in msg || "quota" in msg ->
                "Online AI rate limit hit. Showing Offline Help — try again shortly."
            "400" in msg ->
                "Online AI rejected the request format (HTTP 400). Showing Offline Help."
            else ->
                "Online AI unavailable right now. Showing Offline Help."
        }
    }

    private fun buildContextualPrompt(userPrompt: String, ctx: AssistantContextSnapshot): String = buildString {
        appendLine("[SWIFT CUBE Runtime Context — real data only]")
        appendLine("Event: ${ctx.eventLabel} | Session: ${ctx.sessionName} | Solves: ${ctx.totalSolves}")
        if (ctx.currentScramble.isNotBlank()) appendLine("Current scramble: ${ctx.currentScramble}")
        ctx.bestSingleFormatted?.let { appendLine("Best single: $it") }
        ctx.ao5Formatted?.let { appendLine("Ao5: $it") }
        ctx.ao12Formatted?.let { appendLine("Ao12: $it") }
        appendLine("Method: ${ctx.preferredMethod} | inChallenge=${ctx.methodBookInChallenge || ctx.trainingInChallenge}")
        if (ctx.solverCubeSize != null) {
            appendLine("Solver: ${ctx.solverCubeSize}x${ctx.solverCubeSize}, valid=${ctx.solverIsValid}, verifiedMoves=${ctx.solverMoveCount}")
            ctx.solverValidationSummary?.let { appendLine("Solver validation: $it") }
        }
        if (ctx.methodBookCurrentLessonTitle != null) {
            appendLine("Method Book lesson: ${ctx.methodBookCurrentLessonTitle} (${ctx.methodBookCurrentStage})")
        }
        if (ctx.trainingTotalSessions > 0) {
            appendLine("Training drills: ${ctx.trainingTotalSessions} total, ${ctx.trainingTodaySessions}/${ctx.trainingDailyGoal} today, weakTop=${ctx.trainingWeakAreaTop ?: "none"}")
        }
        appendLine("[/Context]")
        appendLine()
        append(userPrompt)
    }

    private fun suggestQuickActions(prompt: String, ctx: AssistantContextSnapshot): List<AssistantAction> {
        val q = prompt.lowercase()
        return buildList {
            if (q.contains("solver") || q.contains("invalid") || q.contains("parity") || q.contains("flip") || q.contains("twist")) {
                add(AssistantAction("Open Cube Solver", PlatformModules.ROUTE_SOLVER))
            }
            if (q.contains("train") || q.contains("cross") || q.contains("drill") || q.contains("f2l")) {
                add(AssistantAction("Open Training Lab", PlatformModules.ROUTE_TRAINING))
            }
            if (q.contains("lesson") || q.contains("method") || q.contains("oll") || q.contains("pll") || ctx.methodBookInChallenge) {
                add(AssistantAction("Open Method Book", PlatformModules.ROUTE_METHOD_BOOK))
            }
            if (q.contains("stats") || q.contains("ao5") || q.contains("ao12") || q.contains("average")) {
                add(AssistantAction("Open Statistics", PlatformModules.ROUTE_TIMER_STATS))
            }
        }.distinctBy { it.route }.take(3)
    }
}
