package com.detox.app.presentation.duration

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import com.detox.app.presentation.theme.GlassCard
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
import androidx.navigation.NavController
import com.detox.app.R
import com.detox.app.presentation.navigation.Routes

@Composable
fun DurationScreen(
    navController: NavController? = null,
    viewModel: DurationViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.duration_title), style = MaterialTheme.typography.headlineMedium)
        state.interceptedPackage?.let {
            Text(stringResource(R.string.duration_for_app, it), style = MaterialTheme.typography.bodyMedium)
        }
        Text(
            stringResource(R.string.duration_max_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            state.durations.forEach { minutes ->
                GlassCard {
                    Column(
                        Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text("$minutes", style = MaterialTheme.typography.headlineMedium)
                        Text("мин", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        // Explicit per-duration launch buttons — no auto-selection.
        state.durations.forEach { minutes ->
            Button(
                onClick = {
                    viewModel.startSession(minutes) {
                        navController?.navigate(Routes.SESSION) {
                            popUpTo(Routes.DURATION) { inclusive = true }
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Начать на $minutes мин") }
        }
        OutlinedButton(onClick = { navController?.popBackStack() }, modifier = Modifier.fillMaxWidth()) {
            Text("Отмена")
        }
    }
}
