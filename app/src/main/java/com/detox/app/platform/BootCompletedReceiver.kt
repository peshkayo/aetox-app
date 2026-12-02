package com.detox.app.platform

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.detox.app.domain.session.AppState
import com.detox.app.domain.session.SessionCoordinator
import com.detox.app.widget.DetoxWidgetUpdater
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Restores the barrier state after reboot. Android kills all app state on
 * reboot, so the coordinator re-reads Room/DataStore; if a session was
 * still active its persisted deadline resumes the countdown via the
 * foreground service. On Android 12+ starting an FGS from boot may be
 * blocked — the next controlled-app launch or app open restores anyway.
 */
@AndroidEntryPoint
class BootCompletedReceiver : BroadcastReceiver() {

    @Inject lateinit var coordinator: SessionCoordinator

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            try {
                // Application.onCreate has already hydrated settings into
                // the coordinator; restore() re-reads Room deadlines.
                coordinator.restore()
                val snap = coordinator.snapshot.value
                when (snap.state) {
                    AppState.ActiveSession -> runCatching {
                        SessionForegroundService.start(context)
                    }
                    else -> Unit
                }
                DetoxWidgetUpdater.updateAll(context)
            } finally {
                pending.finish()
            }
        }
    }
}
