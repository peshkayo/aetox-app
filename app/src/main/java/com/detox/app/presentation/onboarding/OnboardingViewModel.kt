package com.detox.app.presentation.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.detox.app.data.local.SettingsDataStore
import com.detox.app.data.repository.ControlledAppsRepository
import com.detox.app.data.local.entity.ControlledAppEntity
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val settings: SettingsDataStore,
    private val controlledApps: ControlledAppsRepository,
) : ViewModel() {

    val onboardingCompleted: StateFlow<Boolean> = settings.onboardingCompleted
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    fun completeOnboarding() {
        viewModelScope.launch { settings.setOnboardingCompleted() }
    }

    fun addControlledApp(app: ControlledAppEntity) {
        viewModelScope.launch { controlledApps.upsert(app) }
    }
}
