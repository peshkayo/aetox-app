package com.detox.app.platform

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import com.detox.app.MainActivity
import com.detox.app.data.repository.ControlledAppsRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Detects when a controlled package comes to the foreground.
 *
 * Privacy contract (see spec §5): this service reacts ONLY to
 * TYPE_WINDOW_STATE_CHANGED events, reads the package name, and never
 * inspects window content, text, passwords or keystrokes
 * (`canRetrieveWindowContent=false` in the service config).
 *
 * When no session covers the launch, the user is brought back to Δetox.
 */
@AndroidEntryPoint
class DetoxAccessibilityService : AccessibilityService() {

    @Inject lateinit var controlledApps: ControlledAppsRepository
    @Inject lateinit var coordinator: com.detox.app.domain.session.SessionCoordinator

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onServiceConnected() {
        scope.launch { coordinator.restore() }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName || pkg == "com.android.systemui") return

        scope.launch {
            val enabled = controlledApps.observeEnabled().first()
                .any { it.packageName == pkg }
            if (!enabled) return@launch

            val allowed = coordinator.onControlledAppLaunched(pkg)
            if (!allowed) {
                // Bring the user back to the barrier.
                startActivity(
                    Intent(this@DetoxAccessibilityService, MainActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
                )
            }
        }
    }

    override fun onInterrupt() = Unit
}
