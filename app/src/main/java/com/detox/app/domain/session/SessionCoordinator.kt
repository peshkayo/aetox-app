package com.detox.app.domain.session

import com.detox.app.data.local.entity.CooldownEntity
import com.detox.app.data.local.entity.EquationAttemptEntity
import com.detox.app.data.local.entity.SessionEntity
import com.detox.app.domain.math.DifficultyLevel
import com.detox.app.domain.math.EquationGenerator
import com.detox.app.domain.math.QuadraticEquation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Persistence boundary — implemented by the data layer over Room. */
interface SessionStore {
    /** Sessions started during the current local calendar day. */
    suspend fun countSessionsToday(): Int
    suspend fun insertSession(session: SessionEntity): Long
    suspend fun finishSession(id: Long, endedAt: Long, cooldown: CooldownEntity)
    suspend fun getActiveSession(): SessionEntity?
    suspend fun insertAttempt(attempt: EquationAttemptEntity): Long
    suspend fun getLatestCooldown(): CooldownEntity?
    suspend fun clearHistory()
}

/**
 * Single source of truth for the session barrier state machine.
 *
 * Rules enforced here (and unit-tested without Android):
 *  - at most one active session;
 *  - session length and cooldown follow the user's persisted timer settings;
 *  - difficulty level derives from sessions started today, never from
 *    the number of wrong answers;
 *  - all timing uses the injected monotonic clock so it survives wall-clock
 *    changes; persisted deadlines additionally survive process death.
 */
class SessionCoordinator(
    private val store: SessionStore,
    private val equationGenerator: EquationGenerator,
    private val elapsedClock: () -> Long,
    private val wallClock: () -> Long,
    private val loadTimers: suspend () -> TimerSettings = { TimerSettings() },
) {
    private val mutex = Mutex()

    private val _snapshot = MutableStateFlow(SessionSnapshot())
    val snapshot: StateFlow<SessionSnapshot> = _snapshot.asStateFlow()

    // Transient challenge state (not persisted): current equation + attempts.
    private var pendingPackage: String? = null
    private var currentEquation: QuadraticEquation? = null
    private var currentLevel: DifficultyLevel = DifficultyLevel.Easy

    /**
     * Called by the accessibility layer when a controlled package reaches the
     * foreground. Returns true when the launch should be allowed right now
     * (active session covers it), false when the user must pass the barrier.
     */
    suspend fun onControlledAppLaunched(packageName: String): Boolean = mutex.withLock {
        expireIfNeededLocked()
        val snap = _snapshot.value
        snap.activeSession?.let { return it.packageName == packageName }
        if (snap.isCooldownActive) {
            _snapshot.value = snap.copy(state = AppState.Cooldown)
            return false
        }
        // Duplicate window events must not reset a challenge the user is already solving.
        if (snap.interceptedPackage == packageName &&
            (snap.state == AppState.EquationChallenge || snap.state == AppState.DurationSelection)
        ) return false
        startChallenge(packageName)
        false
    }

    /** Current challenge equation, or null if no challenge is pending. */
    fun currentEquation(): QuadraticEquation? = currentEquation

    fun currentDifficulty(): DifficultyLevel = currentLevel

    /**
     * Validates the user's discriminant answer. On a wrong answer a NEW
     * equation of the same level is generated immediately — the correct
     * answer is never revealed.
     *
     * @return true when the answer was correct and duration selection may start.
     */
    suspend fun submitAnswer(answer: Long): Boolean = mutex.withLock {
        if (_snapshot.value.state != AppState.EquationChallenge) return false
        val eq = currentEquation ?: return false
        val correct = eq.discriminant() == answer
        store.insertAttempt(
            EquationAttemptEntity(
                sessionId = null,
                a = eq.a, b = eq.b, c = eq.c,
                correctDiscriminant = eq.discriminant(),
                submittedAnswer = answer,
                isCorrect = correct,
                difficultyLevel = currentLevel.sessionsThreshold,
                createdAt = wallClock(),
            )
        )
        if (correct) {
            _snapshot.value = _snapshot.value.copy(state = AppState.DurationSelection)
            true
        } else {
            // Same level — wrong answers never raise difficulty.
            currentEquation = equationGenerator.generate(currentLevel)
            _snapshot.value = _snapshot.value.copy(state = AppState.EquationChallenge)
            false
        }
    }

    /** User explicitly picked a configured duration after solving the challenge. */
    suspend fun startSession(durationMinutes: Int): Boolean = mutex.withLock {
        expireIfNeededLocked()
        val timers = loadTimers().normalized()
        if (_snapshot.value.state != AppState.DurationSelection ||
            durationMinutes !in timers.sessionDurations
        ) return false
        startSessionLocked(durationMinutes)
    }

    /** A daily skip grants its own configured duration, independent of the preset list. */
    suspend fun startSkippedSession(recordSkip: suspend () -> Unit = {}): Boolean = mutex.withLock {
        expireIfNeededLocked()
        val timers = loadTimers().normalized()
        if (_snapshot.value.state != AppState.EquationChallenge || timers.skipLimit == 0) return false
        startSessionLocked(timers.skipDurationMinutes, recordSkip)
    }

    /** Voluntary cancellation returns to the dashboard without starting a session. */
    suspend fun cancelChallenge() = mutex.withLock {
        val snap = _snapshot.value
        if (snap.state == AppState.EquationChallenge || snap.state == AppState.DurationSelection) {
            pendingPackage = null
            currentEquation = null
            _snapshot.value = snap.copy(state = AppState.Idle, interceptedPackage = null)
        }
    }

    private suspend fun startSessionLocked(durationMinutes: Int, recordSkip: suspend () -> Unit = {}): Boolean {
        val snap = _snapshot.value
        val pkg = pendingPackage ?: return false
        if (snap.activeSession != null || snap.isCooldownActive) return false

        val level = currentLevel
        val nowElapsed = elapsedClock()
        val session = SessionEntity(
            packageName = pkg,
            startedAt = wallClock(),
            plannedDurationSeconds = durationMinutes * 60,
            status = "active",
            difficultyLevel = level.sessionsThreshold,
        )
        val id = store.insertSession(session)
        recordSkip()
        pendingPackage = null
        currentEquation = null
        val sessionsToday = store.countSessionsToday()
        _snapshot.value = snap.copy(
            state = AppState.ActiveSession,
            interceptedPackage = null,
            sessionsToday = sessionsToday,
            activeSession = ActiveSessionInfo(
                sessionId = id,
                packageName = pkg,
                startedAtElapsedMs = nowElapsed,
                plannedDurationMs = durationMinutes * 60_000L,
                difficultyLevel = level.sessionsThreshold,
            ),
        )
        return true
    }

    /**
     * Ends the active session (expiry or manual stop) and starts the
     * mandatory cooldown. Idempotent.
     */
    suspend fun endActiveSession() {
        mutex.withLock { endActiveSessionLocked() }
    }

    /** Recomputes expiry/cooldown from persisted deadlines; safe to call often. */
    suspend fun expireIfNeeded() {
        mutex.withLock { expireIfNeededLocked() }
    }

    /** Caller must hold [mutex]. */
    private suspend fun expireIfNeededLocked() {
        val snap = _snapshot.value
        val active = snap.activeSession
        if (active != null && active.isExpired(elapsedClock())) {
            endActiveSessionLocked()
            return
        }
        if (snap.state == AppState.Cooldown) {
            val remaining = snap.cooldownEndsAtMs - wallClock()
            if (remaining <= 0) {
                _snapshot.value = snap.copy(
                    state = AppState.Idle,
                    cooldownRemainingMs = 0,
                    cooldownEndsAtMs = 0,
                    cooldownDurationMs = 0,
                )
            } else if (remaining != snap.cooldownRemainingMs) {
                _snapshot.value = snap.copy(cooldownRemainingMs = remaining)
            }
        }
    }

    /** Restores state after process death using persisted rows. */
    suspend fun restore() = mutex.withLock {
        // Do not replace a live monotonic timer with wall-clock-derived time.
        if (_snapshot.value.activeSession != null) {
            expireIfNeededLocked()
            refreshSessionsToday()
            return@withLock
        }
        val activeRow = store.getActiveSession()
        if (activeRow != null) {
            // Session rows store wall-clock times; rebuild the monotonic anchor
            // conservatively — if we cannot prove time remains, expire it.
            val elapsedNow = elapsedClock()
            val wallNow = wallClock()
            val startedElapsed = elapsedNow - (wallNow - activeRow.startedAt).coerceAtLeast(0L)
            val info = ActiveSessionInfo(
                sessionId = activeRow.id,
                packageName = activeRow.packageName,
                startedAtElapsedMs = startedElapsed,
                plannedDurationMs = activeRow.plannedDurationSeconds * 1000L,
                difficultyLevel = activeRow.difficultyLevel,
            )
            if (info.isExpired(elapsedNow)) {
                finishSessionLocked(activeRow.id, activeRow.startedAt + info.plannedDurationMs)
            } else {
                _snapshot.value = _snapshot.value.copy(
                    state = AppState.ActiveSession,
                    activeSession = info,
                )
            }
        } else {
            val cooldown = store.getLatestCooldown()
            val now = wallClock()
            if (cooldown != null && cooldown.endsAt > now) {
                _snapshot.value = _snapshot.value.copy(
                    state = AppState.Cooldown,
                    cooldownRemainingMs = cooldown.endsAt - now,
                    cooldownEndsAtMs = cooldown.endsAt,
                    cooldownDurationMs = (cooldown.endsAt - cooldown.startedAt).coerceAtLeast(0),
                )
            } else {
                expireIfNeededLocked()
            }
        }
        refreshSessionsToday()
    }

    suspend fun clearHistory() = mutex.withLock {
        store.clearHistory()
        refreshSessionsToday()
    }

    suspend fun refreshSessionsToday() {
        val count = store.countSessionsToday()
        _snapshot.value = _snapshot.value.copy(sessionsToday = count)
    }

    private suspend fun startChallenge(packageName: String) {
        expireIfNeededLocked()
        val sessionsToday = store.countSessionsToday()
        currentLevel = DifficultyLevel.forSessionNumber(sessionsToday)
        currentEquation = equationGenerator.generate(currentLevel)
        pendingPackage = packageName
        _snapshot.value = _snapshot.value.copy(
            state = AppState.EquationChallenge,
            interceptedPackage = packageName,
            sessionsToday = sessionsToday,
        )
    }

    private suspend fun endActiveSessionLocked() {
        val snap = _snapshot.value
        val active = snap.activeSession ?: return
        finishSessionLocked(active.sessionId, wallClock())
    }

    private suspend fun finishSessionLocked(sessionId: Long, endedAt: Long) {
        val cooldownMs = loadTimers().normalized().cooldownMinutes * 60_000L
        val endsAt = endedAt + cooldownMs
        store.finishSession(
            sessionId, endedAt,
            CooldownEntity(startedAt = endedAt, endsAt = endsAt, sourceSessionId = sessionId),
        )
        val remaining = (endsAt - wallClock()).coerceAtLeast(0L)
        pendingPackage = null
        currentEquation = null
        val sessionsToday = store.countSessionsToday()
        _snapshot.value = _snapshot.value.copy(
            state = if (remaining > 0) AppState.Cooldown else AppState.Idle,
            sessionsToday = sessionsToday,
            interceptedPackage = null,
            activeSession = null,
            cooldownRemainingMs = remaining,
            cooldownEndsAtMs = if (remaining > 0) endsAt else 0,
            cooldownDurationMs = if (remaining > 0) cooldownMs else 0,
        )
    }

}
