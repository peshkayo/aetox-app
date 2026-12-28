package com.detox.app.presentation.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.detox.app.R

@Composable
fun OnboardingScreen(
    onFinished: () -> Unit,
    onPickApps: () -> Unit = onFinished,
    viewModel: OnboardingViewModel = hiltViewModel(),
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Spacer(Modifier.height(24.dp))
        Text(stringResource(R.string.onboarding_title), style = MaterialTheme.typography.displaySmall)
        Text(
            stringResource(R.string.onboarding_subtitle),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(stringResource(R.string.onboarding_desc), style = MaterialTheme.typography.bodyLarge)

        Text(
            stringResource(R.string.onboarding_permissions_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Text(stringResource(R.string.onboarding_permissions_desc), style = MaterialTheme.typography.bodyMedium)
        Text("• " + stringResource(R.string.onboarding_accessibility), style = MaterialTheme.typography.bodyMedium)
        Text("• " + stringResource(R.string.onboarding_usage_stats), style = MaterialTheme.typography.bodyMedium)

        Spacer(Modifier.height(8.dp))
        Button(shape = MaterialTheme.shapes.medium, onClick = {
            viewModel.completeOnboarding()
            onFinished()
        }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.onboarding_continue))
        }
        OutlinedButton(shape = MaterialTheme.shapes.medium, onClick = {
            viewModel.completeOnboarding()
            onPickApps()
        }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.onboarding_pick_apps))
        }
    }
}
