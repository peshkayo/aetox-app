package com.detox.app.presentation.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.detox.app.data.local.ThemeStyle

// Named palettes — used when the user picks a style other than Dynamic.
// Each is a calm, muted scheme that fits the app's "no shame" tone.

private val MaterialDark = darkColorScheme()
private val MaterialLight = lightColorScheme()

// Basic: flat neutral — near-monochrome, no tint.
private val BasicDark = darkColorScheme(
    primary = Color(0xFFE0E0E0),
    onPrimary = Color(0xFF1C1B1F),
    primaryContainer = Color(0xFF3A393D),
    onPrimaryContainer = Color(0xFFE0E0E0),
    secondary = Color(0xFFB0B0B0),
    background = Color(0xFF121212),
    surface = Color(0xFF1E1E1E),
    surfaceVariant = Color(0xFF2A2A2A),
)
private val BasicLight = lightColorScheme(
    primary = Color(0xFF3D3D3D),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE3E3E3),
    onPrimaryContainer = Color(0xFF1C1B1F),
    secondary = Color(0xFF555555),
    background = Color(0xFFFAFAFA),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFECECEC),
)

// Liquid Glass: frosted translucent surfaces + extra-rounded shapes.
private val GlassDark = darkColorScheme(
    primary = Color(0xFF9EC3FF),
    onPrimary = Color(0xFF0A3261),
    primaryContainer = Color(0xB323477A),
    onPrimaryContainer = Color(0xFFD6E4FF),
    secondary = Color(0xFFB9C6DA),
    background = Color(0xF211141B),
    surface = Color(0xF21E2330),
    surfaceVariant = Color(0xB32A3442),
    surfaceContainerLowest = Color(0xF2131820),
    surfaceContainerLow = Color(0xE61B222C),
    surfaceContainer = Color(0xE6202836),
    surfaceContainerHigh = Color(0xEB2A3442),
    surfaceContainerHighest = Color(0xF2333D4C),
)
private val GlassLight = lightColorScheme(
    primary = Color(0xFF1565C0),
    onPrimary = Color.White,
    primaryContainer = Color(0xB3D6E4FF),
    onPrimaryContainer = Color(0xFF001A41),
    secondary = Color(0xFF535F70),
    background = Color(0xF2F7F9FC),
    surface = Color(0xE6FFFFFF),
    surfaceVariant = Color(0xB3E4EAF2),
    surfaceContainerLowest = Color(0xE6FFFFFF),
    surfaceContainerLow = Color(0xDBF2F6FA),
    surfaceContainer = Color(0xD6ECF1F7),
    surfaceContainerHigh = Color(0xD0E6EDF4),
    surfaceContainerHighest = Color(0xC9E0E9F2),
)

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

// Per-style shapes — this is what makes presets feel different, not just recolored.
private val DefaultShapes = Shapes()
private val GlassShapes = Shapes(
    extraSmall = RoundedCornerShape(14.dp),
    small = RoundedCornerShape(18.dp),
    medium = RoundedCornerShape(26.dp),
    large = RoundedCornerShape(34.dp),
    extraLarge = RoundedCornerShape(44.dp),
)
private val BasicShapes = Shapes(
    extraSmall = RoundedCornerShape(2.dp),
    small = RoundedCornerShape(4.dp),
    medium = RoundedCornerShape(6.dp),
    large = RoundedCornerShape(8.dp),
    extraLarge = RoundedCornerShape(12.dp),
)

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
        ThemeStyle.Material -> if (darkTheme) MaterialDark else MaterialLight
        ThemeStyle.Basic -> if (darkTheme) BasicDark else BasicLight
        ThemeStyle.LiquidGlass -> if (darkTheme) GlassDark else GlassLight
        ThemeStyle.Ocean -> if (darkTheme) OceanDark else OceanLight
        ThemeStyle.Forest -> if (darkTheme) ForestDark else ForestLight
        ThemeStyle.Ember -> if (darkTheme) EmberDark else EmberLight
    }
    val shapes = when (style) {
        ThemeStyle.LiquidGlass -> GlassShapes
        ThemeStyle.Basic -> BasicShapes
        else -> DefaultShapes
    }
    MaterialTheme(colorScheme = colorScheme, shapes = shapes, content = content)
}
