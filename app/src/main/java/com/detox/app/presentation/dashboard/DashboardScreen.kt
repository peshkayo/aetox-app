package com.detox.app.presentation.dashboard

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import com.detox.app.presentation.theme.StyledCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.detox.app.R
import java.util.concurrent.TimeUnit

@Composable
fun DashboardScreen(
    onOpenSettings: () -> Unit,
    onOpenHistory: () -> Unit,
    onPickApps: () -> Unit,
    viewModel: DashboardViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) {
        viewModel.refreshPermissions()
        onPauseOrDispose { }
    }

    val notifPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { viewModel.refreshPermissions() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.dashboard_title), style = MaterialTheme.typography.headlineMedium)
            Row {
                TextButton(onClick = onOpenHistory) { Text(stringResource(R.string.dashboard_history)) }
                TextButton(onClick = onOpenSettings) { Text(stringResource(R.string.dashboard_open_settings)) }
            }
        }

        StyledCard(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    stringResource(R.string.dashboard_sessions_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    state.snapshot.sessionsToday.toString(),
                    style = MaterialTheme.typography.displayMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    stringResource(R.string.dashboard_level, levelLabel(state.currentLevel.name)),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }

        // --- Permission prompts (honest, actionable) ---
        if (!state.accessibilityEnabled) {
            PermissionCard(
                title = stringResource(R.string.perm_accessibility_title),
                desc = stringResource(R.string.perm_accessibility_desc),
                actionLabel = stringResource(R.string.perm_open_settings),
                onAction = viewModel::openAccessibilitySettings,
            )
        }
        if (!state.notificationsGranted && Build.VERSION.SDK_INT >= 33) {
            PermissionCard(
                title = stringResource(R.string.perm_notifications_title),
                desc = stringResource(R.string.perm_notifications_desc),
                actionLabel = stringResource(R.string.perm_grant),
                onAction = { notifPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS) },
            )
        }
        if (!state.usageStatsAvailable) {
            PermissionCard(
                title = stringResource(R.string.perm_usage_title),
                desc = stringResource(R.string.perm_usage_desc),
                actionLabel = stringResource(R.string.perm_open_settings),
                onAction = viewModel::openUsageAccessSettings,
            )
        }

        if (state.snapshot.isCooldownActive) {
            StyledCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        stringResource(R.string.dashboard_cooldown, formatDuration(state.snapshot.cooldownRemainingMs)),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
        }

        // --- Weekly activity chart ---
        if (state.weekStats.isNotEmpty()) {
            StyledCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        stringResource(R.string.dashboard_week_title),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    WeekChart(state.weekStats)
                    val totalSessions = state.weekStats.sumOf { it.sessions }
                    val totalMinutes = state.weekStats.sumOf { it.seconds } / 60
                    Text(
                        stringResource(R.string.dashboard_week_total, totalSessions, totalMinutes),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        Text(stringResource(R.string.dashboard_controlled_apps), style = MaterialTheme.typography.titleMedium)

        if (state.controlledApps.isEmpty()) {
            Text(
                stringResource(R.string.dashboard_no_apps),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                state.controlledApps.forEach { app ->
                    val usageMs = state.usageByPackage[app.packageName]
                    StyledCard(Modifier.fillMaxWidth()) {
                        Row(
                            Modifier.padding(16.dp).fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(app.displayName, style = MaterialTheme.typography.titleSmall)
                                if (state.usageStatsAvailable && usageMs != null) {
                                    Text(
                                        "Сегодня: ${formatDuration(usageMs)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            AssistChip(
                                shape = MaterialTheme.shapes.small,
                                onClick = { viewModel.launchControlledApp(app.packageName) },
                                label = { Text("Открыть") },
                            )
                        }
                    }
                }
            }
        }

        OutlinedButton(shape = MaterialTheme.shapes.medium, onClick = onPickApps, modifier = Modifier.fillMaxWidth()) {
            Text("+ " + stringResource(R.string.app_picker_title))
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun WeekChart(stats: List<DayBucket>) {
    val maxSessions = stats.maxOf { it.sessions }.coerceAtLeast(1)
    Row(
        modifier = Modifier.fillMaxWidth().height(96.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        stats.forEach { day ->
            Column(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(
                                if (day.sessions == 0) 0.03f
                                else (day.sessions.toFloat() / maxSessions).coerceIn(0.08f, 1f)
                            )
                            .clip(MaterialTheme.shapes.extraSmall)
                            .background(
                                if (day.isToday) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                            ),
                    )
                }
                Text(
                    day.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (day.isToday) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun PermissionCard(
    title: String,
    desc: String,
    actionLabel: String,
    onAction: () -> Unit,
) {
    StyledCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(desc, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedButton(shape = MaterialTheme.shapes.medium, onClick = onAction) { Text(actionLabel) }
        }
    }
}

private fun levelLabel(name: String): String = when (name) {
    "Easy" -> "1 — лёгкий"
    "Normal" -> "2 — обычный"
    "Medium" -> "3 — средний"
    "Hard" -> "4 — сложный"
    else -> "5 — максимум"
}

private fun formatDuration(ms: Long): String {
    val totalSec = TimeUnit.MILLISECONDS.toSeconds(ms)
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}
