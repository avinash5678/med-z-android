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
import androidx.compose.material.icons.outlined.Info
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.MedZTheme
import com.example.ui.theme.PastelButter
import com.example.ui.theme.PastelSky
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun HrvRangeChart(ranges: Map<Int, IntRange>) {
    if (ranges.isEmpty()) return
    val colors = MedZTheme.colors
    val labels = listOf("12am", "4am", "8am", "12pm", "4pm", "8pm")
    val description = ranges.toSortedMap().entries.joinToString { (hour, range) -> "$hour h, $range ms" }
    Column(Modifier.fillMaxWidth()) {
        Canvas(Modifier.fillMaxWidth().height(140.dp).semantics { contentDescription = description }) {
            val step = size.width / 24
            val radius = minOf(5.dp.toPx(), step * 0.41f)
            val low = ranges.values.minOf { it.first }
            val high = ranges.values.maxOf { it.last }
            fun y(ms: Int) = if (low == high) center.y else
                radius + (high - ms) * (size.height - 2 * radius) / (high - low)
            labels.indices.forEach { i ->
                val x = (4 * i + 0.5f) * step
                drawLine(colors.divider, Offset(x, 0f), Offset(x, size.height), 1.dp.toPx())
            }
            ranges.forEach { (hour, range) ->
                val x = (hour + 0.5f) * step
                val top = Offset(x, y(range.last))
                if (range.first == range.last) drawCircle(colors.signal, radius, top)
                else drawLine(colors.signal, top, Offset(x, y(range.first)), radius * 2, StrokeCap.Round)
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth()) {
            labels.forEach { label ->
                Text(label, Modifier.weight(1f), color = colors.inkMuted, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
fun ResultsCard(summary: String, stress: String) {
    val colors = MedZTheme.colors
    MedZCard(Modifier.fillMaxWidth(), containerColor = colors.cardNeutral) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Canvas(Modifier.size(78.dp)) {
                drawCircle(PastelSky, size.width * 0.22f)
                for (radius in listOf(0.38f, 0.49f)) {
                    drawCircle(Color(0xFFCDB8E9), size.width * radius, style = Stroke(1.dp.toPx()))
                }
                drawCircle(PastelButter, 6.dp.toPx(), center + Offset(-size.width * 0.27f, size.width * 0.27f))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Results", style = MaterialTheme.typography.titleLarge)
                    Icon(Icons.Outlined.Info, null, Modifier.size(20.dp))
                }
                Text(summary, style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("• Stress $stress", Modifier.weight(1f, fill = false).background(PastelButter, CircleShape)
                        .padding(horizontal = 8.dp, vertical = 4.dp), style = MaterialTheme.typography.labelSmall)
                    Text("• Recovery —", Modifier.background(PastelSky, CircleShape)
                        .padding(horizontal = 8.dp, vertical = 4.dp), style = MaterialTheme.typography.labelSmall)
                }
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
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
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
    val trackColor = Color.White.copy(alpha = 0.85f)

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
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Normal,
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
