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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.detox.app.R
import com.detox.app.domain.session.TimerSettings
import androidx.compose.runtime.saveable.rememberSaveable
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
    val timers by viewModel.timers.collectAsStateWithLifecycle()
    val durations = timers.sessionDurations
    val apps by viewModel.controlledApps.collectAsStateWithLifecycle()
    var showResetDialog by remember { mutableStateOf(false) }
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

        // --- All user-facing timers ---
        Text(stringResource(R.string.settings_timers), style = MaterialTheme.typography.titleLarge)
        Text(stringResource(R.string.settings_timers_future), style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        TimerNumberField(
            tag = "max",
            label = stringResource(R.string.settings_max_session),
            value = timers.maxSessionMinutes,
            range = 1..TimerSettings.MAX_SESSION_MINUTES,
            unit = stringResource(R.string.minutes_short),
            onSave = viewModel::setMaxSessionMinutes,
        )
        TimerNumberField(
            tag = "cooldown",
            label = stringResource(R.string.settings_cooldown_field),
            value = timers.cooldownMinutes,
            range = 0..TimerSettings.MAX_COOLDOWN_MINUTES,
            unit = stringResource(R.string.minutes_short),
            hint = stringResource(R.string.settings_no_cooldown),
            onSave = viewModel::setCooldownMinutes,
        )
        TimerNumberField(
            tag = "skip-limit",
            label = stringResource(R.string.settings_skip_limit),
            value = timers.skipLimit,
            range = 0..TimerSettings.MAX_SKIP_LIMIT,
            hint = stringResource(R.string.settings_no_skips),
            onSave = viewModel::setSkipLimit,
        )
        TimerNumberField(
            tag = "skip-duration",
            label = stringResource(R.string.settings_skip_duration),
            value = timers.skipDurationMinutes,
            range = 1..timers.maxSessionMinutes,
            unit = stringResource(R.string.minutes_short),
            onSave = viewModel::setSkipDuration,
        )
        TimerNumberField(
            tag = "warning",
            label = stringResource(R.string.settings_ending_warning),
            value = timers.endingWarningSeconds,
            range = 0..TimerSettings.MAX_WARNING_SECONDS,
            unit = stringResource(R.string.seconds_short),
            hint = stringResource(R.string.settings_no_warning),
            onSave = viewModel::setEndingWarning,
        )

        Text(stringResource(R.string.settings_durations), style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            (TimerSettings.DEFAULT_DURATIONS.filter { it <= timers.maxSessionMinutes } + durations)
                .distinct().sorted().forEach { minutes ->
                    FilterChip(
                        selected = minutes in durations,
                        enabled = minutes !in durations || durations.size > 1,
                        onClick = { viewModel.toggleSessionDuration(minutes) },
                        label = { Text(stringResource(R.string.duration_minutes, minutes)) },
                    )
                }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val custom = customDurationInput.toIntOrNull()
            OutlinedTextField(
                value = customDurationInput,
                onValueChange = { customDurationInput = it.filter(Char::isDigit).take(3) },
                label = { Text(stringResource(R.string.settings_custom_duration)) },
                suffix = { Text(stringResource(R.string.minutes_short)) },
                singleLine = true,
                isError = customDurationInput.isNotEmpty() && (custom == null || custom !in 1..timers.maxSessionMinutes),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f).testTag("custom-duration-input"),
            )
            OutlinedButton(
                modifier = Modifier.testTag("custom-duration-add"),
                enabled = custom != null && custom in 1..timers.maxSessionMinutes && custom !in durations,
                onClick = {
                    custom?.let { viewModel.addCustomDuration(it) }
                    customDurationInput = ""
                },
            ) { Text(stringResource(R.string.settings_add_timer)) }
        }
        Text(
            stringResource(R.string.settings_durations_hint, timers.maxSessionMinutes),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedButton(onClick = viewModel::resetTimers, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.settings_reset_timers))
        }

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
                    TextButton(onClick = {
                        viewModel.clearHistory()
                        showResetDialog = false
                    }) { Text(stringResource(R.string.settings_clear_history_confirm)) }
                },
                dismissButton = {
                    TextButton(onClick = { showResetDialog = false }) { Text(stringResource(R.string.cancel_action)) }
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

@Composable
private fun TimerNumberField(
    tag: String,
    label: String,
    value: Int,
    range: IntRange,
    unit: String = "",
    hint: String? = null,
    onSave: (Int) -> Unit,
) {
    var input by rememberSaveable(value) { mutableStateOf(value.toString()) }
    val number = input.toIntOrNull()
    val valid = number != null && number in range
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it.filter(Char::isDigit).take(3) },
                label = { Text(label) },
                suffix = if (unit.isNotEmpty()) ({ Text(unit) }) else null,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                isError = !valid,
                modifier = Modifier.weight(1f).testTag("$tag-input"),
            )
            TextButton(modifier = Modifier.testTag("$tag-save"), enabled = valid && number != value, onClick = { number?.let(onSave) }) {
                Text(stringResource(R.string.settings_apply_timer))
            }
        }
        val rangeText = stringResource(R.string.settings_timer_range, range.first, range.last)
        Text(if (hint == null) rangeText else "$rangeText · $hint",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
