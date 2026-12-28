package com.detox.app.domain.session

import com.detox.app.data.local.entity.ControlledAppEntity
import com.detox.app.data.local.entity.CooldownEntity
import com.detox.app.data.local.entity.EquationAttemptEntity
import com.detox.app.data.local.entity.SessionEntity
import com.detox.app.domain.math.DifficultyLevel
import com.detox.app.domain.math.EquationGenerator
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import kotlin.random.Random

/** In-memory SessionStore for JVM tests — no Android dependencies. */
private class FakeSessionStore : SessionStore {
    val sessions = mutableListOf<SessionEntity>()
    val attempts = mutableListOf<EquationAttemptEntity>()
    val cooldowns = mutableListOf<CooldownEntity>()
    var sessionsTodayCount = 0

    override suspend fun countSessionsToday(): Int = sessionsTodayCount
    override suspend fun insertSession(session: SessionEntity): Long {
        val id = (sessions.maxOfOrNull { it.id } ?: 0L) + 1
        sessions += session.copy(id = id)
        sessionsTodayCount++
        return id
    }
    override suspend fun finishSession(id: Long, endedAt: Long, cooldown: CooldownEntity) {
        val i = sessions.indexOfFirst { it.id == id }
        if (i >= 0) sessions[i] = sessions[i].copy(status = "completed", endedAt = endedAt)
        cooldowns += cooldown
    }
    override suspend fun getActiveSession(): SessionEntity? =
        sessions.firstOrNull { it.status == "active" }
    override suspend fun insertAttempt(attempt: EquationAttemptEntity): Long {
        attempts += attempt
        return attempts.size.toLong()
    }
    override suspend fun getLatestCooldown(): CooldownEntity? = cooldowns.maxByOrNull { it.endsAt }
    override suspend fun clearHistory() {
        sessions.removeAll { it.status != "active" }
        attempts.clear()
        sessionsTodayCount = sessions.size
    }
}

class SessionCoordinatorTest {

    private lateinit var store: FakeSessionStore
    private lateinit var coordinator: SessionCoordinator
    private var elapsed = 0L
    private var wall = 1_000_000L
    private var timers = TimerSettings()

    @Before
    fun setUp() {
        store = FakeSessionStore()
        elapsed = 0
        wall = 1_000_000
        timers = TimerSettings()
        coordinator = SessionCoordinator(
            store = store,
            equationGenerator = EquationGenerator(Random(1)),
            elapsedClock = { elapsed },
            wallClock = { wall },
            loadTimers = { timers },
        )
    }

    private fun correctAnswer(): Long =
        coordinator.currentEquation()!!.discriminant()

    @Test
    fun `controlled app launch starts challenge and blocks access`() = runTest {
        val allowed = coordinator.onControlledAppLaunched("com.example.app")
        assertFalse(allowed)
        assertEquals(AppState.EquationChallenge, coordinator.snapshot.value.state)
        assertNotNull(coordinator.currentEquation())
        assertEquals(DifficultyLevel.Easy, coordinator.currentDifficulty())
    }

    @Test
    fun `wrong answer generates a new equation and stays on same level`() = runTest {
        coordinator.onControlledAppLaunched("pkg")
        val first = coordinator.currentEquation()!!.key()
        val ok = coordinator.submitAnswer(coordinator.currentEquation()!!.discriminant() + 1)
        assertFalse(ok)
        val second = coordinator.currentEquation()!!.key()
        assertNotEquals(first, second)
        assertEquals(DifficultyLevel.Easy, coordinator.currentDifficulty())
        assertEquals(AppState.EquationChallenge, coordinator.snapshot.value.state)
    }

    @Test
    fun `correct answer leads to duration selection`() = runTest {
        coordinator.onControlledAppLaunched("pkg")
        val ok = coordinator.submitAnswer(correctAnswer())
        assertTrue(ok)
        assertEquals(AppState.DurationSelection, coordinator.snapshot.value.state)
    }

    @Test
    fun `default session duration is capped at ten minutes`() = runTest {
        coordinator.onControlledAppLaunched("pkg")
        coordinator.submitAnswer(correctAnswer())
        assertFalse(coordinator.startSession(15))
        assertFalse(coordinator.startSession(0))
        assertTrue(coordinator.startSession(10))
    }

    @Test
    fun `no parallel sessions`() = runTest {
        coordinator.onControlledAppLaunched("pkg")
        coordinator.submitAnswer(correctAnswer())
        assertTrue(coordinator.startSession(5))
        assertFalse(coordinator.startSession(1))
        assertEquals(1, store.sessions.count { it.status == "active" })
    }

    @Test
    fun `session expiry uses monotonic clock and starts cooldown`() = runTest {
        coordinator.onControlledAppLaunched("pkg")
        coordinator.submitAnswer(correctAnswer())
        coordinator.startSession(1) // 1 minute
        elapsed += 61_000
        coordinator.expireIfNeeded()
        val snap = coordinator.snapshot.value
        assertEquals(AppState.Cooldown, snap.state)
        assertNull(snap.activeSession)
        assertEquals(TimerSettings().cooldownMinutes * 60_000L, snap.cooldownRemainingMs)
        assertEquals(1, store.cooldowns.size)
    }

    @Test
    fun `cooldown blocks new sessions until it ends`() = runTest {
        coordinator.onControlledAppLaunched("pkg")
        coordinator.submitAnswer(correctAnswer())
        coordinator.startSession(1)
        elapsed += 61_000
        coordinator.expireIfNeeded()

        wall += 5 * 60_000 // 5 minutes into cooldown
        assertFalse(coordinator.onControlledAppLaunched("pkg"))
        assertEquals(AppState.Cooldown, coordinator.snapshot.value.state)

        wall += 6 * 60_000 // cooldown over
        coordinator.expireIfNeeded()
        assertFalse(coordinator.onControlledAppLaunched("pkg"))
        assertEquals(AppState.EquationChallenge, coordinator.snapshot.value.state)
    }

    @Test
    fun `difficulty grows with sessions started today`() = runTest {
        store.sessionsTodayCount = 2 // two sessions already done today
        coordinator.onControlledAppLaunched("pkg")
        assertEquals(DifficultyLevel.Medium, coordinator.currentDifficulty())
    }

    @Test
    fun `restore recovers active session and cooldown`() = runTest {
        // Simulate process restart: build a fresh coordinator over the same store.
        coordinator.onControlledAppLaunched("pkg")
        coordinator.submitAnswer(correctAnswer())
        coordinator.startSession(5)

        val fresh = SessionCoordinator(
            store = store,
            equationGenerator = EquationGenerator(Random(2)),
            elapsedClock = { elapsed },
            wallClock = { wall },
            loadTimers = { timers },
        )
        fresh.restore()
        val snap = fresh.snapshot.value
        assertEquals(AppState.ActiveSession, snap.state)
        assertEquals("pkg", snap.activeSession?.packageName)

        // Elapsed anchor reconstructed from wall clock; still ~5 min left.
        elapsed += 4 * 60_000
        fresh.expireIfNeeded()
        assertEquals(AppState.ActiveSession, fresh.snapshot.value.state)

        elapsed += 2 * 60_000
        fresh.expireIfNeeded()
        assertEquals(AppState.Cooldown, fresh.snapshot.value.state)
    }

    private fun restarted(): SessionCoordinator = SessionCoordinator(
        store = store,
        equationGenerator = EquationGenerator(Random(2)),
        elapsedClock = { elapsed },
        wallClock = { wall },
        loadTimers = { timers },
    )

    @Test
    fun `cooldown timestamps persist and restore after process death`() = runTest {
        coordinator.onControlledAppLaunched("pkg")
        coordinator.submitAnswer(correctAnswer())
        assertTrue(coordinator.startSession(5))
        elapsed += 60_000
        wall += 60_000
        coordinator.endActiveSession()
        val row = store.cooldowns.single()
        assertEquals(0L, row.id)
        assertEquals(wall, row.startedAt)
        assertEquals(wall + 600_000, row.endsAt)
        assertEquals(store.sessions.single().id, row.sourceSessionId)
        wall += 240_000
        val fresh = restarted()
        fresh.restore()
        assertEquals(AppState.Cooldown, fresh.snapshot.value.state)
        assertEquals(360_000L, fresh.snapshot.value.cooldownRemainingMs)
    }

    @Test
    fun `expired persisted session closes once with remaining cooldown`() = runTest {
        coordinator.onControlledAppLaunched("pkg")
        coordinator.submitAnswer(correctAnswer())
        coordinator.startSession(1)
        val plannedEnd = wall + 60_000L
        elapsed += 120_000
        wall += 120_000
        val fresh = restarted()
        fresh.restore()
        assertNull(store.getActiveSession())
        assertEquals(plannedEnd, store.sessions.single().endedAt)
        assertEquals(AppState.Cooldown, fresh.snapshot.value.state)
        assertEquals(540_000L, fresh.snapshot.value.cooldownRemainingMs)
        fresh.restore()
        assertEquals(1, store.cooldowns.size)
        wall += 540_000
        restarted().also { it.restore(); assertEquals(AppState.Idle, it.snapshot.value.state) }
    }

    @Test
    fun `restore after both session and cooldown elapsed returns idle`() = runTest {
        coordinator.onControlledAppLaunched("pkg")
        coordinator.submitAnswer(correctAnswer())
        coordinator.startSession(1)
        wall += 3_600_000
        elapsed += 3_600_000
        val fresh = restarted()
        fresh.restore()
        assertEquals(AppState.Idle, fresh.snapshot.value.state)
        assertNull(store.getActiveSession())
        assertEquals(0L, fresh.snapshot.value.cooldownRemainingMs)
    }

    @Test
    fun `live restore preserves monotonic timer across clock changes`() = runTest {
        coordinator.onControlledAppLaunched("pkg")
        coordinator.submitAnswer(correctAnswer())
        coordinator.startSession(5)
        elapsed += 60_000
        wall -= 10_000
        coordinator.restore()
        assertEquals(240_000L, coordinator.snapshot.value.activeSession!!.remainingMs(elapsed))
    }

    @Test
    fun `other controlled app does not replace running session state`() = runTest {
        coordinator.onControlledAppLaunched("pkg")
        coordinator.submitAnswer(correctAnswer())
        coordinator.startSession(5)
        assertFalse(coordinator.onControlledAppLaunched("other"))
        assertEquals(AppState.ActiveSession, coordinator.snapshot.value.state)
        assertEquals("pkg", coordinator.snapshot.value.activeSession?.packageName)
        assertNull(coordinator.currentEquation())
    }

    @Test
    fun `duplicate launch does not reset an ongoing challenge or chosen duration`() = runTest {
        coordinator.onControlledAppLaunched("pkg")
        val eq = coordinator.currentEquation()
        coordinator.onControlledAppLaunched("pkg")
        assertEquals(eq, coordinator.currentEquation())
        coordinator.submitAnswer(correctAnswer())
        coordinator.onControlledAppLaunched("pkg")
        assertEquals(AppState.DurationSelection, coordinator.snapshot.value.state)
    }

    @Test
    fun `custom session maximum and preset drive real timer`() = runTest {
        timers = TimerSettings(maxSessionMinutes = 90, sessionDurations = setOf(15, 45, 90), cooldownMinutes = 25)
        coordinator.onControlledAppLaunched("pkg")
        assertFalse(coordinator.startSession(45))
        coordinator.submitAnswer(correctAnswer())
        assertFalse(coordinator.startSession(30))
        assertFalse(coordinator.startSession(91))
        assertTrue(coordinator.startSession(45))
        assertEquals(45 * 60_000L, coordinator.snapshot.value.activeSession!!.plannedDurationMs)
        timers = timers.copy(maxSessionMinutes = 5, sessionDurations = setOf(5))
        assertEquals(45 * 60_000L, coordinator.snapshot.value.activeSession!!.plannedDurationMs)
        coordinator.endActiveSession()
        assertEquals(25 * 60_000L, coordinator.snapshot.value.cooldownRemainingMs)
    }

    @Test
    fun `zero cooldown returns idle immediately and stays idle on restore`() = runTest {
        timers = timers.copy(cooldownMinutes = 0)
        coordinator.onControlledAppLaunched("pkg")
        coordinator.submitAnswer(correctAnswer())
        assertTrue(coordinator.startSession(1))
        coordinator.endActiveSession()
        assertEquals(AppState.Idle, coordinator.snapshot.value.state)
        assertEquals(0L, coordinator.snapshot.value.cooldownRemainingMs)
        restarted().also { it.restore(); assertEquals(AppState.Idle, it.snapshot.value.state) }
    }

    @Test
    fun `active cooldown preserves its original configured length`() = runTest {
        timers = timers.copy(cooldownMinutes = 90)
        coordinator.onControlledAppLaunched("pkg")
        coordinator.submitAnswer(correctAnswer())
        coordinator.startSession(1)
        coordinator.endActiveSession()
        timers = timers.copy(cooldownMinutes = 0)
        wall += 10 * 60_000
        val restored = restarted()
        restored.restore()
        assertEquals(80 * 60_000L, restored.snapshot.value.cooldownRemainingMs)
        assertEquals(90 * 60_000L, restored.snapshot.value.cooldownDurationMs)
    }

    @Test
    fun `configured skip works independently of durations and logs one use`() = runTest {
        timers = TimerSettings(maxSessionMinutes = 30, sessionDurations = setOf(15, 30), skipDurationMinutes = 7)
        coordinator.onControlledAppLaunched("pkg")
        var uses = 0
        assertTrue(coordinator.startSkippedSession { uses++ })
        assertFalse(coordinator.startSkippedSession { uses++ })
        assertEquals(1, uses)
        assertEquals(7 * 60_000L, coordinator.snapshot.value.activeSession!!.plannedDurationMs)
    }

    @Test
    fun `disabled skips and cancelled challenge cannot start a session`() = runTest {
        timers = timers.copy(skipLimit = 0)
        coordinator.onControlledAppLaunched("pkg")
        assertFalse(coordinator.startSkippedSession())
        coordinator.submitAnswer(correctAnswer())
        coordinator.cancelChallenge()
        assertEquals(AppState.Idle, coordinator.snapshot.value.state)
        assertFalse(coordinator.startSession(1))
        assertFalse(coordinator.onControlledAppLaunched("pkg"))
        assertEquals(AppState.EquationChallenge, coordinator.snapshot.value.state)
    }

    @Test
    fun `history reset preserves a running session and cooldown preference`() = runTest {
        timers = timers.copy(cooldownMinutes = 0)
        coordinator.onControlledAppLaunched("pkg")
        coordinator.submitAnswer(correctAnswer())
        coordinator.startSession(1)
        coordinator.endActiveSession()
        coordinator.onControlledAppLaunched("pkg")
        coordinator.submitAnswer(correctAnswer())
        coordinator.startSession(3)
        val activeId = coordinator.snapshot.value.activeSession!!.sessionId
        coordinator.clearHistory()
        assertEquals(1, store.sessions.size)
        assertEquals(activeId, store.sessions.single().id)
        assertEquals(activeId, coordinator.snapshot.value.activeSession!!.sessionId)
        assertEquals(0, store.attempts.size)
    }
}
