package com.detox.app.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.detox.app.data.local.SettingsDataStore
import com.detox.app.data.local.ThemePreference
import com.detox.app.data.local.ThemeStyle
import com.detox.app.data.repository.ControlledAppsRepository
import com.detox.app.domain.session.SessionCoordinator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settings: SettingsDataStore,
    private val appsRepository: ControlledAppsRepository,
    private val coordinator: SessionCoordinator,
) : ViewModel() {

    val theme: StateFlow<ThemePreference> = settings.theme
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ThemePreference.System)

    val themeStyle: StateFlow<ThemeStyle> = settings.themeStyle
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ThemeStyle.Dynamic)

    val cooldownMinutes: StateFlow<Int> = settings.cooldownMinutes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SettingsDataStore.DEFAULT_COOLDOWN_MINUTES)

    val skipLimit: StateFlow<Int> = settings.skipLimit
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SettingsDataStore.DEFAULT_SKIP_LIMIT)

    val sessionDurations: StateFlow<Set<Int>> = settings.sessionDurations
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SettingsDataStore.ALL_DURATIONS)

    val controlledApps = appsRepository.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun setTheme(theme: ThemePreference) {
        viewModelScope.launch { settings.setTheme(theme) }
    }

    fun setThemeStyle(style: ThemeStyle) {
        viewModelScope.launch { settings.setThemeStyle(style) }
    }

    fun setCooldownMinutes(minutes: Int) {
        viewModelScope.launch {
            settings.setCooldownMinutes(minutes)
            coordinator.cooldownMinutes = minutes
        }
    }

    fun setSkipLimit(limit: Int) {
        viewModelScope.launch { settings.setSkipLimit(limit) }
    }

    fun toggleSessionDuration(minutes: Int) {
        viewModelScope.launch {
            val current = sessionDurations.value.toMutableSet()
            if (minutes in current) {
                if (current.size > 1) current.remove(minutes) // keep at least one
            } else {
                current.add(minutes)
            }
            settings.setSessionDurations(current)
            coordinator.sessionDurations = current
        }
    }

    fun addCustomDuration(minutes: Int) {
        viewModelScope.launch {
            if (minutes !in 1..SettingsDataStore.MAX_SESSION_DURATION) return@launch
            val updated = sessionDurations.value + minutes
            settings.setSessionDurations(updated)
            coordinator.sessionDurations = updated
        }
    }

    fun setAppEnabled(packageName: String, enabled: Boolean) {
        viewModelScope.launch { appsRepository.setEnabled(packageName, enabled) }
    }

    fun removeApp(packageName: String) {
        viewModelScope.launch { appsRepository.delete(packageName) }
    }
}
