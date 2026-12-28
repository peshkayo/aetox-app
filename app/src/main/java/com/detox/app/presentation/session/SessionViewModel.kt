package com.detox.app.presentation.session

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.detox.app.domain.session.SessionCoordinator
import com.detox.app.domain.session.remainingSeconds
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SessionUiState(
    val packageName: String? = null,
    val remainingSeconds: Long = 0,
    val totalSeconds: Long = 0,
)

@HiltViewModel
class SessionViewModel @Inject constructor(
    private val coordinator: SessionCoordinator,
) : ViewModel() {

    /** Monotonic clock reading, updated every 500 ms to drive the countdown. */
    private val tick = MutableStateFlow(SystemClock.elapsedRealtime())

    val uiState: StateFlow<SessionUiState> = combine(coordinator.snapshot, tick) { snap, now ->
        val s = snap.activeSession
        SessionUiState(
            packageName = s?.packageName,
            remainingSeconds = s?.let { remainingSeconds(it.remainingMs(now)) } ?: 0,
            totalSeconds = (s?.plannedDurationMs ?: 0) / 1000,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SessionUiState())

    init {
        viewModelScope.launch {
            while (true) {
                tick.value = SystemClock.elapsedRealtime()
                coordinator.expireIfNeeded()
                delay(500)
            }
        }
    }

    fun stopSession() {
        viewModelScope.launch { coordinator.endActiveSession() }
    }
}
