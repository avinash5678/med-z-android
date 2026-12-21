package com.example.ui.components

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize

class GlassBackdrop internal constructor(internal val layer: GraphicsLayer) {
    internal var origin by mutableStateOf(Offset.Zero)
}

@Composable
internal fun rememberGlassBackdrop(enabled: Boolean): GlassBackdrop? {
    if (!enabled || Build.VERSION.SDK_INT < 31 || !LocalView.current.isHardwareAccelerated) return null
    val layer = rememberGraphicsLayer()
    return remember(layer) { GlassBackdrop(layer) }
}

internal fun Modifier.recordBackdrop(source: GlassBackdrop?): Modifier =
    if (source == null) this else onGloballyPositioned { source.origin = it.positionInRoot() }
        .drawWithContent {
            // Screenshots and print previews can use a software canvas even on a hardware window.
            if (!drawContext.canvas.nativeCanvas.isHardwareAccelerated) {
                drawContent()
                return@drawWithContent
            }
            source.layer.record { this@drawWithContent.drawContent() }
            drawLayer(source.layer)
        }

// Only the overlay-sized layer is filtered. Text and icons are painted separately above it.
@Composable
internal fun FrostedBackdrop(source: GlassBackdrop, modifier: Modifier, radius: Dp, saturation: Float) {
    if (Build.VERSION.SDK_INT < 31) return
    var position by remember { mutableStateOf(Offset.Zero) }
    // A quarter-size blur buffer filters 1/16 of the pixels. Keep the rim and text full resolution.
    val sample = rememberGraphicsLayer()
    val px = with(LocalDensity.current) { radius.toPx() / 4f }
    val effect = remember(px, saturation) {
        val filter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(saturation) })
        RenderEffect.createColorFilterEffect(filter,
            RenderEffect.createBlurEffect(px, px, Shader.TileMode.CLAMP)).asComposeRenderEffect()
    }
    Box(modifier.onGloballyPositioned { position = it.positionInRoot() }
        .clip(CircleShape)
        .drawBehind {
            if (!drawContext.canvas.nativeCanvas.isHardwareAccelerated) return@drawBehind
            val offset = source.origin - position
            val buffer = IntSize((size.width / 4).toInt().coerceAtLeast(1), (size.height / 4).toInt().coerceAtLeast(1))
            val sx = size.width / buffer.width
            val sy = size.height / buffer.height
            sample.renderEffect = effect
            sample.record(size = buffer) {
                scale(1f / sx, 1f / sy, Offset.Zero) {
                    translate(offset.x, offset.y) { drawLayer(source.layer) }
                }
            }
            scale(sx, sy, Offset.Zero) { drawLayer(sample) }
        })
}
