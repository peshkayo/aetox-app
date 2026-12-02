package com.detox.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.lifecycleScope
import com.detox.app.data.local.SettingsDataStore
import com.detox.app.data.local.ThemePreference
import com.detox.app.domain.session.SessionCoordinator
import com.detox.app.presentation.navigation.DetoxNavHost
import com.detox.app.presentation.theme.DetoxTheme
import com.detox.app.presentation.theme.GlassBackground
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var coordinator: SessionCoordinator
    @Inject lateinit var settings: SettingsDataStore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        lifecycleScope.launch {
            coordinator.restore()
        }

        setContent {
            val themePref by settings.theme.collectAsState(initial = ThemePreference.System)
            val themeStyle by settings.themeStyle.collectAsState(initial = com.detox.app.data.local.ThemeStyle.Dynamic)
            val dark = when (themePref) {
                ThemePreference.System -> isSystemInDarkTheme()
                ThemePreference.Light -> false
                ThemePreference.Dark -> true
            }
            DetoxTheme(darkTheme = dark, style = themeStyle) {
                Box(Modifier.fillMaxSize()) {
                    if (themeStyle == com.detox.app.data.local.ThemeStyle.LiquidGlass) {
                        GlassBackground(dark = dark)
                    }
                    Surface(modifier = Modifier.fillMaxSize()) {
                    val onboardingDone by androidx.compose.runtime.produceState<Boolean?>(
                        initialValue = null,
                    ) {
                        settings.onboardingCompleted.collect { value = it }
                    }
                    when (onboardingDone) {
                        null -> Unit // still loading
                        else -> DetoxNavHost(
                            coordinator = coordinator,
                            onboardingCompleted = onboardingDone == true,
                        )
                    }
                    }
                }
            }
        }
    }
}
