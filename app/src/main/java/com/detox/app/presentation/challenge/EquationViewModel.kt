package com.detox.app.presentation.challenge

import android.content.Context
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.detox.app.data.local.SettingsDataStore
import com.detox.app.domain.math.DifficultyLevel
import com.detox.app.domain.math.QuadraticEquation
import com.detox.app.domain.session.SessionCoordinator
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class EquationUiState(
    val equation: QuadraticEquation? = null,
    val level: DifficultyLevel = DifficultyLevel.Easy,
    val sessionsToday: Int = 0,
    /** Brief neutral feedback after a wrong answer; never reveals the answer. */
    val wrongAttempts: Int = 0,
    val solved: Boolean = false,
    val skipsRemaining: Int = 0,
) {
    val levelTitle: String get() = when (level) {
        DifficultyLevel.Easy -> "Уровень 1 — лёгкий"
        DifficultyLevel.Normal -> "Уровень 2 — обычный"
        DifficultyLevel.Medium -> "Уровень 3 — средний"
        DifficultyLevel.Hard -> "Уровень 4 — сложный"
        DifficultyLevel.Challenge -> "Уровень 5 — максимум"
    }
}

@HiltViewModel
class EquationViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val coordinator: SessionCoordinator,
    private val settings: SettingsDataStore,
) : ViewModel() {

    private val wrongAttempts = MutableStateFlow(0)
    private val solved = MutableStateFlow(false)

    private val skipsUsed = settings.equationSkipsUsedToday
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    private val skipLimit = settings.skipLimit
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SettingsDataStore.DEFAULT_SKIP_LIMIT)

    val uiState: StateFlow<EquationUiState> = combine(
        coordinator.snapshot,
        wrongAttempts,
        solved,
        skipsUsed,
        skipLimit,
    ) { snap, wrong, done, skips, limit ->
        EquationUiState(
            equation = coordinator.currentEquation(),
            level = coordinator.currentDifficulty(),
            sessionsToday = snap.sessionsToday,
            wrongAttempts = wrong,
            solved = done,
            skipsRemaining = (limit - skips).coerceAtLeast(0),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), EquationUiState())

    fun submit(raw: String) {
        val answer = raw.trim().toLongOrNull() ?: return
        viewModelScope.launch {
            val ok = coordinator.submitAnswer(answer)
            if (ok) {
                solved.value = true
            } else {
                wrongAttempts.value += 1
            }
        }
    }

    /**
     * Bypasses the equation entirely: consumes one daily skip and starts a
     * fixed 1-minute session for the intercepted package.
     */
    fun skipChallenge() {
        viewModelScope.launch {
            val used = settings.equationSkipsUsedToday.first()
            val limit = settings.skipLimit.first()
            if (used >= limit) return@launch
            settings.recordEquationSkip()
            if (coordinator.startSession(SessionCoordinator.SKIP_DURATION_MINUTES)) {
                val pkg = coordinator.snapshot.value.activeSession?.packageName
                if (pkg != null) {
                    context.packageManager.getLaunchIntentForPackage(pkg)
                        ?.let { context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                }
            }
        }
    }

    fun consumeSolved() {
        solved.value = false
    }
}
