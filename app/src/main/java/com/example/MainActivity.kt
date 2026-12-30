package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.assistant.AssistantViewModel
import com.example.assistant.configureAppCheck
import com.example.cameratimer.CameraTimerViewModel
import com.example.externaltimer.ExternalTimerViewModel
import com.example.methodbook.MethodBookViewModel
import com.example.personalization.AppBackgroundHost
import com.example.personalization.ThemeViewModel
import com.example.playground.PlaygroundViewModel
import com.example.smartcube.SmartCubeViewModel
import com.example.social.CommunityProfileViewModel
import com.example.solver.SolverViewModel
import com.example.timer.ui.TimerViewModel
import com.example.training.TrainingViewModel
import com.example.ui.AppViewModel
import com.example.ui.navigation.SwiftCubeRootRouter
import com.example.ui.theme.SwiftCubeTheme
import com.example.ui.theme.resolveDarkTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure optional App Check with launch intent before any UI, ViewModels, or Firebase calls.
        // Returns cleanly in local-only builds (e.g., side-by-side `.diagnostic` package).
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        val app = application as? SwiftCubeApplication
        val container = app?.container
        if (container == null) {
            val detail = app?.startupError ?: "Application container was unavailable."
            setContent {
                SwiftCubeTheme(dynamicColor = false) {
                    StartupRecoveryScreen(detail = detail)
                }
            }
            return
        }

        setContent {
            val viewModel: AppViewModel = viewModel(
                factory = AppViewModel.Factory(
                    preferencesRepository = container.preferencesRepository,
                    authRepository = container.authRepository,
                    guestDataMigrationManager = container.guestDataMigrationManager,
                    connectivityObserver = container.connectivityObserver,
                    packageName = packageName,
                    firebaseInitialized = container.firebaseInitialized,
                    firestoreAvailable = container.cloudRepository != null,
                    backendAvailabilityReason = container.backendAvailabilityReason,
                ),
            )
            val timerViewModel: TimerViewModel = viewModel(
                factory = TimerViewModel.Factory(
                    solveRepository = container.solveRepository,
                    timerPreferencesRepository = container.timerPreferencesRepository,
                    scrambleService = container.scrambleService,
                    backupManager = container.backupManager,
                ),
            )
            val themeViewModel: ThemeViewModel = viewModel(
                factory = ThemeViewModel.Factory(
                    repository = container.themePreferencesRepository,
                ),
            )
            val assistantViewModel: AssistantViewModel = viewModel(
                factory = AssistantViewModel.Factory(
                    historyRepository = container.assistantHistoryRepository,
                    provider = container.assistantProvider,
                    cloudRepository = container.cloudRepository,
                ),
            )
            val playgroundViewModel: PlaygroundViewModel = viewModel(
                factory = PlaygroundViewModel.Factory(
                    repository = container.playgroundPreferencesRepository,
                ),
            )
            val solverViewModel: SolverViewModel = viewModel(
                factory = SolverViewModel.Factory(
                    repository = container.solverPreferencesRepository,
                ),
            )
            val methodBookViewModel: MethodBookViewModel = viewModel(
                factory = MethodBookViewModel.Factory(
                    repository = container.methodBookPreferencesRepository,
                ),
            )
            val trainingViewModel: TrainingViewModel = viewModel(
                factory = TrainingViewModel.Factory(
                    trainingRepository = container.trainingPreferencesRepository,
                    solveRepository = container.solveRepository,
                    methodBookRepository = container.methodBookPreferencesRepository,
                    preferencesRepository = container.preferencesRepository,
                    playgroundRepository = container.playgroundPreferencesRepository,
                    scrambleService = container.scrambleService,
                ),
            )
            val cameraTimerViewModel: CameraTimerViewModel = viewModel(
                factory = CameraTimerViewModel.Factory(
                    cameraSolveRepository = container.cameraSolveRepository,
                    solveRepository = container.solveRepository,
                    scrambleService = container.scrambleService,
                ),
            )
            val externalTimerViewModel: ExternalTimerViewModel = viewModel(
                factory = ExternalTimerViewModel.Factory(
                    manager = container.externalTimerManager,
                    repository = container.externalTimerRepository,
                ),
            )
            val smartCubeViewModel: SmartCubeViewModel = viewModel(
                factory = SmartCubeViewModel.Factory(
                    bleManager = container.smartCubeBleManager,
                    solveRepository = container.solveRepository,
                    scrambleService = container.scrambleService,
                ),
            )
            val communityViewModel: CommunityProfileViewModel = viewModel(
                factory = CommunityProfileViewModel.Factory(
                    communityRepository = container.communityPreferencesRepository,
                    solveRepository = container.solveRepository,
                    cloudRepository = container.cloudRepository,
                    assistantProvider = container.assistantProvider,
                ),
            )
            LaunchedEffect(externalTimerViewModel, timerViewModel) {
                externalTimerViewModel.signals.collect { signal ->
                    timerViewModel.handleExternalSignal(signal)
                }
            }
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val themeState by themeViewModel.uiState.collectAsStateWithLifecycle()
            val timerUiState by timerViewModel.uiState.collectAsStateWithLifecycle()

            LaunchedEffect(
                uiState.accountProfile?.uid,
                uiState.accountProfile?.username,
                uiState.profileDisplayName,
                uiState.accountProfile?.email,
                uiState.accountProfile?.emailVerified,
            ) {
                assistantViewModel.bindAuthenticatedUser(uiState.accountProfile?.uid)
                communityViewModel.bindAccount(
                    uid = uiState.accountProfile?.uid,
                    username = uiState.accountProfile?.username,
                    displayName = uiState.profileDisplayName,
                    email = uiState.accountProfile?.email,
                    emailVerified = uiState.accountProfile?.emailVerified == true,
                )
            }
            // Automatic cloud sync on startup, sign-in, and whenever connectivity returns
            LaunchedEffect(
                uiState.accountProfile?.uid,
                uiState.cloudSyncEnabled,
                uiState.isCloudOnline,
            ) {
                if (!uiState.accountProfile?.uid.isNullOrBlank() && uiState.cloudSyncEnabled && uiState.isCloudOnline) {
                    viewModel.syncCloudData(pullFromCloud = true)
                }
            }
            // Automatic debounced cloud push whenever local solves change
            LaunchedEffect(
                uiState.accountProfile?.uid,
                uiState.cloudSyncEnabled,
                uiState.isCloudOnline,
                timerUiState.stats.totalCount,
            ) {
                if (!uiState.accountProfile?.uid.isNullOrBlank() &&
                    uiState.cloudSyncEnabled &&
                    uiState.isCloudOnline &&
                    timerUiState.stats.totalCount > 0
                ) {
                    kotlinx.coroutines.delay(1_500L)
                    viewModel.syncCloudData(pullFromCloud = false)
                }
            }
            LaunchedEffect(uiState.offlineOnlyAssistant) {
                assistantViewModel.setOfflineOnlyMode(uiState.offlineOnlyAssistant)
            }

            SwiftCubeTheme(
                themeMode = uiState.themeMode,
                dynamicColor = false,
                appThemeConfig = themeState.effectiveConfig,
            ) {
                val darkTheme = resolveDarkTheme(uiState.themeMode, themeState.effectiveConfig)
                val isImmersiveArActive = androidx.compose.runtime.remember {
                    androidx.compose.runtime.mutableStateOf(false)
                }
                SyncSystemBars(activity = this, darkTheme = darkTheme)

                AppBackgroundHost(
                    config = themeState.effectiveConfig,
                    showOverlay = !isImmersiveArActive.value,
                    onMissingWallpaper = themeViewModel::recoverMissingWallpaper,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    SwiftCubeRootRouter(
                        uiState = uiState,
                        viewModel = viewModel,
                        timerViewModel = timerViewModel,
                        themeViewModel = themeViewModel,
                        assistantViewModel = assistantViewModel,
                        playgroundViewModel = playgroundViewModel,
                        solverViewModel = solverViewModel,
                        methodBookViewModel = methodBookViewModel,
                        trainingViewModel = trainingViewModel,
                        cameraTimerViewModel = cameraTimerViewModel,
                        externalTimerViewModel = externalTimerViewModel,
                        smartCubeViewModel = smartCubeViewModel,
                        communityViewModel = communityViewModel,
                        onImmersiveArChanged = { isImmersiveArActive.value = it },
                    )
                }
            }
        }
    }
}

@Composable
private fun StartupRecoveryScreen(detail: String) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "SWIFT CUBE",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = "Startup hit an unexpected error before launching the workspace. Please restart the app or reinstall the matching build.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

@Composable
private fun SyncSystemBars(
    activity: ComponentActivity,
    darkTheme: Boolean,
) {
    DisposableEffect(activity, darkTheme) {
        val barStyle = if (darkTheme) {
            SystemBarStyle.dark(Color.TRANSPARENT)
        } else {
            SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        }
        activity.enableEdgeToEdge(
            statusBarStyle = barStyle,
            navigationBarStyle = barStyle,
        )
        onDispose {}
    }
}
