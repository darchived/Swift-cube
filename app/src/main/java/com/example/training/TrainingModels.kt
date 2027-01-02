package com.example.training

import com.example.methodbook.ChallengeObjective
import com.example.methodbook.LearningMethodId
import org.json.JSONArray
import org.json.JSONObject

enum class TrainingTab(val label: String, val testTag: String) {
    TRAINER("Trainer", "training_tab_trainer"),
    DASHBOARD("Dashboard", "training_tab_dashboard"),
    CROSS("Cross", "training_tab_cross"),
    F2L("F2L", "training_tab_f2l"),
    OLL_PLL("OLL / PLL", "training_tab_oll_pll"),
    EXECUTION("Execution", "training_tab_execution"),
    INSPECTION("Inspection", "training_tab_inspection"),
    ANALYTICS("Stats", "training_tab_analytics"),
}

enum class TrainingDifficulty(val label: String, val description: String) {
    EASY("Starter", "2–4 move setups for building pattern intuition"),
    MEDIUM("Standard", "5–6 move setups balancing lookahead and efficiency"),
    FULL_SCRAMBLE("TNoodle 3×3", "Full authentic WCA 3×3 scrambles"),
}

enum class TrainingCategory(val label: String) {
    CROSS("Cross"),
    F2L("F2L"),
    OLL("OLL"),
    PLL("PLL"),
    EXECUTION("Execution"),
    INSPECTION("Inspection"),
}

enum class LastLayerCaseType(val label: String) {
    OLL("OLL"),
    PLL("PLL"),
}

enum class DrillInteractionMode(val label: String) {
    LEARN_DEMO("Watch & Learn"),
    RECOGNIZE("Recognition Quiz"),
    PRACTICE("Practice"),
    CHALLENGE("Independent"),
}

enum class CaseLearningStatus(val label: String) {
    UNLEARNED("Unlearned"),
    LEARNING("Learning"),
    FINISHED("Finished"),
    NEEDS_REVIEW("Needs Review"),
}

enum class TrainingPracticeMode(val label: String, val description: String) {
    BALANCED("Balanced", "Spreads repetitions evenly while prioritizing unpracticed cases"),
    REALISTIC("Realistic Prob", "Weights cases by true WCA last-layer odds (1/54, 1/108, 1/216; 1/18, 1/36, 1/72)"),
    SLOWEST("Slowest", "Prioritizes cases with slowest combined rec + exec times or Needs Review"),
}

data class TrainingGoalConfig(
    val dailySessionTarget: Int = 5,
    val weeklySessionTarget: Int = 25,
    val crossMoveTarget: Int = 8,
    val inspectionSecondsLimit: Int = 15,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("dailySessionTarget", dailySessionTarget)
        put("weeklySessionTarget", weeklySessionTarget)
        put("crossMoveTarget", crossMoveTarget)
        put("inspectionSecondsLimit", inspectionSecondsLimit)
    }

    companion object {
        fun fromJson(obj: JSONObject?): TrainingGoalConfig {
            if (obj == null) return TrainingGoalConfig()
            return TrainingGoalConfig(
                dailySessionTarget = obj.optInt("dailySessionTarget", 5).coerceIn(1, 50),
                weeklySessionTarget = obj.optInt("weeklySessionTarget", 25).coerceIn(3, 250),
                crossMoveTarget = obj.optInt("crossMoveTarget", 8).coerceIn(4, 14),
                inspectionSecondsLimit = obj.optInt("inspectionSecondsLimit", 15).coerceIn(5, 30),
            )
        }
    }
}

data class TrainingSessionRecord(
    val id: String,
    val category: TrainingCategory,
    val title: String,
    val caseId: String? = null,
    val timestampMs: Long,
    val dateKey: String, // YYYY-MM-DD
    val durationMs: Long,
    val recognitionMs: Long? = null,
    val executionMs: Long? = null,
    val moveCount: Int = 0,
    val optimalMoveCount: Int? = null,
    val accuracyPct: Int? = null, // 0..100 when measured
    val passed: Boolean,
    val hintsUsed: Int = 0,
    val detail: String = "",
    val scramble: String = "",
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("category", category.name)
        put("title", title)
        if (caseId != null) put("caseId", caseId)
        put("timestampMs", timestampMs)
        put("dateKey", dateKey)
        put("durationMs", durationMs)
        if (recognitionMs != null) put("recognitionMs", recognitionMs)
        if (executionMs != null) put("executionMs", executionMs)
        put("moveCount", moveCount)
        if (optimalMoveCount != null) put("optimalMoveCount", optimalMoveCount)
        if (accuracyPct != null) put("accuracyPct", accuracyPct)
        put("passed", passed)
        put("hintsUsed", hintsUsed)
        put("detail", detail)
        put("scramble", scramble)
    }

    companion object {
        fun fromJson(obj: JSONObject): TrainingSessionRecord? {
            val id = obj.optString("id").takeIf { it.isNotBlank() } ?: return null
            val cat = runCatching { TrainingCategory.valueOf(obj.optString("category")) }
                .getOrNull() ?: return null
            val title = obj.optString("title").takeIf { it.isNotBlank() } ?: return null
            return TrainingSessionRecord(
                id = id,
                category = cat,
                title = title,
                caseId = obj.optString("caseId").takeIf { it.isNotBlank() },
                timestampMs = obj.optLong("timestampMs", 0L),
                dateKey = obj.optString("dateKey"),
                durationMs = obj.optLong("durationMs", 0L),
                recognitionMs = if (obj.has("recognitionMs")) obj.optLong("recognitionMs") else null,
                executionMs = if (obj.has("executionMs")) obj.optLong("executionMs") else null,
                moveCount = obj.optInt("moveCount", 0),
                optimalMoveCount = if (obj.has("optimalMoveCount")) obj.optInt("optimalMoveCount") else null,
                accuracyPct = if (obj.has("accuracyPct")) obj.optInt("accuracyPct") else null,
                passed = obj.optBoolean("passed", false),
                hintsUsed = obj.optInt("hintsUsed", 0),
                detail = obj.optString("detail"),
                scramble = obj.optString("scramble"),
            )
        }
    }
}

data class CasePracticeStat(
    val caseId: String,
    val attempts: Int = 0,
    val successes: Int = 0,
    val recognitionAttempts: Int = 0,
    val recognitionCorrect: Int = 0,
    val bestTimeMs: Long? = null,
    val bestMoves: Int? = null,
    val lastPracticedMs: Long = 0L,
    val status: CaseLearningStatus = CaseLearningStatus.UNLEARNED,
    val isHidden: Boolean = false,
    val lastRecMs: Long? = null,
    val bestRecMs: Long? = null,
    val totalRecMs: Long = 0L,
    val recTimedCount: Int = 0,
    val lastExecMs: Long? = null,
    val bestExecMs: Long? = null,
    val totalExecMs: Long = 0L,
    val execTimedCount: Int = 0,
) {
    val accuracyPct: Int?
        get() = if (attempts > 0) ((successes * 100f) / attempts).toInt().coerceIn(0, 100) else null

    val recognitionPct: Int?
        get() = if (recognitionAttempts > 0) {
            ((recognitionCorrect * 100f) / recognitionAttempts).toInt().coerceIn(0, 100)
        } else null

    val avgRecMs: Long?
        get() = if (recTimedCount > 0) totalRecMs / recTimedCount else null

    val avgExecMs: Long?
        get() = if (execTimedCount > 0) totalExecMs / execTimedCount else null

    val avgTotalMs: Long?
        get() = when {
            avgRecMs != null && avgExecMs != null -> avgRecMs!! + avgExecMs!!
            avgExecMs != null -> avgExecMs
            avgRecMs != null -> avgRecMs
            else -> bestTimeMs
        }

    fun toJson(): JSONObject = JSONObject().apply {
        put("caseId", caseId)
        put("attempts", attempts)
        put("successes", successes)
        put("recognitionAttempts", recognitionAttempts)
        put("recognitionCorrect", recognitionCorrect)
        if (bestTimeMs != null) put("bestTimeMs", bestTimeMs)
        if (bestMoves != null) put("bestMoves", bestMoves)
        put("lastPracticedMs", lastPracticedMs)
        put("status", status.name)
        put("isHidden", isHidden)
        if (lastRecMs != null) put("lastRecMs", lastRecMs)
        if (bestRecMs != null) put("bestRecMs", bestRecMs)
        put("totalRecMs", totalRecMs)
        put("recTimedCount", recTimedCount)
        if (lastExecMs != null) put("lastExecMs", lastExecMs)
        if (bestExecMs != null) put("bestExecMs", bestExecMs)
        put("totalExecMs", totalExecMs)
        put("execTimedCount", execTimedCount)
    }

    companion object {
        fun fromJson(obj: JSONObject): CasePracticeStat? {
            val id = obj.optString("caseId").takeIf { it.isNotBlank() } ?: return null
            val parsedStatus = runCatching { CaseLearningStatus.valueOf(obj.optString("status")) }
                .getOrDefault(CaseLearningStatus.UNLEARNED)
            return CasePracticeStat(
                caseId = id,
                attempts = obj.optInt("attempts", 0),
                successes = obj.optInt("successes", 0),
                recognitionAttempts = obj.optInt("recognitionAttempts", 0),
                recognitionCorrect = obj.optInt("recognitionCorrect", 0),
                bestTimeMs = if (obj.has("bestTimeMs")) obj.optLong("bestTimeMs") else null,
                bestMoves = if (obj.has("bestMoves")) obj.optInt("bestMoves") else null,
                lastPracticedMs = obj.optLong("lastPracticedMs", 0L),
                status = parsedStatus,
                isHidden = obj.optBoolean("isHidden", false),
                lastRecMs = if (obj.has("lastRecMs")) obj.optLong("lastRecMs") else null,
                bestRecMs = if (obj.has("bestRecMs")) obj.optLong("bestRecMs") else null,
                totalRecMs = obj.optLong("totalRecMs", 0L),
                recTimedCount = obj.optInt("recTimedCount", 0),
                lastExecMs = if (obj.has("lastExecMs")) obj.optLong("lastExecMs") else null,
                bestExecMs = if (obj.has("bestExecMs")) obj.optLong("bestExecMs") else null,
                totalExecMs = obj.optLong("totalExecMs", 0L),
                execTimedCount = obj.optInt("execTimedCount", 0),
            )
        }
    }
}

data class TrainingProgressState(
    val goals: TrainingGoalConfig = TrainingGoalConfig(),
    val records: List<TrainingSessionRecord> = emptyList(),
    val caseStats: Map<String, CasePracticeStat> = emptyMap(),
    val favoriteCaseIds: Set<String> = emptySet(),
) {
    fun toJsonString(): String = JSONObject().apply {
        put("format", SERIALIZATION_FORMAT)
        put("goals", goals.toJson())
        put("records", JSONArray().apply { records.take(250).forEach { put(it.toJson()) } })
        val statsObj = JSONObject()
        caseStats.forEach { (id, stat) -> statsObj.put(id, stat.toJson()) }
        put("caseStats", statsObj)
        put("favoriteCaseIds", JSONArray(favoriteCaseIds.toList()))
    }.toString()

    companion object {
        const val SERIALIZATION_FORMAT = "swift_cube_training_v1"

        fun fromJsonString(raw: String?): TrainingProgressState {
            if (raw.isNullOrBlank()) return TrainingProgressState()
            return runCatching {
                val obj = JSONObject(raw)
                val goals = TrainingGoalConfig.fromJson(obj.optJSONObject("goals"))
                val recArr = obj.optJSONArray("records")
                val records = buildList {
                    if (recArr != null) {
                        for (i in 0 until recArr.length()) {
                            recArr.optJSONObject(i)?.let { TrainingSessionRecord.fromJson(it)?.let(::add) }
                        }
                    }
                }
                val statsObj = obj.optJSONObject("caseStats")
                val stats = buildMap {
                    if (statsObj != null) {
                        val keys = statsObj.keys()
                        while (keys.hasNext()) {
                            val k = keys.next()
                            statsObj.optJSONObject(k)?.let { json ->
                                CasePracticeStat.fromJson(json)?.let { put(k, it) }
                            }
                        }
                    }
                }
                val favArr = obj.optJSONArray("favoriteCaseIds")
                val favs = buildSet {
                    if (favArr != null) {
                        for (i in 0 until favArr.length()) {
                            favArr.optString(i).takeIf { it.isNotBlank() }?.let(::add)
                        }
                    }
                }
                TrainingProgressState(
                    goals = goals,
                    records = records,
                    caseStats = stats,
                    favoriteCaseIds = favs,
                )
            }.getOrDefault(TrainingProgressState())
        }
    }
}

data class F2lTrainingCase(
    val id: String,
    val name: String,
    val slotLabel: String,
    val difficulty: String,
    val setupNotation: String,
    val solutionNotation: String,
    val recognitionCue: String,
    val whyItWorks: String,
    val slotVariations: List<String>,
    val progressiveHints: List<String>,
    val recognitionDistractors: List<String>,
    val movePadTokens: List<String>,
)

data class LastLayerTrainingCase(
    val id: String,
    val type: LastLayerCaseType,
    val code: String,
    val name: String,
    val groupLabel: String,
    val isTwoLook: Boolean,
    val probabilityWeight: Int, // 4, 2, or 1 (out of 216 for OLL, out of 72 for PLL)
    val probabilityLabel: String,
    val difficulty: String,
    val setupNotation: String,
    val solutionNotation: String,
    val recognitionCue: String,
    val ergonomicNote: String,
    val distractors: List<String>,
    val progressiveHints: List<String>,
    val objective: ChallengeObjective,
    val movePadTokens: List<String>,
)

data class ExecutionDrillSpec(
    val id: String,
    val title: String,
    val sourceLabel: String,
    val cubeSize: Int,
    val setupNotation: String,
    val targetAlgorithm: String,
    val ergonomicNote: String,
    val expectedObjective: ChallengeObjective,
)

data class ExecutionRoundResult(
    val roundNumber: Int,
    val durationMs: Long,
    val moveCount: Int,
    val targetMoveCount: Int,
    val exactNotationMatch: Boolean,
    val goalReached: Boolean,
    val enteredMoves: List<String>,
) {
    val tpsEstimate: Float?
        get() = if (durationMs >= 100L && moveCount > 0) {
            moveCount / (durationMs / 1000f)
        } else null
}

data class WeakAreaSummary(
    val area: String,
    val evidence: String,
    val suggestedTab: TrainingTab? = null,
    val suggestedMethodRoute: String? = null,
)

data class TrainingRecommendation(
    val id: String,
    val title: String,
    val reason: String,
    val difficultyBadge: String,
    val targetTab: TrainingTab? = null,
    val targetMethodId: LearningMethodId? = null,
    val targetCaseId: String? = null,
)

data class CategoryBreakdownStat(
    val category: TrainingCategory,
    val attempts: Int,
    val passedCount: Int,
    val accuracyPct: Int?,
    val avgDurationMs: Long?,
)

data class TrainingAnalyticsSnapshot(
    val totalSessions: Int = 0,
    val todaySessions: Int = 0,
    val weekSessions: Int = 0,
    val overallAccuracyPct: Int? = null,
    val recognitionAccuracyPct: Int? = null,
    val avgCrossMoves: Float? = null,
    val avgCrossOptimalMoves: Float? = null,
    val bestCrossMoves: Int? = null,
    val bestExecutionMs: Long? = null,
    val executionConsistencyMs: Long? = null,
    val inspectionSuccessRatePct: Int? = null,
    val timerBestSingleMs: Long? = null,
    val timerAo5Ms: Long? = null,
    val timerAo12Ms: Long? = null,
    val timerMeanMs: Long? = null,
    val timerConsistencyPct: Int? = null,
    val timerStdDevMs: Long? = null,
    val timerSolveCount: Int = 0,
    val methodMasteredCount: Int = 0,
    val methodTotalCount: Int = 0,
    val categoryBreakdown: List<CategoryBreakdownStat> = emptyList(),
    val trendAccuracyPoints: List<Int> = emptyList(),
    val weakAreas: List<WeakAreaSummary> = emptyList(),
    val recommendations: List<TrainingRecommendation> = emptyList(),
    val adaptiveTier: TrainingDifficulty = TrainingDifficulty.EASY,
)
