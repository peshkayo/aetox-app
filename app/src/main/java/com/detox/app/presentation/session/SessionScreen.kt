package com.detox.app.presentation.session

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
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
import com.detox.app.domain.session.formatCountdown
import com.detox.app.data.local.ThemeStyle
import com.detox.app.presentation.theme.LocalThemeStyle
import androidx.compose.ui.text.font.FontFamily

@Composable
fun SessionScreen(
    viewModel: SessionViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.session_title), style = MaterialTheme.typography.headlineMedium)
        val style = LocalThemeStyle.current
        val progress = if (state.totalSeconds > 0) (state.remainingSeconds.toFloat() / state.totalSeconds).coerceIn(0f, 1f) else 0f
        val timerText: @Composable () -> Unit = {
            Text(
                formatMmSs(state.remainingSeconds),
                style = MaterialTheme.typography.displayLarge,
                fontFamily = if (style == ThemeStyle.Paper) FontFamily.Serif else FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
        if (style == ThemeStyle.Focus || style == ThemeStyle.Aurora) {
            Box(Modifier.size(232.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxSize(),
                    strokeWidth = if (style == ThemeStyle.Aurora) 5.dp else 12.dp,
                )
                timerText()
            }
        } else {
            timerText()
            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
        }
        OutlinedButton(shape = MaterialTheme.shapes.medium, onClick = viewModel::stopSession) { Text(stringResource(R.string.session_stop)) }
    }
}

internal fun formatMmSs(totalSeconds: Long): String = formatCountdown(totalSeconds)
