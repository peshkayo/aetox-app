package com.detox.app.presentation.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.detox.app.data.local.ThemeStyle

/** Cards wrap their content, use the correct foreground, and retain native ripple semantics. */
@Composable
fun StyledCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) = StyledSurface(modifier, null, content)

@Composable
fun StyledCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) = StyledSurface(modifier, onClick, content)

@Composable
private fun StyledSurface(
    modifier: Modifier,
    onClick: (() -> Unit)?,
    content: @Composable () -> Unit,
) {
    val style = LocalThemeStyle.current
    val scheme = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.large
    if (style == ThemeStyle.Aurora) {
        val dark = LocalDarkTheme.current
        // A single translucent rounded layer avoids the rectangular artifacts
        // caused by compositing a shadowed, partly transparent Material surface.
        Column(
            modifier.clip(shape)
                .background(scheme.surface.copy(alpha = if (dark) .74f else .76f))
                .border(1.dp, Color.White.copy(alpha = if (dark) .25f else .8f), shape)
                .then(if (onClick == null) Modifier else Modifier.clickable(onClick = onClick)),
        ) {
            CompositionLocalProvider(LocalContentColor provides scheme.onSurface) { content() }
        }
        return
    }
    val color = if (style == ThemeStyle.Dynamic) scheme.surfaceContainer else scheme.surface
    val border = when (style) {
        ThemeStyle.Ink, ThemeStyle.Terminal -> BorderStroke(1.dp, scheme.outline)
        ThemeStyle.Paper, ThemeStyle.Graphite -> BorderStroke(1.dp, scheme.outlineVariant)
        else -> null
    }
    val elevation = if (style == ThemeStyle.Focus) 2.dp else 0.dp
    if (onClick == null) {
        Surface(modifier, shape, color, scheme.onSurface, shadowElevation = elevation, border = border) {
            Column { content() }
        }
    } else {
        Surface(onClick, modifier, shape = shape, color = color, contentColor = scheme.onSurface,
            shadowElevation = elevation, border = border) {
            Column { content() }
        }
    }
}
