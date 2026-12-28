package com.detox.app.domain.session

import org.junit.Assert.*
import org.junit.Test

class TimerSettingsTest {
    @Test fun `defaults remain backward compatible`() {
        val d = TimerSettings()
        assertEquals(setOf(1, 3, 5, 10), d.sessionDurations)
        assertEquals(10, d.maxSessionMinutes)
        assertEquals(10, d.cooldownMinutes)
        assertEquals(1, d.skipDurationMinutes)
        assertEquals(30, d.endingWarningSeconds)
    }

    @Test fun `normalization prevents invalid or empty options`() {
        val settings = TimerSettings(maxSessionMinutes = 500, sessionDurations = setOf(-1, 0, 181),
            cooldownMinutes = -1, skipLimit = 500, skipDurationMinutes = 1000, endingWarningSeconds = 1000).normalized()
        assertEquals(180, settings.maxSessionMinutes)
        assertEquals(setOf(180), settings.sessionDurations)
        assertEquals(0, settings.cooldownMinutes)
        assertEquals(30, settings.skipLimit)
        assertEquals(180, settings.skipDurationMinutes)
        assertEquals(600, settings.endingWarningSeconds)
    }

    @Test fun `lower maximum trims presets and skip duration`() {
        val settings = TimerSettings(maxSessionMinutes = 4, sessionDurations = setOf(3, 9), skipDurationMinutes = 20).normalized()
        assertEquals(setOf(3), settings.sessionDurations)
        assertEquals(4, settings.skipDurationMinutes)
    }

    @Test fun `warning threshold and disabled warning`() {
        val timers = TimerSettings(endingWarningSeconds = 120)
        assertFalse(timers.shouldWarn(120_001))
        assertTrue(timers.shouldWarn(120_000))
        assertFalse(timers.shouldWarn(0))
        assertFalse(timers.copy(endingWarningSeconds = 0).shouldWarn(1000))
    }

    @Test fun `countdown does not reach zero early or break long sessions`() {
        assertEquals(1L, remainingSeconds(1))
        assertEquals(0L, remainingSeconds(-1))
        assertEquals("2:30:00", formatCountdown(9000))
        assertEquals("1:01", formatCountdown(61))
    }
}
