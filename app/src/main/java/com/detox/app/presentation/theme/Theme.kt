package com.detox.app.presentation.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.detox.app.data.local.ThemeStyle

// Named palettes — used when the user picks a style other than Dynamic.
// Each is a calm, muted scheme that fits the app's "no shame" tone.

private val OceanLight = lightColorScheme(
    primary = Color(0xFF1565C0),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6E4FF),
    onPrimaryContainer = Color(0xFF001A41),
    secondary = Color(0xFF535F70),
    background = Color(0xFFF7F9FC),
    surface = Color(0xFFF7F9FC),
)
private val OceanDark = darkColorScheme(
    primary = Color(0xFF9EC3FF),
    onPrimary = Color(0xFF0A3261),
    primaryContainer = Color(0xFF23477A),
    onPrimaryContainer = Color(0xFFD6E4FF),
    secondary = Color(0xFFB9C6DA),
    background = Color(0xFF10141B),
    surface = Color(0xFF10141B),
)

private val ForestLight = lightColorScheme(
    primary = Color(0xFF2E7D32),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFC8E6C9),
    onPrimaryContainer = Color(0xFF0B3D0E),
    secondary = Color(0xFF4B6452),
    background = Color(0xFFF5F9F4),
    surface = Color(0xFFF5F9F4),
)
private val ForestDark = darkColorScheme(
    primary = Color(0xFF9BD6A4),
    onPrimary = Color(0xFF0B3D0E),
    primaryContainer = Color(0xFF2C5B33),
    onPrimaryContainer = Color(0xFFC8E6C9),
    secondary = Color(0xFFB7CCB9),
    background = Color(0xFF101510),
    surface = Color(0xFF101510),
)

private val EmberLight = lightColorScheme(
    primary = Color(0xFFC85A00),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDCC2),
    onPrimaryContainer = Color(0xFF3E1500),
    secondary = Color(0xFF77574E),
    background = Color(0xFFFBF6F2),
    surface = Color(0xFFFBF6F2),
)
private val EmberDark = darkColorScheme(
    primary = Color(0xFFFFB77A),
    onPrimary = Color(0xFF4A2800),
    primaryContainer = Color(0xFF703C00),
    onPrimaryContainer = Color(0xFFFFDCC2),
    secondary = Color(0xFFE0BFAC),
    background = Color(0xFF17120F),
    surface = Color(0xFF17120F),
)

private val DefaultDark = darkColorScheme()
private val DefaultLight = lightColorScheme()

@Composable
fun DetoxTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    style: ThemeStyle = ThemeStyle.Dynamic,
    content: @Composable () -> Unit,
) {
    val colorScheme = when (style) {
        ThemeStyle.Dynamic -> {
            val context = LocalContext.current
            if (darkTheme) {
                dynamicDarkColorScheme(context)
            } else {
                dynamicLightColorScheme(context)
            }
        }
        ThemeStyle.Ocean -> if (darkTheme) OceanDark else OceanLight
        ThemeStyle.Forest -> if (darkTheme) ForestDark else ForestLight
        ThemeStyle.Ember -> if (darkTheme) EmberDark else EmberLight
    }
    MaterialTheme(colorScheme = colorScheme, content = content)
}
