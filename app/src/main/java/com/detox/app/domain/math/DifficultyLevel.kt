package com.detox.app.domain.math

/**
 * Adaptive difficulty level. The level is determined by the number of
 * sessions the user has already started during the current local day,
 * BEFORE the current session:
 *
 *  - 1st session -> [Easy]
 *  - 2nd         -> [Normal]
 *  - 3rd         -> [Medium]
 *  - 4th         -> [Hard]
 *  - 5th and beyond -> [Challenge] (capped, difficulty never grows past this)
 *
 * A wrong answer never raises the level by itself.
 */
enum class DifficultyLevel(val sessionsThreshold: Int) {
    Easy(1),
    Normal(2),
    Medium(3),
    Hard(4),
    Challenge(5),
    ;

    companion object {
        /** Level for the session that is about to start. [sessionsAlreadyToday] >= 0. */
        fun forSessionNumber(sessionsAlreadyToday: Int): DifficultyLevel {
            val n = sessionsAlreadyToday.coerceAtLeast(0) + 1
            return entries.firstOrNull { it.sessionsThreshold >= n } ?: Challenge
        }
    }
}
