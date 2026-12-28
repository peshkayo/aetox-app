package com.detox.app.data.repository

import androidx.room.withTransaction
import com.detox.app.data.local.DetoxDatabase

import com.detox.app.data.local.dao.ControlledAppDao
import com.detox.app.data.local.dao.DayStat
import com.detox.app.data.local.dao.CooldownDao
import com.detox.app.data.local.dao.EquationAttemptDao
import com.detox.app.data.local.dao.SessionDao
import com.detox.app.data.local.entity.ControlledAppEntity
import com.detox.app.data.local.entity.CooldownEntity
import com.detox.app.data.local.entity.EquationAttemptEntity
import com.detox.app.data.local.entity.SessionEntity
import com.detox.app.domain.session.SessionStore
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SessionRepository @Inject constructor(
    private val database: DetoxDatabase,
    private val sessionDao: SessionDao,
    private val attemptDao: EquationAttemptDao,
    private val cooldownDao: CooldownDao,
) : SessionStore {

    override suspend fun countSessionsToday(): Int = sessionDao.countSessionsToday()

    override suspend fun insertSession(session: SessionEntity): Long =
        sessionDao.insert(session)

    override suspend fun finishSession(id: Long, endedAt: Long, cooldown: CooldownEntity) {
        database.withTransaction {
            sessionDao.updateStatus(id, "completed", endedAt)
            cooldownDao.insert(cooldown)
        }
    }

    override suspend fun getActiveSession(): SessionEntity? = sessionDao.getActiveSession()

    override suspend fun insertAttempt(attempt: EquationAttemptEntity): Long =
        attemptDao.insert(attempt)

    override suspend fun getLatestCooldown(): CooldownEntity? = cooldownDao.getLatest()

    override suspend fun clearHistory() {
        database.withTransaction {
            attemptDao.clear()
            sessionDao.clearCompleted()
        }
    }

    fun observeRecentSessions(limit: Int = 50): Flow<List<SessionEntity>> =
        sessionDao.observeRecent(limit)

    fun observeDailyStats(sinceMs: Long): Flow<List<DayStat>> =
        sessionDao.observeDailyStats(sinceMs)
}

@Singleton
class ControlledAppsRepository @Inject constructor(
    private val dao: ControlledAppDao,
) {
    fun observeAll(): Flow<List<ControlledAppEntity>> = dao.observeAll()
    fun observeEnabled(): Flow<List<ControlledAppEntity>> = dao.observeEnabled()
    suspend fun getAll(): List<ControlledAppEntity> = dao.getAll()
    suspend fun upsert(app: ControlledAppEntity) = dao.upsert(app)
    suspend fun setEnabled(packageName: String, enabled: Boolean) =
        dao.setEnabled(packageName, enabled)
    suspend fun delete(packageName: String) = dao.delete(packageName)
}
