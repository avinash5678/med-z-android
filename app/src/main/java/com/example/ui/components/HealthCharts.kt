package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.MedZTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Crisp P-QRS-T ECG waveform rendered on Jetpack Compose Canvas.
 * Supports static mini sparkline mode (Home / Diagnostics cards) and live scrolling phase (ECG Recording).
 */
@Composable
fun EcgWaveformCanvas(
    modifier: Modifier = Modifier,
    lineColor: Color = MedZTheme.colors.accent,
    baselineColor: Color = MedZTheme.colors.inkPrimary.copy(alpha = 0.14f),
    phase: Float = 0f,
    cycles: Float = 2.6f,
    strokeWidth: Dp = 2.dp,
    showCursorDot: Boolean = false,
    showBaseline: Boolean = false,
    isFlatLine: Boolean = false
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        val midY = h * 0.58f
        val amp = h * 0.42f

        if (showBaseline) {
            drawLine(
                color = baselineColor,
                start = Offset(0f, midY + amp * 0.45f),
                end = Offset(w, midY + amp * 0.45f),
                strokeWidth = 1.dp.toPx()
            )
            // Vertical dashed marker line like Reference 1 Diagnostics card
            drawLine(
                color = baselineColor.copy(alpha = 0.45f),
                start = Offset(w * 0.62f, h * 0.08f),
                end = Offset(w * 0.62f, h),
                strokeWidth = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
            )
        }

        if (isFlatLine) {
            drawLine(
                color = lineColor.copy(alpha = 0.35f),
                start = Offset(0f, midY),
                end = Offset(w, midY),
                strokeWidth = strokeWidth.toPx(),
                cap = StrokeCap.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
            )
            return@Canvas
        }

        val samples = 140
        val path = Path()
        var lastX = 0f
        var lastY = midY

        for (i in 0..samples) {
            val frac = i.toFloat() / samples
            val x = frac * w
            val t = ((frac * cycles + phase) % 1f + 1f) % 1f
            val yNorm = ecgSample(t)
            val y = (midY - yNorm * amp).coerceIn(2f, h - 2f)
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            if (i == (samples * 0.78f).toInt()) {
                lastX = x
                lastY = y
            }
        }

        drawPath(
            path = path,
            color = lineColor,
            style = Stroke(
                width = strokeWidth.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )

        if (showCursorDot) {
            drawCircle(
                color = lineColor.copy(alpha = 0.25f),
                radius = 9.dp.toPx(),
                center = Offset(lastX, lastY)
            )
            drawCircle(
                color = lineColor,
                radius = 4.dp.toPx(),
                center = Offset(lastX, lastY)
            )
        }
    }
}

private fun ecgSample(t: Float): Float {
    return when {
        // P wave
        t in 0.14f..0.24f -> {
            val u = (t - 0.14f) / 0.10f
            0.16f * sin(u * PI).toFloat()
        }
        // Q dip
        t in 0.30f..0.34f -> {
            val u = (t - 0.30f) / 0.04f
            -0.20f * sin(u * PI).toFloat()
        }
        // R spike
        t in 0.34f..0.41f -> {
            val u = (t - 0.34f) / 0.07f
            1.0f * sin(u * PI).toFloat()
        }
        // S dip
        t in 0.41f..0.46f -> {
            val u = (t - 0.41f) / 0.05f
            -0.36f * sin(u * PI).toFloat()
        }
        // T wave
        t in 0.56f..0.72f -> {
            val u = (t - 0.56f) / 0.16f
            0.28f * sin(u * PI).toFloat()
        }
        else -> 0f
    }
}

/**
 * Stacked pill-dot distribution chart modeled after Reference 2 ("Heart Rate Variability", 12am..8pm).
 * Values are normalized in [0f, 1f] for each bucket; null or 0f buckets render subtle placeholder dots.
 */
@Composable
fun DotBarChart(
    bucketValues: List<Float>,
    labels: List<String> = listOf("12am", "4am", "8am", "12pm", "4pm", "8pm"),
    accentColor: Color = MedZTheme.colors.accent,
    modifier: Modifier = Modifier
) {
    val colors = MedZTheme.colors
    val columnCount = bucketValues.size.coerceAtLeast(1)

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(136.dp)
        ) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas

            val stepX = w / columnCount
            val dotRadius = (stepX * 0.28f).coerceIn(3.dp.toPx(), 5.5.dp.toPx())
            val maxDotsPerCol = 9
            val verticalGap = h / (maxDotsPerCol + 1)

            // Faint vertical grid guidelines aligned to label columns
            val gridStep = w / labels.size.coerceAtLeast(1)
            for (g in 0 until labels.size) {
                val gx = gridStep * g + gridStep * 0.5f
                drawLine(
                    color = colors.divider.copy(alpha = 0.55f),
                    start = Offset(gx, 0f),
                    end = Offset(gx, h),
                    strokeWidth = 1.dp.toPx()
                )
            }

            bucketValues.forEachIndexed { colIndex, rawValue ->
                val cx = stepX * colIndex + stepX * 0.5f
                val normalized = rawValue.coerceIn(0f, 1f)
                if (normalized <= 0.01f) {
                    // Subtle resting dot for slots without readings
                    drawCircle(
                        color = colors.divider.copy(alpha = 0.5f),
                        radius = dotRadius * 0.6f,
                        center = Offset(cx, h - verticalGap)
                    )
                } else {
                    val activeDots = (normalized * maxDotsPerCol).toInt().coerceIn(2, maxDotsPerCol)
                    val topOffset = ((maxDotsPerCol - activeDots) * 0.45f).toInt()
                    for (d in 0 until activeDots) {
                        val rowIdx = (topOffset + d).coerceIn(0, maxDotsPerCol - 1)
                        val cy = verticalGap * (rowIdx + 1)
                        val alpha = if (d == 0 || d == activeDots - 1) 0.58f else 0.94f
                        drawCircle(
                            color = accentColor.copy(alpha = alpha),
                            radius = dotRadius,
                            center = Offset(cx, cy)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            labels.forEachIndexed { idx, label ->
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (idx == labels.size - 2) FontWeight.Bold else FontWeight.Medium,
                    color = if (idx == labels.size - 2) colors.inkPrimary else colors.inkMuted
                )
            }
        }
    }
}

/**
 * Horizontal segmented metric strip like Reference 1's mint green R-R interval card.
 */
@Composable
fun SegmentedMetricStrip(
    segments: List<Pair<String, Boolean>>,
    activeColor: Color = MedZTheme.colors.inkPrimary,
    inactiveColor: Color = Color.White.copy(alpha = 0.72f),
    modifier: Modifier = Modifier
) {
    val colors = MedZTheme.colors
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            segments.forEach { (_, isHighlighted) ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(if (isHighlighted) activeColor else inactiveColor)
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            segments.forEach { (label, _) ->
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.inkSecondary
                )
            }
        }
    }
}

/**
 * Smooth sparkline curve for trends on Health & Records cards.
 */
@Composable
fun SparklineCanvas(
    values: List<Float>,
    lineColor: Color = MedZTheme.colors.accent,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        if (values.size < 2 || size.width <= 0f || size.height <= 0f) return@Canvas
        val minV = values.minOrNull() ?: 0f
        val maxV = values.maxOrNull() ?: 1f
        val range = (maxV - minV).coerceAtLeast(1f)
        val stepX = size.width / (values.size - 1)

        val path = Path()
        values.forEachIndexed { idx, v ->
            val x = idx * stepX
            val y = size.height - ((v - minV) / range) * (size.height * 0.78f) - size.height * 0.11f
            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }

        drawPath(
            path = path,
            color = lineColor,
            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

/**
 * Circular orange countdown progress ring with Pause/Resume button modeled after Reference 2's ECG Recording screen.
 */
@Composable
fun CircularProgressRing(
    progress: Float,
    timeLabel: String,
    isRunning: Boolean,
    onTogglePause: () -> Unit,
    accentColor: Color = MedZTheme.colors.accent,
    ringSize: Dp = 152.dp,
    modifier: Modifier = Modifier
) {
    val colors = MedZTheme.colors
    val trackColor = if (colors.isDark) Color.White.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.85f)

    Box(
        modifier = modifier
            .size(ringSize)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onTogglePause)
            .semantics { contentDescription = if (isRunning) "Pause recording" else "Start recording" },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 6.dp.toPx()
            val inset = strokePx / 2f + 4.dp.toPx()
            val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)

            // Soft dial background
            drawCircle(
                color = trackColor,
                radius = size.minDimension / 2f - strokePx
            )

            // Subtle top tick marks like Reference 2
            val center = Offset(size.width / 2f, size.height / 2f)
            val tickOuter = size.minDimension / 2f - strokePx - 4.dp.toPx()
            val tickInner = tickOuter - 6.dp.toPx()
            for (tick in -2..2) {
                val angleRad = ((-90.0 + tick * 14.0) * PI / 180.0)
                drawLine(
                    color = colors.inkMuted.copy(alpha = 0.45f),
                    start = Offset(
                        center.x + (tickInner * cos(angleRad)).toFloat(),
                        center.y + (tickInner * sin(angleRad)).toFloat()
                    ),
                    end = Offset(
                        center.x + (tickOuter * cos(angleRad)).toFloat(),
                        center.y + (tickOuter * sin(angleRad)).toFloat()
                    ),
                    strokeWidth = 1.5.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Active sweep arc in vibrant orange gradient
            val sweep = (progress.coerceIn(0f, 1f)) * 360f
            drawArc(
                brush = Brush.sweepGradient(
                    colors = listOf(
                        accentColor.copy(alpha = 0.25f),
                        accentColor,
                        accentColor
                    )
                ),
                startAngle = -90f,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = timeLabel,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = colors.inkPrimary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Icon(
                imageVector = if (isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (isRunning) "Pause" else "Start",
                tint = colors.inkPrimary,
                modifier = Modifier.size(28.dp)
            )
        }
    }
}
