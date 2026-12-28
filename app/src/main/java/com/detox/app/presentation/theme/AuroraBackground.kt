package com.detox.app.presentation.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/** One stationary gradient behind the translucent panels, not an image per card. */
@Composable
fun AuroraBackground(dark: Boolean, modifier: Modifier = Modifier) {
    val base = if (dark) Color(0xFF10192D) else Color(0xFFE7EFFD)
    val top = if (dark) Color(0xFF30416D) else Color(0xFFC4D7FF)
    val bottom = if (dark) Color(0xFF1E4C51) else Color(0xFFB5E8DE)
    Canvas(modifier.fillMaxSize()) {
        drawRect(base)
        drawRect(Brush.radialGradient(
            listOf(top, Color.Transparent), center = Offset(size.width * .84f, size.height * .12f),
            radius = size.height * .64f,
        ))
        drawRect(Brush.radialGradient(
            listOf(bottom, Color.Transparent), center = Offset(size.width * .18f, size.height * .92f),
            radius = size.height * .64f,
        ))
    }
}
