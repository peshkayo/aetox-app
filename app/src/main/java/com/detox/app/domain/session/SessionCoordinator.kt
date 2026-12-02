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
    suspend fun updateSessionStatus(id: Long, status: String, endedAt: Long?)
    suspend fun getActiveSession(): SessionEntity?
    suspend fun insertAttempt(attempt: EquationAttemptEntity): Long
    suspend fun insertCooldown(cooldown: CooldownEntity): Long
    suspend fun getLatestCooldown(): CooldownEntity?
}

/**
 * Single source of truth for the session barrier state machine.
 *
 * Rules enforced here (and unit-tested without Android):
 *  - at most one active session;
 *  - session length capped at [MAX_SESSION_MINUTES];
 *  - exactly [COOLDOWN_MINUTES] cooldown after every finished session;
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
) {
    private val mutex = Mutex()

    private val _snapshot = MutableStateFlow(SessionSnapshot())
    val snapshot: StateFlow<SessionSnapshot> = _snapshot.asStateFlow()

    // Transient challenge state (not persisted): current equation + attempts.
    private var pendingPackage: String? = null
    private var currentEquation: QuadraticEquation? = null
    private var currentLevel: DifficultyLevel = DifficultyLevel.Easy

    /**
     * User-configurable values, synced from DataStore by the app layer
     * (see DetoxApp/SettingsViewModel). Defaults match the spec.
     */
    @Volatile var cooldownMinutes: Int = COOLDOWN_MINUTES
    @Volatile var sessionDurations: Set<Int> = ALLOWED_DURATIONS.toSet()

    /**
     * Called by the accessibility layer when a controlled package reaches the
     * foreground. Returns true when the launch should be allowed right now
     * (active session covers it), false when the user must pass the barrier.
     */
    suspend fun onControlledAppLaunched(packageName: String): Boolean = mutex.withLock {
        expireIfNeededLocked()
        val snap = _snapshot.value
        if (snap.activeSession?.packageName == packageName) return true
        if (snap.isCooldownActive) {
            _snapshot.value = snap.copy(state = AppState.Cooldown)
            return false
        }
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

    /** User explicitly picked a duration and confirmed launch. */
    suspend fun startSession(durationMinutes: Int): Boolean = mutex.withLock {
        expireIfNeededLocked()
        val snap = _snapshot.value
        val pkg = pendingPackage ?: return false
        if (snap.activeSession != null || snap.isCooldownActive) return false
        if (durationMinutes !in sessionDurations || durationMinutes !in 1..MAX_SESSION_MINUTES) {
            return false
        }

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
        true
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
                )
            } else if (remaining != snap.cooldownRemainingMs) {
                _snapshot.value = snap.copy(cooldownRemainingMs = remaining)
            }
        }
    }

    /** Restores state after process death using persisted rows. */
    suspend fun restore() = mutex.withLock {
        val activeRow = store.getActiveSession()
        if (activeRow != null) {
            // Session rows store wall-clock times; rebuild the monotonic anchor
            // conservatively — if we cannot prove time remains, expire it.
            val elapsedNow = elapsedClock()
            val wallNow = wallClock()
            val startedElapsed = elapsedNow - (wallNow - activeRow.startedAt)
            val info = ActiveSessionInfo(
                sessionId = activeRow.id,
                packageName = activeRow.packageName,
                startedAtElapsedMs = startedElapsed,
                plannedDurationMs = activeRow.plannedDurationSeconds * 1000L,
                difficultyLevel = activeRow.difficultyLevel,
            )
            if (info.isExpired(elapsedNow)) {
                endActiveSessionLocked()
            } else {
                _snapshot.value = _snapshot.value.copy(
                    state = AppState.ActiveSession,
                    activeSession = info,
                )
            }
        } else {
            val cooldown = store.getLatestCooldown()
            if (cooldown != null && cooldown.endsAt > wallClock()) {
                _snapshot.value = _snapshot.value.copy(
                    state = AppState.Cooldown,
                    cooldownRemainingMs = cooldown.endsAt - wallClock(),
                    cooldownEndsAtMs = cooldown.endsAt,
                )
            }
        }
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
        store.updateSessionStatus(active.sessionId, "completed", wallClock())
        val cooldownMs = cooldownMinutes.coerceIn(1, 120) * 60_000L
        val endsAt = wallClock() + cooldownMs
        store.insertCooldown(
            CooldownEntity(wallClock(), endsAt, active.sessionId)
        )
        pendingPackage = null
        currentEquation = null
        val sessionsToday = store.countSessionsToday()
        _snapshot.value = snap.copy(
            state = AppState.Cooldown,
            sessionsToday = sessionsToday,
            interceptedPackage = null,
            activeSession = null,
            cooldownRemainingMs = cooldownMs,
            cooldownEndsAtMs = endsAt,
        )
    }

    companion object {
        val ALLOWED_DURATIONS = listOf(1, 3, 5, 10)
        const val MAX_SESSION_MINUTES = 10
        const val COOLDOWN_MINUTES = 10

        /** Daily equation skips; each grants a fixed 1-minute session. */
        const val MAX_SKIPS_PER_DAY = 3
        const val SKIP_DURATION_MINUTES = 1
    }
}
