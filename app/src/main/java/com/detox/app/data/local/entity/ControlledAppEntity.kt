package com.detox.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "controlled_apps")
data class ControlledAppEntity(
    @PrimaryKey val packageName: String,
    val displayName: String,
    val enabled: Boolean = true,
    val addedAt: Long,
)
