package com.detox.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "sessions")
data class SessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val startedAt: Long,
    val plannedDurationSeconds: Int,
    val endedAt: Long? = null,
    /** planned | active | completed | expired */
    val status: String,
    val difficultyLevel: Int,
    val equationId: Long? = null,
)

@Entity(
    tableName = "equation_attempts",
    foreignKeys = [
        ForeignKey(
            entity = SessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
        )
    ],
    indices = [Index("sessionId")],
)
data class EquationAttemptEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long? = null,
    val a: Int,
    val b: Int,
    val c: Int,
    val correctDiscriminant: Long,
    val submittedAnswer: Long?,
    val isCorrect: Boolean,
    val difficultyLevel: Int,
    val createdAt: Long,
)

@Entity(tableName = "cooldowns")
data class CooldownEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startedAt: Long,
    val endsAt: Long,
    val sourceSessionId: Long? = null,
)
