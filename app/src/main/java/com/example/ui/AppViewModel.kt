package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.PreferencesRepository
import com.example.core.UserPreferences
import com.example.model.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AppUiState(
    val isLoaded: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val onboardingCompleted: Boolean = false,
    val showOnboardingReplay: Boolean = false,
    val preferredEvent: String = "3×3×3",
    val preferredMethod: String = "Beginner",
) {
    val shouldShowOnboarding: Boolean
        get() = isLoaded && (!onboardingCompleted || showOnboardingReplay)
}

class AppViewModel(
    private val preferencesRepository: PreferencesRepository,
) : ViewModel() {

    private val replayOnboarding = MutableStateFlow(false)

    val uiState: StateFlow<AppUiState> = combine(
        preferencesRepository.preferences,
        replayOnboarding,
    ) { prefs: UserPreferences, replay: Boolean ->
        AppUiState(
            isLoaded = true,
            themeMode = prefs.themeMode,
            onboardingCompleted = prefs.onboardingCompleted,
            showOnboardingReplay = replay,
            preferredEvent = prefs.preferredEvent,
            preferredMethod = prefs.preferredMethod,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = AppUiState(isLoaded = false),
    )

    fun setThemeMode(themeMode: ThemeMode) {
        viewModelScope.launch {
            preferencesRepository.setThemeMode(themeMode)
        }
    }

    fun setPreferredEvent(event: String) {
        viewModelScope.launch {
            preferencesRepository.setPreferredEvent(event)
        }
    }

    fun setPreferredMethod(method: String) {
        viewModelScope.launch {
            preferencesRepository.setPreferredMethod(method)
        }
    }

    fun completeOnboarding(
        themeMode: ThemeMode,
        preferredEvent: String,
        preferredMethod: String,
    ) {
        viewModelScope.launch {
            preferencesRepository.completeOnboarding(
                themeMode = themeMode,
                preferredEvent = preferredEvent,
                preferredMethod = preferredMethod,
            )
            replayOnboarding.value = false
        }
    }

    fun skipOnboarding() {
        viewModelScope.launch {
            preferencesRepository.setOnboardingCompleted(true)
            replayOnboarding.value = false
        }
    }

    fun openOnboardingReplay() {
        replayOnboarding.value = true
    }

    class Factory(
        private val preferencesRepository: PreferencesRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(AppViewModel::class.java)) {
                "Unknown ViewModel class: ${modelClass.name}"
            }
            return AppViewModel(preferencesRepository) as T
        }
    }
}
