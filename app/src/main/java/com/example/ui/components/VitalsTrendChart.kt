package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Mood
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.HealthMetric
import com.example.ui.theme.MedZPalette
import com.example.ui.theme.MedZRadii
import com.example.ui.theme.MedZTheme
import com.example.util.ClinicalEvaluator
import com.example.util.SymptomJournalParser
import com.example.util.SymptomLogEntry
import com.example.util.SymptomSeverity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

enum class TrendMetricType(val label: String, val unit: String) {
    HEART_RATE("Heart Rate", "bpm"),
    HRV("HRV", "ms"),
    BLOOD_PRESSURE("Blood Pressure", "mmHg"),
    GLUCOSE("Glucose", "mg/dL"),
    SLEEP("Sleep", "hrs"),
    STEPS("Steps", "steps"),
    STRESS("Stress", "idx")
}

data class DailyTrendPoint(
    val dateKey: String,
    val shortLabel: String,
    val value: Float?,
    val vitalSummary: String?,
    val symptoms: List<SymptomLogEntry>
)

object VitalsTrendSeriesBuilder {

    fun buildDailySeries(
        metrics: List<HealthMetric>,
        symptomLogs: List<SymptomLogEntry>,
        rangeDays: Int,
        metricType: TrendMetricType,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): List<DailyTrendPoint> {
        val days = rangeDays.coerceIn(7, 30)
        val keyFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { this.timeZone = timeZone }
        val shortFmt = SimpleDateFormat(if (days <= 7) "EEE" else "d", Locale.getDefault()).apply { this.timeZone = timeZone }

        val cal = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_YEAR, -(days - 1))
        }
        val dateKeys = mutableListOf<Pair<String, String>>()
        repeat(days) {
            val d = cal.time
            dateKeys.add(keyFmt.format(d) to shortFmt.format(d))
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }

        val metricsByDay = metrics.groupBy { m ->
            val ts = m.effectiveRecordedAtMs
            if (ts > 0L) keyFmt.format(Date(ts)) else m.date
        }
        val symptomsByDay = SymptomJournalParser.groupByDateKey(
            entries = symptomLogs,
            days = days,
            nowMillis = nowMillis,
            timeZone = timeZone
        )

        return dateKeys.map { (key, shortLbl) ->
            val dayMetrics = metricsByDay[key].orEmpty()
            val value: Float? = when (metricType) {
                TrendMetricType.HEART_RATE -> {
                    val hrs = dayMetrics.mapNotNull { it.heartRate }
                    if (hrs.isNotEmpty()) hrs.average().toFloat() else null
                }
                TrendMetricType.HRV -> {
                    ClinicalEvaluator.computeHrvSdnnMs(dayMetrics)?.toFloat()
                }
                TrendMetricType.BLOOD_PRESSURE -> {
                    val sys = dayMetrics.mapNotNull { it.bloodPressureSys }
                    if (sys.isNotEmpty()) sys.average().toFloat() else null
                }
                TrendMetricType.GLUCOSE -> {
                    val gl = dayMetrics.mapNotNull { it.bloodSugar }
                    if (gl.isNotEmpty()) gl.average().toFloat() else null
                }
                TrendMetricType.SLEEP -> {
                    val slp = dayMetrics.mapNotNull { it.sleepHours }
                    if (slp.isNotEmpty()) slp.max().toFloat() else null
                }
                TrendMetricType.STEPS -> {
                    val stp = dayMetrics.mapNotNull { it.steps }
                    if (stp.isNotEmpty()) stp.max().toFloat() else null
                }
                TrendMetricType.STRESS -> {
                    val hrs = dayMetrics.mapNotNull { it.heartRate }
                    if (hrs.isNotEmpty()) {
                        val avgHr = hrs.average().toFloat()
                        val hrv = ClinicalEvaluator.computeHrvSdnnMs(dayMetrics)
                        ((avgHr - 50f) * 1.35f - ((hrv ?: 45) - 45) * 0.35f).coerceIn(10f, 95f)
                    } else null
                }
            }

            val summaryParts = mutableListOf<String>()
            dayMetrics.mapNotNull { it.heartRate }.takeIf { it.isNotEmpty() }?.let {
                summaryParts.add("HR ${it.average().roundToInt()} bpm")
            }
            dayMetrics.firstOrNull { it.bloodPressureSys != null && it.bloodPressureDia != null }?.let {
                summaryParts.add("BP ${it.bloodPressureSys}/${it.bloodPressureDia}")
            }
            dayMetrics.mapNotNull { it.bloodSugar }.takeIf { it.isNotEmpty() }?.let {
                summaryParts.add("Glucose ${it.average().roundToInt()} mg/dL")
            }
            dayMetrics.mapNotNull { it.sleepHours }.maxOrNull()?.let {
                summaryParts.add("Sleep ${String.format(Locale.US, "%.1f", it)}h")
            }
            dayMetrics.mapNotNull { it.steps }.maxOrNull()?.let {
                summaryParts.add("$it steps")
            }

            DailyTrendPoint(
                dateKey = key,
                shortLabel = shortLbl,
                value = value,
                vitalSummary = summaryParts.takeIf { it.isNotEmpty() }?.joinToString(" • "),
                symptoms = symptomsByDay[key].orEmpty()
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VitalsTrendChartCard(
    metrics: List<HealthMetric>,
    symptomLogs: List<SymptomLogEntry>,
    rangeDays: Int,
    onLogSymptomClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MedZTheme.colors
    var selectedMetric by remember { mutableStateOf(TrendMetricType.HEART_RATE) }

    val series = remember(metrics, symptomLogs, rangeDays, selectedMetric) {
        VitalsTrendSeriesBuilder.buildDailySeries(
            metrics = metrics,
            symptomLogs = symptomLogs,
            rangeDays = rangeDays,
            metricType = selectedMetric
        )
    }

    var selectedPointKey by remember(rangeDays, selectedMetric) { mutableStateOf<String?>(null) }
    val selectedPoint = remember(series, selectedPointKey) {
        series.firstOrNull { it.dateKey == selectedPointKey && it.symptoms.isNotEmpty() }
    }

    val validValues = remember(series) { series.mapNotNull { it.value } }
    val hasAnyVitalsInSeries = validValues.isNotEmpty()
    val hasAnySymptomsInSeries = remember(series) { series.any { it.symptoms.isNotEmpty() } }

    val chipListState = rememberLazyListState()
    val snapFling = rememberSnapFlingBehavior(lazyListState = chipListState)

    MedZCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("vitals_trend_chart_card"),
        containerColor = colors.cardSurface,
        cornerRadius = 20.dp
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${rangeDays}-Day Trend & Symptoms",
                        style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = colors.inkPrimary
                    )
                    Text(
                        text = if (hasAnySymptomsInSeries) {
                            "Tap symptom dots to correlate with ${selectedMetric.label.lowercase()}"
                        } else {
                            "Log symptoms to overlay mood & symptom markers"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.inkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (hasAnySymptomsInSeries) {
                    SourceBadge(
                        label = "${series.sumOf { it.symptoms.size }} logs",
                        containerColor = colors.accent.copy(alpha = 0.14f),
                        contentColor = colors.accent
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Horizontal Snap-Scrolling Metric Selector Pills
            LazyRow(
                state = chipListState,
                flingBehavior = snapFling,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(TrendMetricType.entries, key = { it.name }) { type ->
                    PillChip(
                        label = type.label,
                        selected = selectedMetric == type,
                        onClick = { selectedMetric = type },
                        modifier = Modifier.testTag("trend_metric_chip_${type.name.lowercase()}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Min / Max Reference Pills (fixed height row for zero-CLS)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(26.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (validValues.isNotEmpty()) {
                    val minFormatted = formatTrendValue(validValues.min(), selectedMetric)
                    val maxFormatted = formatTrendValue(validValues.max(), selectedMetric)
                    ReferenceBoundPill(
                        prefix = "MIN",
                        valueText = "$minFormatted ${selectedMetric.unit}",
                        colors = colors
                    )
                    ReferenceBoundPill(
                        prefix = "MAX",
                        valueText = "$maxFormatted ${selectedMetric.unit}",
                        colors = colors
                    )
                } else {
                    Text(
                        text = "No ${selectedMetric.label.lowercase()} logs in range",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.inkMuted
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Strictly Fixed-Height Chart Container (zero vertical jump switching 7D / 30D)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
            ) {
                if (!hasAnyVitalsInSeries && !hasAnySymptomsInSeries) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.iconButtonBg.copy(alpha = 0.55f))
                            .padding(18.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "No ${selectedMetric.label.lowercase()} or symptom logs in the last $rangeDays days",
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.SemiBold,
                                color = colors.inkPrimary
                            )
                            Text(
                                text = "Log your vitals or add a quick symptom check-in to visualize trends and correlations.",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.inkSecondary
                            )
                        }
                    }
                } else {
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val chartWidthDp = maxWidth
                        val chartHeightDp = 144.dp
                        val pointCount = series.size.coerceAtLeast(2)

                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(chartHeightDp)
                        ) {
                            val w = size.width
                            val h = size.height
                            if (w <= 0f || h <= 0f) return@Canvas

                            val padX = 14.dp.toPx()
                            val usableW = (w - padX * 2f).coerceAtLeast(1f)
                            val stepX = usableW / (pointCount - 1).coerceAtLeast(1)
                            val baselineY = h - 10.dp.toPx()
                            val topPad = 14.dp.toPx()
                            val dashGrid = PathEffect.dashPathEffect(floatArrayOf(5f, 6f), 0f)

                            // Faint dashed horizontal gridlines
                            for (g in 0..2) {
                                val gy = topPad + g * ((baselineY - topPad) / 2f)
                                drawLine(
                                    color = colors.divider.copy(alpha = 0.55f),
                                    start = Offset(padX, gy),
                                    end = Offset(w - padX, gy),
                                    strokeWidth = 1.dp.toPx(),
                                    pathEffect = dashGrid
                                )
                            }

                            // Dashed symptom timeline axis at bottom
                            drawLine(
                                color = colors.divider.copy(alpha = 0.9f),
                                start = Offset(padX, baselineY),
                                end = Offset(w - padX, baselineY),
                                strokeWidth = 1.2.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                            )

                            if (validValues.isNotEmpty()) {
                                val minV = validValues.min()
                                val maxV = validValues.max()
                                val rangeV = (maxV - minV).coerceAtLeast(1f)
                                val plotH = (baselineY - 18.dp.toPx() - topPad).coerceAtLeast(12f)

                                val coords = series.mapIndexedNotNull { idx, pt ->
                                    val v = pt.value ?: return@mapIndexedNotNull null
                                    val x = padX + idx * stepX
                                    val y = topPad + plotH - ((v - minV) / rangeV) * plotH
                                    Offset(x, y)
                                }

                                if (coords.size >= 2) {
                                    // Smooth cubic Bezier curve
                                    val smoothPath = Path().apply {
                                        moveTo(coords.first().x, coords.first().y)
                                        for (i in 1 until coords.size) {
                                            val prev = coords[i - 1]
                                            val curr = coords[i]
                                            val midX = (prev.x + curr.x) / 2f
                                            cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
                                        }
                                    }
                                    val fillPath = Path().apply {
                                        addPath(smoothPath)
                                        lineTo(coords.last().x, baselineY - 6.dp.toPx())
                                        lineTo(coords.first().x, baselineY - 6.dp.toPx())
                                        close()
                                    }
                                    drawPath(
                                        path = fillPath,
                                        brush = Brush.verticalGradient(
                                            colors = listOf(
                                                colors.accent.copy(alpha = 0.28f),
                                                colors.accent.copy(alpha = 0.01f)
                                            )
                                        )
                                    )
                                    drawPath(
                                        path = smoothPath,
                                        color = colors.accent,
                                        style = Stroke(
                                            width = 2.6.dp.toPx(),
                                            cap = StrokeCap.Round,
                                            join = StrokeJoin.Round
                                        )
                                    )
                                }

                                coords.forEach { pt ->
                                    drawCircle(
                                        color = colors.cardSurface,
                                        radius = 4.5.dp.toPx(),
                                        center = pt
                                    )
                                    drawCircle(
                                        color = colors.accent,
                                        radius = 3.dp.toPx(),
                                        center = pt
                                    )
                                }
                            }

                            // Subtle vertical dashed stems for logged symptom days
                            series.forEachIndexed { idx, pt ->
                                if (pt.symptoms.isNotEmpty()) {
                                    val x = padX + idx * stepX
                                    val markerColor = symptomSeverityColor(
                                        pt.symptoms.maxBy { it.severity.ordinal }.severity,
                                        colors
                                    )
                                    drawLine(
                                        color = markerColor.copy(alpha = 0.45f),
                                        start = Offset(x, topPad),
                                        end = Offset(x, baselineY),
                                        strokeWidth = 1.dp.toPx(),
                                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f), 0f)
                                    )
                                }
                            }
                        }

                        // Clamped Clickable & Hoverable Symptom Indicator Dots (never clipped off card edges)
                        val usableDp = (chartWidthDp - 28.dp).coerceAtLeast(1.dp)
                        val stepDp = usableDp / (pointCount - 1).coerceAtLeast(1)
                        val maxOffsetX = (chartWidthDp - 48.dp).coerceAtLeast(0.dp)

                        series.forEachIndexed { idx, pt ->
                            if (pt.symptoms.isNotEmpty()) {
                                val markerSeverity = pt.symptoms.maxBy { it.severity.ordinal }.severity
                                val dotColor = symptomSeverityColor(markerSeverity, colors)
                                val isFocused = selectedPointKey == pt.dateKey
                                val xCenterDp = 14.dp + stepDp * idx
                                val clampedOffsetX = (xCenterDp - 24.dp).coerceIn(0.dp, maxOffsetX)

                                Box(
                                    modifier = Modifier
                                        .offset(x = clampedOffsetX, y = 110.dp)
                                        .minimumInteractiveComponentSize()
                                        .size(48.dp)
                                        .pointerInput(pt.dateKey) {
                                            awaitPointerEventScope {
                                                while (true) {
                                                    val event = awaitPointerEvent()
                                                    if (event.type == PointerEventType.Enter || event.type == PointerEventType.Move) {
                                                        selectedPointKey = pt.dateKey
                                                    }
                                                }
                                            }
                                        }
                                        .clickable {
                                            selectedPointKey = if (isFocused) null else pt.dateKey
                                        }
                                        .semantics {
                                            contentDescription = "Symptom marker for ${pt.dateKey}: ${pt.symptoms.first().displayHeadline()}"
                                        }
                                        .testTag("symptom_chart_marker_${pt.dateKey}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(if (isFocused) 16.dp else 12.dp)
                                            .clip(CircleShape)
                                            .background(dotColor)
                                            .border(
                                                width = 2.dp,
                                                color = if (isFocused) colors.inkPrimary else Color.White,
                                                shape = CircleShape
                                            )
                                    )
                                }
                            }
                        }

                        // Timeline X-Axis Labels with tabular numerals
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.BottomCenter)
                                .padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            val labelIndices = if (rangeDays <= 7) {
                                series.indices.toList()
                            } else {
                                listOf(0, 7, 14, 21, series.lastIndex).filter { it in series.indices }.distinct()
                            }
                            labelIndices.forEach { idx ->
                                val pt = series[idx]
                                Text(
                                    text = pt.shortLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = if (pt.symptoms.isNotEmpty()) FontWeight.Bold else FontWeight.Normal,
                                    color = if (pt.symptoms.isNotEmpty()) colors.accent else colors.inkMuted
                                )
                            }
                        }
                    }
                }
            }

            // Bounded Tooltip Popover inside card width
            AnimatedVisibility(visible = selectedPoint != null) {
                selectedPoint?.let { pt ->
                    Spacer(modifier = Modifier.height(10.dp))
                    val displayDate = remember(pt.dateKey) { formatDateKeyLabel(pt.dateKey) }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.iconButtonBg.copy(alpha = 0.9f))
                            .border(0.75.dp, colors.divider.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                            .padding(12.dp)
                            .testTag("symptom_chart_popover")
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Outlined.Mood,
                                        contentDescription = null,
                                        tint = colors.accent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = displayDate,
                                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                        fontWeight = FontWeight.Bold,
                                        color = colors.inkPrimary
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(CircleShape)
                                        .clickable { selectedPointKey = null }
                                        .padding(4.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Close symptom details",
                                        tint = colors.inkMuted,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }

                            if (!pt.vitalSummary.isNullOrBlank()) {
                                Text(
                                    text = pt.vitalSummary,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.accent
                                )
                            }

                            pt.symptoms.forEach { entry ->
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = entry.displayHeadline(),
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.inkPrimary
                                    )
                                    SourceBadge(
                                        label = entry.severity.label,
                                        containerColor = symptomSeverityColor(entry.severity, colors).copy(alpha = 0.18f),
                                        contentColor = symptomSeverityColor(entry.severity, colors)
                                    )
                                    SourceBadge(
                                        label = "Mood: ${entry.mood.label}",
                                        containerColor = colors.cardSurface,
                                        contentColor = colors.inkSecondary
                                    )
                                }
                                if (entry.note.isNotBlank()) {
                                    Text(
                                        text = entry.note,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.inkSecondary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (!hasAnySymptomsInSeries && hasAnyVitalsInSeries) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(MedZRadii.chip))
                        .background(colors.iconButtonBg)
                        .clickable(onClick = onLogSymptomClick)
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Mood,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "+ Log Symptom / Mood to overlay chart",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.accent
                    )
                }
            }
        }
    }
}

@Composable
private fun ReferenceBoundPill(
    prefix: String,
    valueText: String,
    colors: MedZPalette
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(MedZRadii.chip))
            .background(colors.iconButtonBg)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = prefix,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = colors.inkMuted
        )
        Text(
            text = valueText,
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
            color = colors.inkPrimary
        )
    }
}

private fun formatTrendValue(value: Float, metricType: TrendMetricType): String {
    return if (metricType == TrendMetricType.SLEEP) {
        String.format(Locale.US, "%.1f", value)
    } else {
        value.roundToInt().toString()
    }
}

fun symptomSeverityColor(severity: SymptomSeverity, colors: MedZPalette): Color {
    return when (severity) {
        SymptomSeverity.MILD -> colors.statusGood
        SymptomSeverity.MODERATE -> colors.statusCaution
        SymptomSeverity.SEVERE -> colors.danger
    }
}

private fun formatDateKeyLabel(dateKey: String): String {
    return runCatching {
        val inFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val outFmt = SimpleDateFormat("EEE, MMM d", Locale.getDefault())
        outFmt.format(inFmt.parse(dateKey) ?: return dateKey)
    }.getOrDefault(dateKey)
}
