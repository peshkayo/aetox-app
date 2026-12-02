package com.detox.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.detox.app.data.local.dao.EquationAttemptDao
import com.detox.app.data.local.dao.SessionDao
import com.detox.app.data.local.dao.CooldownDao
import com.detox.app.data.local.dao.ControlledAppDao
import com.detox.app.data.local.entity.ControlledAppEntity
import com.detox.app.data.local.entity.CooldownEntity
import com.detox.app.data.local.entity.EquationAttemptEntity
import com.detox.app.data.local.entity.SessionEntity

@Database(
    entities = [
        ControlledAppEntity::class,
        SessionEntity::class,
        EquationAttemptEntity::class,
        CooldownEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class DetoxDatabase : RoomDatabase() {
    abstract fun controlledAppDao(): ControlledAppDao
    abstract fun sessionDao(): SessionDao
    abstract fun equationAttemptDao(): EquationAttemptDao
    abstract fun cooldownDao(): CooldownDao

    companion object {
        @Volatile private var instance: DetoxDatabase? = null

        fun get(context: Context): DetoxDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    DetoxDatabase::class.java,
                    "detox.db",
                ).build().also { instance = it }
            }
    }
}
