package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.timer.ui.TimerViewModel
import com.example.ui.AppViewModel
import com.example.ui.navigation.SwiftCubeRootRouter
import com.example.ui.theme.SwiftCubeTheme
import com.example.ui.theme.resolveDarkTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as SwiftCubeApplication).container
        setContent {
            val viewModel: AppViewModel = viewModel(
                factory = AppViewModel.Factory(
                    preferencesRepository = container.preferencesRepository,
                    authRepository = container.authRepository,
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
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            SwiftCubeTheme(themeMode = uiState.themeMode, dynamicColor = false) {
                val darkTheme = resolveDarkTheme(uiState.themeMode)
                SyncSystemBars(activity = this, darkTheme = darkTheme)

                SwiftCubeRootRouter(
                    uiState = uiState,
                    viewModel = viewModel,
                    timerViewModel = timerViewModel,
                )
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
