package com.detox.app.presentation.cooldown

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import com.detox.app.presentation.theme.StyledCard
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.detox.app.R
import com.detox.app.presentation.navigation.Routes
import com.detox.app.presentation.session.formatMmSs

private val alternatives = listOf(
    R.string.alt_cpp, R.string.alt_math, R.string.alt_read,
    R.string.alt_project, R.string.alt_break,
)

@Composable
fun CooldownScreen(
    navController: NavController? = null,
    viewModel: CooldownViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(stringResource(R.string.cooldown_title), style = MaterialTheme.typography.headlineMedium)
        Text(
            stringResource(R.string.cooldown_desc, state.cooldownMinutes),
            style = MaterialTheme.typography.bodyLarge,
        )
        Text(
            stringResource(R.string.cooldown_remaining, formatMmSs(state.remainingSeconds)),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.primary,
        )

        Text(stringResource(R.string.cooldown_alternatives_title), style = MaterialTheme.typography.titleMedium)
        alternatives.forEach { res ->
            StyledCard(Modifier.fillMaxWidth()) {
                ListItem(headlineContent = { Text(stringResource(res)) },
                    colors = androidx.compose.material3.ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent))
            }
        }

        Button(

            shape = MaterialTheme.shapes.medium,
            onClick = { navController?.popBackStack(Routes.DASHBOARD, inclusive = false) },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("На главный экран") }
    }
}
