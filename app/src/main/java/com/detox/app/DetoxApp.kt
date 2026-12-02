package com.detox.app

import android.app.Application
import com.detox.app.data.local.SettingsDataStore
import com.detox.app.domain.session.AppState
import com.detox.app.domain.session.SessionCoordinator
import com.detox.app.platform.SessionForegroundService
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class DetoxApp : Application() {

    @Inject lateinit var coordinator: SessionCoordinator
    @Inject lateinit var settings: SettingsDataStore

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        // Keep the session countdown service in sync with the state machine,
        // regardless of which UI (if any) is currently visible.
        appScope.launch {
            coordinator.snapshot
                .map { it.state == AppState.ActiveSession }
                .distinctUntilChanged()
                .collect { active ->
                    if (active) SessionForegroundService.start(this@DetoxApp)
                    else SessionForegroundService.stop(this@DetoxApp)
                }
        }
        // Hydrate user-configurable values before restoring session state.
        appScope.launch {
            coordinator.cooldownMinutes = settings.cooldownMinutes.first()
            coordinator.sessionDurations = settings.sessionDurations.first()
            coordinator.restore()
        }
    }
}
