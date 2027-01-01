package com.example.trainer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

data class TrainerUiState(
    val area: TrainerArea = TrainerArea.HOME,
    val selectedCollectionId: TrainerCollectionId? = null,
    val activeAlgorithmCaseId: String? = null,
    val activeAlgorithmSequenceIndex: Int = 0,
    val activeAlgorithmSequenceIds: List<String> = emptyList(),
    val selectedMethodId: TrainerMethodId? = null,
    val activeMethodStageId: String? = null,
    val selectedNotationSymbol: String? = null,
    val lessonStep: TrainerLessonStep = TrainerLessonStep.INTRO,
    val viewMode: TrainerViewMode = TrainerViewMode.VIEW_2D,
    val playback: TrainerPlaybackState? = null,
    val progress: TrainerProgressState = TrainerProgressState(),
) {
    val activeCollection: TrainerCollectionSpec?
        get() = selectedCollectionId?.let { TrainerCatalog.findCollection(it) }

    val activeAlgorithmCase: TrainerAlgorithmCase?
        get() = activeAlgorithmCaseId?.let { TrainerCatalog.findAlgorithmById(it) }

    val activeMethod: TrainerMethodSpec?
        get() = selectedMethodId?.let { TrainerCatalog.findMethod(it) }

    val activeMethodStage: TrainerMethodStage?
        get() = activeMethod?.stages?.firstOrNull { it.id == activeMethodStageId }

    val activeNotation: TrainerNotationEntry?
        get() = selectedNotationSymbol?.let { TrainerCatalog.findNotation(it) }

    val isLessonOpen: Boolean
        get() = activeAlgorithmCaseId != null || activeMethodStageId != null || selectedNotationSymbol != null
}

class TrainerViewModel(
    private val progressRepository: TrainerProgressRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(TrainerUiState())
    val uiState: StateFlow<TrainerUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            progressRepository.progress.collectLatest { saved ->
                _uiState.value = _uiState.value.copy(progress = saved)
            }
        }
    }

    fun selectArea(area: TrainerArea) {
        _uiState.value = _uiState.value.copy(
            area = area,
            selectedCollectionId = null,
            activeAlgorithmCaseId = null,
            activeAlgorithmSequenceIds = emptyList(),
            activeAlgorithmSequenceIndex = 0,
            selectedMethodId = null,
            activeMethodStageId = null,
            selectedNotationSymbol = null,
            lessonStep = TrainerLessonStep.INTRO,
            viewMode = TrainerViewMode.VIEW_2D,
            playback = null,
        )
    }

    fun openCollection(id: TrainerCollectionId) {
        _uiState.value = _uiState.value.copy(
            area = TrainerArea.ALGORITHMS,
            selectedCollectionId = id,
            activeAlgorithmCaseId = null,
            playback = null,
        )
    }

    fun closeCollection() {
        _uiState.value = _uiState.value.copy(
            selectedCollectionId = null,
            activeAlgorithmCaseId = null,
            playback = null,
        )
    }

    fun openAlgorithmCase(caseId: String, sequenceIds: List<String>? = null) {
        val spec = TrainerCatalog.findAlgorithmById(caseId) ?: return
        val seq = sequenceIds ?: TrainerCatalog.findCollection(spec.collectionId).allCases.map { it.id }
        val idx = seq.indexOf(caseId).coerceAtLeast(0)
        val startState = TrainerCubeEngine.buildStartingState(spec)
        val moves = TrainerCubeEngine.parseMoves(spec.alg)
        _uiState.value = _uiState.value.copy(
            area = TrainerArea.ALGORITHMS,
            selectedCollectionId = spec.collectionId,
            activeAlgorithmCaseId = spec.id,
            activeAlgorithmSequenceIds = seq,
            activeAlgorithmSequenceIndex = idx,
            lessonStep = TrainerLessonStep.INTRO,
            viewMode = TrainerViewMode.VIEW_2D,
            playback = TrainerPlaybackState(startState = startState, moves = moves, stepIndex = 0),
        )
    }

    fun openMethod(methodId: TrainerMethodId) {
        _uiState.value = _uiState.value.copy(
            area = TrainerArea.METHODS,
            selectedMethodId = methodId,
            activeMethodStageId = null,
            playback = null,
        )
    }

    fun closeMethod() {
        _uiState.value = _uiState.value.copy(
            selectedMethodId = null,
            activeMethodStageId = null,
            playback = null,
        )
    }

    fun openMethodStage(methodId: TrainerMethodId, stageId: String) {
        val method = TrainerCatalog.findMethod(methodId)
        val stage = method.stages.firstOrNull { it.id == stageId } ?: return
        val startState = TrainerCubeState.solved(stage.cubeSize).applyMoves(stage.setupMoves)
        val moves = TrainerCubeEngine.parseMoves(stage.exampleAlg)
        _uiState.value = _uiState.value.copy(
            area = TrainerArea.METHODS,
            selectedMethodId = methodId,
            activeMethodStageId = stage.id,
            lessonStep = TrainerLessonStep.INTRO,
            viewMode = TrainerViewMode.VIEW_2D,
            playback = TrainerPlaybackState(startState = startState, moves = moves, stepIndex = 0),
        )
    }

    fun openNotation(symbol: String) {
        val entry = TrainerCatalog.findNotation(symbol) ?: return
        val startState = TrainerCubeState.solved(3)
        val moves = TrainerCubeEngine.parseMoves(entry.demoMoves)
        _uiState.value = _uiState.value.copy(
            area = TrainerArea.NOTATIONS,
            selectedNotationSymbol = entry.symbol,
            lessonStep = TrainerLessonStep.EXAMPLE,
            viewMode = TrainerViewMode.VIEW_3D,
            playback = TrainerPlaybackState(startState = startState, moves = moves, stepIndex = 0),
        )
    }

    fun closeLesson() {
        val cur = _uiState.value
        _uiState.value = cur.copy(
            activeAlgorithmCaseId = null,
            activeMethodStageId = null,
            selectedNotationSymbol = null,
            lessonStep = TrainerLessonStep.INTRO,
            viewMode = TrainerViewMode.VIEW_2D,
            playback = null,
        )
    }

    fun setLessonStep(step: TrainerLessonStep) {
        _uiState.value = _uiState.value.copy(lessonStep = step)
    }

    fun setViewMode(mode: TrainerViewMode) {
        _uiState.value = _uiState.value.copy(viewMode = mode)
    }

    fun playbackForward() {
        val pb = _uiState.value.playback ?: return
        _uiState.value = _uiState.value.copy(playback = pb.forward())
    }

    fun playbackReverse() {
        val pb = _uiState.value.playback ?: return
        _uiState.value = _uiState.value.copy(playback = pb.reverse())
    }

    fun playbackReplay() {
        val pb = _uiState.value.playback ?: return
        _uiState.value = _uiState.value.copy(playback = pb.replay())
    }

    fun finishCurrentLessonOrAdvance() {
        val cur = _uiState.value
        when {
            cur.activeAlgorithmCaseId != null -> {
                val algId = cur.activeAlgorithmCaseId
                viewModelScope.launch { progressRepository.markAlgorithmCompleted(algId) }
                val nextIdx = cur.activeAlgorithmSequenceIndex + 1
                if (nextIdx < cur.activeAlgorithmSequenceIds.size) {
                    openAlgorithmCase(cur.activeAlgorithmSequenceIds[nextIdx], cur.activeAlgorithmSequenceIds)
                } else {
                    closeLesson()
                }
            }
            cur.selectedMethodId != null && cur.activeMethodStageId != null -> {
                val mId = cur.selectedMethodId
                val sId = cur.activeMethodStageId
                viewModelScope.launch { progressRepository.markMethodStageCompleted(mId, sId) }
                val stages = TrainerCatalog.findMethod(mId).stages
                val idx = stages.indexOfFirst { it.id == sId }
                if (idx >= 0 && idx + 1 < stages.size) {
                    openMethodStage(mId, stages[idx + 1].id)
                } else {
                    closeLesson()
                }
            }
            cur.selectedNotationSymbol != null -> {
                val sym = cur.selectedNotationSymbol
                viewModelScope.launch { progressRepository.markNotationCompleted(sym) }
                val list = TrainerCatalog.notations
                val idx = list.indexOfFirst { it.symbol == sym }
                if (idx >= 0 && idx + 1 < list.size) {
                    openNotation(list[idx + 1].symbol)
                } else {
                    closeLesson()
                }
            }
        }
    }

    fun handleBack(onExitTrainer: () -> Unit) {
        val cur = _uiState.value
        when {
            cur.isLessonOpen -> closeLesson()
            cur.selectedCollectionId != null -> closeCollection()
            cur.selectedMethodId != null -> closeMethod()
            cur.area != TrainerArea.HOME -> selectArea(TrainerArea.HOME)
            else -> onExitTrainer()
        }
    }

    class Factory(
        private val progressRepository: TrainerProgressRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(TrainerViewModel::class.java)) {
                "Unknown ViewModel class: ${modelClass.name}"
            }
            return TrainerViewModel(progressRepository) as T
        }
    }
}
