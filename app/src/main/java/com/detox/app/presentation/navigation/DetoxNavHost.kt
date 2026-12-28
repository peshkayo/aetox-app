package com.detox.app.presentation.navigation

import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.ui.Modifier
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.detox.app.domain.session.AppState
import com.detox.app.domain.session.SessionCoordinator
import com.detox.app.presentation.challenge.EquationScreen
import com.detox.app.presentation.cooldown.CooldownScreen
import com.detox.app.presentation.dashboard.DashboardScreen
import com.detox.app.presentation.duration.DurationScreen
import com.detox.app.presentation.history.HistoryScreen
import com.detox.app.presentation.onboarding.OnboardingScreen
import com.detox.app.presentation.session.SessionScreen
import com.detox.app.presentation.settings.AppPickerScreen
import com.detox.app.presentation.settings.SettingsScreen
import javax.inject.Inject

@Composable
fun DetoxNavHost(
    coordinator: SessionCoordinator,
    onboardingCompleted: Boolean,
    navController: NavHostController = rememberNavController(),
) {
    val snapshot by coordinator.snapshot.collectAsState()

    // Drive navigation from the session state machine.
    LaunchedEffect(snapshot.state, snapshot.activeSession != null) {
        val route = when {
            snapshot.state == AppState.ActiveSession -> Routes.SESSION
            snapshot.state == AppState.Cooldown -> Routes.COOLDOWN
            snapshot.state == AppState.DurationSelection -> Routes.DURATION
            snapshot.state == AppState.EquationChallenge ||
                snapshot.state == AppState.Intercepted -> Routes.EQUATION
            else -> null
        }
        if (route == null && snapshot.state == AppState.Idle &&
            navController.currentDestination?.route in listOf(Routes.SESSION, Routes.COOLDOWN)
        ) {
            navController.popBackStack(Routes.DASHBOARD, inclusive = false)
        } else if (route != null) {
            navController.navigate(route) {
                launchSingleTop = true
                popUpTo(Routes.DASHBOARD) { saveState = true }
            }
        }
    }

    NavHost(
        navController = navController,
        modifier = Modifier.safeDrawingPadding(),
        startDestination = if (onboardingCompleted) Routes.DASHBOARD else Routes.ONBOARDING,
    ) {
        composable(Routes.ONBOARDING) {
            OnboardingScreen(
                onFinished = {
                    navController.navigate(Routes.DASHBOARD) {
                        popUpTo(Routes.ONBOARDING) { inclusive = true }
                    }
                },
                onPickApps = {
                    navController.navigate(Routes.APP_PICKER)
                },
            )
        }
        composable(Routes.DASHBOARD) {
            DashboardScreen(
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                onOpenHistory = { navController.navigate(Routes.HISTORY) },
                onPickApps = { navController.navigate(Routes.APP_PICKER) },
            )
        }
        composable(Routes.EQUATION) { EquationScreen(navController = navController) }
        composable(Routes.DURATION) { DurationScreen(navController = navController) }
        composable(Routes.SESSION) { SessionScreen(navController = navController) }
        composable(Routes.COOLDOWN) { CooldownScreen(navController = navController) }
        composable(Routes.HISTORY) { HistoryScreen() }
        composable(Routes.SETTINGS) {
            SettingsScreen(onPickApps = { navController.navigate(Routes.APP_PICKER) })
        }
        composable(Routes.APP_PICKER) { AppPickerScreen() }
    }
}
