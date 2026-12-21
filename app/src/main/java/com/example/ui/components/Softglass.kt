package com.example.ui.components

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.ui.theme.MedZTheme
import com.example.ui.theme.MedZVisualTheme

enum class Glass {
    Primary, Sky, Butter, Clear, Alert, Thumb, Track, Dock, Bare
}

internal data class GlassStyle(
    val top: Color, val bottom: Color, val ink: Color,
    val edge: Color, val rim: Float, val shadow: Color
)

private val charcoal = Color(0xFF141414)
private val pearl = Color.White.copy(alpha = .85f)
private val shade = Color(0xFF0F172A).copy(alpha = .06f)
private val orange = Color(0xFFFF6B1A)
private val warm = GlassStyle(Color(0xFFFF8A4C).copy(alpha = .22f), orange.copy(alpha = .14f),
    Color(0xFF9A3412), orange.copy(alpha = .28f), .85f, orange.copy(alpha = .12f))
private val crimson = GlassStyle(Color(0xFFEF4444).copy(alpha = .18f), Color(0xFFDC2626).copy(alpha = .12f),
    Color(0xFF991B1B), Color(0xFFEF4444).copy(alpha = .30f), .75f, Color(0xFFDC2626).copy(alpha = .12f))
private val clear = GlassStyle(Color.White.copy(alpha = .82f), Color.White.copy(alpha = .56f),
    charcoal, pearl, .95f, shade)
private val thumb = clear.copy(top = Color.White, bottom = Color.White.copy(alpha = .92f))
private val dock = clear.copy(top = Color.White.copy(alpha = .78f), bottom = Color.White.copy(alpha = .78f))
private val track = Color.Black.copy(alpha = .04f)
private val rail = GlassStyle(track, track, charcoal, Color.Transparent, 0f, Color.Transparent)

private fun pastel(color: Color, ink: Color, opacity: Float = .24f) =
    GlassStyle(color.copy(alpha = opacity), color.copy(alpha = .14f), ink,
        color.copy(alpha = .4f), .9f, color.copy(alpha = .12f))

private val sage = pastel(Color(0xFF8FC466), Color(0xFF1C2A14))
private val sky = pastel(Color(0xFF74BAD6), Color(0xFF102630))
private val butter = pastel(Color(0xFFF5C84C), Color(0xFF2D2407), .28f)

internal fun Glass.style(theme: MedZVisualTheme) = when (this) {
    Glass.Alert -> crimson
    Glass.Clear, Glass.Bare -> clear
    Glass.Track -> rail
    Glass.Thumb -> thumb
    Glass.Dock -> dock
    else -> when {
        theme == MedZVisualTheme.MINIMAL_ORANGE -> warm
        this == Glass.Sky -> sky
        this == Glass.Butter -> butter
        else -> sage
    }
}

val Glass.ink: Color
    @Composable get() = style(MedZTheme.colors.visualTheme).ink

fun Modifier.glass(
    variant: Glass,
    shape: Shape = CircleShape,
    source: MutableInteractionSource? = null,
    enabled: Boolean = true
): Modifier = composed {
    val style = variant.style(MedZTheme.colors.visualTheme)
    val pressed = source?.collectIsPressedAsState()?.value == true
    val focused = source?.collectIsFocusedAsState()?.value == true
    val hover = source?.collectIsHoveredAsState()?.value == true
    val depth = if (source == null) null else animateFloatAsState(if (pressed && enabled) 1f else 0f,
        tween(140, easing = CubicBezierEasing(.22f, 1f, .36f, 1f)), label = "glassPress")
    val elevation = when (variant) {
        Glass.Track, Glass.Bare -> 0.dp
        Glass.Thumb -> 3.dp
        Glass.Clear -> 4.dp
        Glass.Dock -> 12.dp
        else -> 6.dp
    }
    val base = graphicsLayer {
        this.shape = shape
        clip = true
        shadowElevation = elevation.toPx()
        ambientShadowColor = style.shadow
        spotShadowColor = style.shadow
        scaleX = 1f - .035f * (depth?.value ?: 0f)
        scaleY = scaleX
        alpha = if (enabled) 1f else .48f
    }
    val surface = if (variant == Glass.Bare) base else base
        .drawWithCache {
            val fill = Brush.verticalGradient(listOf(style.top, style.bottom))
            val edge = (2.dp.toPx() / size.height.coerceAtLeast(1f)).coerceAtMost(.45f)
            val light = Brush.verticalGradient(0f to Color.White.copy(alpha = style.rim),
                edge to Color.Transparent, 1f-edge to Color.Transparent, 1f to style.shadow)
            onDrawBehind {
                drawRect(fill)
                drawRect(light)
                if (enabled && (focused || hover)) drawRect(Color.White.copy(alpha = .17f))
                if (pressed) drawRect(style.ink.copy(alpha = .06f))
            }
        }
        .border(1.dp, style.edge, shape)
    when {
        focused -> surface.border(2.dp, style.ink, shape)
        variant == Glass.Clear -> surface.border(.5.dp, Color.Black.copy(alpha = .05f), shape)
        else -> surface
    }
}

fun Modifier.glassClick(
    variant: Glass = Glass.Clear,
    enabled: Boolean = true,
    role: Role = Role.Button,
    onClick: () -> Unit
): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    glass(variant, source = source, enabled = enabled)
        .clickable(source, ripple(), enabled = enabled, role = role, onClick = onClick)
}

@Composable
fun GlassButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    variant: Glass = Glass.Primary,
    contentPadding: PaddingValues = if (variant == Glass.Clear) PaddingValues(horizontal = 12.dp, vertical = 8.dp) else ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val ink = variant.ink
    Button(
        onClick = onClick,
        modifier = modifier.minimumInteractiveComponentSize().glass(variant, source = source, enabled = enabled),
        enabled = enabled,
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent, contentColor = ink,
            disabledContainerColor = Color.Transparent, disabledContentColor = ink),
        elevation = null,
        contentPadding = contentPadding,
        interactionSource = source,
        content = content
    )
}

@Composable
fun GlassIconButton(onClick: () -> Unit, modifier: Modifier, content: @Composable () -> Unit) {
    val source = remember { MutableInteractionSource() }
    androidx.compose.material3.IconButton(
        onClick = onClick,
        modifier = modifier.glass(Glass.Clear, source = source),
        interactionSource = source,
        content = content
    )
}
