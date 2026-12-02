package com.detox.app.presentation.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import com.detox.app.presentation.theme.GlassCard
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.detox.app.R
import com.detox.app.data.local.SettingsDataStore
import com.detox.app.data.local.ThemePreference
import com.detox.app.data.local.ThemeStyle

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    onPickApps: () -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val theme by viewModel.theme.collectAsStateWithLifecycle()
    val themeStyle by viewModel.themeStyle.collectAsStateWithLifecycle()
    val cooldown by viewModel.cooldownMinutes.collectAsStateWithLifecycle()
    val skipLimit by viewModel.skipLimit.collectAsStateWithLifecycle()
    val durations by viewModel.sessionDurations.collectAsStateWithLifecycle()
    val apps by viewModel.controlledApps.collectAsStateWithLifecycle()
    var showResetDialog by remember { mutableStateOf(false) }
    var cooldownInput by remember(cooldown) { mutableStateOf(cooldown.toString()) }
    var customDurationInput by remember { mutableStateOf("") }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.headlineMedium)

        // --- Theme mode ---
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

        // --- Theme style ---
        Text(stringResource(R.string.settings_theme_style), style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ThemeStyle.entries.forEach { style ->
                FilterChip(
                    selected = themeStyle == style,
                    onClick = { viewModel.setThemeStyle(style) },
                    label = { Text(styleLabel(style)) },
                )
            }
        }

        // --- Cooldown duration (custom, 1-120 min) ---
        Text(stringResource(R.string.settings_cooldown), style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(
            value = cooldownInput,
            onValueChange = { raw ->
                cooldownInput = raw.filter { it.isDigit() }.take(3)
                cooldownInput.toIntOrNull()?.let { viewModel.setCooldownMinutes(it) }
            },
            label = { Text(stringResource(R.string.settings_cooldown_field)) },
            suffix = { Text("мин") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            stringResource(R.string.settings_cooldown_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        // --- Daily skip limit (0-10) ---
        Text(stringResource(R.string.settings_skip_limit), style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            (0..10).forEach { n ->
                FilterChip(
                    selected = skipLimit == n,
                    onClick = { viewModel.setSkipLimit(n) },
                    label = { Text("$n") },
                )
            }
        }

        // --- Session durations (presets + custom 1-10 min) ---
        Text(stringResource(R.string.settings_durations), style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingsDataStore.ALL_DURATIONS.sorted().forEach { minutes ->
                FilterChip(
                    selected = minutes in durations,
                    onClick = { viewModel.toggleSessionDuration(minutes) },
                    label = { Text("$minutes мин") },
                )
            }
            // Custom durations not in the preset list
            (durations - SettingsDataStore.ALL_DURATIONS).sorted().forEach { minutes ->
                FilterChip(
                    selected = true,
                    onClick = { viewModel.toggleSessionDuration(minutes) },
                    label = { Text("$minutes мин ✕") },
                )
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = customDurationInput,
                onValueChange = { customDurationInput = it.filter(Char::isDigit).take(2) },
                label = { Text(stringResource(R.string.settings_custom_duration)) },
                suffix = { Text("мин") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f),
            )
            OutlinedButton(onClick = {
                customDurationInput.toIntOrNull()?.let { viewModel.addCustomDuration(it) }
                customDurationInput = ""
            }) { Text("+") }
        }
        Text(
            stringResource(R.string.settings_durations_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        // --- Controlled apps ---
        Text(stringResource(R.string.settings_apps), style = MaterialTheme.typography.titleMedium)
        apps.forEach { app ->
            GlassCard(Modifier.fillMaxWidth()) {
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

        // --- Permissions ---
        Text(stringResource(R.string.settings_permissions), style = MaterialTheme.typography.titleMedium)
        val context = androidx.compose.ui.platform.LocalContext.current
        OutlinedButton(onClick = {
            context.startActivity(android.content.Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }, modifier = Modifier.fillMaxWidth()) { Text("Accessibility Service") }
        OutlinedButton(onClick = {
            context.startActivity(android.content.Intent(android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS))
        }, modifier = Modifier.fillMaxWidth()) { Text("Доступ к статистике использования") }

        // --- Privacy ---
        Text(stringResource(R.string.settings_privacy), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.settings_privacy_desc), style = MaterialTheme.typography.bodyMedium)

        TextButton(onClick = { showResetDialog = true }) {
            Text(stringResource(R.string.settings_reset), color = MaterialTheme.colorScheme.error)
        }
    }

    if (showResetDialog) {
        val dialog: @Composable () -> Unit = {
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
        if (themeStyle == ThemeStyle.LiquidGlass) {
            com.detox.app.presentation.theme.GlassDialog(onDismissRequest = { showResetDialog = false }) {
                dialog()
            }
        } else {
            dialog()
        }
    }
}

private fun styleLabel(style: ThemeStyle): String = when (style) {
    ThemeStyle.Dynamic -> "Системная"
    ThemeStyle.Material -> "Material"
    ThemeStyle.Basic -> "Basic"
    ThemeStyle.LiquidGlass -> "Liquid Glass"
    ThemeStyle.Ocean -> "Ocean"
    ThemeStyle.Forest -> "Forest"
    ThemeStyle.Ember -> "Ember"
}
