package com.example.core

import android.content.Context
import android.util.Log
import com.example.assistant.AssistantHistoryRepository
import com.example.assistant.AssistantProvider
import com.example.assistant.DataStoreAssistantHistoryRepository
import com.example.assistant.FirebaseAiAssistantProvider
import com.example.assistant.OfflineSpeedcubingAssistantProvider
import com.example.auth.AuthRepository
import com.example.auth.FirebaseAuthRepository
import com.example.auth.UnconfiguredAuthRepository
import com.example.cameratimer.CameraSolveRepository
import com.example.cameratimer.DataStoreCameraSolveRepository
import com.example.cloud.ConnectivityObserver
import com.example.cloud.GuestDataMigrationManager
import com.example.cloud.SwiftCubeCloudRepository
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
import com.google.firebase.FirebaseApp

private const val STARTUP_TAG = "SwiftCubeStartup"

/**
 * Lightweight manual dependency container. Local features must remain usable even when a
 * CI/testing build has no Firebase google-services configuration. Cloud services are only
 * constructed after the default Firebase app is confirmed to exist.
 */
interface AppContainer {
    val preferencesRepository: PreferencesRepository
    val authRepository: AuthRepository
    val cloudRepository: SwiftCubeCloudRepository?
    val connectivityObserver: ConnectivityObserver?
    val guestDataMigrationManager: GuestDataMigrationManager?
    val assistantProvider: AssistantProvider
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

    // Evaluated lazily: MainActivity configures App Check before any Firebase-backed
    // dependency is requested from this container.
    private val hasDefaultFirebaseApp: Boolean
        get() = FirebaseApp.getApps(appContext).any { it.name == FirebaseApp.DEFAULT_APP_NAME }

    init {
        if (!hasDefaultFirebaseApp) {
            Log.w(
                STARTUP_TAG,
                "No default Firebase app configuration found. Starting in local-only mode; " +
                    "Google Sign-In, Firestore sync, and online AI are disabled for this build.",
            )
        }
    }

    override val preferencesRepository: PreferencesRepository by lazy {
        DataStorePreferencesRepository.create(appContext)
    }

    override val connectivityObserver: ConnectivityObserver? by lazy {
        if (hasDefaultFirebaseApp) ConnectivityObserver(appContext) else null
    }

    override val cloudRepository: SwiftCubeCloudRepository? by lazy {
        if (hasDefaultFirebaseApp) runCatching {
            SwiftCubeCloudRepository(appContext)
        }.onFailure {
            Log.e(STARTUP_TAG, "Firebase is configured but Firestore could not be initialized; cloud features are disabled.", it)
        }.getOrNull() else null
    }

    override val authRepository: AuthRepository by lazy {
        val cloud = cloudRepository
        if (hasDefaultFirebaseApp && cloud != null) {
            FirebaseAuthRepository(context = appContext, cloudRepository = cloud)
        } else {
            UnconfiguredAuthRepository()
        }
    }

    override val assistantProvider: AssistantProvider by lazy {
        val observer = connectivityObserver
        if (hasDefaultFirebaseApp && observer != null) {
            FirebaseAiAssistantProvider(
                connectivityObserver = observer,
                cloudRepository = cloudRepository,
            )
        } else {
            OfflineSpeedcubingAssistantProvider()
        }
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

    override val guestDataMigrationManager: GuestDataMigrationManager? by lazy {
        val cloud = cloudRepository
        if (hasDefaultFirebaseApp && cloud != null) {
            GuestDataMigrationManager(
                solveRepository = solveRepository,
                assistantHistoryRepository = assistantHistoryRepository,
                preferencesRepository = preferencesRepository,
                cloudRepository = cloud,
            )
        } else {
            null
        }
    }

    override val scrambleService: ScrambleService by lazy {
        ScrambleService()
    }

    override val backupManager: BackupManager by lazy {
        BackupManager(solveRepository)
    }
}
