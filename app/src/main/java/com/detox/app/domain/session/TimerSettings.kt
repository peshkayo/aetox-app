package com.detox.app.domain.session

/** Defaults preserve existing installations; only future sessions use new limits. */
data class TimerSettings(
    val maxSessionMinutes: Int = 10,
    val sessionDurations: Set<Int> = DEFAULT_DURATIONS,
    val cooldownMinutes: Int = 10,
    val skipLimit: Int = 3,
    val skipDurationMinutes: Int = 1,
    val endingWarningSeconds: Int = 30,
) {
    fun normalized(): TimerSettings {
        val max = maxSessionMinutes.coerceIn(1, MAX_SESSION_MINUTES)
        return copy(
            maxSessionMinutes = max,
            sessionDurations = sessionDurations.filter { it in 1..max }.toSet().ifEmpty { setOf(max) },
            cooldownMinutes = cooldownMinutes.coerceIn(0, MAX_COOLDOWN_MINUTES),
            skipLimit = skipLimit.coerceIn(0, MAX_SKIP_LIMIT),
            skipDurationMinutes = skipDurationMinutes.coerceIn(1, max),
            endingWarningSeconds = endingWarningSeconds.coerceIn(0, MAX_WARNING_SECONDS),
        )
    }

    fun shouldWarn(remainingMs: Long): Boolean =
        endingWarningSeconds > 0 && remainingMs in 1..(endingWarningSeconds * 1000L)

    companion object {
        val DEFAULT_DURATIONS = setOf(1, 3, 5, 10)
        const val MAX_SESSION_MINUTES = 180
        const val MAX_COOLDOWN_MINUTES = 240
        const val MAX_SKIP_LIMIT = 30
        const val MAX_WARNING_SECONDS = 600
    }
}

/** Round up countdown displays: do not show 0:00 while time still remains. */
fun remainingSeconds(remainingMs: Long): Long = (remainingMs.coerceAtLeast(0) + 999L) / 1000L

fun formatCountdown(seconds: Long): String {
    val total = seconds.coerceAtLeast(0)
    val minutes = total / 60
    return if (minutes >= 60) "%d:%02d:%02d".format(minutes / 60, minutes % 60, total % 60)
    else "%d:%02d".format(minutes, total % 60)
}
