package com.detox.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.detox.app.data.local.entity.ControlledAppEntity
import com.detox.app.data.local.entity.CooldownEntity
import com.detox.app.data.local.entity.EquationAttemptEntity
import com.detox.app.data.local.entity.SessionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ControlledAppDao {
    @Query("SELECT * FROM controlled_apps ORDER BY displayName")
    fun observeAll(): Flow<List<ControlledAppEntity>>

    @Query("SELECT * FROM controlled_apps WHERE enabled = 1")
    fun observeEnabled(): Flow<List<ControlledAppEntity>>

    @Query("SELECT * FROM controlled_apps")
    suspend fun getAll(): List<ControlledAppEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(app: ControlledAppEntity)

    @Query("UPDATE controlled_apps SET enabled = :enabled WHERE packageName = :packageName")
    suspend fun setEnabled(packageName: String, enabled: Boolean)

    @Query("DELETE FROM controlled_apps WHERE packageName = :packageName")
    suspend fun delete(packageName: String)
}

@Dao
interface SessionDao {
    @Insert
    suspend fun insert(session: SessionEntity): Long

    @Query("SELECT * FROM sessions WHERE status = 'active' LIMIT 1")
    suspend fun getActiveSession(): SessionEntity?

    @Query("UPDATE sessions SET status = :status, endedAt = :endedAt WHERE id = :id")
    suspend fun updateStatus(id: Long, status: String, endedAt: Long?)

    @Query("SELECT COUNT(*) FROM sessions WHERE date(startedAt / 1000, 'unixepoch', 'localtime') = date('now', 'localtime')")
    suspend fun countSessionsToday(): Int

    @Query("DELETE FROM sessions WHERE status != 'active'")
    suspend fun clearCompleted()

    @Query("SELECT * FROM sessions ORDER BY startedAt DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<SessionEntity>>

    @Query(
        """SELECT strftime('%Y-%m-%d', startedAt / 1000, 'unixepoch', 'localtime') AS day,
           COUNT(*) AS sessions,
           COALESCE(SUM(CASE WHEN endedAt IS NULL THEN 0
               ELSE MIN(plannedDurationSeconds * 1000, MAX(0, endedAt - startedAt)) END), 0) / 1000 AS seconds
           FROM sessions
           WHERE startedAt >= :sinceMs
           GROUP BY day"""
    )
    fun observeDailyStats(sinceMs: Long): Flow<List<DayStat>>
}

/** Aggregated per-day session stats for the dashboard chart. */
data class DayStat(
    val day: String,
    val sessions: Int,
    val seconds: Int,
)

@Dao
interface EquationAttemptDao {
    @Insert
    suspend fun insert(attempt: EquationAttemptEntity): Long

    @Query("DELETE FROM equation_attempts")
    suspend fun clear()

    @Query("SELECT COUNT(*) FROM equation_attempts WHERE date(createdAt / 1000, 'unixepoch', 'localtime') = date('now', 'localtime') AND isCorrect = 1")
    suspend fun countCorrectToday(): Int
}

@Dao
interface CooldownDao {
    @Insert
    suspend fun insert(cooldown: CooldownEntity): Long

    @Query("SELECT * FROM cooldowns ORDER BY endsAt DESC LIMIT 1")
    suspend fun getLatest(): CooldownEntity?

    @Query("DELETE FROM cooldowns")
    suspend fun clear()
}
