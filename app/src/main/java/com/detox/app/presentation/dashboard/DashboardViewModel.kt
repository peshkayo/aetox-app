package com.detox.app.presentation.dashboard

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.detox.app.data.local.entity.ControlledAppEntity
import com.detox.app.data.repository.ControlledAppsRepository
import com.detox.app.domain.math.DifficultyLevel
import com.detox.app.domain.session.SessionCoordinator
import com.detox.app.domain.session.SessionSnapshot
import com.detox.app.platform.UsageStatsProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AppUsage(val packageName: String, val foregroundMsToday: Long?)

data class DashboardUiState(
    val snapshot: SessionSnapshot = SessionSnapshot(),
    val controlledApps: List<ControlledAppEntity> = emptyList(),
    val usageStatsAvailable: Boolean = false,
    val accessibilityEnabled: Boolean = false,
    val notificationsGranted: Boolean = true,
    val usageByPackage: Map<String, Long> = emptyMap(),
) {
    val currentLevel: DifficultyLevel
        get() = DifficultyLevel.forSessionNumber(snapshot.sessionsToday)
}

@HiltViewModel
class DashboardViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val coordinator: SessionCoordinator,
    private val controlledAppsRepo: ControlledAppsRepository,
    private val usageStats: UsageStatsProvider,
) : ViewModel() {

    private val permissions = MutableStateFlow(PermissionsSnapshot())

    val uiState: StateFlow<DashboardUiState> = combine(
        coordinator.snapshot,
        controlledAppsRepo.observeAll(),
        permissions,
    ) { snap, apps, perms ->
        DashboardUiState(
            snapshot = snap,
            controlledApps = apps,
            usageStatsAvailable = perms.usageStats,
            accessibilityEnabled = perms.accessibility,
            notificationsGranted = perms.notifications,
            usageByPackage = if (perms.usageStats) {
                usageStats.foregroundTimeToday(apps.map { it.packageName }.toSet())
            } else emptyMap(),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardUiState())

    init {
        viewModelScope.launch {
            coordinator.restore()
            // Keep cooldown countdown fresh while dashboard is visible.
            while (true) {
                coordinator.expireIfNeeded()
                delay(1000)
            }
        }
    }

    fun refreshPermissions() {
        val nm = context.getSystemService(android.app.NotificationManager::class.java)
        val notificationsOk = Build.VERSION.SDK_INT < 33 ||
            nm.areNotificationsEnabled()
        permissions.value = PermissionsSnapshot(
            usageStats = usageStats.isPermissionGranted(),
            accessibility = isAccessibilityEnabled(),
            notifications = notificationsOk,
        )
    }

    private fun isAccessibilityEnabled(): Boolean {
        val enabled = try {
            android.provider.Settings.Secure.getString(
                context.contentResolver,
                android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            ) ?: ""
        } catch (e: Exception) { "" }
        return enabled.contains(context.packageName)
    }

    /** Launch a controlled app through its launcher intent (goes through the barrier). */
    fun launchControlledApp(packageName: String) {
        val intent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun openAccessibilitySettings() {
        context.startActivity(
            Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    fun openUsageAccessSettings() {
        context.startActivity(
            Intent(android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    fun openNotificationSettings() {
        if (Build.VERSION.SDK_INT >= 26) {
            context.startActivity(
                Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    private data class PermissionsSnapshot(
        val usageStats: Boolean = false,
        val accessibility: Boolean = false,
        val notifications: Boolean = true,
    )
}
