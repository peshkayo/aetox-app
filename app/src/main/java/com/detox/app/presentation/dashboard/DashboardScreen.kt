package com.detox.app.presentation.dashboard

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
    LaunchedEffect(Unit) { viewModel.refreshPermissions() }

    val notifPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { viewModel.refreshPermissions() }

    Column(
        modifier = Modifier
            .fillMaxSize()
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
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        stringResource(R.string.dashboard_cooldown, formatDuration(state.snapshot.cooldownRemainingMs)),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    stringResource(R.string.dashboard_sessions, state.snapshot.sessionsToday),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    stringResource(R.string.dashboard_level, levelLabel(state.currentLevel.name)),
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (!state.usageStatsAvailable) {
                    Text(
                        stringResource(R.string.dashboard_stats_unavailable),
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
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(state.controlledApps, key = { it.packageName }) { app ->
                    val usageMs = state.usageByPackage[app.packageName]
                    Card(Modifier.fillMaxWidth()) {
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
                                onClick = { viewModel.launchControlledApp(app.packageName) },
                                label = { Text("Открыть") },
                            )
                        }
                    }
                }
            }
        }

        OutlinedButton(onClick = onPickApps, modifier = Modifier.fillMaxWidth()) {
            Text("+ " + stringResource(R.string.app_picker_title))
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun PermissionCard(
    title: String,
    desc: String,
    actionLabel: String,
    onAction: () -> Unit,
) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(desc, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedButton(onClick = onAction) { Text(actionLabel) }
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
