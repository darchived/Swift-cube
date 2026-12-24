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
import com.example.ui.AppViewModel
import com.example.ui.navigation.SwiftCubeAppShell
import com.example.ui.onboarding.OnboardingScreen
import com.example.ui.theme.SwiftCubeTheme
import com.example.ui.theme.resolveDarkTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as SwiftCubeApplication).container
        setContent {
            val viewModel: AppViewModel = viewModel(
                factory = AppViewModel.Factory(container.preferencesRepository),
            )
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            SwiftCubeTheme(themeMode = uiState.themeMode, dynamicColor = false) {
                val darkTheme = resolveDarkTheme(uiState.themeMode)
                SyncSystemBars(activity = this, darkTheme = darkTheme)

                when {
                    !uiState.isLoaded -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.background),
                        )
                    }
                    uiState.shouldShowOnboarding -> {
                        OnboardingScreen(
                            initialThemeMode = uiState.themeMode,
                            initialEvent = uiState.preferredEvent,
                            initialMethod = uiState.preferredMethod,
                            onPreviewThemeMode = viewModel::setThemeMode,
                            onComplete = viewModel::completeOnboarding,
                            onSkip = viewModel::skipOnboarding,
                        )
                    }
                    else -> {
                        SwiftCubeAppShell(
                            uiState = uiState,
                            onSelectThemeMode = viewModel::setThemeMode,
                            onSelectPreferredEvent = viewModel::setPreferredEvent,
                            onSelectPreferredMethod = viewModel::setPreferredMethod,
                            onReplayOnboarding = viewModel::openOnboardingReplay,
                        )
                    }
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
