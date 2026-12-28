package com.detox.app.presentation.dashboard

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.detox.app.data.local.dao.DayStat
import com.detox.app.data.local.entity.ControlledAppEntity
import com.detox.app.data.repository.ControlledAppsRepository
import com.detox.app.data.repository.SessionRepository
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

/** One bar in the weekly activity chart. */
data class DayBucket(
    val label: String,
    val sessions: Int,
    val seconds: Int,
    val isToday: Boolean,
)

data class DashboardUiState(
    val snapshot: SessionSnapshot = SessionSnapshot(),
    val controlledApps: List<ControlledAppEntity> = emptyList(),
    val usageStatsAvailable: Boolean = false,
    val accessibilityEnabled: Boolean = false,
    val notificationsGranted: Boolean = true,
    val usageByPackage: Map<String, Long> = emptyMap(),
    val weekStats: List<DayBucket> = emptyList(),
) {
    val currentLevel: DifficultyLevel
        get() = DifficultyLevel.forSessionNumber(snapshot.sessionsToday)
}

@HiltViewModel
class DashboardViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val coordinator: SessionCoordinator,
    private val controlledAppsRepo: ControlledAppsRepository,
    private val sessionRepo: SessionRepository,
    private val usageStats: UsageStatsProvider,
) : ViewModel() {

    private val permissions = MutableStateFlow(PermissionsSnapshot())

    /** Start of the day 6 days ago — the window for the weekly chart. */
    private val weekStartMs: Long = java.util.Calendar.getInstance().apply {
        add(java.util.Calendar.DAY_OF_YEAR, -6)
        set(java.util.Calendar.HOUR_OF_DAY, 0)
        set(java.util.Calendar.MINUTE, 0)
        set(java.util.Calendar.SECOND, 0)
        set(java.util.Calendar.MILLISECOND, 0)
    }.timeInMillis

    private val dayFormat = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
    private val labelFormat = java.text.SimpleDateFormat("EEE", java.util.Locale("ru"))

    val uiState: StateFlow<DashboardUiState> = combine(
        coordinator.snapshot,
        controlledAppsRepo.observeAll(),
        permissions,
        sessionRepo.observeDailyStats(weekStartMs),
    ) { snap, apps, perms, stats ->
        DashboardUiState(
            snapshot = snap,
            controlledApps = apps,
            usageStatsAvailable = perms.usageStats,
            accessibilityEnabled = perms.accessibility,
            notificationsGranted = perms.notifications,
            usageByPackage = if (perms.usageStats) {
                usageStats.foregroundTimeToday(apps.map { it.packageName }.toSet())
            } else emptyMap(),
            weekStats = buildWeekBuckets(stats),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardUiState())

    /** Maps sparse DB rows onto the last 7 calendar days, oldest → today. */
    private fun buildWeekBuckets(stats: List<DayStat>): List<DayBucket> {
        val byDay = stats.associateBy { it.day }
        val calendar = java.util.Calendar.getInstance()
        return (6 downTo 0).map { back ->
            calendar.timeInMillis = System.currentTimeMillis()
            calendar.add(java.util.Calendar.DAY_OF_YEAR, -back)
            // Normalize to local midnight for a stable day key.
            calendar.set(java.util.Calendar.HOUR_OF_DAY, 0)
            calendar.set(java.util.Calendar.MINUTE, 0)
            calendar.set(java.util.Calendar.SECOND, 0)
            calendar.set(java.util.Calendar.MILLISECOND, 0)
            val key = dayFormat.format(calendar.time)
            val row = byDay[key]
            DayBucket(
                label = labelFormat.format(calendar.time).replaceFirstChar { it.uppercase() },
                sessions = row?.sessions ?: 0,
                seconds = row?.seconds ?: 0,
                isToday = back == 0,
            )
        }
    }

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
            refreshedAtMs = android.os.SystemClock.elapsedRealtime(),
        )
    }

    private fun isAccessibilityEnabled(): Boolean {
        val enabled = try {
            android.provider.Settings.Secure.getString(
                context.contentResolver,
                android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            ) ?: ""
        } catch (e: Exception) { "" }
        val service = android.content.ComponentName(context, com.detox.app.platform.DetoxAccessibilityService::class.java)
        return enabled.split(':').mapNotNull(android.content.ComponentName::unflattenFromString).contains(service)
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
        val refreshedAtMs: Long = 0,
    )
}
