package com.detox.app.platform

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import com.detox.app.data.local.entity.ControlledAppEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

data class InstalledApp(
    val packageName: String,
    val label: String,
    val icon: Drawable?,
)

/** Lists launchable apps via PackageManager (respects <queries> visibility). */
@Singleton
class InstalledAppsProvider @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    fun launchableApps(): List<InstalledApp> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(intent, PackageManager.MATCH_ALL)
            .mapNotNull { ri ->
                val pkg = ri.activityInfo?.packageName ?: return@mapNotNull null
                InstalledApp(
                    packageName = pkg,
                    label = ri.loadLabel(pm)?.toString() ?: pkg,
                    icon = ri.loadIcon(pm),
                )
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }

    fun toEntity(app: InstalledApp): ControlledAppEntity =
        ControlledAppEntity(
            packageName = app.packageName,
            displayName = app.label,
            enabled = true,
            addedAt = System.currentTimeMillis(),
        )
}
