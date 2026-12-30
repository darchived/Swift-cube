package com.example.core

import android.content.Context
import android.util.Log
import com.example.archive.ArchiveManager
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
import com.example.cloud.BackendDiagnostics
import com.example.cloud.ConnectivityObserver
import com.example.cloud.GuestDataMigrationManager
import com.example.cloud.SwiftCubeCloudRepository
import com.example.cloud.resolveBackendDiagnostics
import com.example.externaltimer.DataStoreExternalTimerRepository
import com.example.externaltimer.ExternalTimerManager
import com.example.externaltimer.ExternalTimerRepository
import com.example.methodbook.DataStoreMethodBookPreferencesRepository
import com.example.methodbook.MethodBookPreferencesRepository
import com.example.music.DataStoreMusicRepository
import com.example.music.MusicRepository
import com.example.personalization.AppThemePreferencesRepository
import com.example.personalization.DataStoreAppThemePreferencesRepository
import com.example.playground.DataStorePlaygroundPreferencesRepository
import com.example.playground.PlaygroundPreferencesRepository
import com.example.smartcube.SmartCubeBleManager
import com.example.social.CommunityPreferencesRepository
import com.example.social.DataStoreCommunityPreferencesRepository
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

private const val CONTAINER_TAG = "AppContainer"

/**
 * Lightweight manual dependency container for SWIFT CUBE.
 * Provides lazy local repositories alongside optional Phase 7 Firebase Auth, Cloud Firestore,
 * Guest Data Migration, Connectivity, and Firebase AI Logic assistant services.
 *
 * When Firebase config is absent or initialization fails (e.g., `.diagnostic` side-by-side
 * package or offline/unconfigured environment), cloud services fall back safely to honest
 * local-only implementations instead of crashing startup.
 */
interface AppContainer {
    val preferencesRepository: PreferencesRepository
    val authRepository: AuthRepository
    val cloudRepository: SwiftCubeCloudRepository?
    val firebaseInitialized: Boolean
    val backendAvailabilityReason: String?
    val connectivityObserver: ConnectivityObserver
    fun backendDiagnostics(isOnline: Boolean): BackendDiagnostics
    val guestDataMigrationManager: GuestDataMigrationManager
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
    val smartCubeBleManager: SmartCubeBleManager
    val communityPreferencesRepository: CommunityPreferencesRepository
    val solveRepository: SolveRepository
    val scrambleService: ScrambleService
    val backupManager: BackupManager
    val musicRepository: MusicRepository
    val archiveManager: ArchiveManager
}

class DefaultAppContainer(context: Context) : AppContainer {
    private val appContext = context.applicationContext

    private val firebaseInitState: Pair<Boolean, String?> by lazy {
        try {
            val options = com.google.firebase.FirebaseOptions.fromResource(appContext)
            val app = FirebaseApp.getApps(appContext).firstOrNull()
                ?: if (options != null) FirebaseApp.initializeApp(appContext, options) else FirebaseApp.initializeApp(appContext)
            if (app != null) {
                true to null
            } else {
                val resId = appContext.resources.getIdentifier("google_app_id", "string", appContext.packageName)
                val reason = if (resId == 0) {
                    "Firebase configuration is missing for ${appContext.packageName} (google_app_id resource not generated). Local Guest Mode works offline."
                } else {
                    "Cloud backend is not configured for package ${appContext.packageName}. Local features are active; Guest Mode works offline."
                }
                Log.w(CONTAINER_TAG, reason)
                false to reason
            }
        } catch (t: Throwable) {
            val detail = t.message?.take(120) ?: t::class.simpleName.orEmpty()
            val reason = "Cloud backend initialization unavailable ($detail). Local features are active; Guest Mode works offline."
            Log.w(CONTAINER_TAG, reason, t)
            false to reason
        }
    }

    override val firebaseInitialized: Boolean
        get() = firebaseInitState.first

    override val backendAvailabilityReason: String?
        get() = firebaseInitState.second

    override fun backendDiagnostics(isOnline: Boolean): BackendDiagnostics = resolveBackendDiagnostics(
        packageName = appContext.packageName,
        firebaseAppInitialized = firebaseInitialized,
        firestoreAvailable = cloudRepository != null,
        authAvailable = authRepository.isBackendConfigured,
        isOnline = isOnline,
        isAuthenticated = authRepository.currentUser() != null,
        availabilityReason = backendAvailabilityReason ?: authRepository.statusNotice,
    )

    override val preferencesRepository: PreferencesRepository by lazy {
        DataStorePreferencesRepository.create(appContext)
    }

    override val connectivityObserver: ConnectivityObserver by lazy {
        ConnectivityObserver(appContext)
    }

    override val cloudRepository: SwiftCubeCloudRepository? by lazy {
        if (!firebaseInitState.first) {
            null
        } else {
            try {
                SwiftCubeCloudRepository(appContext)
            } catch (t: Throwable) {
                Log.e(CONTAINER_TAG, "Firestore unavailable at startup; continuing in local-only mode.", t)
                null
            }
        }
    }

    override val authRepository: AuthRepository by lazy {
        if (!firebaseInitState.first) {
            UnconfiguredAuthRepository(
                customStatusNotice = firebaseInitState.second
                    ?: "Firebase configuration is missing in this build. Continue as Guest to use all local features.",
            )
        } else {
            try {
                FirebaseAuthRepository(
                    context = appContext,
                    cloudRepository = cloudRepository,
                )
            } catch (t: Throwable) {
                Log.e(CONTAINER_TAG, "Firebase Auth unavailable at startup; using unconfigured fallback.", t)
                UnconfiguredAuthRepository(
                    customStatusNotice = "Firebase Auth could not initialize on this build (${t.message?.take(100) ?: t::class.simpleName}). Continue as Guest for local access.",
                )
            }
        }
    }

    override val assistantProvider: AssistantProvider by lazy {
        val remote = cloudRepository
        if (!firebaseInitState.first || remote == null) {
            OfflineSpeedcubingAssistantProvider()
        } else {
            try {
                FirebaseAiAssistantProvider(
                    connectivityObserver = connectivityObserver,
                    cloudRepository = remote,
                )
            } catch (t: Throwable) {
                Log.e(CONTAINER_TAG, "Firebase AI Logic unavailable at startup; using offline help fallback.", t)
                OfflineSpeedcubingAssistantProvider()
            }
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

    override val smartCubeBleManager: SmartCubeBleManager by lazy {
        SmartCubeBleManager(appContext)
    }

    override val communityPreferencesRepository: CommunityPreferencesRepository by lazy {
        DataStoreCommunityPreferencesRepository.create(appContext)
    }

    private val database: SwiftCubeDatabase by lazy {
        SwiftCubeDatabase.getInstance(appContext)
    }

    override val solveRepository: SolveRepository by lazy {
        SolveRepository(database.timerDao())
    }

    override val guestDataMigrationManager: GuestDataMigrationManager by lazy {
        GuestDataMigrationManager(
            solveRepository = solveRepository,
            assistantHistoryRepository = assistantHistoryRepository,
            preferencesRepository = preferencesRepository,
            cloudRepository = cloudRepository,
        )
    }

    override val scrambleService: ScrambleService by lazy {
        ScrambleService()
    }

    override val backupManager: BackupManager by lazy {
        BackupManager(solveRepository)
    }

    override val musicRepository: MusicRepository by lazy {
        DataStoreMusicRepository.create(appContext)
    }

    override val archiveManager: ArchiveManager by lazy {
        ArchiveManager(
            themeRepository = themePreferencesRepository,
            timerPreferencesRepository = timerPreferencesRepository,
            backupManager = backupManager,
            musicRepository = musicRepository,
        )
    }
}
