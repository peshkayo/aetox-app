package com.detox.app.presentation.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.detox.app.data.local.ThemeStyle
import org.junit.Assert.*
import org.junit.Test

class ThemeTest {
    @Test fun legacyStyleIdsMapToRedesignedThemes() {
        val previous = listOf("Dynamic", "Material", "Basic", "LiquidGlass", "Ocean", "Forest", "Ember")
        assertEquals(ThemeStyle.entries, previous.map(ThemeStyle::fromStorage))
        assertEquals(ThemeStyle.Dynamic, ThemeStyle.fromStorage(null))
        assertEquals(ThemeStyle.Dynamic, ThemeStyle.fromStorage("unknown"))
        ThemeStyle.entries.forEach { assertEquals(it, ThemeStyle.fromStorage(it.storageId)) }
    }

    private fun ratio(a: Color, b: Color): Float {
        val l1 = a.luminance()
        val l2 = b.luminance()
        return (maxOf(l1, l2) + .05f) / (minOf(l1, l2) + .05f)
    }

    @Test fun paletteTextRemainsReadableInBothModes() {
        ThemeStyle.entries.forEach { style ->
            listOf(false, true).forEach { dark ->
                val c = fixedColorScheme(style, dark)
                val roles = listOf(
                    c.onBackground to c.background,
                    c.onSurface to c.surface,
                    c.onSurfaceVariant to c.surface,
                    c.onSurfaceVariant to c.background,
                    c.onPrimary to c.primary,
                    c.primary to c.background,
                    c.onSecondary to c.secondary,
                    c.onTertiary to c.tertiary,
                    c.onPrimaryContainer to c.primaryContainer,
                    c.onSecondaryContainer to c.secondaryContainer,
                    c.onTertiaryContainer to c.tertiaryContainer,
                    c.onError to c.error,
                    c.error to c.background,
                    c.onErrorContainer to c.errorContainer,
                    c.onSurface to c.surfaceContainerHighest,
                    c.onPrimaryFixed to c.primaryFixed,
                    c.onPrimaryFixedVariant to c.primaryFixedDim,
                    c.onSecondaryFixed to c.secondaryFixed,
                    c.onSecondaryFixedVariant to c.secondaryFixedDim,
                    c.onTertiaryFixed to c.tertiaryFixed,
                    c.onTertiaryFixedVariant to c.tertiaryFixedDim,
                )
                roles.forEach { (fg, bg) ->
                    assertTrue("$style (dark=$dark): $fg on $bg gives ${ratio(fg, bg)}",
                        ratio(fg, bg) >= 4.5f)
                }
            }
        }
    }
}
