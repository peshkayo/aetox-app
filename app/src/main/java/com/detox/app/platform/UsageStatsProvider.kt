package com.detox.app.platform

import android.app.AppOpsManager
import android.app.usage.UsageStats
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Process
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Calendar
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Reads foreground-time statistics via UsageStatsManager.
 * Requires the special "Usage Access" app-op granted by the user;
 * returns null-safe empty data when unavailable — the UI must show
 * "statistics unavailable" rather than fake numbers.
 */
@Singleton
class UsageStatsProvider @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    fun isPermissionGranted(): Boolean {
        val appOps = context.getSystemService(AppOpsManager::class.java) ?: return false
        return try {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName,
            ) == AppOpsManager.MODE_ALLOWED
        } catch (e: Exception) {
            false
        }
    }

    /** Foreground time in millis per package for [packages] since local midnight. */
    fun foregroundTimeToday(packages: Set<String>): Map<String, Long> {
        if (!isPermissionGranted() || packages.isEmpty()) return emptyMap()
        val usm = context.getSystemService(UsageStatsManager::class.java) ?: return emptyMap()
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        val stats = usm.queryUsageStats(
            UsageStatsManager.INTERVAL_DAILY,
            cal.timeInMillis,
            System.currentTimeMillis(),
        ) ?: return emptyMap()
        return stats
            .filter { it.packageName in packages }
            .groupBy { it.packageName }
            .mapValues { (_, list) -> list.sumOf { it.totalTimeInForeground } }
    }
}
