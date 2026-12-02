package com.detox.app.presentation.theme

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * Animated colorful blobs drawn behind the whole UI. Liquid Glass surfaces
 * are translucent, so this is what makes the "glass" effect visible —
 * the same trick real frosted glass uses: something bright behind,
 * frosted panel in front.
 */
@Composable
fun GlassBackground(dark: Boolean, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "glass")
    val t = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(14_000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "glassT",
    ).value

    val blobs = if (dark) {
        listOf(
            Triple(Color(0xFF1E3A8A), Offset(0.15f, 0.1f), 0.55f),
            Triple(Color(0xFF4C1D95), Offset(0.85f, 0.25f), 0.5f),
            Triple(Color(0xFF0E7490), Offset(0.5f, 0.85f), 0.6f),
            Triple(Color(0xFF7C2D12), Offset(0.9f, 0.9f), 0.4f),
        )
    } else {
        listOf(
            Triple(Color(0xFF93C5FD), Offset(0.15f, 0.1f), 0.6f),
            Triple(Color(0xFFC4B5FD), Offset(0.85f, 0.25f), 0.55f),
            Triple(Color(0xFF67E8F9), Offset(0.5f, 0.85f), 0.65f),
            Triple(Color(0xFFFDA4AF), Offset(0.9f, 0.9f), 0.45f),
        )
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        drawRect(brush = Brush.verticalGradient(listOf(Color(0xFF0B0F1A), Color(0xFF101726))))
        if (!dark) drawRect(brush = Brush.verticalGradient(listOf(Color(0xFFEFF4FF), Color(0xFFF5F3FF))))
        blobs.forEachIndexed { i, (color, base, radiusFrac) ->
            val drift = (t - 0.5f) * (if (i % 2 == 0) 1f else -1f) * 0.08f
            val cx = size.width * (base.x + drift)
            val cy = size.height * (base.y - drift)
            val radius = size.maxDimension * radiusFrac
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(color.copy(alpha = if (dark) 0.35f else 0.45f), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = radius,
                ),
                radius = radius,
                center = Offset(cx, cy),
            )
        }
    }
}
