package com.detox.app.di

import android.content.Context
import android.os.SystemClock
import com.detox.app.data.local.DetoxDatabase
import com.detox.app.data.local.SettingsDataStore
import com.detox.app.data.local.dao.ControlledAppDao
import com.detox.app.data.local.dao.CooldownDao
import com.detox.app.data.local.dao.EquationAttemptDao
import com.detox.app.data.local.dao.SessionDao
import com.detox.app.data.repository.ControlledAppsRepository
import com.detox.app.data.repository.SessionRepository
import com.detox.app.domain.math.EquationGenerator
import com.detox.app.domain.session.SessionCoordinator
import com.detox.app.domain.session.SessionStore
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.first
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides @Singleton
    fun provideDatabase(@ApplicationContext context: Context): DetoxDatabase =
        DetoxDatabase.get(context)

    @Provides fun provideControlledAppDao(db: DetoxDatabase): ControlledAppDao = db.controlledAppDao()
    @Provides fun provideSessionDao(db: DetoxDatabase): SessionDao = db.sessionDao()
    @Provides fun provideAttemptDao(db: DetoxDatabase): EquationAttemptDao = db.equationAttemptDao()
    @Provides fun provideCooldownDao(db: DetoxDatabase): CooldownDao = db.cooldownDao()

    @Provides @Singleton
    fun provideSessionStore(repo: SessionRepository): SessionStore = repo

    @Provides @Singleton
    fun provideEquationGenerator(): EquationGenerator = EquationGenerator()

    @Provides @Singleton
    fun provideSessionCoordinator(
        store: SessionStore,
        generator: EquationGenerator,
        settings: SettingsDataStore,
    ): SessionCoordinator = SessionCoordinator(
        store = store,
        equationGenerator = generator,
        // Monotonic clock survives wall-clock changes; wall clock is used only
        // for persisted timestamps (session rows, cooldown deadlines).
        elapsedClock = { SystemClock.elapsedRealtime() },
        wallClock = { System.currentTimeMillis() },
        loadTimers = { settings.timerSettings.first() },
    )
}
