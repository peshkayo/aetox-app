package com.detox.app.presentation.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.detox.app.R
import com.detox.app.data.local.ThemePreference

@Composable
fun SettingsScreen(
    onPickApps: () -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val theme by viewModel.theme.collectAsStateWithLifecycle()
    val apps by viewModel.controlledApps.collectAsStateWithLifecycle()
    var showResetDialog by remember { mutableStateOf(false) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.headlineMedium)

        Text(stringResource(R.string.settings_theme), style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ThemePreference.entries.forEach { pref ->
                FilterChip(
                    selected = theme == pref,
                    onClick = { viewModel.setTheme(pref) },
                    label = {
                        Text(
                            when (pref) {
                                ThemePreference.System -> stringResource(R.string.settings_theme_system)
                                ThemePreference.Light -> stringResource(R.string.settings_theme_light)
                                ThemePreference.Dark -> stringResource(R.string.settings_theme_dark)
                            }
                        )
                    },
                )
            }
        }

        Text(stringResource(R.string.settings_apps), style = MaterialTheme.typography.titleMedium)
        apps.forEach { app ->
            Card(Modifier.fillMaxWidth()) {
                Row(
                    Modifier.padding(16.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(app.displayName, Modifier.weight(1f))
                    Switch(
                        checked = app.enabled,
                        onCheckedChange = { viewModel.setAppEnabled(app.packageName, it) },
                    )
                }
            }
        }
        OutlinedButton(onClick = onPickApps, modifier = Modifier.fillMaxWidth()) {
            Text("+ " + stringResource(R.string.app_picker_title))
        }

        Text(stringResource(R.string.settings_permissions), style = MaterialTheme.typography.titleMedium)
        val context = androidx.compose.ui.platform.LocalContext.current
        OutlinedButton(onClick = {
            context.startActivity(android.content.Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }, modifier = Modifier.fillMaxWidth()) { Text("Accessibility Service") }
        OutlinedButton(onClick = {
            context.startActivity(android.content.Intent(android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS))
        }, modifier = Modifier.fillMaxWidth()) { Text("Доступ к статистике использования") }

        Text(stringResource(R.string.settings_privacy), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.settings_privacy_desc), style = MaterialTheme.typography.bodyMedium)

        TextButton(onClick = { showResetDialog = true }) {
            Text(stringResource(R.string.settings_reset), color = MaterialTheme.colorScheme.error)
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text(stringResource(R.string.settings_reset)) },
            text = { Text(stringResource(R.string.settings_reset_confirm)) },
            confirmButton = {
                TextButton(onClick = { showResetDialog = false }) { Text("Отмена") }
            },
            dismissButton = {
                TextButton(onClick = {
                    // TODO(stage 3+): wire repository reset
                    showResetDialog = false
                }) { Text("Сбросить") }
            },
        )
    }
}
