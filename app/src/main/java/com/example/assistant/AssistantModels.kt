package com.example.assistant

import org.json.JSONArray
import org.json.JSONObject

enum class AssistantRole(val storageKey: String) {
    USER("user"),
    ASSISTANT("assistant"),
    ;

    companion object {
        fun fromKey(key: String?): AssistantRole =
            entries.firstOrNull { it.storageKey == key } ?: ASSISTANT
    }
}

/**
 * Real, working navigation or settings shortcuts attached to assistant replies.
 */
data class AssistantAction(
    val label: String,
    val route: String,
    val requiresConfirmation: Boolean = false,
    val confirmationMessage: String? = null,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("label", label)
        put("route", route)
        put("requiresConfirmation", requiresConfirmation)
        if (confirmationMessage != null) put("confirmationMessage", confirmationMessage)
    }

    companion object {
        fun fromJson(obj: JSONObject): AssistantAction? {
            val label = obj.optString("label").takeIf { it.isNotBlank() } ?: return null
            val route = obj.optString("route").takeIf { it.isNotBlank() } ?: return null
            return AssistantAction(
                label = label,
                route = route,
                requiresConfirmation = obj.optBoolean("requiresConfirmation", false),
                confirmationMessage = obj.optString("confirmationMessage").takeIf { it.isNotBlank() },
            )
        }
    }
}

data class AssistantMessage(
    val id: String,
    val role: AssistantRole,
    val text: String,
    val timestampMs: Long,
    val actions: List<AssistantAction> = emptyList(),
    val isOfflineReply: Boolean = true,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("role", role.storageKey)
        put("text", text)
        put("timestampMs", timestampMs)
        put("isOfflineReply", isOfflineReply)
        put("actions", JSONArray().apply { actions.forEach { put(it.toJson()) } })
    }

    companion object {
        fun fromJson(obj: JSONObject): AssistantMessage? {
            val id = obj.optString("id").takeIf { it.isNotBlank() } ?: return null
            val text = obj.optString("text")
            val actionsArr = obj.optJSONArray("actions")
            val actions = buildList {
                if (actionsArr != null) {
                    for (i in 0 until actionsArr.length()) {
                        actionsArr.optJSONObject(i)?.let { AssistantAction.fromJson(it)?.let(::add) }
                    }
                }
            }
            return AssistantMessage(
                id = id,
                role = AssistantRole.fromKey(obj.optString("role")),
                text = text,
                timestampMs = obj.optLong("timestampMs", 0L),
                actions = actions,
                isOfflineReply = obj.optBoolean("isOfflineReply", true),
            )
        }

        fun listToJsonString(messages: List<AssistantMessage>): String {
            val arr = JSONArray()
            messages.forEach { arr.put(it.toJson()) }
            return arr.toString()
        }

        fun listFromJsonString(raw: String?): List<AssistantMessage> {
            if (raw.isNullOrBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        arr.optJSONObject(i)?.let { fromJson(it)?.let(::add) }
                    }
                }
            }.getOrDefault(emptyList())
        }
    }
}

/**
 * Real runtime context injected into the assistant. Never fabricated.
 */
data class AssistantContextSnapshot(
    val eventLabel: String = "3×3",
    val sessionName: String = "Main",
    val currentScramble: String = "",
    val totalSolves: Int = 0,
    val bestSingleFormatted: String? = null,
    val ao5Formatted: String? = null,
    val ao12Formatted: String? = null,
    val meanFormatted: String? = null,
    val dnfCount: Int = 0,
    val plusTwoCount: Int = 0,
    val displayVersion: String = "",
    val preferredMethod: String = "CFOP",
    val authConfigured: Boolean = false,
    // Phase 3 live 3D Playground context (strictly real runtime state)
    val playgroundCubeSize: Int? = null,
    val playgroundIsSolved: Boolean? = null,
    val playgroundMoveCount: Int = 0,
    val playgroundLastMove: String? = null,
    val playgroundAlgorithm: String = "",
    val playgroundLoadedScramble: String = "",
    // Phase 4 live Cube Solver context (strictly real runtime state)
    val solverCubeSize: Int? = null,
    val solverIsValid: Boolean? = null,
    val solverValidationSummary: String? = null,
    val solverNotation: String = "",
    val solverMoveCount: Int = 0,
    val solverCurrentStep: Int = 0,
    val solverCurrentMoveText: String? = null,
    val solverExplanationMode: String? = null,
    // Phase 5 live Method Book context (strictly real runtime state)
    val methodBookCurrentMethod: String? = null,
    val methodBookCurrentLessonTitle: String? = null,
    val methodBookCurrentStage: String? = null,
    val methodBookMasteredCount: Int = 0,
    val methodBookTotalLessons: Int = 0,
    val methodBookNeedsReviewTitle: String? = null,
    val methodBookInChallenge: Boolean = false,
    val methodBookChallengeObjective: String? = null,
    // Phase 6 live Training Lab context (strictly real runtime state)
    val trainingTodaySessions: Int = 0,
    val trainingDailyGoal: Int = 5,
    val trainingTotalSessions: Int = 0,
    val trainingOverallAccuracyPct: Int? = null,
    val trainingCrossAvgMoves: Float? = null,
    val trainingWeakAreaTop: String? = null,
    val trainingActiveTab: String? = null,
    val trainingInChallenge: Boolean = false,
)

data class AssistantReply(
    val text: String,
    val actions: List<AssistantAction> = emptyList(),
    val isOfflineReply: Boolean = true,
)

/**
 * Modular provider interface so a real cloud LLM provider can be wired later
 * without changing the UI, history repository, or ViewModel contract.
 */
interface AssistantProvider {
    val modeLabel: String
    val isCloudConnected: Boolean

    suspend fun respond(
        prompt: String,
        context: AssistantContextSnapshot,
    ): AssistantReply
}
