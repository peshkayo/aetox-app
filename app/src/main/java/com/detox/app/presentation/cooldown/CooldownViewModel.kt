package com.detox.app.presentation.cooldown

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

data class CooldownUiState(
    val remainingSeconds: Long = 0,
    val cooldownMinutes: Int = 10,
)

@HiltViewModel
class CooldownViewModel @Inject constructor(
    private val coordinator: SessionCoordinator,
) : ViewModel() {

    private val tick = MutableStateFlow(System.currentTimeMillis())

    val uiState: StateFlow<CooldownUiState> = combine(coordinator.snapshot, tick) { snap, now ->
        val remainingMs = if (snap.cooldownEndsAtMs > 0) {
            (snap.cooldownEndsAtMs - now).coerceAtLeast(0)
        } else snap.cooldownRemainingMs
        CooldownUiState(
            remainingSeconds = remainingSeconds(remainingMs),
            cooldownMinutes = (snap.cooldownDurationMs / 60_000L).toInt(),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CooldownUiState())

    init {
        viewModelScope.launch {
            while (true) {
                tick.value = System.currentTimeMillis()
                coordinator.expireIfNeeded()
                delay(1000)
            }
        }
    }
}
