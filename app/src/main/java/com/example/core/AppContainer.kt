package com.example.core

import android.content.Context
import com.example.assistant.AssistantHistoryRepository
import com.example.assistant.DataStoreAssistantHistoryRepository
import com.example.auth.AuthRepository
import com.example.auth.UnconfiguredAuthRepository
import com.example.cameratimer.CameraSolveRepository
import com.example.cameratimer.DataStoreCameraSolveRepository
import com.example.externaltimer.DataStoreExternalTimerRepository
import com.example.externaltimer.ExternalTimerManager
import com.example.externaltimer.ExternalTimerRepository
import com.example.methodbook.DataStoreMethodBookPreferencesRepository
import com.example.methodbook.MethodBookPreferencesRepository
import com.example.personalization.AppThemePreferencesRepository
import com.example.personalization.DataStoreAppThemePreferencesRepository
import com.example.playground.DataStorePlaygroundPreferencesRepository
import com.example.playground.PlaygroundPreferencesRepository
import com.example.solver.DataStoreSolverPreferencesRepository
import com.example.solver.SolverPreferencesRepository
import com.example.timer.data.BackupManager
import com.example.timer.data.DataStoreTimerPreferencesRepository
import com.example.timer.data.SolveRepository
import com.example.timer.data.SwiftCubeDatabase
import com.example.timer.data.TimerPreferencesRepository
import com.example.timer.scramble.ScrambleService
import com.example.training.DataStoreTrainingPreferencesRepository
import com.example.training.TrainingPreferencesRepository

/**
 * Lightweight manual dependency container for SWIFT CUBE.
 * Prepared to grow with 3D/solver modules (Phases 3-5) and Firebase services (Phase 7)
 * without introducing a heavy DI framework before it is needed.
 */
interface AppContainer {
    val preferencesRepository: PreferencesRepository
    val authRepository: AuthRepository
    val timerPreferencesRepository: TimerPreferencesRepository
    val themePreferencesRepository: AppThemePreferencesRepository
    val assistantHistoryRepository: AssistantHistoryRepository
    val playgroundPreferencesRepository: PlaygroundPreferencesRepository
    val solverPreferencesRepository: SolverPreferencesRepository
    val methodBookPreferencesRepository: MethodBookPreferencesRepository
    val trainingPreferencesRepository: TrainingPreferencesRepository
    val cameraSolveRepository: CameraSolveRepository
    val externalTimerRepository: ExternalTimerRepository
    val externalTimerManager: ExternalTimerManager
    val solveRepository: SolveRepository
    val scrambleService: ScrambleService
    val backupManager: BackupManager
}

class DefaultAppContainer(context: Context) : AppContainer {
    private val appContext = context.applicationContext

    override val preferencesRepository: PreferencesRepository by lazy {
        DataStorePreferencesRepository.create(appContext)
    }

    override val authRepository: AuthRepository by lazy {
        UnconfiguredAuthRepository()
    }

    override val timerPreferencesRepository: TimerPreferencesRepository by lazy {
        DataStoreTimerPreferencesRepository.create(appContext)
    }

    override val themePreferencesRepository: AppThemePreferencesRepository by lazy {
        DataStoreAppThemePreferencesRepository.create(appContext)
    }

    override val assistantHistoryRepository: AssistantHistoryRepository by lazy {
        DataStoreAssistantHistoryRepository.create(appContext)
    }

    override val playgroundPreferencesRepository: PlaygroundPreferencesRepository by lazy {
        DataStorePlaygroundPreferencesRepository.create(appContext)
    }

    override val solverPreferencesRepository: SolverPreferencesRepository by lazy {
        DataStoreSolverPreferencesRepository.create(appContext)
    }

    override val methodBookPreferencesRepository: MethodBookPreferencesRepository by lazy {
        DataStoreMethodBookPreferencesRepository.create(appContext)
    }

    override val trainingPreferencesRepository: TrainingPreferencesRepository by lazy {
        DataStoreTrainingPreferencesRepository.create(appContext)
    }

    override val cameraSolveRepository: CameraSolveRepository by lazy {
        DataStoreCameraSolveRepository.create(appContext)
    }

    override val externalTimerRepository: ExternalTimerRepository by lazy {
        DataStoreExternalTimerRepository.create(appContext)
    }

    override val externalTimerManager: ExternalTimerManager by lazy {
        ExternalTimerManager(appContext)
    }

    private val database: SwiftCubeDatabase by lazy {
        SwiftCubeDatabase.getInstance(appContext)
    }

    override val solveRepository: SolveRepository by lazy {
        SolveRepository(database.timerDao())
    }

    override val scrambleService: ScrambleService by lazy {
        ScrambleService()
    }

    override val backupManager: BackupManager by lazy {
        BackupManager(solveRepository)
    }
}
