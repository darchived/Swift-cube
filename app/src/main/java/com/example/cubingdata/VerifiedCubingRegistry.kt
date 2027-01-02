package com.example.cubingdata

import com.example.methodbook.AlgorithmEntry
import com.example.methodbook.ChallengeObjective
import com.example.methodbook.LearningMethodId
import com.example.methodbook.MethodSubTrack

/**
 * Single verified source of truth shared by Phase 5 (Method Book) and Phase 6 (Training Lab).
 * Guarantees that every OLL, PLL, Trigger, F2L, Beginner, Roux, ZZ, Petrus, and Ortega
 * algorithm, setup, recognition cue, and symmetry probability comes from one audited place.
 */
object VerifiedCubingRegistry {

    val triggers: List<VerifiedTriggerSpec> get() = VerifiedTriggersCatalog.all
    val crossCases: List<VerifiedCrossCase> get() = VerifiedCrossCatalog.all
    val ollCases: List<VerifiedOllCase> get() = VerifiedOllCatalog.all
    val pllCases: List<VerifiedPllCase> get() = VerifiedPllCatalog.all
    val f2lCases: List<VerifiedF2lCase> get() = VerifiedF2lAndOtherCatalog.f2lCases
    val fullF2lCases: List<VerifiedF2lCase> get() = VerifiedFullF2lCatalog.all
    val cmllCases: List<VerifiedCmllCase> get() = VerifiedCmllCatalog.all
    val beginnerLblCases: List<VerifiedSystemAlgCase> get() = VerifiedF2lAndOtherCatalog.beginnerLblCases
    val rouxCases: List<VerifiedSystemAlgCase> get() = VerifiedF2lAndOtherCatalog.rouxCases
    val zzAndPetrusCases: List<VerifiedSystemAlgCase> get() = VerifiedF2lAndOtherCatalog.zzAndPetrusCases
    val ortega2x2Cases: List<VerifiedSystemAlgCase> get() = VerifiedF2lAndOtherCatalog.ortega2x2Cases

    val twoLookOllCases: List<VerifiedOllCase> get() = VerifiedOllCatalog.twoLookCases
    val twoLookPllCases: List<VerifiedPllCase> get() = VerifiedPllCatalog.twoLookCases

    val ollShapeGroups: List<String> by lazy {
        ollCases.map { it.shapeGroup }.distinct()
    }

    val pllGroups: List<String> by lazy {
        pllCases.map { it.group }.distinct()
    }

    val cmllGroups: List<String> get() = VerifiedCmllCatalog.groups

    /**
     * Unified algorithm entries exposed in Phase 5 Method Book Algorithms tab.
     */
    val methodBookAlgorithms: List<AlgorithmEntry> by lazy {
        buildList {
            // 1. Triggers (17)
            triggers.forEach { t ->
                add(
                    AlgorithmEntry(
                        id = t.id,
                        name = t.name,
                        methodId = LearningMethodId.BEGINNER_LBL,
                        subTrack = MethodSubTrack.ADVANCED_BEGINNER,
                        stageTag = t.stageTag,
                        shapeGroup = if (t.preservesF2l) "F2L-Preserving" else "Sub-Trigger / Cycle",
                        isTwoLook = false,
                        cubeSize = 3,
                        notation = t.alg,
                        setupNotation = t.setupNotation,
                        purpose = t.purpose,
                        explanation = "${t.classification}. ${t.explanation}",
                        difficulty = if (t.preservesF2l) "Core" else "Trigger",
                        recognitionCue = t.recognitionCue,
                        expectedPostObjective = t.postObjective,
                    ),
                )
            }
            // 2. Beginner LBL
            beginnerLblCases.forEach { b -> add(b.toAlgorithmEntry()) }
            // 3. F2L
            f2lCases.forEach { f ->
                add(
                    AlgorithmEntry(
                        id = f.id,
                        name = f.name,
                        methodId = LearningMethodId.CFOP,
                        subTrack = f.trackHint,
                        stageTag = "CFOP · F2L (${f.category})",
                        shapeGroup = f.category,
                        isTwoLook = f.trackHint == MethodSubTrack.NORMAL_CFOP,
                        cubeSize = 3,
                        notation = f.alg,
                        setupNotation = f.setupNotation,
                        purpose = f.recognitionCue,
                        explanation = f.explanation,
                        difficulty = f.difficulty,
                        recognitionCue = f.recognitionCue,
                        expectedPostObjective = f.objective,
                    ),
                )
            }
            // 4. All 57 OLL
            ollCases.forEach { o ->
                add(
                    AlgorithmEntry(
                        id = o.id,
                        name = o.name,
                        methodId = LearningMethodId.CFOP,
                        subTrack = if (o.isTwoLook) MethodSubTrack.NORMAL_CFOP else MethodSubTrack.ADVANCED_CFOP,
                        stageTag = if (o.isTwoLook) "CFOP · OLL (2-Look & Full)" else "CFOP · OLL (57 Full)",
                        shapeGroup = o.shapeGroup,
                        isTwoLook = o.isTwoLook,
                        probabilityLabel = o.probabilityLabel,
                        cubeSize = 3,
                        notation = o.alg,
                        setupNotation = o.setupNotation,
                        purpose = o.twoLookRole ?: "Orients all 9 yellow stickers cleanly in 1 look (probability ${o.probabilityLabel}).",
                        explanation = o.ergonomicNote,
                        difficulty = o.difficulty,
                        recognitionCue = o.recognitionCue,
                        expectedPostObjective = ChallengeObjective.OLL_FULL_FACE_SOLVED,
                    ),
                )
            }
            // 5. All 21 PLL
            pllCases.forEach { p ->
                add(
                    AlgorithmEntry(
                        id = p.id,
                        name = "${p.code} Perm · ${p.name}",
                        methodId = LearningMethodId.CFOP,
                        subTrack = if (p.isTwoLook) MethodSubTrack.NORMAL_CFOP else MethodSubTrack.ADVANCED_CFOP,
                        stageTag = if (p.isTwoLook) "CFOP · PLL (2-Look & Full)" else "CFOP · PLL (21 Full)",
                        shapeGroup = p.group,
                        isTwoLook = p.isTwoLook,
                        probabilityLabel = p.probabilityLabel,
                        cubeSize = 3,
                        notation = p.alg,
                        setupNotation = p.setupNotation,
                        purpose = p.twoLookRole ?: "Permutes final layer cleanly while preserving orientation (probability ${p.probabilityLabel}).",
                        explanation = p.ergonomicNote,
                        difficulty = p.difficulty,
                        recognitionCue = p.recognitionCue,
                        expectedPostObjective = ChallengeObjective.SOLVED_UP_TO_AUF,
                    ),
                )
            }
            // 6. Roux, ZZ, Petrus, Ortega
            rouxCases.forEach { add(it.toAlgorithmEntry()) }
            zzAndPetrusCases.forEach { add(it.toAlgorithmEntry()) }
            ortega2x2Cases.forEach { add(it.toAlgorithmEntry()) }
        }
    }

    private fun VerifiedSystemAlgCase.toAlgorithmEntry(): AlgorithmEntry = AlgorithmEntry(
        id = id,
        name = name,
        methodId = methodId,
        subTrack = subTrack,
        stageTag = stageTag,
        shapeGroup = subTrack.title,
        isTwoLook = true,
        cubeSize = cubeSize,
        notation = alg,
        setupNotation = setupNotation,
        purpose = purpose,
        explanation = explanation,
        difficulty = difficulty,
        recognitionCue = recognitionCue,
        expectedPostObjective = expectedObjective,
    )
}
