package com.detox.app.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.detox.app.data.local.SettingsDataStore
import com.detox.app.data.local.ThemePreference
import com.detox.app.data.local.ThemeStyle
import com.detox.app.data.repository.ControlledAppsRepository
import com.detox.app.domain.session.TimerSettings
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

    val timers: StateFlow<TimerSettings> = settings.timerSettings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TimerSettings())

    val controlledApps = appsRepository.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun setTheme(theme: ThemePreference) {
        viewModelScope.launch { settings.setTheme(theme) }
    }

    fun setThemeStyle(style: ThemeStyle) {
        viewModelScope.launch { settings.setThemeStyle(style) }
    }

    private fun updateTimers(change: (TimerSettings) -> TimerSettings) {
        viewModelScope.launch { settings.updateTimers(change) }
    }

    fun setMaxSessionMinutes(minutes: Int) = updateTimers { it.copy(maxSessionMinutes = minutes) }
    fun setCooldownMinutes(minutes: Int) = updateTimers { it.copy(cooldownMinutes = minutes) }
    fun setSkipLimit(limit: Int) = updateTimers { it.copy(skipLimit = limit) }
    fun setSkipDuration(minutes: Int) = updateTimers { it.copy(skipDurationMinutes = minutes) }
    fun setEndingWarning(seconds: Int) = updateTimers { it.copy(endingWarningSeconds = seconds) }
    fun resetTimers() = updateTimers { TimerSettings() }
    fun clearHistory() { viewModelScope.launch { coordinator.clearHistory() } }

    fun toggleSessionDuration(minutes: Int) = updateTimers { timers ->
        val current = timers.sessionDurations
        when {
            minutes !in 1..timers.maxSessionMinutes -> timers
            minutes in current && current.size > 1 -> timers.copy(sessionDurations = current - minutes)
            minutes !in current -> timers.copy(sessionDurations = current + minutes)
            else -> timers
        }
    }

    fun addCustomDuration(minutes: Int) = updateTimers { timers ->
        if (minutes in 1..timers.maxSessionMinutes) timers.copy(sessionDurations = timers.sessionDurations + minutes)
        else timers
    }

    fun setAppEnabled(packageName: String, enabled: Boolean) {
        viewModelScope.launch { appsRepository.setEnabled(packageName, enabled) }
    }

    fun removeApp(packageName: String) {
        viewModelScope.launch { appsRepository.delete(packageName) }
    }
}
