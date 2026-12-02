package com.detox.app.presentation.theme

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp

/**
 * Drop-in replacement for Material3 `Card`. In the Liquid Glass style it
 * renders a REAL gaussian-blurred snapshot of the blob background
 * (recorded offscreen through a [GraphicsLayer] with [BlurEffect]) plus a
 * vibrancy tint and a specular top highlight — the same recipe as Apple's
 * Liquid Glass. In every other style it delegates to the regular Card.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    if (!LocalLiquidGlass.current) {
        Card(modifier = modifier) { content() }
        return
    }
    GlassSurface(modifier = modifier, onClick = null, content = content)
}

@Composable
fun GlassCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    if (!LocalLiquidGlass.current) {
        Card(onClick = onClick, modifier = modifier) { content() }
        return
    }
    GlassSurface(modifier = modifier, onClick = onClick, content = content)
}

@Composable
private fun GlassSurface(
    modifier: Modifier,
    onClick: (() -> Unit)?,
    content: @Composable () -> Unit,
) {
    val backdrop = rememberGlassBackdrop()
    val shape = MaterialTheme.shapes.large
    Surface(
        modifier = modifier
            .clip(shape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onClick,
                    )
                } else Modifier
            ),
        shape = shape,
        color = Color.Transparent,
    ) {
        Box(Modifier.fillMaxSize()) {
            backdrop?.let {
                Image(
                    bitmap = it,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            // Vibrancy tint keeps text readable over the blurred colors.
            Box(
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.38f))
            )
            // Specular highlight along the top edge.
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.White.copy(alpha = 0.22f),
                            0.25f to Color.White.copy(alpha = 0.04f),
                            1f to Color.Transparent,
                        )
                    )
            )
            Column(Modifier.fillMaxSize()) { content() }
        }
    }
}

/**
 * Renders the same blob gradient as [GlassBackground] into an offscreen
 * [GraphicsLayer], applies a real [BlurEffect], and returns the result as
 * an [ImageBitmap]. The blur is genuine GPU gaussian blur — not a fake
 * translucent overlay.
 */
@Composable
private fun rememberGlassBackdrop(): ImageBitmap? {
    val srcLayer = rememberGraphicsLayer()
    val blurLayer = rememberGraphicsLayer()
    var result by remember { mutableStateOf<ImageBitmap?>(null) }

    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current

    LaunchedEffect(Unit) {
        val size = IntSize(512, 512)
        srcLayer.record(density, layoutDirection, size) { drawGlassScene() }
        val src = srcLayer.toImageBitmap()

        blurLayer.renderEffect = BlurEffect(
            radiusX = 42f,
            radiusY = 42f,
            edgeTreatment = TileMode.Clamp,
        )
        blurLayer.record(density, layoutDirection, size) { drawImage(src) }
        result = blurLayer.toImageBitmap()
    }
    return result
}

private fun DrawScope.drawGlassScene() {
    val w = size.width
    val h = size.height
    drawRect(
        brush = Brush.verticalGradient(
            listOf(Color(0xFF0B0F1A), Color(0xFF101726)),
        )
    )
    data class Blob(val color: Color, val x: Float, val y: Float, val r: Float)
    val blobs = listOf(
        Blob(Color(0xFF1E3A8A), 0.15f, 0.10f, 0.55f),
        Blob(Color(0xFF4C1D95), 0.85f, 0.25f, 0.50f),
        Blob(Color(0xFF0E7490), 0.50f, 0.85f, 0.60f),
        Blob(Color(0xFF7C2D12), 0.90f, 0.90f, 0.40f),
        Blob(Color(0xFF831843), 0.10f, 0.80f, 0.45f),
    )
    blobs.forEach { blob ->
        val cx = w * blob.x
        val cy = h * blob.y
        val radius = w * blob.r
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(blob.color.copy(alpha = 0.8f), Color.Transparent),
                center = Offset(cx, cy),
                radius = radius,
            ),
            radius = radius,
            center = Offset(cx, cy),
        )
    }
}
