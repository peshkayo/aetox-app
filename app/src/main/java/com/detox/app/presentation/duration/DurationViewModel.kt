package com.detox.app.presentation.duration

import android.content.Context
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.detox.app.data.local.SettingsDataStore
import com.detox.app.domain.session.SessionCoordinator
import com.detox.app.domain.session.TimerSettings
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DurationUiState(
    val appName: String? = null,
    val durations: List<Int> = emptyList(),
    val maxMinutes: Int = 10,
    val cooldownMinutes: Int = 10,
)

@HiltViewModel
class DurationViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val coordinator: SessionCoordinator,
    settings: SettingsDataStore,
) : ViewModel() {
    val uiState: StateFlow<DurationUiState> = combine(
        coordinator.snapshot, settings.timerSettings,
    ) { snap, timers ->
        val name = snap.interceptedPackage?.let { pkg ->
            runCatching {
                val pm = context.packageManager
                pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
            }.getOrDefault(pkg)
        }
        DurationUiState(name, timers.sessionDurations.sorted(), timers.maxSessionMinutes, timers.cooldownMinutes)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DurationUiState())

    fun startSession(minutes: Int) {
        viewModelScope.launch {
            if (coordinator.startSession(minutes)) {
                val pkg = coordinator.snapshot.value.activeSession?.packageName
                pkg?.let { context.packageManager.getLaunchIntentForPackage(it) }?.let {
                    context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            }
        }
    }

    fun cancel() { viewModelScope.launch { coordinator.cancelChallenge() } }
}
