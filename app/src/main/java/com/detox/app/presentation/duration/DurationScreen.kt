package com.detox.app.presentation.duration

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.detox.app.R

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DurationScreen(viewModel: DurationViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    BackHandler(onBack = viewModel::cancel)

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.duration_title), style = MaterialTheme.typography.headlineMedium)
        state.appName?.let { Text(stringResource(R.string.duration_for_app, it), style = MaterialTheme.typography.bodyMedium) }
        Text(stringResource(R.string.duration_max_note, state.maxMinutes), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            if (state.cooldownMinutes == 0) stringResource(R.string.duration_no_cooldown)
            else stringResource(R.string.duration_next_cooldown, state.cooldownMinutes),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            state.durations.forEach { minutes ->
                Button(shape = MaterialTheme.shapes.medium, onClick = { viewModel.startSession(minutes) }) {
                    Text(stringResource(R.string.duration_minutes, minutes))
                }
            }
        }
        OutlinedButton(shape = MaterialTheme.shapes.medium, onClick = viewModel::cancel, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.cancel_action))
        }
    }
}
