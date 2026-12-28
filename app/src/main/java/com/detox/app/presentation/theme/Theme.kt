package com.detox.app.presentation.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.detox.app.data.local.ThemeStyle

val LocalThemeStyle = staticCompositionLocalOf { ThemeStyle.Dynamic }
val LocalDarkTheme = staticCompositionLocalOf { false }

private fun contrastColor(color: Color): Color =
    if (color.luminance() > 0.179f) Color.Black else Color.White

// All surface/container roles use the same individual palette, including
// dialogs, switches, selected chips and text. No default purple role leakage.
private fun palette(
    dark: Boolean,
    background: Long,
    surface: Long,
    ink: Long,
    accent: Long,
    secondary: Long,
    tertiary: Long,
): ColorScheme {
    val bg = Color(background)
    val panel = Color(surface)
    val text = Color(ink)
    val primary = Color(accent)
    val secondaryColor = Color(secondary)
    val tertiaryColor = Color(tertiary)
    val error = if (dark) Color(0xFFFFB4AB) else Color(0xFFAC2720)
    val errContainer = lerp(bg, error, 0.16f)
    fun container(color: Color) = lerp(panel, color, if (dark) 0.22f else 0.13f)
    val base = if (dark) darkColorScheme() else lightColorScheme()
    fun fixed(color: Color) = lerp(color, Color.White, .58f)
    fun fixedDim(color: Color) = lerp(color, Color.White, .42f)
    return base.copy(
        primary = primary,
        onPrimary = contrastColor(primary),
        primaryContainer = container(primary),
        onPrimaryContainer = text,
        secondary = secondaryColor,
        onSecondary = contrastColor(secondaryColor),
        secondaryContainer = container(secondaryColor),
        onSecondaryContainer = text,
        tertiary = tertiaryColor,
        onTertiary = contrastColor(tertiaryColor),
        tertiaryContainer = container(tertiaryColor),
        onTertiaryContainer = text,
        error = error,
        onError = contrastColor(error),
        errorContainer = errContainer,
        onErrorContainer = text,
        background = bg,
        onBackground = text,
        surface = panel,
        onSurface = text,
        surfaceVariant = lerp(panel, text, 0.08f),
        onSurfaceVariant = lerp(text, panel, if (dark) 0.23f else 0.24f),
        surfaceTint = primary,
        outline = lerp(text, panel, 0.44f),
        outlineVariant = lerp(text, panel, 0.83f),
        inverseSurface = text,
        inverseOnSurface = bg,
        inversePrimary = if (dark) lerp(primary, Color.Black, .45f) else lerp(primary, Color.White, .45f),
        scrim = Color.Black,
        surfaceDim = lerp(bg, Color.Black, if (dark) .12f else .05f),
        surfaceBright = lerp(panel, Color.White, if (dark) .08f else .6f),
        surfaceContainerLowest = bg,
        surfaceContainerLow = lerp(bg, panel, .75f),
        surfaceContainer = panel,
        surfaceContainerHigh = lerp(panel, text, .045f),
        surfaceContainerHighest = lerp(panel, text, .075f),
        primaryFixed = fixed(primary),
        primaryFixedDim = fixedDim(primary),
        onPrimaryFixed = contrastColor(fixedDim(primary)),
        onPrimaryFixedVariant = contrastColor(fixedDim(primary)),
        secondaryFixed = fixed(secondaryColor),
        secondaryFixedDim = fixedDim(secondaryColor),
        onSecondaryFixed = contrastColor(fixedDim(secondaryColor)),
        onSecondaryFixedVariant = contrastColor(fixedDim(secondaryColor)),
        tertiaryFixed = fixed(tertiaryColor),
        tertiaryFixedDim = fixedDim(tertiaryColor),
        onTertiaryFixed = contrastColor(fixedDim(tertiaryColor)),
        onTertiaryFixedVariant = contrastColor(fixedDim(tertiaryColor)),
    )
}

internal fun fixedColorScheme(style: ThemeStyle, dark: Boolean): ColorScheme = when (style) {
    ThemeStyle.Dynamic, ThemeStyle.Focus -> if (dark)
        palette(true, 0xFF101420, 0xFF1B2232, 0xFFF0F2FD, 0xFFB6C4FF, 0xFFB2C2DF, 0xFF7ED8D1)
    else palette(false, 0xFFF1F3FA, 0xFFFFFFFF, 0xFF19243B, 0xFF3B57B7, 0xFF50648F, 0xFF006C64)
    ThemeStyle.Ink -> if (dark)
        palette(true, 0xFF0C0C0C, 0xFF161616, 0xFFF5F5F5, 0xFFECECEC, 0xFFBABABA, 0xFFD2D2D2)
    else palette(false, 0xFFFAFAFA, 0xFFFFFFFF, 0xFF151515, 0xFF171717, 0xFF535353, 0xFF6A6A6A)
    ThemeStyle.Aurora -> if (dark)
        palette(true, 0xFF10192D, 0xFF202D46, 0xFFF2F7FF, 0xFFA9D5FF, 0xFFB8BDF6, 0xFF83DFD7)
    else palette(false, 0xFFE7EFFD, 0xFFFAFCFF, 0xFF142945, 0xFF245A9A, 0xFF514F93, 0xFF166E69)
    ThemeStyle.Paper -> if (dark)
        palette(true, 0xFF251F18, 0xFF30291F, 0xFFF7E8D1, 0xFFF0C17D, 0xFFD8BA93, 0xFFC4D49E)
    else palette(false, 0xFFF5EEE0, 0xFFFFFAEF, 0xFF3D3022, 0xFF8F471F, 0xFF6F5B43, 0xFF48662A)
    ThemeStyle.Terminal -> if (dark)
        palette(true, 0xFF0A1711, 0xFF12241A, 0xFFDDF7E4, 0xFF80E5A4, 0xFF9FC5AA, 0xFFD8DE8C)
    else palette(false, 0xFFEAF1E9, 0xFFF8FCF7, 0xFF183524, 0xFF166C40, 0xFF476E53, 0xFF68660D)
    ThemeStyle.Graphite -> if (dark)
        palette(true, 0xFF1A1B1D, 0xFF2A2C30, 0xFFF5F3EF, 0xFFFFBC82, 0xFFC4C4CA, 0xFF92C6E5)
    else palette(false, 0xFFECEDEE, 0xFFFFFFFF, 0xFF26282A, 0xFFA94E13, 0xFF55585C, 0xFF306985)
}

@Composable
internal fun styleColorScheme(style: ThemeStyle, dark: Boolean): ColorScheme {
    if (style == ThemeStyle.Dynamic && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val context = LocalContext.current
        return if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    }
    return fixedColorScheme(style, dark)
}

internal fun styleShapes(style: ThemeStyle): Shapes {
    fun round(s: Int, m: Int, l: Int, xl: Int, xxl: Int) = Shapes(
        extraSmall = RoundedCornerShape(s.dp),
        small = RoundedCornerShape(m.dp),
        medium = RoundedCornerShape(l.dp),
        large = RoundedCornerShape(xl.dp),
        extraLarge = RoundedCornerShape(xxl.dp),
    )
    return when (style) {
        ThemeStyle.Dynamic -> Shapes()
        ThemeStyle.Focus -> round(6, 12, 18, 24, 32)
        ThemeStyle.Ink -> round(0, 2, 4, 6, 8)
        ThemeStyle.Aurora -> round(12, 18, 26, 32, 40)
        ThemeStyle.Paper -> round(2, 4, 6, 10, 12)
        ThemeStyle.Terminal -> round(0, 0, 2, 2, 4)
        ThemeStyle.Graphite -> Shapes(
            extraSmall = CutCornerShape(2.dp),
            small = CutCornerShape(4.dp),
            medium = CutCornerShape(8.dp),
            large = CutCornerShape(12.dp),
            extraLarge = CutCornerShape(18.dp),
        )
    }
}

internal fun styleTypography(style: ThemeStyle): Typography {
    val default = Typography()
    val headlines = when (style) {
        ThemeStyle.Paper -> FontFamily.Serif
        ThemeStyle.Terminal -> FontFamily.Monospace
        else -> FontFamily.SansSerif
    }
    val body = if (style == ThemeStyle.Terminal) FontFamily.Monospace else FontFamily.SansSerif
    val headingWeight = if (style == ThemeStyle.Paper || style == ThemeStyle.Aurora) FontWeight.Medium else FontWeight.SemiBold
    return default.copy(
        displayLarge = default.displayLarge.copy(fontFamily = headlines, fontWeight = headingWeight),
        displayMedium = default.displayMedium.copy(fontFamily = headlines, fontWeight = headingWeight),
        displaySmall = default.displaySmall.copy(fontFamily = headlines, fontWeight = headingWeight),
        headlineLarge = default.headlineLarge.copy(fontFamily = headlines, fontWeight = headingWeight),
        headlineMedium = default.headlineMedium.copy(fontFamily = headlines, fontWeight = headingWeight),
        headlineSmall = default.headlineSmall.copy(fontFamily = headlines, fontWeight = headingWeight),
        titleLarge = default.titleLarge.copy(fontFamily = headlines, fontWeight = headingWeight),
        titleMedium = default.titleMedium.copy(fontFamily = headlines, fontWeight = headingWeight),
        titleSmall = default.titleSmall.copy(fontFamily = headlines),
        bodyLarge = default.bodyLarge.copy(fontFamily = body),
        bodyMedium = default.bodyMedium.copy(fontFamily = body),
        bodySmall = default.bodySmall.copy(fontFamily = body),
        labelLarge = default.labelLarge.copy(fontFamily = body),
        labelMedium = default.labelMedium.copy(fontFamily = body),
        labelSmall = default.labelSmall.copy(fontFamily = body),
    )
}

@Composable
fun DetoxTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    style: ThemeStyle = ThemeStyle.Dynamic,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalThemeStyle provides style, LocalDarkTheme provides darkTheme) {
        MaterialTheme(
            colorScheme = styleColorScheme(style, darkTheme),
            shapes = styleShapes(style),
            typography = styleTypography(style),
            content = content,
        )
    }
}
