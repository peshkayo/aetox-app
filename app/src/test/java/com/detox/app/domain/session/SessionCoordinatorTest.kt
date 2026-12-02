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
    override suspend fun updateSessionStatus(id: Long, status: String, endedAt: Long?) {
        val i = sessions.indexOfFirst { it.id == id }
        if (i >= 0) sessions[i] = sessions[i].copy(status = status, endedAt = endedAt)
    }
    override suspend fun getActiveSession(): SessionEntity? =
        sessions.firstOrNull { it.status == "active" }
    override suspend fun insertAttempt(attempt: EquationAttemptEntity): Long {
        attempts += attempt
        return attempts.size.toLong()
    }
    override suspend fun insertCooldown(cooldown: CooldownEntity): Long {
        cooldowns += cooldown
        return cooldowns.size.toLong()
    }
    override suspend fun getLatestCooldown(): CooldownEntity? = cooldowns.maxByOrNull { it.endsAt }
}

class SessionCoordinatorTest {

    private lateinit var store: FakeSessionStore
    private lateinit var coordinator: SessionCoordinator
    private var elapsed = 0L
    private var wall = 1_000_000L

    @Before
    fun setUp() {
        store = FakeSessionStore()
        elapsed = 0
        wall = 1_000_000
        coordinator = SessionCoordinator(
            store = store,
            equationGenerator = EquationGenerator(Random(1)),
            elapsedClock = { elapsed },
            wallClock = { wall },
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
    fun `session duration is capped at ten minutes`() = runTest {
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
        assertEquals(SessionCoordinator.COOLDOWN_MINUTES * 60_000L, snap.cooldownRemainingMs)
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
        val startedWall = store.sessions.first().startedAt

        val fresh = SessionCoordinator(
            store = store,
            equationGenerator = EquationGenerator(Random(2)),
            elapsedClock = { elapsed },
            wallClock = { wall },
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
}
