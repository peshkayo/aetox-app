package com.detox.app.domain.session

/** High-level app states from the spec (section 8). */
enum class AppState {
    /** No interception, no active session — normal app usage. */
    Idle,

    /** A controlled app was opened and the user was routed to the barrier. */
    Intercepted,

    /** Math challenge is being solved. */
    EquationChallenge,

    /** Correct answer given; user picks a configured duration. */
    DurationSelection,

    /** A session grant is active for a controlled package. */
    ActiveSession,

    /** Post-session cooldown (if configured). */
    Cooldown,

    /** A required Android permission (accessibility / usage stats) is missing. */
    PermissionsRequired,
}

/** Immutable snapshot of the session/cooldown state used by UI and services. */
data class SessionSnapshot(
    val state: AppState = AppState.Idle,
    /** Package the user is trying to reach, when intercepted. */
    val interceptedPackage: String? = null,
    /** Active session info, if any. */
    val activeSession: ActiveSessionInfo? = null,
    /** Remaining cooldown time in millis, if cooldown is active. */
    val cooldownRemainingMs: Long = 0,
    /** Epoch millis when cooldown ends, if active. */
    val cooldownEndsAtMs: Long = 0,
    /** Length of the already-started cooldown, not the next-session preference. */
    val cooldownDurationMs: Long = 0,
    /** Sessions already started today (drives difficulty). */
    val sessionsToday: Int = 0,
) {
    val hasActiveSession: Boolean get() = state == AppState.ActiveSession && activeSession != null
    val isCooldownActive: Boolean get() = state == AppState.Cooldown && cooldownRemainingMs > 0
}

data class ActiveSessionInfo(
    val sessionId: Long,
    val packageName: String,
    val startedAtElapsedMs: Long,
    val plannedDurationMs: Long,
    val difficultyLevel: Int,
) {
    /** Remaining time computed from a monotonic clock reading. */
    fun remainingMs(nowElapsedMs: Long): Long =
        (plannedDurationMs - (nowElapsedMs - startedAtElapsedMs)).coerceAtLeast(0)

    fun isExpired(nowElapsedMs: Long): Boolean = remainingMs(nowElapsedMs) <= 0
}
