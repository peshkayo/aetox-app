package com.detox.app.domain.math

import kotlin.random.Random

/**
 * Generates quadratic equations for the discriminant barrier.
 *
 * Guarantees:
 *  - `a != 0` always (enforced by [QuadraticEquation] itself);
 *  - coefficients stay inside per-level bounds, so `|D|` never explodes;
 *  - all three discriminant signs (positive / zero / negative) occur naturally;
 *  - recently shown equations are not repeated while alternatives exist.
 *
 * Pure Kotlin — no Android dependencies — so it is fully unit-testable on the JVM.
 */
class EquationGenerator(
    private val random: Random = Random.Default,
    private val recentHistorySize: Int = DEFAULT_HISTORY_SIZE,
) {
    private val recentKeys = ArrayDeque<String>(recentHistorySize)

    /** Coefficient sampling ranges per difficulty level. */
    private data class Range(val aMin: Int, val aMax: Int, val bcMin: Int, val bcMax: Int)

    private fun rangeFor(level: DifficultyLevel): Range = when (level) {
        DifficultyLevel.Easy -> Range(aMin = 1, aMax = 3, bcMin = -9, bcMax = 9)
        DifficultyLevel.Normal -> Range(aMin = -4, aMax = 4, bcMin = -15, bcMax = 15)
        DifficultyLevel.Medium -> Range(aMin = -6, aMax = 6, bcMin = -25, bcMax = 25)
        DifficultyLevel.Hard -> Range(aMin = -9, aMax = 9, bcMin = -40, bcMax = 40)
        DifficultyLevel.Challenge -> Range(aMin = -12, aMax = 12, bcMin = -60, bcMax = 60)
    }

    /**
     * Generates a new equation for [level]. [level] must already reflect the
     * number of sessions started today — wrong answers do not change it.
     */
    fun generate(level: DifficultyLevel): QuadraticEquation {
        val range = rangeFor(level)
        // The space of possible equations is large; a bounded retry loop is
        // enough to dodge recent duplicates in practice.
        repeat(MAX_ATTEMPTS) {
            val a = randomNonZero(range.aMin, range.aMax)
            val b = randomIn(range.bcMin, range.bcMax)
            val c = randomIn(range.bcMin, range.bcMax)
            val eq = QuadraticEquation(a, b, c)
            if (eq.key() !in recentKeys && kotlin.math.abs(eq.discriminant()) <= MAX_DISCRIMINANT) {
                remember(eq)
                return eq
            }
        }
        // Fallback: accept a duplicate rather than loop forever.
        val eq = QuadraticEquation(
            a = randomNonZero(range.aMin, range.aMax),
            b = randomIn(range.bcMin, range.bcMax),
            c = randomIn(range.bcMin, range.bcMax),
        )
        remember(eq)
        return eq
    }

    private fun remember(eq: QuadraticEquation) {
        recentKeys.addLast(eq.key())
        while (recentKeys.size > recentHistorySize) recentKeys.removeFirst()
    }

    private fun randomIn(min: Int, max: Int): Int =
        if (min > max) randomIn(max, min) else random.nextInt(min, max + 1)

    private fun randomNonZero(min: Int, max: Int): Int {
        var value = 0
        while (value == 0) value = randomIn(min, max)
        return value
    }

    companion object {
        const val DEFAULT_HISTORY_SIZE = 30
        private const val MAX_ATTEMPTS = 200

        /** Hard cap on |D| so answers stay typeable and proportional. */
        const val MAX_DISCRIMINANT = 1_000_000L
    }
}
