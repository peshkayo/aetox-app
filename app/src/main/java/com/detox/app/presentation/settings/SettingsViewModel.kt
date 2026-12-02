package com.detox.app.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.detox.app.data.local.SettingsDataStore
import com.detox.app.data.local.ThemePreference
import com.detox.app.data.repository.ControlledAppsRepository
import com.detox.app.data.repository.SessionRepository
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
    private val sessions: SessionRepository,
) : ViewModel() {

    val theme: StateFlow<ThemePreference> = settings.theme
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ThemePreference.System)

    val controlledApps = appsRepository.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun setTheme(theme: ThemePreference) {
        viewModelScope.launch { settings.setTheme(theme) }
    }

    fun setAppEnabled(packageName: String, enabled: Boolean) {
        viewModelScope.launch { appsRepository.setEnabled(packageName, enabled) }
    }

    fun removeApp(packageName: String) {
        viewModelScope.launch { appsRepository.delete(packageName) }
    }
}
