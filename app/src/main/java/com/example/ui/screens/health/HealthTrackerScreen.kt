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
import com.example.util.ClinicalEvaluator
import com.example.util.ClinicalSeverity

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HealthTrackerScreen(
    viewModel: HealthViewModel,
    onOpenEcgRecording: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsState()
    val colors = MedZTheme.colors
    var showLogSheet by remember { mutableStateOf(false) }

    val filteredMetrics = remember(state.metricsList, state.selectedRangeDays) {
        ClinicalEvaluator.filterMetricsByDays(state.metricsList, state.selectedRangeDays)
    }
    val latest = filteredMetrics.firstOrNull() ?: state.latestMetric
    val hrList = remember(filteredMetrics) { filteredMetrics.mapNotNull { it.heartRate } }
    val hrMin = hrList.minOrNull()
    val hrMax = hrList.maxOrNull()
    val hrvMs = remember(filteredMetrics) { ClinicalEvaluator.computeHrvSdnnMs(filteredMetrics) }
    val rrMs = remember(latest) { ClinicalEvaluator.computeRrIntervalMs(latest?.heartRate) }
    val stress = remember(latest, hrvMs) { ClinicalEvaluator.evaluateStress(latest?.heartRate, hrvMs) }
    val insightText = remember(filteredMetrics, state.userAge) {
        ClinicalEvaluator.computeInsightMessage(filteredMetrics, state.userAge)
    }
    val timeBuckets = remember(filteredMetrics) {
        ClinicalEvaluator.buildTimeOfDayBuckets(filteredMetrics)
    }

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
            // 1. Top Bar: Measure ECG button, Title, Log Vitals button
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RoundIconButton(
                        icon = Icons.Outlined.FavoriteBorder,
                        contentDescription = "Open ECG Recording",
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

            // 2. Editorial Weekly Summary Header (Reference 2 Right Screen)
            item {
                Column {
                    Text(
                        text = "Hi, ${state.firstName}!",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.inkPrimary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (state.selectedRangeDays == 7) {
                            "Here's your weekly summary"
                        } else {
                            "Here's your 30-day summary"
                        },
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.inkSecondary
                    )
                }
            }

            // 3. 7D / 30D Segmented Control
            item {
                MedZSegmentedControl(
                    options = listOf("7D", "30D"),
                    selectedIndex = if (state.selectedRangeDays == 7) 0 else 1,
                    onSelect = { idx -> viewModel.setRangeDays(if (idx == 0) 7 else 30) },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Friendly error state with retry
            if (state.errorMessage != null) {
                item {
                    ErrorRetryCard(
                        message = state.errorMessage ?: "Unable to sync health data.",
                        onRetry = { viewModel.refresh() }
                    )
                }
            }

            // Skeleton Loading State
            if (state.isLoading && state.metricsList.isEmpty()) {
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
                // 4. Giant Heart Rate Number + Real Min/Max Range
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Row(verticalAlignment = Alignment.Top) {
                            if (latest?.heartRate != null) {
                                AnimatedVitalNumber(
                                    targetValue = latest.heartRate,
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
                                text = "No readings",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.inkMuted,
                                modifier = Modifier.padding(bottom = 12.dp)
                            )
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
                                        text = "ms",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.inkSecondary
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                            if (hrList.isEmpty()) {
                                EmptyStateCard(
                                    title = "No heart rate data in this period",
                                    subtitle = "Log your heart rate or run a 30s pulse measurement to plot daily distribution.",
                                    actionLabel = "Measure Pulse",
                                    onActionClick = onOpenEcgRecording,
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

                // 6. Stress Level + R-R Interval Pair (Reference 2 Right Screen)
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
                                        text = "ms",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.inkSecondary,
                                        modifier = Modifier.padding(bottom = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // 7. Vibrant Orange Computed Insight Banner (Reference 2 Right Screen)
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

                // 8. Core Vitals Stat Tiles (Blood Pressure, Glucose, Weight, Sleep, Steps, Hydration)
                item {
                    Text(
                        text = "Body Metrics",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = colors.inkPrimary
                    )
                }

                item {
                    val bpAssessment = ClinicalEvaluator.evaluateBloodPressure(latest?.bloodPressureSys, latest?.bloodPressureDia)
                    val glucoseAssessment = ClinicalEvaluator.evaluateBloodSugar(latest?.bloodSugar)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        StatTile(
                            label = "Blood Pressure",
                            value = if (latest?.bloodPressureSys != null && latest.bloodPressureDia != null) {
                                "${latest.bloodPressureSys}/${latest.bloodPressureDia}"
                            } else "—",
                            unit = if (latest?.bloodPressureSys != null) "mmHg" else "",
                            statusLabel = bpAssessment.label,
                            statusColor = severityColor(bpAssessment.severity),
                            icon = Icons.Outlined.MonitorHeart,
                            containerColor = colors.bentoSky,
                            onClick = { showLogSheet = true },
                            modifier = Modifier.weight(1f)
                        )
                        StatTile(
                            label = "Glucose",
                            value = latest?.bloodSugar?.toString() ?: "—",
                            unit = if (latest?.bloodSugar != null) "mg/dL" else "",
                            statusLabel = glucoseAssessment.label,
                            statusColor = severityColor(glucoseAssessment.severity),
                            icon = Icons.Outlined.Bloodtype,
                            containerColor = colors.bentoMint,
                            onClick = { showLogSheet = true },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                item {
                    val sleepAssessment = ClinicalEvaluator.evaluateSleep(latest?.sleepHours)
                    val stepsAssessment = ClinicalEvaluator.evaluateSteps(latest?.steps)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        StatTile(
                            label = "Sleep",
                            value = latest?.sleepHours?.let { String.format("%.1f", it) } ?: "—",
                            unit = if (latest?.sleepHours != null) "hrs" else "",
                            statusLabel = sleepAssessment.label,
                            statusColor = severityColor(sleepAssessment.severity),
                            icon = Icons.Outlined.Bedtime,
                            containerColor = colors.bentoButter,
                            onClick = { showLogSheet = true },
                            modifier = Modifier.weight(1f)
                        )
                        StatTile(
                            label = "Steps",
                            value = latest?.steps?.toString() ?: "—",
                            unit = if (latest?.steps != null) "steps" else "",
                            statusLabel = stepsAssessment.label,
                            statusColor = severityColor(stepsAssessment.severity),
                            icon = Icons.AutoMirrored.Outlined.DirectionsWalk,
                            containerColor = colors.cardSurface,
                            onClick = { showLogSheet = true },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        StatTile(
                            label = "Weight",
                            value = latest?.weightKg?.let { String.format("%.1f", it) } ?: "—",
                            unit = if (latest?.weightKg != null) "kg" else "",
                            statusLabel = if (latest?.weightKg != null) "Logged" else "Not logged",
                            statusColor = colors.inkSecondary,
                            icon = Icons.Outlined.MonitorWeight,
                            containerColor = colors.cardSurface,
                            onClick = { showLogSheet = true },
                            modifier = Modifier.weight(1f)
                        )
                        StatTile(
                            label = "Hydration",
                            value = latest?.waterMl?.toString() ?: "—",
                            unit = if (latest?.waterMl != null) "mL" else "",
                            statusLabel = if ((latest?.waterMl ?: 0) >= 2000) "Hydrated" else if (latest?.waterMl != null) "Low" else "Not logged",
                            statusColor = if ((latest?.waterMl ?: 0) >= 2000) colors.statusGood else colors.inkSecondary,
                            icon = Icons.Outlined.WaterDrop,
                            containerColor = colors.cardSurface,
                            onClick = { showLogSheet = true },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Empty CTA if literally no vitals logged yet
                if (state.metricsList.isEmpty()) {
                    item {
                        EmptyStateCard(
                            title = "Start tracking your real vitals",
                            subtitle = "Every metric, status badge, and insight is computed from your actual readings.",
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
            isSaving = state.isSaving,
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

    val hasAnyValue = listOf(hrText, sysText, diaText, sugarText, sleepText, stepsText, waterText, weightText)
        .any { it.isNotBlank() }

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
                text = "Enter one or more measurements to save to your health timeline.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkSecondary
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = hrText,
                    onValueChange = { hrText = it.filter(Char::isDigit) },
                    label = { Text("Heart Rate (bpm)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f).testTag("input_heart_rate")
                )
                OutlinedTextField(
                    value = sugarText,
                    onValueChange = { sugarText = it.filter(Char::isDigit) },
                    label = { Text("Glucose (mg/dL)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = sysText,
                    onValueChange = { sysText = it.filter(Char::isDigit) },
                    label = { Text("BP Systolic") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = diaText,
                    onValueChange = { diaText = it.filter(Char::isDigit) },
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
                    onValueChange = { sleepText = it },
                    label = { Text("Sleep (hrs)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = stepsText,
                    onValueChange = { stepsText = it.filter(Char::isDigit) },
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
                    onValueChange = { weightText = it },
                    label = { Text("Weight (kg)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = waterText,
                    onValueChange = { waterText = it.filter(Char::isDigit) },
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
                    onSave(
                        hrText.toIntOrNull()?.coerceIn(30, 250),
                        sysText.toIntOrNull()?.coerceIn(50, 300),
                        diaText.toIntOrNull()?.coerceIn(30, 200),
                        sugarText.toIntOrNull()?.coerceIn(20, 800),
                        sleepText.toDoubleOrNull()?.coerceIn(0.0, 24.0),
                        stepsText.toIntOrNull()?.coerceIn(0, 100000),
                        waterText.toIntOrNull()?.coerceIn(0, 15000),
                        weightText.toDoubleOrNull()?.coerceIn(1.0, 500.0)
                    )
                },
                enabled = hasAnyValue && !isSaving,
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
