package com.example.ui.screens.health

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DirectionsWalk
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Bloodtype
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.MonitorWeight
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.example.ui.components.AnimatedVitalNumber
import com.example.ui.components.DotBarChart
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorRetryCard
import com.example.ui.components.MedZCard
import com.example.ui.components.MedZSegmentedControl
import com.example.ui.components.RoundIconButton
import com.example.ui.components.SkeletonBox
import com.example.ui.components.StatTile
import com.example.ui.theme.MedZRadii
import com.example.ui.theme.MedZTheme
import com.example.ui.viewmodel.HealthViewModel
import com.example.util.AppSettingsState
import com.example.util.ClinicalEvaluator
import com.example.util.ClinicalSeverity
import com.example.util.GlucoseUnit
import com.example.util.UnitConverter
import com.example.util.VitalsValidator
import com.example.util.WeightUnit
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HealthTrackerScreen(
    viewModel: HealthViewModel,
    settings: AppSettingsState,
    onOpenEcgRecording: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val state by viewModel.sharedState.collectAsState()
    val controls by viewModel.controls.collectAsState()
    val colors = MedZTheme.colors
    var showLogSheet by remember { mutableStateOf(false) }

    // All range-based HR stats derive strictly from the same filteredMetrics slice (zero mismatch)
    val filteredMetrics = remember(state.metrics, controls.selectedRangeDays) {
        state.metricsInRange(controls.selectedRangeDays)
    }
    val latestHrInRange = remember(filteredMetrics) {
        filteredMetrics.firstOrNull { it.heartRate != null }
    }
    val hrList = remember(filteredMetrics) {
        filteredMetrics.mapNotNull { it.heartRate }
    }
    val hrMin = hrList.minOrNull()
    val hrMax = hrList.maxOrNull()
    val hrvMs = remember(filteredMetrics) {
        ClinicalEvaluator.computeHrvSdnnMs(filteredMetrics)
    }
    val rrMs = remember(latestHrInRange) {
        ClinicalEvaluator.computeRrIntervalMs(latestHrInRange?.heartRate)
    }
    val stress = remember(latestHrInRange, hrvMs) {
        ClinicalEvaluator.evaluateStress(latestHrInRange?.heartRate, hrvMs)
    }
    val insightText = remember(filteredMetrics, state.userProfile?.age) {
        ClinicalEvaluator.computeInsightMessage(filteredMetrics, state.userProfile?.age)
    }
    val timeBuckets = remember(filteredMetrics) {
        ClinicalEvaluator.buildTimeOfDayBuckets(filteredMetrics)
    }
    val streakDays = remember(state.metrics) {
        ClinicalEvaluator.computeLoggingStreakDays(state.metrics)
    }

    // Per-metric latest real readings from SharedHealthState
    val bpMetric = state.latestBpMetric
    val glucoseMetric = state.latestGlucoseMetric
    val sleepMetric = state.latestSleepMetric
    val stepsMetric = state.latestStepsMetric
    val weightMetric = state.latestWeightMetric
    val waterMetric = state.latestWaterMetric

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.backgroundBrush)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .testTag("health_tracker_list"),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // 1. Top Bar: Pulse Timer button, Title, Log Vitals button
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RoundIconButton(
                        icon = Icons.Outlined.FavoriteBorder,
                        contentDescription = "Open Pulse Timer",
                        onClick = onOpenEcgRecording,
                        modifier = Modifier.testTag("health_open_ecg_button")
                    )
                    Text(
                        text = "Heart Rate",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.inkPrimary
                    )
                    RoundIconButton(
                        icon = Icons.Rounded.Add,
                        contentDescription = "Log Vitals",
                        onClick = { showLogSheet = true },
                        containerColor = colors.tabActiveBg,
                        iconTint = colors.tabActiveIcon,
                        modifier = Modifier.testTag("health_log_vitals_button")
                    )
                }
            }

            // 2. Editorial Weekly Summary Header + Real Logging Streak
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Hi, ${state.firstName}!",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.inkPrimary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (controls.selectedRangeDays == 7) {
                                "Here's your weekly summary"
                            } else {
                                "Here's your 30-day summary"
                            },
                            style = MaterialTheme.typography.headlineMedium,
                            color = colors.inkSecondary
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
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = colors.inkPrimary
                            )
                        }
                    }
                }
            }

            // 3. 7D / 30D Segmented Control
            item {
                MedZSegmentedControl(
                    options = listOf("7D", "30D"),
                    selectedIndex = if (controls.selectedRangeDays == 7) 0 else 1,
                    onSelect = { idx -> viewModel.setRangeDays(if (idx == 0) 7 else 30) },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Friendly error state with retry
            val errorMsg = controls.actionError ?: state.errorMessage
            if (errorMsg != null) {
                item {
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
                item {
                    SkeletonBox(modifier = Modifier.fillMaxWidth().height(80.dp), cornerRadius = 20.dp)
                }
                item {
                    SkeletonBox(modifier = Modifier.fillMaxWidth().height(210.dp), cornerRadius = MedZRadii.card)
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        SkeletonBox(modifier = Modifier.weight(1f).height(120.dp), cornerRadius = MedZRadii.tile)
                        SkeletonBox(modifier = Modifier.weight(1f).height(120.dp), cornerRadius = MedZRadii.tile)
                    }
                }
            } else {
                // 4. Giant Heart Rate Number + Real Min/Max Range (strictly from filteredMetrics)
                item {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Row(verticalAlignment = Alignment.Top) {
                                if (latestHrInRange?.heartRate != null) {
                                    AnimatedVitalNumber(
                                        targetValue = latestHrInRange.heartRate,
                                        style = MaterialTheme.typography.displayLarge,
                                        color = colors.inkPrimary
                                    )
                                } else {
                                    Text(
                                        text = "—",
                                        style = MaterialTheme.typography.displayLarge,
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
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(bottom = 10.dp)
                                ) {
                                    Text(
                                        text = "$hrMax",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.inkPrimary
                                    )
                                    Text(
                                        text = "Max",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.inkSecondary
                                    )
                                    Text(
                                        text = "$hrMin",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.inkPrimary
                                    )
                                    Text(
                                        text = "Min",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.inkSecondary
                                    )
                                }
                            } else {
                                Text(
                                    text = "No readings in ${controls.selectedRangeDays}D",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.inkMuted,
                                    modifier = Modifier.padding(bottom = 12.dp)
                                )
                            }
                        }
                        if (latestHrInRange != null) {
                            val updated = ClinicalEvaluator.relativeTimeLabel(latestHrInRange.createdAt, latestHrInRange.date)
                            if (updated.isNotBlank()) {
                                Text(
                                    text = "Last updated $updated • Manual log",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.inkMuted
                                )
                            }
                        }
                    }
                }

                // 5. Heart Rate Variability Dot-Bar Chart Card (12am to 8pm)
                item {
                    MedZCard(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = colors.cardSurface,
                        cornerRadius = MedZRadii.card
                    ) {
                        Column(modifier = Modifier.padding(20.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Heart Rate Variability",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.inkPrimary
                                )
                                Row(verticalAlignment = Alignment.Bottom) {
                                    Text(
                                        text = hrvMs?.toString() ?: "—",
                                        style = MaterialTheme.typography.titleLarge,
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
                            Spacer(modifier = Modifier.height(16.dp))
                            if (hrList.isEmpty()) {
                                EmptyStateCard(
                                    title = "No heart rate data in this period",
                                    subtitle = "Log your heart rate or run a manual pulse check to plot daily distribution.",
                                    actionLabel = "Log Heart Rate",
                                    onActionClick = { showLogSheet = true },
                                    showIllustration = false
                                )
                            } else {
                                DotBarChart(
                                    bucketValues = timeBuckets,
                                    accentColor = colors.accent
                                )
                            }
                        }
                    }
                }

                // 6. Stress Level + R-R Interval Pair
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        MedZCard(
                            modifier = Modifier.weight(1f),
                            containerColor = colors.cardSurface,
                            cornerRadius = MedZRadii.tile
                        ) {
                            Column(modifier = Modifier.padding(18.dp)) {
                                Text(
                                    text = "Stress Level",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.inkSecondary
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = stress.label,
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.inkPrimary
                                )
                            }
                        }

                        MedZCard(
                            modifier = Modifier.weight(1f),
                            containerColor = colors.cardSurface,
                            cornerRadius = MedZRadii.tile
                        ) {
                            Column(modifier = Modifier.padding(18.dp)) {
                                Text(
                                    text = "R-R Interval",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.inkSecondary
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(verticalAlignment = Alignment.Bottom) {
                                    Text(
                                        text = rrMs?.toString() ?: "—",
                                        style = MaterialTheme.typography.headlineMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.inkPrimary
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (rrMs != null) "ms" else "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.inkSecondary,
                                        modifier = Modifier.padding(bottom = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // 7. Vibrant Orange Computed Insight Banner (only shown when real HR readings exist)
                if (insightText != null) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(MedZRadii.tile))
                                .background(colors.accent)
                                .padding(horizontal = 18.dp, vertical = 16.dp)
                                .testTag("health_insight_banner")
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Outlined.Info,
                                    contentDescription = "Clinical insight",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = insightText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }

                // 8. Core Vitals Stat Tiles (respecting selected units + showing relative timestamps)
                item {
                    Text(
                        text = "Body Metrics",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = colors.inkPrimary
                    )
                }

                item {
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
                            footerLabel = bpMetric?.let { "Updated ${ClinicalEvaluator.relativeTimeLabel(it.createdAt, it.date)}" },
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
                            footerLabel = glucoseMetric?.let { "Updated ${ClinicalEvaluator.relativeTimeLabel(it.createdAt, it.date)}" },
                            icon = Icons.Outlined.Bloodtype,
                            containerColor = colors.bentoMint,
                            onClick = { showLogSheet = true },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                item {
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
                            footerLabel = sleepMetric?.let { "Updated ${ClinicalEvaluator.relativeTimeLabel(it.createdAt, it.date)}" },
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
                            footerLabel = stepsMetric?.let { "Updated ${ClinicalEvaluator.relativeTimeLabel(it.createdAt, it.date)}" },
                            icon = Icons.AutoMirrored.Outlined.DirectionsWalk,
                            containerColor = colors.cardSurface,
                            onClick = { showLogSheet = true },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                item {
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
                            footerLabel = weightMetric?.let { "Updated ${ClinicalEvaluator.relativeTimeLabel(it.createdAt, it.date)}" },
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
                            footerLabel = waterMetric?.let { "Updated ${ClinicalEvaluator.relativeTimeLabel(it.createdAt, it.date)}" },
                            icon = Icons.Outlined.WaterDrop,
                            containerColor = colors.cardSurface,
                            onClick = { showLogSheet = true },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Empty CTA if no vitals logged yet
                if (state.metrics.isEmpty()) {
                    item {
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

            Button(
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
                shape = RoundedCornerShape(MedZRadii.chip),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.tabActiveBg,
                    contentColor = colors.tabActiveIcon
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("save_vitals_button")
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = colors.tabActiveIcon,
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
