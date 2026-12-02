package com.detox.app.presentation.duration

import android.content.Context
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.detox.app.domain.session.SessionCoordinator
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DurationUiState(
    val interceptedPackage: String? = null,
    val durations: List<Int> = SessionCoordinator.ALLOWED_DURATIONS,
    val busy: Boolean = false,
) {
    val maxMinutes = SessionCoordinator.MAX_SESSION_MINUTES
}

@HiltViewModel
class DurationViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val coordinator: SessionCoordinator,
) : ViewModel() {

    val uiState: StateFlow<DurationUiState> = coordinator.snapshot
        .map {
            DurationUiState(
                interceptedPackage = it.interceptedPackage,
                durations = coordinator.sessionDurations.sorted(),
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DurationUiState())

    fun startSession(minutes: Int, onStarted: () -> Unit) {
        viewModelScope.launch {
            if (coordinator.startSession(minutes)) {
                // Hand the user off to the controlled app they asked for.
                val pkg = coordinator.snapshot.value.activeSession?.packageName
                if (pkg != null) {
                    context.packageManager.getLaunchIntentForPackage(pkg)
                        ?.let { context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                }
                onStarted()
            }
        }
    }
}
