package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Biotech
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.ui.theme.MedZRadii
import com.example.ui.theme.MedZTheme
import com.example.util.BiomarkerDataPoint
import com.example.util.BiomarkerSeries
import com.example.util.BiomarkerStatus
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private val LabCardCorner = 20.dp

@Composable
fun LabTrendsCard(
    seriesList: List<BiomarkerSeries>,
    onAddLabReportClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MedZTheme.colors
    val haptic = LocalHapticFeedback.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("lab_trends_section"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Lab Trends",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = colors.inkPrimary
                )
                Text(
                    text = if (seriesList.isEmpty()) {
                        "Longitudinal biomarker tracking"
                    } else {
                        "${seriesList.size} tracked biomarker${if (seriesList.size == 1) "" else "s"} from saved reports"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = colors.inkSecondary
                )
            }
            Row(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(MedZRadii.chip))
                    .background(colors.cardSurface)
                    .border(0.75.dp, colors.divider, RoundedCornerShape(MedZRadii.chip))
                    .clickable(role = Role.Button) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onAddLabReportClick()
                    }
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .testTag("lab_trends_add_report_button"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Add or extract lab report",
                    tint = colors.accent,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Log Lab",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.inkPrimary
                )
            }
        }

        if (seriesList.isEmpty()) {
            MedZCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("lab_trends_empty_card"),
                containerColor = colors.cardSurface,
                cornerRadius = LabCardCorner
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(colors.bentoSky.copy(alpha = 0.85f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Biotech,
                            contentDescription = null,
                            tint = colors.inkPrimary,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "No lab biomarkers tracked yet",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = colors.inkPrimary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Save a lab report or extract values (HbA1c, Hemoglobin, Vitamin D, TSH, Cholesterol) from a report photo to chart clinical trends.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkSecondary
                        )
                    }
                }
            }
            return@Column
        }

        var selectedBiomarkerId by remember { mutableStateOf(seriesList.first().definition.id) }
        LaunchedEffect(seriesList) {
            if (seriesList.none { it.definition.id == selectedBiomarkerId }) {
                selectedBiomarkerId = seriesList.first().definition.id
            }
        }
        val activeSeries = remember(seriesList, selectedBiomarkerId) {
            seriesList.firstOrNull { it.definition.id == selectedBiomarkerId } ?: seriesList.first()
        }

        // Snap-scrolling horizontal biomarker selector strip
        val rowState = rememberLazyListState()
        val snapFling = rememberSnapFlingBehavior(lazyListState = rowState)
        LazyRow(
            state = rowState,
            flingBehavior = snapFling,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 2.dp)
        ) {
            items(seriesList, key = { it.definition.id }) { series ->
                val isSelected = series.definition.id == activeSeries.definition.id
                val statusColor = biomarkerStatusColor(series.overallStatus)
                Row(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(MedZRadii.chip))
                        .background(if (isSelected) colors.tabActiveBg else colors.cardSurface)
                        .border(
                            width = 0.75.dp,
                            color = if (isSelected) Color.Transparent else colors.divider,
                            shape = RoundedCornerShape(MedZRadii.chip)
                        )
                        .clickable(role = Role.Tab) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            selectedBiomarkerId = series.definition.id
                        }
                        .padding(horizontal = 14.dp, vertical = 9.dp)
                        .testTag("biomarker_pill_${series.definition.id}"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(statusColor)
                    )
                    Spacer(modifier = Modifier.width(7.dp))
                    Text(
                        text = series.definition.displayName,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                        color = if (isSelected) colors.tabActiveIcon else colors.inkPrimary,
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = series.latestPoint.formattedValue,
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = if (isSelected) colors.tabActiveIcon.copy(alpha = 0.8f) else colors.inkSecondary,
                        maxLines = 1
                    )
                }
            }
        }

        // Fixed-height Clinical Line Chart Card (Zero CLS)
        var inspectedIndex by remember(activeSeries.definition.id, activeSeries.points.size) {
            mutableStateOf<Int?>(null)
        }
        val activePoint = inspectedIndex?.let { idx ->
            activeSeries.points.getOrNull(idx)
        } ?: activeSeries.latestPoint
        val activeStatusColor = biomarkerStatusColor(activePoint.status)

        MedZCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("lab_trends_chart_card"),
            containerColor = colors.cardSurface,
            cornerRadius = LabCardCorner
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header Value Summary
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = activeSeries.definition.displayName,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.inkSecondary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = activePoint.formattedValue,
                                style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Bold,
                                color = colors.inkPrimary
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = activeSeries.definition.unit,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.inkSecondary,
                                modifier = Modifier.padding(bottom = 4.dp)
                            )
                        }
                        Text(
                            text = "Normal ref: ${activeSeries.definition.referenceRangeLabel} • ${activePoint.dateLabel}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = colors.inkMuted
                        )
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(MedZRadii.chip))
                            .background(activeStatusColor.copy(alpha = 0.14f))
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = activePoint.status.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = activeStatusColor
                        )
                    }
                }

                // Interactive Fixed-Height Canvas Chart (Zero CLS)
                BiomarkerLineChartCanvas(
                    series = activeSeries,
                    selectedIndex = inspectedIndex,
                    onSelectIndex = { idx ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        inspectedIndex = if (inspectedIndex == idx) null else idx
                    }
                )

                if (activeSeries.points.size == 1) {
                    Text(
                        text = "Single confirmed reading shown on reference band. Add another report to chart trend direction.",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.inkMuted
                    )
                }

                HorizontalDivider(thickness = 0.75.dp, color = colors.divider)

                // Grouped Past Readings List
                Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                    val orderedDesc = remember(activeSeries.points) { activeSeries.points.asReversed() }
                    orderedDesc.forEachIndexed { rowIdx, point ->
                        val rowStatusColor = biomarkerStatusColor(point.status)
                        val isRowSelected = inspectedIndex != null &&
                            activeSeries.points.getOrNull(inspectedIndex!!) == point
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (isRowSelected) colors.accentSoft.copy(alpha = 0.45f) else Color.Transparent
                                )
                                .clickable {
                                    val originalIdx = activeSeries.points.indexOf(point)
                                    if (originalIdx >= 0) {
                                        inspectedIndex = if (inspectedIndex == originalIdx) null else originalIdx
                                    }
                                }
                                .padding(horizontal = 6.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = point.dateLabel,
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.inkPrimary
                                )
                                Text(
                                    text = listOfNotNull(
                                        point.recordTitle.takeIf { it.isNotBlank() },
                                        point.labName?.takeIf { it.isNotBlank() }
                                    ).joinToString(" • "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.inkMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "${point.formattedValue} ${point.unit}",
                                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.Bold,
                                    color = colors.inkPrimary
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(MedZRadii.chip))
                                        .background(rowStatusColor.copy(alpha = 0.12f))
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = point.status.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = rowStatusColor
                                    )
                                }
                            }
                        }
                        if (rowIdx < orderedDesc.lastIndex) {
                            HorizontalDivider(
                                thickness = 0.75.dp,
                                color = colors.divider.copy(alpha = 0.75f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BiomarkerLineChartCanvas(
    series: BiomarkerSeries,
    selectedIndex: Int?,
    onSelectIndex: (Int) -> Unit
) {
    val colors = MedZTheme.colors
    val density = LocalDensity.current
    val points = series.points
    val def = series.definition

    val yBounds = remember(series) {
        val values = points.map { it.value } + listOf(def.normalMin, def.normalMax)
        val minRaw = values.minOrNull() ?: 0.0
        val maxRaw = values.maxOrNull() ?: 10.0
        val span = max(maxRaw - minRaw, 1.0)
        val pad = span * 0.22
        val lo = max(0.0, minRaw - pad)
        val hi = maxRaw + pad
        lo to hi
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(188.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFFFAFAFC))
            .border(0.75.dp, colors.divider, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        val chartHeightDp = 136.dp
        val chartWidthPx = with(density) { maxWidth.toPx() }
        val chartHeightPx = with(density) { chartHeightDp.toPx() }
        val horizPadPx = with(density) { 14.dp.toPx() }
        val vertPadPx = with(density) { 10.dp.toPx() }
        val usableWidth = (chartWidthPx - horizPadPx * 2f).coerceAtLeast(1f)
        val usableHeight = (chartHeightPx - vertPadPx * 2f).coerceAtLeast(1f)

        val (minY, maxY) = yBounds
        val rangeY = (maxY - minY).coerceAtLeast(0.1)

        fun mapX(index: Int): Float {
            if (points.size <= 1) return horizPadPx + usableWidth / 2f
            return horizPadPx + (index.toFloat() / (points.size - 1).toFloat()) * usableWidth
        }

        fun mapY(v: Double): Float {
            val norm = ((v - minY) / rangeY).toFloat().coerceIn(0f, 1f)
            return vertPadPx + (1f - norm) * usableHeight
        }

        val coords = remember(points, chartWidthPx, chartHeightPx, minY, maxY) {
            points.mapIndexed { idx, p -> Offset(mapX(idx), mapY(p.value)) }
        }

        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(chartHeightDp)
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(chartHeightDp)
                        .pointerInput(coords) {
                            detectTapGestures { tapOffset ->
                                if (coords.isEmpty()) return@detectTapGestures
                                val closestIdx = coords.indices.minByOrNull { idx ->
                                    abs(coords[idx].x - tapOffset.x)
                                } ?: return@detectTapGestures
                                onSelectIndex(closestIdx)
                            }
                        }
                ) {
                    val bandTop = mapY(def.normalMax)
                    val bandBottom = mapY(def.normalMin)
                    val bandHeight = (bandBottom - bandTop).coerceAtLeast(4f)

                    // Normal clinical reference range band
                    drawRect(
                        color = colors.statusGood.copy(alpha = 0.12f),
                        topLeft = Offset(0f, bandTop),
                        size = Size(size.width, bandHeight)
                    )

                    // Dashed horizontal reference & grid lines
                    val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                    listOf(0.15f, 0.5f, 0.85f).forEach { ratio ->
                        val gy = vertPadPx + usableHeight * ratio
                        drawLine(
                            color = colors.divider.copy(alpha = 0.7f),
                            start = Offset(0f, gy),
                            end = Offset(size.width, gy),
                            strokeWidth = 1f,
                            pathEffect = dashEffect
                        )
                    }

                    // Trend line connecting confirmed points
                    if (coords.size >= 2) {
                        val linePath = Path().apply {
                            moveTo(coords.first().x, coords.first().y)
                            for (i in 1 until coords.size) {
                                lineTo(coords[i].x, coords[i].y)
                            }
                        }
                        drawPath(
                            path = linePath,
                            color = colors.accent,
                            style = Stroke(
                                width = 2.6.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )
                    }

                    // Data point nodes
                    coords.forEachIndexed { idx, pt ->
                        val pointStatus = points[idx].status
                        val dotColor = when (pointStatus) {
                            BiomarkerStatus.NORMAL -> colors.statusGood
                            BiomarkerStatus.BORDERLINE, BiomarkerStatus.OUT_OF_RANGE -> colors.statusCaution
                            BiomarkerStatus.UNKNOWN -> colors.accent
                        }
                        val isSelected = selectedIndex == idx
                        if (isSelected) {
                            drawCircle(
                                color = dotColor.copy(alpha = 0.24f),
                                radius = 10.dp.toPx(),
                                center = pt
                            )
                        }
                        drawCircle(
                            color = Color.White,
                            radius = 5.5.dp.toPx(),
                            center = pt
                        )
                        drawCircle(
                            color = dotColor,
                            radius = 4.dp.toPx(),
                            center = pt
                        )
                    }
                }

                // Viewport-clamped inspect tooltip (never clips off left/right screen edge)
                val inspectedIdx = selectedIndex?.takeIf { it in coords.indices }
                if (inspectedIdx != null) {
                    val pt = coords[inspectedIdx]
                    val dataPoint = points[inspectedIdx]
                    val tooltipWidthPx = with(density) { 126.dp.toPx() }
                    val clampedX = min(
                        max(pt.x - tooltipWidthPx / 2f, 0f),
                        (chartWidthPx - tooltipWidthPx).coerceAtLeast(0f)
                    ).roundToInt()
                    val tooltipY = max((pt.y - with(density) { 46.dp.toPx() }), 0f).roundToInt()

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = colors.tabActiveBg,
                        modifier = Modifier
                            .offset { IntOffset(clampedX, tooltipY) }
                            .widthIn(min = 96.dp, max = 132.dp)
                            .testTag("lab_trend_tooltip")
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)) {
                            Text(
                                text = "${dataPoint.formattedValue} ${dataPoint.unit}",
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Bold,
                                color = colors.tabActiveIcon,
                                maxLines = 1
                            )
                            Text(
                                text = "${dataPoint.dateLabel} • ${dataPoint.status.label}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = colors.tabActiveIcon.copy(alpha = 0.8f),
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Crisp tnum date axis below chart
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (points.size == 1) {
                    Spacer(modifier = Modifier.width(1.dp))
                    Text(
                        text = points.first().dateLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = colors.inkMuted
                    )
                    Spacer(modifier = Modifier.width(1.dp))
                } else {
                    Text(
                        text = points.first().dateLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = colors.inkMuted
                    )
                    if (points.size >= 3) {
                        Text(
                            text = points[points.size / 2].dateLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = colors.inkMuted
                        )
                    }
                    Text(
                        text = points.last().dateLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = colors.inkMuted
                    )
                }
            }
        }
    }
}

@Composable
private fun biomarkerStatusColor(status: BiomarkerStatus): Color {
    val colors = MedZTheme.colors
    return when (status) {
        BiomarkerStatus.NORMAL -> colors.statusGood
        BiomarkerStatus.BORDERLINE, BiomarkerStatus.OUT_OF_RANGE -> colors.statusCaution
        BiomarkerStatus.UNKNOWN -> colors.inkMuted
    }
}
