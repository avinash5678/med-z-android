package com.example.ui.screens.health

import com.example.ui.navigation.TabBottomPadding
import androidx.compose.foundation.lazy.LazyListState
import com.example.ui.components.SegmentedMetricStrip
import com.example.ui.components.SparklineCanvas
import androidx.compose.foundation.shape.CircleShape
import com.example.ui.components.glass
import com.example.ui.components.glassClick
import com.example.ui.components.ink
import com.example.ui.components.GlassButton
import com.example.ui.components.Glass
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DirectionsWalk
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Bloodtype
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.MonitorWeight
import androidx.compose.material.icons.outlined.Mood
import androidx.compose.material.icons.outlined.Watch
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.HealthMetric
import com.example.data.repository.SharedHealthState
import com.example.ui.components.AnimatedVitalNumber
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorRetryCard
import com.example.ui.components.HrvRangeChart
import com.example.ui.components.LogSymptomBottomSheet
import com.example.ui.components.MedZCard
import com.example.ui.components.MedZSegmentedControl
import com.example.ui.components.ResultsCard
import com.example.ui.components.RoundIconButton
import com.example.ui.components.SkeletonBox
import com.example.ui.components.SourceBadge
import com.example.ui.components.StatTile
import com.example.ui.components.TrendMetricType
import com.example.ui.components.VitalsTrendChartCard
import com.example.ui.components.VitalsTrendSeriesBuilder
import com.example.ui.components.symptomSeverityColor
import com.example.ui.theme.MedZRadii
import com.example.ui.theme.MedZTheme
import com.example.ui.theme.MedZVisualTheme
import com.example.ui.viewmodel.HealthViewModel
import com.example.util.AppPreferences
import com.example.util.AppSettingsState
import com.example.util.ClinicalEvaluator
import com.example.util.ClinicalSeverity
import com.example.util.GlucoseUnit
import com.example.util.SymptomLogEntry
import com.example.util.SymptomJournalParser
import com.example.util.UnitConverter
import com.example.util.VitalsValidator
import com.example.util.WeightUnit
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.StateFlow

private val TrackerInsetCorner = MedZRadii.card

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HealthTrackerScreen(
    viewModel: HealthViewModel,
    settings: AppSettingsState,
    onOpenEcgRecording: () -> Unit = {},
    watchConnected: Boolean,
    onOpenSmartwatch: () -> Unit = {},
    overrideState: SharedHealthState? = null,
    liveWatchBpmFlow: StateFlow<Int?>? = null,
    appPreferences: AppPreferences? = null,
    openLogVitalsSignal: Int = 0,
    openLogSymptomSignal: Int = 0,
    onLogVitalsSignalConsumed: () -> Unit = {},
    onLogSymptomSignalConsumed: () -> Unit = {},
    topRightProfileAction: @Composable () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val realState by viewModel.sharedState.collectAsState()
    val state = overrideState ?: realState
    val controls by viewModel.controls.collectAsState()
    val colors = MedZTheme.colors
    var showLogSheet by remember { mutableStateOf(false) }
    var showSymptomSheet by remember { mutableStateOf(false) }
    val liveSettings = appPreferences?.state?.collectAsState()?.value ?: settings
    val symptomLogs = liveSettings.symptomLogs

    LaunchedEffect(openLogVitalsSignal) {
        if (openLogVitalsSignal > 0) {
            showLogSheet = true
            onLogVitalsSignalConsumed()
        }
    }
    LaunchedEffect(openLogSymptomSignal) {
        if (openLogSymptomSignal > 0) {
            showSymptomSheet = true
            onLogSymptomSignalConsumed()
        }
    }

    val filteredMetrics = remember(state.metrics, controls.selectedRangeDays) {
        state.metricsInRange(controls.selectedRangeDays)
    }
    val latestHrInRange = remember(filteredMetrics) {
        filteredMetrics.firstOrNull { it.heartRate != null }
    }
    val hrList = remember(filteredMetrics) {
        filteredMetrics.mapNotNull { it.heartRate }
    }
    val hrMin = hrList.takeIf { it.size >= 3 }?.minOrNull()
    val hrMax = hrList.takeIf { it.size >= 3 }?.maxOrNull()
    val hrvMs = remember(filteredMetrics) {
        ClinicalEvaluator.computeHrvSdnnMs(filteredMetrics)
    }
    val stress = remember(symptomLogs, controls.selectedRangeDays) {
        SymptomJournalParser.latestStress(SymptomJournalParser.filterRecent(symptomLogs, controls.selectedRangeDays))
    }
    val insightText = remember(filteredMetrics) {
        ClinicalEvaluator.computeInsightMessage(filteredMetrics)
    }
    val timeBuckets = remember(filteredMetrics) {
        ClinicalEvaluator.hourlyHrvRanges(filteredMetrics)
    }
    val averageHrv = remember(filteredMetrics, controls.selectedRangeDays) {
        VitalsTrendSeriesBuilder.buildDailySeries(filteredMetrics, emptyList(), controls.selectedRangeDays, TrendMetricType.HRV)
            .mapNotNull { it.value }.takeIf { it.isNotEmpty() }?.average()?.roundToInt()
    }
    val streakDays = remember(state.metrics) {
        ClinicalEvaluator.computeLoggingStreakDays(state.metrics)
    }

    val bpMetric = state.latestBpMetric
    val glucoseMetric = state.latestGlucoseMetric
    val sleepMetric = state.latestSleepMetric
    val stepsMetric = state.latestStepsMetric
    val weightMetric = state.latestWeightMetric
    val waterMetric = state.latestWaterMetric


    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.backgroundBrush)
    ) {
        HealthTrackerIosHeader(
            onOpenEcgRecording = onOpenEcgRecording,
            onOpenLogVitals = { showLogSheet = true },
            topRightProfileAction = topRightProfileAction
        )
        LazyColumn(
            state = remember { LazyListState() },
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .testTag("health_tracker_list"),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = 12.dp,
                bottom = TabBottomPadding
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Editorial Weekly Summary Header + Real Logging Streak
            item(key = "tracker_summary_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Hi, ${state.firstName}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.inkPrimary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (controls.selectedRangeDays == 7) {
                                "7-Day Summary"
                            } else {
                                "30-Day Summary"
                            },
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontFeatureSettings = "tnum",
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.4).sp
                            ),
                            color = colors.inkPrimary
                        )
                    }
                    if (streakDays > 0) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(MedZRadii.chip))
                                .background(colors.bentoButter)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LocalFireDepartment,
                                contentDescription = "Logging streak",
                                tint = colors.accent,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "${streakDays}d streak",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Bold,
                                color = colors.inkPrimary
                            )
                        }
                    }
                }
            }

            // 2. Smooth GPU Sliding 7D / 30D Segmented Control + Quick Actions
            item(key = "tracker_controls") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    MedZSegmentedControl(
                        options = listOf("7D", "30D"),
                        selectedIndex = if (controls.selectedRangeDays == 7) 0 else 1,
                        onSelect = { idx -> viewModel.setRangeDays(if (idx == 0) 7 else 30) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (appPreferences != null) {
                            Row(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .glassClick(Glass.Primary) { showLogSheet = true }
                                    .padding(horizontal = 10.dp, vertical = 10.dp)
                                    .testTag("health_quick_log_vitals_pill"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    tint = colors.accent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Log vitals",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.inkPrimary
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .glassClick(Glass.Clear) { showSymptomSheet = true }
                                    .padding(horizontal = 10.dp, vertical = 10.dp)
                                    .testTag("health_log_symptom_button"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Mood,
                                    contentDescription = null,
                                    tint = colors.inkPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Journal",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.inkPrimary
                                )
                            }
                        }
                        if (!watchConnected) Row(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .glassClick(Glass.Clear, onClick = onOpenSmartwatch)
                                .padding(horizontal = 10.dp, vertical = 10.dp)
                                .testTag("health_smartwatch_shortcut"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Watch,
                                contentDescription = "Smartwatch Config",
                                tint = colors.accent,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Watch",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.inkPrimary
                            )
                        }
                    }
                }
            }

            val errorMsg = controls.actionError ?: state.errorMessage
            if (errorMsg != null) {
                item(key = "tracker_error") {
                    ErrorRetryCard(
                        message = errorMsg,
                        onRetry = {
                            viewModel.clearStatus()
                            viewModel.refresh()
                        }
                    )
                }
            }

            // Skeleton Loading State
            if (state.isLoading && state.metrics.isEmpty()) {
                item(key = "tracker_skel_1") {
                    SkeletonBox(modifier = Modifier.fillMaxWidth().height(92.dp), cornerRadius = TrackerInsetCorner)
                }
                item(key = "tracker_skel_2") {
                    SkeletonBox(modifier = Modifier.fillMaxWidth().height(230.dp), cornerRadius = TrackerInsetCorner)
                }
                item(key = "tracker_skel_3") {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        SkeletonBox(modifier = Modifier.weight(1f).height(112.dp), cornerRadius = TrackerInsetCorner)
                        SkeletonBox(modifier = Modifier.weight(1f).height(112.dp), cornerRadius = TrackerInsetCorner)
                    }
                }
            } else {
                // 3. Isolated Leaf Giant Heart Rate Display + Real Min/Max Bounds
                item(key = "tracker_hr_hero") {
                    LiveTrackerHeartRateCard(
                        latestHrMetric = latestHrInRange,
                        hrMin = hrMin,
                        hrMax = hrMax,
                        rangeDays = controls.selectedRangeDays,
                        liveWatchBpmFlow = liveWatchBpmFlow,
                    )
                }

                // 4. Heart Rate Variability Dot-Bar Chart Card (Fixed Height for Zero-CLS)
                item(key = "tracker_hrv_card") {
                    MedZCard(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = colors.cardSurface,
                        cornerRadius = TrackerInsetCorner
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Heart Rate Variability",
                                    modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.inkPrimary
                                )
                                Row(verticalAlignment = Alignment.Bottom) {
                                    Text(
                                        text = hrvMs?.toString() ?: "—",
                                        style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                                        fontWeight = FontWeight.Bold,
                                        color = colors.inkPrimary
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (hrvMs != null) "ms" else "need 3+ logs",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.inkSecondary
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(172.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                if (timeBuckets.isEmpty()) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(colors.iconButtonBg.copy(alpha = 0.55f))
                                            .padding(18.dp),
                                        verticalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(
                                                text = if (hrList.isEmpty()) "No heart rate data in this period" else "No hourly ranges yet",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = colors.inkPrimary
                                            )
                                            Text(
                                                text = "Need 3+ BLE logs with R-R intervals in the same hour.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = colors.inkSecondary
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .glassClick(Glass.Primary) { showLogSheet = true }
                                                .padding(horizontal = 16.dp, vertical = 8.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "Log Heart Rate",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = Glass.Primary.ink
                                            )
                                        }
                                    }
                                } else {
                                    HrvRangeChart(timeBuckets)
                                }
                            }
                        }
                    }
                }

                // 6. Stress Level + Average Variability Grouped Inset Pair
                item(key = "tracker_stress_rr") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        MedZCard(
                            modifier = Modifier.weight(1f),
                            containerColor = colors.cardSurface,
                            cornerRadius = TrackerInsetCorner
                        ) {
                            Column(modifier = Modifier.padding(18.dp)) {
                                Text(
                                    text = "Reported stress",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.inkSecondary
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = stress,
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Normal,
                                    color = colors.inkPrimary
                                )
                            }
                        }

                        MedZCard(
                            modifier = Modifier.weight(1f),
                            containerColor = colors.cardSurface,
                            cornerRadius = TrackerInsetCorner
                        ) {
                            Column(modifier = Modifier.padding(18.dp)) {
                                Text(
                                    text = "Average variability",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.inkSecondary
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(verticalAlignment = Alignment.Bottom) {
                                    Text(
                                        text = averageHrv?.toString() ?: "—",
                                        style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                                        fontWeight = FontWeight.Normal,
                                        color = colors.inkPrimary
                                    )
                                    if (averageHrv != null) {
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "ms",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.inkSecondary,
                                            modifier = Modifier.padding(bottom = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 7. Computed Clinical Insight Banner (only when real HR readings exist)
                if (insightText != null) {
                    item(key = "tracker_insight_banner") {
                        if (colors.visualTheme == MedZVisualTheme.PASTEL) {
                            ResultsCard(insightText, stress)
                            return@item
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(TrackerInsetCorner))
                                .glass(Glass.Primary, RoundedCornerShape(TrackerInsetCorner))
                                .padding(horizontal = 18.dp, vertical = 16.dp)
                                .testTag("health_insight_banner")
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Outlined.Info,
                                    contentDescription = "Clinical insight",
                                    tint = Glass.Primary.ink,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = insightText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = colors.inkPrimary
                                )
                            }
                        }
                    }
                }

                // 5. 7D / 30D Vitals Trend Chart with Symptom & Mood Overlay Markers
                item(key = "tracker_trend_chart") {
                    VitalsTrendChartCard(
                        metrics = state.metrics,
                        symptomLogs = symptomLogs,
                        rangeDays = controls.selectedRangeDays,
                        onLogSymptomClick = { showSymptomSheet = true }
                    )
                }

                item(key = "diagnostics_pair") {
                    DiagnosticsSnapshotPair(
                        latestHrMetric = latestHrInRange,
                        allMetrics = filteredMetrics,
                        onOpenEcg = onOpenEcgRecording
                    )
                }

                // 8. Core Vitals Stat Tiles
                item(key = "tracker_body_metrics_header") {
                    Text(
                        text = "Body Metrics",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.inkPrimary,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                item(key = "tracker_metrics_row_1") {
                    val bpAssessment = ClinicalEvaluator.evaluateBloodPressure(bpMetric?.bloodPressureSys, bpMetric?.bloodPressureDia)
                    val glucoseAssessment = ClinicalEvaluator.evaluateBloodSugar(glucoseMetric?.bloodSugar)
                    val (glucoseVal, glucoseUnitLabel) = UnitConverter.formatGlucose(glucoseMetric?.bloodSugar, settings.glucoseUnit)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        StatTile(
                            label = "Blood Pressure",
                            value = if (bpMetric?.bloodPressureSys != null && bpMetric.bloodPressureDia != null) {
                                "${bpMetric.bloodPressureSys}/${bpMetric.bloodPressureDia}"
                            } else "—",
                            unit = if (bpMetric?.bloodPressureSys != null) "mmHg" else "",
                            statusLabel = if (bpMetric != null) bpAssessment.label else "No data",
                            statusColor = severityColor(bpAssessment.severity),
                            footerLabel = bpMetric?.let { "Updated ${ClinicalEvaluator.relativeTimeLabel(it)}" },
                            icon = Icons.Outlined.MonitorHeart,
                            containerColor = colors.bentoSky,
                            onClick = { showLogSheet = true },
                            modifier = Modifier.weight(1f)
                        )
                        StatTile(
                            label = "Glucose",
                            value = glucoseVal,
                            unit = glucoseUnitLabel,
                            statusLabel = if (glucoseMetric != null) glucoseAssessment.label else "No data",
                            statusColor = severityColor(glucoseAssessment.severity),
                            footerLabel = glucoseMetric?.let { "Updated ${ClinicalEvaluator.relativeTimeLabel(it)}" },
                            icon = Icons.Outlined.Bloodtype,
                            containerColor = colors.bentoMint,
                            onClick = { showLogSheet = true },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                item(key = "tracker_metrics_row_2") {
                    val sleepAssessment = ClinicalEvaluator.evaluateSleep(sleepMetric?.sleepHours)
                    val stepsAssessment = ClinicalEvaluator.evaluateSteps(stepsMetric?.steps)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        StatTile(
                            label = "Sleep",
                            value = sleepMetric?.sleepHours?.let { String.format(Locale.US, "%.1f", it) } ?: "—",
                            unit = if (sleepMetric?.sleepHours != null) "hrs" else "",
                            statusLabel = if (sleepMetric != null) sleepAssessment.label else "No data",
                            statusColor = severityColor(sleepAssessment.severity),
                            footerLabel = sleepMetric?.let { "Updated ${ClinicalEvaluator.relativeTimeLabel(it)}" },
                            icon = Icons.Outlined.Bedtime,
                            containerColor = colors.bentoButter,
                            onClick = { showLogSheet = true },
                            modifier = Modifier.weight(1f)
                        )
                        StatTile(
                            label = "Steps",
                            value = stepsMetric?.steps?.toString() ?: "—",
                            unit = if (stepsMetric?.steps != null) "steps" else "",
                            statusLabel = if (stepsMetric != null) stepsAssessment.label else "No data",
                            statusColor = severityColor(stepsAssessment.severity),
                            footerLabel = stepsMetric?.let {
                                val updated = ClinicalEvaluator.relativeTimeLabel(it)
                                if (updated.isNotBlank()) "$updated • ${it.shortSourceLabel}" else it.shortSourceLabel
                            },
                            icon = Icons.AutoMirrored.Outlined.DirectionsWalk,
                            containerColor = colors.cardSurface,
                            onClick = { showLogSheet = true },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                item(key = "tracker_metrics_row_3") {
                    val (weightVal, weightUnitLabel) = UnitConverter.formatWeight(weightMetric?.weightKg, settings.weightUnit)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        StatTile(
                            label = "Weight",
                            value = weightVal,
                            unit = weightUnitLabel,
                            statusLabel = if (weightMetric?.weightKg != null) "Recorded" else "No data",
                            statusColor = colors.inkSecondary,
                            footerLabel = weightMetric?.let { "Updated ${ClinicalEvaluator.relativeTimeLabel(it)}" },
                            icon = Icons.Outlined.MonitorWeight,
                            containerColor = colors.cardSurface,
                            onClick = { showLogSheet = true },
                            modifier = Modifier.weight(1f)
                        )
                        StatTile(
                            label = "Hydration",
                            value = waterMetric?.waterMl?.toString() ?: "—",
                            unit = if (waterMetric?.waterMl != null) "mL" else "",
                            statusLabel = when {
                                waterMetric?.waterMl == null -> "No data"
                                waterMetric.waterMl >= 2000 -> "Hydrated"
                                else -> "Low"
                            },
                            statusColor = if ((waterMetric?.waterMl ?: 0) >= 2000) colors.statusGood else colors.inkSecondary,
                            footerLabel = waterMetric?.let { "Updated ${ClinicalEvaluator.relativeTimeLabel(it)}" },
                            icon = Icons.Outlined.WaterDrop,
                            containerColor = colors.cardSurface,
                            onClick = { showLogSheet = true },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // 9. Recent Symptoms & Mood Timeline
                item(key = "tracker_symptoms_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Recent Symptoms",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.inkPrimary
                        )
                        if (appPreferences != null) {
                            Text(
                                text = "+ Log",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = colors.accent,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .glassClick(Glass.Clear) { showSymptomSheet = true }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                if (symptomLogs.isEmpty()) {
                    item(key = "tracker_symptoms_empty") {
                        EmptyStateCard(
                            title = "No symptoms logged yet",
                            subtitle = "Track headaches, fatigue, mood, or sleep quality in 10 seconds to spot correlations on your charts.",
                            actionLabel = if (appPreferences != null) "Log Symptom / Mood" else null,
                            onActionClick = if (appPreferences != null) { { showSymptomSheet = true } } else null,
                            showIllustration = false
                        )
                    }
                } else {
                    items(symptomLogs.take(20), key = { "sym_${it.id}" }) { entry ->
                        SymptomTimelineRow(
                            entry = entry,
                            onDelete = { appPreferences?.deleteSymptomLog(entry.id) }
                        )
                    }
                }

                if (state.metrics.isEmpty()) {
                    item(key = "tracker_vitals_empty") {
                        EmptyStateCard(
                            title = "Start tracking your real vitals",
                            subtitle = "Every metric, status badge, and insight is computed strictly from your own readings.",
                            actionLabel = "Log First Vitals",
                            onActionClick = { showLogSheet = true }
                        )
                    }
                }
            }
        }
    }

    if (showLogSheet) {
        LogVitalsBottomSheet(
            settings = settings,
            isSaving = controls.isSaving,
            onDismiss = { showLogSheet = false },
            onSave = { hr, sys, dia, sugar, sleep, steps, water, weight ->
                viewModel.logVitals(
                    heartRate = hr,
                    bpSys = sys,
                    bpDia = dia,
                    bloodSugar = sugar,
                    sleepHours = sleep,
                    steps = steps,
                    waterMl = water,
                    weightKg = weight,
                    onSuccess = { showLogSheet = false }
                )
            }
        )
    }

    if (showSymptomSheet && appPreferences != null) {
        LogSymptomBottomSheet(
            onDismiss = { showSymptomSheet = false },
            onSave = { entry ->
                appPreferences.addSymptomLog(entry)
                showSymptomSheet = false
            }
        )
    }
}

@Composable
private fun HealthTrackerIosHeader(
    onOpenEcgRecording: () -> Unit,
    onOpenLogVitals: () -> Unit,
    topRightProfileAction: @Composable () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MedZTheme.colors
    val headerBg = colors.canvasTop.copy(alpha = 0.96f)

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = headerBg,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Column(modifier = Modifier.statusBarsPadding()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                RoundIconButton(
                    icon = Icons.Outlined.FavoriteBorder,
                    contentDescription = "Open Pulse Timer",
                    onClick = onOpenEcgRecording,
                    size = 40.dp,
                    modifier = Modifier.testTag("health_open_ecg_button")
                )
                Text(
                    text = "Health Analysis",
                    modifier = Modifier.weight(1f).padding(horizontal = 6.dp),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.2).sp
                    ),
                    color = colors.inkPrimary
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RoundIconButton(
                        icon = Icons.Rounded.Add,
                        contentDescription = "Log Vitals",
                        onClick = onOpenLogVitals,
                        variant = Glass.Primary,
                        size = 40.dp,
                        modifier = Modifier.testTag("health_log_vitals_button")
                    )
                    topRightProfileAction()
                }
            }
        }
    }
}

/**
 * Leaf composable isolating live smartwatch BPM stream so 3s watch ticks never recompose the entire tracker.
 */
@Composable
private fun LiveTrackerHeartRateCard(
    latestHrMetric: HealthMetric?,
    hrMin: Int?,
    hrMax: Int?,
    rangeDays: Int,
    liveWatchBpmFlow: StateFlow<Int?>?,
) {
    val colors = MedZTheme.colors
    val liveTickBpm by liveWatchBpmFlow?.collectAsState() ?: remember { mutableStateOf(null) }
    val activeHr = liveTickBpm ?: latestHrMetric?.heartRate

    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Row(verticalAlignment = Alignment.Top) {
                if (activeHr != null) {
                    AnimatedVitalNumber(
                        targetValue = activeHr,
                        style = MaterialTheme.typography.displayLarge,
                        color = colors.inkPrimary
                    )
                } else {
                    Text(
                        text = "—",
                        style = MaterialTheme.typography.displayLarge.copy(fontFeatureSettings = "tnum"),
                        color = colors.inkPrimary
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "bpm",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.inkSecondary,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }

            if (hrMax != null && hrMin != null) {
                Column(Modifier.padding(bottom = 6.dp)) {
                    Text("$hrMax  Max", style = MaterialTheme.typography.bodyMedium, color = colors.inkSecondary)
                    Text("$hrMin  Min", style = MaterialTheme.typography.bodyMedium, color = colors.inkSecondary)
                }
            } else {
                Text(
                    text = if (latestHrMetric == null) "No readings in ${rangeDays}D" else "Need 3+ real logs",
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = colors.inkMuted,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
            }
        }

        latestHrMetric?.measuredIntervals?.lastOrNull()?.let {
            Text("Saved R-R · $it ms", style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary)
        }
        if (liveTickBpm != null || latestHrMetric != null) {
            Spacer(modifier = Modifier.height(6.dp))
            val badgeLabel = when {
                liveTickBpm != null -> "Watch Live"
                else -> latestHrMetric?.sourceDisplayLabel ?: "Manual"
            }
            val updatedLabel = if (liveTickBpm != null) {
                "Streaming live"
            } else {
                latestHrMetric?.let { ClinicalEvaluator.relativeTimeLabel(it) }.orEmpty()
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SourceBadge(
                    label = badgeLabel,
                    containerColor = colors.iconButtonBg,
                    contentColor = colors.inkSecondary
                )
                if (updatedLabel.isNotBlank()) {
                    Text(
                        text = if (liveTickBpm != null) updatedLabel else "Last updated $updatedLabel",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = if (liveTickBpm != null) colors.accent else colors.inkMuted,
                        fontWeight = if (liveTickBpm != null) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SymptomTimelineRow(
    entry: SymptomLogEntry,
    onDelete: () -> Unit
) {
    val colors = MedZTheme.colors
    val sevColor = symptomSeverityColor(entry.severity, colors)
    MedZCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("symptom_log_row_${entry.id}"),
        containerColor = colors.cardSurface,
        cornerRadius = TrackerInsetCorner
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.Top
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = entry.displayHeadline(),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.inkPrimary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SourceBadge(
                        label = entry.severity.label,
                        containerColor = sevColor.copy(alpha = 0.16f),
                        contentColor = sevColor
                    )
                    SourceBadge(
                        label = "Mood: ${entry.mood.label}",
                        containerColor = colors.iconButtonBg,
                        contentColor = colors.inkSecondary
                    )
                    Text(
                        text = entry.formattedTimeLabel(),
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = colors.inkMuted,
                        modifier = Modifier.align(Alignment.CenterVertically)
                    )
                }
                if (entry.note.isNotBlank()) {
                    Text(
                        text = entry.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary
                    )
                }
            }
            RoundIconButton(
                icon = Icons.Outlined.DeleteOutline,
                contentDescription = "Delete symptom log",
                onClick = onDelete,
                size = 40.dp,
                modifier = Modifier.testTag("delete_symptom_${entry.id}")
            )
        }
    }
}

@Composable
private fun severityColor(severity: ClinicalSeverity): Color {
    val colors = MedZTheme.colors
    return when (severity) {
        ClinicalSeverity.GOOD -> colors.statusGood
        ClinicalSeverity.CAUTION -> colors.statusCaution
        ClinicalSeverity.ALERT -> colors.danger
        ClinicalSeverity.NEUTRAL -> colors.inkSecondary
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LogVitalsBottomSheet(
    settings: AppSettingsState,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (Int?, Int?, Int?, Int?, Double?, Int?, Int?, Double?) -> Unit
) {
    val colors = MedZTheme.colors
    var hrText by remember { mutableStateOf("") }
    var sysText by remember { mutableStateOf("") }
    var diaText by remember { mutableStateOf("") }
    var sugarText by remember { mutableStateOf("") }
    var sleepText by remember { mutableStateOf("") }
    var stepsText by remember { mutableStateOf("") }
    var waterText by remember { mutableStateOf("") }
    var weightText by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    val glucoseUnitLabel = if (settings.glucoseUnit == GlucoseUnit.MG_DL) "mg/dL" else "mmol/L"
    val weightUnitLabel = if (settings.weightUnit == WeightUnit.KG) "kg" else "lb"

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.cardSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Log Vitals",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = colors.inkPrimary
            )
            Text(
                text = "Values are validated against plausible clinical ranges and stored in UTC.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkSecondary
            )

            if (validationError != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.danger.copy(alpha = 0.14f))
                        .padding(12.dp)
                        .testTag("vitals_validation_error")
                ) {
                    Text(
                        text = validationError ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.danger
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = hrText,
                    onValueChange = { hrText = it.filter(Char::isDigit); validationError = null },
                    label = { Text("Heart Rate (bpm)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f).testTag("input_heart_rate")
                )
                OutlinedTextField(
                    value = sugarText,
                    onValueChange = { sugarText = it; validationError = null },
                    label = { Text("Glucose ($glucoseUnitLabel)") },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (settings.glucoseUnit == GlucoseUnit.MMOL_L) KeyboardType.Decimal else KeyboardType.Number
                    ),
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = sysText,
                    onValueChange = { sysText = it.filter(Char::isDigit); validationError = null },
                    label = { Text("BP Systolic") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = diaText,
                    onValueChange = { diaText = it.filter(Char::isDigit); validationError = null },
                    label = { Text("BP Diastolic") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = sleepText,
                    onValueChange = { sleepText = it; validationError = null },
                    label = { Text("Sleep (hrs)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = stepsText,
                    onValueChange = { stepsText = it.filter(Char::isDigit); validationError = null },
                    label = { Text("Steps") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = weightText,
                    onValueChange = { weightText = it; validationError = null },
                    label = { Text("Weight ($weightUnitLabel)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = waterText,
                    onValueChange = { waterText = it.filter(Char::isDigit); validationError = null },
                    label = { Text("Water (mL)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            GlassButton(
                onClick = {
                    val result = VitalsValidator.validate(
                        hrRaw = hrText.trim(),
                        sysRaw = sysText.trim(),
                        diaRaw = diaText.trim(),
                        glucoseRaw = sugarText.trim(),
                        glucoseUnit = settings.glucoseUnit,
                        sleepRaw = sleepText.trim(),
                        stepsRaw = stepsText.trim(),
                        waterRaw = waterText.trim(),
                        weightRaw = weightText.trim(),
                        weightUnit = settings.weightUnit
                    )
                    if (!result.isValid) {
                        validationError = result.errorMessage
                    } else {
                        validationError = null
                        onSave(
                            result.heartRate,
                            result.bpSys,
                            result.bpDia,
                            result.bloodSugarMgDl,
                            result.sleepHours,
                            result.steps,
                            result.waterMl,
                            result.weightKg
                        )
                    }
                },
                enabled = !isSaving,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("save_vitals_button")
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = Glass.Primary.ink,
                        strokeWidth = 2.dp
                    )
                } else {
                    Text(
                        text = "Save Vitals",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun DiagnosticsSnapshotPair(
    latestHrMetric: HealthMetric?,
    allMetrics: List<HealthMetric>,
    onOpenEcg: () -> Unit
) {
    val colors = MedZTheme.colors
    val iconCircle = Color.White
    val latestHr = latestHrMetric?.heartRate
    val updatedLabel = remember(latestHrMetric) {
        latestHrMetric?.let { ClinicalEvaluator.relativeTimeLabel(it) }?.takeIf { it.isNotBlank() }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        MedZCard(
            modifier = Modifier.fillMaxWidth(),
            containerColor = colors.bentoSky,
            cornerRadius = TrackerInsetCorner,
            onClick = onOpenEcg
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(iconCircle),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.MonitorHeart,
                                contentDescription = "Heartbeat",
                                tint = colors.inkPrimary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Diagnostics",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.inkPrimary
                            )
                            if (updatedLabel != null) {
                                Text(
                                    text = "Updated $updatedLabel",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = colors.inkSecondary
                                )
                            }
                        }
                    }
                    if (latestHr != null) {
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(MedZRadii.chip))
                                    .background(iconCircle)
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "$latestHr bpm",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.Bold,
                                    color = colors.inkPrimary
                                )
                            }
                            SourceBadge(
                                label = latestHrMetric.shortSourceLabel,
                                containerColor = iconCircle.copy(alpha = 0.85f),
                                contentColor = colors.inkSecondary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(verticalAlignment = Alignment.Bottom) {
                    if (latestHr != null) {
                        AnimatedVitalNumber(
                            targetValue = latestHr,
                            style = MaterialTheme.typography.displayLarge.copy(fontFeatureSettings = "tnum"),
                            color = colors.inkPrimary
                        )
                    } else {
                        Text(
                            text = "—",
                            style = MaterialTheme.typography.displayMedium,
                            color = colors.inkPrimary
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (latestHr != null) "bpm" else "No data yet",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.inkSecondary,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                val pulse = remember(allMetrics) {
                    allMetrics.sortedBy { it.effectiveRecordedAtMs }.mapNotNull { it.heartRate?.toFloat() }
                }
                Box(Modifier.fillMaxWidth().height(90.dp), contentAlignment = Alignment.Center) {
                    if (pulse.size >= 2) SparklineCanvas(pulse, colors.signal, Modifier.fillMaxSize())
                    else Text(if (pulse.isEmpty()) "No pulse recording yet — connect BLE watch or log manually" else "Log another reading to see the trend.")
                }
            }
        }

        val intervals = remember(allMetrics) {
            allMetrics.sortedByDescending { it.effectiveRecordedAtMs }.asSequence()
                .flatMap { it.measuredIntervals.asReversed() }.take(4).toList()
        }
        val latestRr = intervals.firstOrNull()
        val recentRrSegments = intervals.mapIndexed { idx, ms -> "$ms ms" to (idx == 0) }

        MedZCard(
            modifier = Modifier.fillMaxWidth(),
            containerColor = colors.bentoMint,
            cornerRadius = TrackerInsetCorner
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(iconCircle),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.FavoriteBorder,
                            contentDescription = "R-R interval",
                            tint = colors.inkPrimary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = latestRr?.toString() ?: "—",
                                style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Bold,
                                color = colors.inkPrimary
                            )
                            if (latestRr != null) {
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "ms",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.inkSecondary,
                                    modifier = Modifier.padding(bottom = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = if (latestRr != null) "Latest measured R-R interval" else "Connect a watch that reports R-R intervals",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkSecondary
                        )
                    }
                }
                if (recentRrSegments.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(14.dp))
                    SegmentedMetricStrip(recentRrSegments, inactiveColor = colors.inkPrimary.copy(alpha = 0.16f))
                }
            }
        }
    }
}
