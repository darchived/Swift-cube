package com.example.training

import com.example.methodbook.LearningMethodId
import com.example.methodbook.MasteryStatus
import com.example.methodbook.MethodBookCatalog
import com.example.methodbook.MethodBookProgressState
import com.example.timer.model.SolvePenalty
import com.example.timer.model.SolveRecord
import com.example.timer.model.StatisticsCalculator
import java.time.LocalDate
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Pure offline analytics + personalized training plan engine.
 * Strictly reads real Timer Room solves, Method Book progress, and Training Lab records.
 * Never fabricates statistics, progress, or weak-area claims.
 */
object TrainingStatsAndPlanEngine {

    fun compute(
        training: TrainingProgressState,
        timerSolvesNewestFirst: List<SolveRecord>,
        methodBook: MethodBookProgressState,
        preferredMethod: String,
        today: LocalDate = LocalDate.now(),
    ): TrainingAnalyticsSnapshot {
        val todayKey = today.toString()
        val weekKeys = (0..6).map { today.minusDays(it.toLong()).toString() }.toSet()

        val records = training.records
        val todaySessions = records.count { it.dateKey == todayKey }
        val weekSessions = records.count { it.dateKey in weekKeys }

        val overallAccuracyPct = if (records.isNotEmpty()) {
            val accuracyValues = records.map { rec ->
                rec.accuracyPct ?: if (rec.passed) 100 else 0
            }
            accuracyValues.average().roundToInt().coerceIn(0, 100)
        } else null

        val recStats = training.caseStats.values.filter { it.recognitionAttempts > 0 }
        val recognitionTotal = recStats.sumOf { it.recognitionAttempts }
        val recognitionCorrect = recStats.sumOf { it.recognitionCorrect }
        val recognitionAccuracyPct = if (recognitionTotal > 0) {
            ((recognitionCorrect * 100f) / recognitionTotal).roundToInt().coerceIn(0, 100)
        } else null

        val crossRecords = records.filter { it.category == TrainingCategory.CROSS && it.passed && it.moveCount > 0 }
        val avgCrossMoves = if (crossRecords.isNotEmpty()) {
            crossRecords.map { it.moveCount }.average().toFloat()
        } else null
        val crossWithOptimal = crossRecords.filter { (it.optimalMoveCount ?: 0) > 0 }
        val avgCrossOptimal = if (crossWithOptimal.isNotEmpty()) {
            crossWithOptimal.mapNotNull { it.optimalMoveCount }.average().toFloat()
        } else null
        val bestCrossMoves = crossRecords.minOfOrNull { it.moveCount }

        val execRecords = records.filter { it.category == TrainingCategory.EXECUTION && it.passed && it.durationMs > 0L }
        val bestExecMs = execRecords.minOfOrNull { it.durationMs }
        val execStdDevMs = computeStdDevMs(execRecords.map { it.durationMs })

        val inspectionRecords = records.filter { it.category == TrainingCategory.INSPECTION }
        val inspectionRatePct = if (inspectionRecords.isNotEmpty()) {
            ((inspectionRecords.count { it.passed } * 100f) / inspectionRecords.size).roundToInt().coerceIn(0, 100)
        } else null

        // Real Room Timer statistics
        val timerStats = StatisticsCalculator.calculate(timerSolvesNewestFirst)
        val validSolveTimes = timerSolvesNewestFirst.mapNotNull { it.effectiveMs }
        val timerStdDevMs = computeStdDevMs(validSolveTimes)
        val timerConsistencyPct = if (timerStdDevMs != null && timerStats.sessionMeanMs != null && timerStats.sessionMeanMs > 0L) {
            val cv = timerStdDevMs.toDouble() / timerStats.sessionMeanMs.toDouble()
            ((1.0 - cv.coerceIn(0.0, 1.0)) * 100.0).roundToInt().coerceIn(0, 100)
        } else null

        val methodMasteredCount = methodBook.lessonProgress.values.count {
            it.computeMasteryStatus() == MasteryStatus.MASTERED
        }

        val breakdown = TrainingCategory.entries.map { cat ->
            val catRecs = records.filter { it.category == cat }
            val passedCount = catRecs.count { it.passed }
            val accPct = if (catRecs.isNotEmpty()) {
                catRecs.map { it.accuracyPct ?: if (it.passed) 100 else 0 }.average().roundToInt()
            } else null
            val avgDur = catRecs.mapNotNull { it.durationMs.takeIf { d -> d > 0L } }.takeIf { it.isNotEmpty() }
                ?.average()?.toLong()
            CategoryBreakdownStat(
                category = cat,
                attempts = catRecs.size,
                passedCount = passedCount,
                accuracyPct = accPct,
                avgDurationMs = avgDur,
            )
        }

        // Chronological accuracy points for trend chart (last 12 sessions)
        val trendPoints = records
            .take(12)
            .asReversed()
            .map { rec -> rec.accuracyPct ?: if (rec.passed) 100 else 0 }

        // Weak areas strictly from observed evidence
        val weakAreas = buildWeakAreas(
            training = training,
            timerSolves = timerSolvesNewestFirst,
            timerConsistencyPct = timerConsistencyPct,
            methodBook = methodBook,
            avgCrossMoves = avgCrossMoves,
            avgCrossOptimal = avgCrossOptimal,
            recognitionAccuracyPct = recognitionAccuracyPct,
            inspectionRatePct = inspectionRatePct,
        )

        val adaptiveTier = chooseAdaptiveTier(
            training = training,
            avgCrossMoves = avgCrossMoves,
            avgCrossOptimal = avgCrossOptimal,
            overallAccuracyPct = overallAccuracyPct,
        )

        val recommendations = buildRecommendations(
            training = training,
            weakAreas = weakAreas,
            methodBook = methodBook,
            preferredMethod = preferredMethod,
            adaptiveTier = adaptiveTier,
            timerSolveCount = timerSolvesNewestFirst.size,
        )

        return TrainingAnalyticsSnapshot(
            totalSessions = records.size,
            todaySessions = todaySessions,
            weekSessions = weekSessions,
            overallAccuracyPct = overallAccuracyPct,
            recognitionAccuracyPct = recognitionAccuracyPct,
            avgCrossMoves = avgCrossMoves,
            avgCrossOptimalMoves = avgCrossOptimal,
            bestCrossMoves = bestCrossMoves,
            bestExecutionMs = bestExecMs,
            executionConsistencyMs = execStdDevMs,
            inspectionSuccessRatePct = inspectionRatePct,
            timerBestSingleMs = timerStats.bestSingleMs,
            timerAo5Ms = timerStats.currentAo5Ms,
            timerAo12Ms = timerStats.currentAo12Ms,
            timerMeanMs = timerStats.sessionMeanMs,
            timerConsistencyPct = timerConsistencyPct,
            timerStdDevMs = timerStdDevMs,
            timerSolveCount = timerSolvesNewestFirst.size,
            methodMasteredCount = methodMasteredCount,
            methodTotalCount = MethodBookCatalog.lessons.size,
            categoryBreakdown = breakdown,
            trendAccuracyPoints = trendPoints,
            weakAreas = weakAreas,
            recommendations = recommendations,
            adaptiveTier = adaptiveTier,
        )
    }

    private fun computeStdDevMs(values: List<Long>): Long? {
        if (values.size < 3) return null
        val mean = values.average()
        val variance = values.sumOf { (it - mean).pow(2) } / values.size.toDouble()
        return sqrt(variance).toLong()
    }

    private fun buildWeakAreas(
        training: TrainingProgressState,
        timerSolves: List<SolveRecord>,
        timerConsistencyPct: Int?,
        methodBook: MethodBookProgressState,
        avgCrossMoves: Float?,
        avgCrossOptimal: Float?,
        recognitionAccuracyPct: Int?,
        inspectionRatePct: Int?,
    ): List<WeakAreaSummary> = buildList {
        if (avgCrossMoves != null && avgCrossOptimal != null && (avgCrossMoves - avgCrossOptimal) >= 2.0f) {
            add(
                WeakAreaSummary(
                    area = "Cross Move Efficiency",
                    evidence = String.format(
                        java.util.Locale.US,
                        "Averaging %.1f HTM vs %.1f optimal moves.",
                        avgCrossMoves,
                        avgCrossOptimal,
                    ),
                    suggestedTab = TrainingTab.CROSS,
                ),
            )
        }

        if (recognitionAccuracyPct != null && recognitionAccuracyPct < 80) {
            add(
                WeakAreaSummary(
                    area = "Case Recognition Accuracy",
                    evidence = "Recognition quiz accuracy is $recognitionAccuracyPct% across recorded checks.",
                    suggestedTab = TrainingTab.OLL_PLL,
                ),
            )
        }

        val lowCases = training.caseStats.values
            .filter { it.attempts >= 2 && (it.accuracyPct ?: 100) < 75 }
            .sortedBy { it.accuracyPct ?: 100 }
            .take(2)
        lowCases.forEach { cs ->
            val label = TrainingCatalog.findF2lCase(cs.caseId)?.name
                ?: TrainingCatalog.findLastLayerCase(cs.caseId)?.name
                ?: cs.caseId
            add(
                WeakAreaSummary(
                    area = "Low Accuracy: $label",
                    evidence = "${cs.successes}/${cs.attempts} successful (${cs.accuracyPct ?: 0}%).",
                    suggestedTab = if (TrainingCatalog.findF2lCase(cs.caseId) != null) {
                        TrainingTab.F2L
                    } else {
                        TrainingTab.OLL_PLL
                    },
                ),
            )
        }

        if (inspectionRatePct != null && inspectionRatePct < 75) {
            add(
                WeakAreaSummary(
                    area = "Inspection Planning Within Limit",
                    evidence = "Inspection completion rate is $inspectionRatePct%.",
                    suggestedTab = TrainingTab.INSPECTION,
                ),
            )
        }

        if (timerSolves.size >= 5) {
            val dnfPlusTwo = timerSolves.count { it.penalty != SolvePenalty.NONE }
            if (dnfPlusTwo * 5 >= timerSolves.size) {
                add(
                    WeakAreaSummary(
                        area = "Timer Penalty Rate (+2 / DNF)",
                        evidence = "$dnfPlusTwo of ${timerSolves.size} recorded solves carry a +2 or DNF penalty.",
                        suggestedTab = TrainingTab.INSPECTION,
                    ),
                )
            }
            if (timerConsistencyPct != null && timerConsistencyPct < 78) {
                add(
                    WeakAreaSummary(
                        area = "Solve Time Consistency",
                        evidence = "Consistency index is $timerConsistencyPct% across ${timerSolves.size} recorded solves.",
                        suggestedTab = TrainingTab.EXECUTION,
                    ),
                )
            }
        }

        val needsReviewLesson = MethodBookCatalog.lessons.firstOrNull { lesson ->
            methodBook.lessonProgress[lesson.id]?.computeMasteryStatus() == MasteryStatus.NEEDS_REVIEW
        }
        if (needsReviewLesson != null) {
            add(
                WeakAreaSummary(
                    area = "Method Review: ${needsReviewLesson.title}",
                    evidence = "Flagged for review by Method Book mastery evidence.",
                    suggestedMethodRoute = com.example.model.PlatformModules.ROUTE_METHOD_BOOK,
                ),
            )
        }
    }

    private fun chooseAdaptiveTier(
        training: TrainingProgressState,
        avgCrossMoves: Float?,
        avgCrossOptimal: Float?,
        overallAccuracyPct: Int?,
    ): TrainingDifficulty {
        val crossPassed = training.records.count { it.category == TrainingCategory.CROSS && it.passed }
        return when {
            crossPassed >= 6 &&
                (overallAccuracyPct ?: 0) >= 75 &&
                (avgCrossMoves == null || avgCrossOptimal == null || (avgCrossMoves - avgCrossOptimal) <= 2.5f) ->
                TrainingDifficulty.FULL_SCRAMBLE
            crossPassed >= 2 || (overallAccuracyPct ?: 0) >= 65 ->
                TrainingDifficulty.MEDIUM
            else ->
                TrainingDifficulty.EASY
        }
    }

    private fun buildRecommendations(
        training: TrainingProgressState,
        weakAreas: List<WeakAreaSummary>,
        methodBook: MethodBookProgressState,
        preferredMethod: String,
        adaptiveTier: TrainingDifficulty,
        timerSolveCount: Int,
    ): List<TrainingRecommendation> = buildList {
        // 1. Address concrete weak area first if observed
        weakAreas.firstOrNull()?.let { weak ->
            add(
                TrainingRecommendation(
                    id = "rec_weak_${weak.area}",
                    title = "Target Weak Area: ${weak.area}",
                    reason = weak.evidence,
                    difficultyBadge = "Priority",
                    targetTab = weak.suggestedTab,
                    targetMethodId = if (weak.suggestedMethodRoute != null) LearningMethodId.CFOP else null,
                ),
            )
        }

        // 2. Method Book gap if no lessons mastered yet
        val mastered = methodBook.lessonProgress.values.count { it.computeMasteryStatus() == MasteryStatus.MASTERED }
        if (mastered == 0) {
            val targetMethod = when (preferredMethod.uppercase()) {
                "ROUX" -> LearningMethodId.ROUX
                "ZZ" -> LearningMethodId.ZZ
                "CFOP" -> LearningMethodId.CFOP
                else -> LearningMethodId.BEGINNER_LBL
            }
            add(
                TrainingRecommendation(
                    id = "rec_method_foundation",
                    title = "Verify Concept Mastery in ${targetMethod.title}",
                    reason = "No Method Book lessons mastered yet—complete a Guided + Independent Challenge cycle.",
                    difficultyBadge = "Concept Check",
                    targetMethodId = targetMethod,
                ),
            )
        }

        // 3. Cross training recommendation matched to adaptive tier
        val crossCount = training.records.count { it.category == TrainingCategory.CROSS }
        add(
            TrainingRecommendation(
                id = "rec_cross_drill",
                title = "Cross Efficiency Drill (${adaptiveTier.label})",
                reason = if (crossCount == 0) {
                    "No cross drills logged yet—inspect and solve the 4 bottom edges within ${training.goals.crossMoveTarget} moves."
                } else {
                    "Push Cross planning toward optimal HTM using 3D inspection & move counting."
                },
                difficultyBadge = adaptiveTier.label,
                targetTab = TrainingTab.CROSS,
            ),
        )

        // 4. F2L or OLL/PLL recognition recommendation
        val f2lCount = training.records.count { it.category == TrainingCategory.F2L }
        val llCount = training.records.count { it.category == TrainingCategory.OLL || it.category == TrainingCategory.PLL }
        if (f2lCount <= llCount) {
            add(
                TrainingRecommendation(
                    id = "rec_f2l_pairing",
                    title = "F2L Pair Recognition & Insertion",
                    reason = "Build intuitive corner-edge pairing without touching already solved slots.",
                    difficultyBadge = "Intermediate",
                    targetTab = TrainingTab.F2L,
                    targetCaseId = TrainingCatalog.f2lCases.first().id,
                ),
            )
        } else {
            add(
                TrainingRecommendation(
                    id = "rec_oll_pll_rec",
                    title = "OLL / PLL Case Recognition & Execution",
                    reason = "Drill case spotting without algorithm labels, then execute cleanly up to AUF.",
                    difficultyBadge = "Last Layer",
                    targetTab = TrainingTab.OLL_PLL,
                    targetCaseId = TrainingCatalog.lastLayerCases.first().id,
                ),
            )
        }

        // 5. Execution or Inspection drill
        if (timerSolveCount < 5) {
            add(
                TrainingRecommendation(
                    id = "rec_inspection",
                    title = "15s Inspection Planning Sprint",
                    reason = "Establish clean inspection habits before pushing timed Ao5 solves.",
                    difficultyBadge = "${training.goals.inspectionSecondsLimit}s Limit",
                    targetTab = TrainingTab.INSPECTION,
                ),
            )
        } else {
            add(
                TrainingRecommendation(
                    id = "rec_execution",
                    title = "Algorithm Execution Consistency Rounds",
                    reason = "Run 3+ timed rounds on a saved algorithm to narrow execution time spread.",
                    difficultyBadge = "Consistency",
                    targetTab = TrainingTab.EXECUTION,
                ),
            )
        }
    }
}
