package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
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

        // STEP 1: Configure App Check with launch intent before any UI, ViewModels, or Firebase calls
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        val container = (application as SwiftCubeApplication).container
        setContent {
            val viewModel: AppViewModel = viewModel(
                factory = AppViewModel.Factory(
                    preferencesRepository = container.preferencesRepository,
                    authRepository = container.authRepository,
                    guestDataMigrationManager = container.guestDataMigrationManager,
                    connectivityObserver = container.connectivityObserver,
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
                ),
            )
            val externalTimerViewModel: ExternalTimerViewModel = viewModel(
                factory = ExternalTimerViewModel.Factory(
                    manager = container.externalTimerManager,
                    repository = container.externalTimerRepository,
                ),
            )
            LaunchedEffect(externalTimerViewModel, timerViewModel) {
                externalTimerViewModel.signals.collect { signal ->
                    timerViewModel.handleExternalSignal(signal)
                }
            }
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val themeState by themeViewModel.uiState.collectAsStateWithLifecycle()

            LaunchedEffect(uiState.accountProfile?.uid) {
                assistantViewModel.bindAuthenticatedUser(uiState.accountProfile?.uid)
            }
            LaunchedEffect(uiState.offlineOnlyAssistant) {
                assistantViewModel.setOfflineOnlyMode(uiState.offlineOnlyAssistant)
            }

            SwiftCubeTheme(
                themeMode = uiState.themeMode,
                dynamicColor = false,
                appThemeConfig = themeState.config,
            ) {
                val darkTheme = resolveDarkTheme(uiState.themeMode, themeState.config)
                SyncSystemBars(activity = this, darkTheme = darkTheme)

                AppBackgroundHost(
                    config = themeState.config,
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
                    )
                }
            }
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
