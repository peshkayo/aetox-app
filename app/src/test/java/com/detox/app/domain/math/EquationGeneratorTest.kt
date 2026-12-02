package com.detox.app.domain.math

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class EquationGeneratorTest {

    private fun generator(seed: Int = 42) = EquationGenerator(random = Random(seed))

    @Test
    fun `discriminant formula is correct for known equations`() {
        // 2x^2 + 3x - 5 = 0 -> D = 9 + 40 = 49
        assertEquals(49L, QuadraticEquation(2, 3, -5).discriminant())
        // x^2 - 4x + 4 = 0 -> D = 0
        assertEquals(0L, QuadraticEquation(1, -4, 4).discriminant())
        // x^2 + x + 1 = 0 -> D = -3
        assertEquals(-3L, QuadraticEquation(1, 1, 1).discriminant())
        // negative a: -x^2 + 2x + 3 -> D = 4 + 12 = 16
        assertEquals(16L, QuadraticEquation(-1, 2, 3).discriminant())
    }

    @Test(expected = IllegalArgumentException::class)
    fun `a equal to zero is rejected`() {
        QuadraticEquation(0, 1, 1)
    }

    @Test
    fun `generated equations always have non-zero a`() {
        val gen = generator()
        repeat(500) {
            val eq = gen.generate(DifficultyLevel.entries.random())
            assertNotEquals(0, eq.a)
        }
    }

    @Test
    fun `discriminant always matches b squared minus 4ac`() {
        val gen = generator(seed = 7)
        for (level in DifficultyLevel.entries) {
            repeat(200) {
                val eq = gen.generate(level)
                val expected = eq.b.toLong() * eq.b - 4L * eq.a * eq.c
                assertEquals(expected, eq.discriminant())
            }
        }
    }

    @Test
    fun `all discriminant signs appear across a large sample`() {
        val gen = generator(seed = 1234)
        var pos = 0; var zero = 0; var neg = 0
        repeat(3000) {
            val d = gen.generate(DifficultyLevel.Challenge).discriminant()
            when {
                d > 0 -> pos++
                d == 0L -> zero++
                else -> neg++
            }
        }
        assertTrue("expected positive D, got $pos", pos > 0)
        assertTrue("expected negative D, got $neg", neg > 0)
        assertTrue("expected zero D at least sometimes, got $zero", zero > 0)
    }

    @Test
    fun `coefficients stay within level bounds`() {
        val bounds = mapOf(
            DifficultyLevel.Easy to Triple(1..3, -9..9, -9..9),
            DifficultyLevel.Normal to Triple(-4..4, -15..15, -15..15),
            DifficultyLevel.Medium to Triple(-6..6, -25..25, -25..25),
            DifficultyLevel.Hard to Triple(-9..9, -40..40, -40..40),
            DifficultyLevel.Challenge to Triple(-12..12, -60..60, -60..60),
        )
        val gen = generator(seed = 99)
        for ((level, ranges) in bounds) {
            val (aRange, bRange, cRange) = ranges
            repeat(300) {
                val eq = gen.generate(level)
                assertTrue("a=${eq.a} out of range for $level", eq.a in aRange && eq.a != 0)
                assertTrue("b=${eq.b} out of range for $level", eq.b in bRange)
                assertTrue("c=${eq.c} out of range for $level", eq.c in cRange)
                assertTrue(
                    "D too large for $level: ${eq.discriminant()}",
                    kotlin.math.abs(eq.discriminant()) <= EquationGenerator.MAX_DISCRIMINANT,
                )
            }
        }
    }

    @Test
    fun `recent equations are not repeated`() {
        val gen = generator(seed = 5)
        val seen = mutableSetOf<String>()
        repeat(50) {
            val eq = gen.generate(DifficultyLevel.Easy)
            assertTrue("duplicate equation ${eq.key()}", seen.add(eq.key()))
        }
    }

    @Test
    fun `difficulty level follows sessions started today`() {
        assertEquals(DifficultyLevel.Easy, DifficultyLevel.forSessionNumber(0))
        assertEquals(DifficultyLevel.Easy, DifficultyLevel.forSessionNumber(1 - 1))
        assertEquals(DifficultyLevel.Normal, DifficultyLevel.forSessionNumber(1))
        assertEquals(DifficultyLevel.Medium, DifficultyLevel.forSessionNumber(2))
        assertEquals(DifficultyLevel.Hard, DifficultyLevel.forSessionNumber(3))
        assertEquals(DifficultyLevel.Challenge, DifficultyLevel.forSessionNumber(4))
        // capped: 10th session of the day is still Challenge
        assertEquals(DifficultyLevel.Challenge, DifficultyLevel.forSessionNumber(9))
        assertEquals(DifficultyLevel.Challenge, DifficultyLevel.forSessionNumber(100))
    }
}
