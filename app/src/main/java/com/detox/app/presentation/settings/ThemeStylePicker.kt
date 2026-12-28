package com.detox.app.presentation.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.detox.app.R
import com.detox.app.data.local.ThemeStyle
import com.detox.app.presentation.theme.LocalDarkTheme
import com.detox.app.presentation.theme.styleColorScheme
import com.detox.app.presentation.theme.styleShapes
import com.detox.app.presentation.theme.styleTypography

@Composable
internal fun ThemeStylePicker(selectedStyle: ThemeStyle, onSelect: (ThemeStyle) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ThemeStyle.entries.chunked(2).forEach { styles ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                styles.forEach { style ->
                    StyleTile(style, style == selectedStyle, { onSelect(style) }, Modifier.weight(1f))
                }
                if (styles.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun StyleTile(style: ThemeStyle, isSelected: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val preview = styleColorScheme(style, LocalDarkTheme.current)
    val shapes = styleShapes(style)
    val typography = styleTypography(style)
    val active = MaterialTheme.colorScheme
    // Preview uses its own actual theme tokens, independent of the currently selected theme.
    Surface(
        onClick = onClick,
        modifier = modifier.testTag("style-${style.name}").semantics { selected = isSelected },
        shape = MaterialTheme.shapes.medium,
        color = active.surface,
        border = BorderStroke(if (isSelected) 2.dp else 1.dp,
            if (isSelected) active.primary else active.outlineVariant),
    ) {
        Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(
                Modifier.fillMaxWidth().height(64.dp).clip(shapes.medium).background(
                    Brush.linearGradient(
                        if (style == ThemeStyle.Aurora) listOf(preview.background, preview.secondaryContainer, preview.tertiaryContainer)
                        else listOf(preview.background, preview.background),
                    ),
                ).border(1.dp, preview.outlineVariant, shapes.medium).padding(7.dp),
            ) {
                Column(
                    Modifier.fillMaxWidth().clip(shapes.small)
                        .background(preview.surface.copy(alpha = if (style == ThemeStyle.Aurora) .76f else 1f))
                        .border(1.dp, preview.outlineVariant, shapes.small)
                        .padding(horizontal = 7.dp, vertical = 3.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text("05:00", color = preview.onSurface,
                        style = typography.titleLarge.copy(fontSize = 20.sp, lineHeight = 24.sp))
                    Box(Modifier.fillMaxWidth().height(5.dp).clip(shapes.small)
                        .background(lerp(preview.surface, preview.primary, .18f))) {
                        Box(Modifier.fillMaxWidth(.65f).height(5.dp).clip(shapes.small)
                            .background(preview.primary))
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(style.label()), Modifier.weight(1f),
                    style = MaterialTheme.typography.labelLarge)
                if (isSelected) {
                    Box(Modifier.width(12.dp).height(12.dp).clip(RoundedCornerShape(50))
                        .background(active.primary))
                }
            }
        }
    }
}

private fun ThemeStyle.label(): Int = when (this) {
    ThemeStyle.Dynamic -> R.string.style_dynamic
    ThemeStyle.Focus -> R.string.style_focus
    ThemeStyle.Ink -> R.string.style_ink
    ThemeStyle.Aurora -> R.string.style_aurora
    ThemeStyle.Paper -> R.string.style_paper
    ThemeStyle.Terminal -> R.string.style_terminal
    ThemeStyle.Graphite -> R.string.style_graphite
}
