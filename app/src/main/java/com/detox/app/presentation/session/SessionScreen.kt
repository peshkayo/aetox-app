package com.detox.app.presentation.session

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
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
import androidx.navigation.NavController
import com.detox.app.R
import java.util.concurrent.TimeUnit

@Composable
fun SessionScreen(
    navController: NavController? = null,
    viewModel: SessionViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.session_title), style = MaterialTheme.typography.headlineMedium)
        Text(
            formatMmSs(state.remainingSeconds),
            style = MaterialTheme.typography.displayLarge,
            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
        )
        OutlinedButton(onClick = {
            viewModel.stopSession()
            navController?.navigate(com.detox.app.presentation.navigation.Routes.COOLDOWN) {
                popUpTo(com.detox.app.presentation.navigation.Routes.SESSION) { inclusive = true }
            }
        }) { Text(stringResource(R.string.session_stop)) }
    }
}

internal fun formatMmSs(totalSeconds: Long): String {
    val m = TimeUnit.SECONDS.toMinutes(totalSeconds)
    val s = totalSeconds % 60
    return "%d:%02d".format(m, s)
}
