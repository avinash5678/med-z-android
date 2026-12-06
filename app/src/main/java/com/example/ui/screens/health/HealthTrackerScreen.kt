package com.example.ui.screens.health

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bloodtype
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.NightlightRound
import androidx.compose.material.icons.filled.Scale
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.HealthMetric
import com.example.ui.components.SectionHeader
import com.example.ui.theme.MedicalAmber
import com.example.ui.theme.MedicalBlue
import com.example.ui.theme.MedicalTeal
import com.example.ui.theme.VioletContainer
import com.example.ui.theme.VioletPrimary
import com.example.ui.viewmodel.HealthViewModel

@Composable
fun HealthTrackerScreen(
    viewModel: HealthViewModel,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsState()
    var showLogDialog by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showLogDialog = true },
                containerColor = VioletPrimary,
                contentColor = Color.White,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.testTag("log_vitals_fab")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(imageVector = Icons.Default.Add, contentDescription = "Log Vitals")
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Log Vitals", fontWeight = FontWeight.Bold)
                }
            }
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentPadding = PaddingValues(bottom = 80.dp)
        ) {
            // Screen Header
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 16.dp)
                ) {
                    Text(
                        text = "Health Tracker",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Continuous vitals logging & lifestyle health metrics",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Summary Progress Dashboard
            item {
                val latest = state.latestMetric
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Text(
                            text = "Daily Lifestyle Goals",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(16.dp))

                        // Steps Progress (Target 10,000)
                        val steps = latest?.steps ?: 8450
                        GoalProgressBar(
                            title = "Daily Steps",
                            current = steps,
                            target = 10000,
                            unit = "steps",
                            color = VioletPrimary,
                            icon = Icons.Default.DirectionsWalk
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        // Water Progress (Target 2,500ml)
                        val water = latest?.waterMl ?: 2200
                        GoalProgressBar(
                            title = "Hydration Intake",
                            current = water,
                            target = 2500,
                            unit = "ml",
                            color = MedicalBlue,
                            icon = Icons.Default.WaterDrop
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        // Sleep Progress (Target 8 hours)
                        val sleep = latest?.sleepHours ?: 7.5
                        GoalProgressBar(
                            title = "Sleep Duration",
                            current = (sleep * 10).toInt(),
                            target = 80,
                            unit = "hrs",
                            displayValue = "$sleep / 8.0 hrs",
                            color = MedicalTeal,
                            icon = Icons.Default.NightlightRound
                        )
                    }
                }
            }

            // Vitals Grid
            item {
                Spacer(modifier = Modifier.height(16.dp))
                SectionHeader(title = "Clinical Vitals")

                val latest = state.latestMetric
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        VitalDetailCard(
                            title = "Heart Rate",
                            value = "${latest?.heartRate ?: 72}",
                            unit = "bpm",
                            reference = "Normal (60-100)",
                            icon = Icons.Default.Favorite,
                            color = Color(0xFFEF4444),
                            modifier = Modifier.weight(1f)
                        )
                        VitalDetailCard(
                            title = "Blood Pressure",
                            value = "${latest?.bloodPressureSys ?: 118}/${latest?.bloodPressureDia ?: 78}",
                            unit = "mmHg",
                            reference = "Optimal (<120/80)",
                            icon = Icons.Default.MonitorHeart,
                            color = MedicalTeal,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        VitalDetailCard(
                            title = "Blood Glucose",
                            value = "${latest?.bloodSugar ?: 95}",
                            unit = "mg/dL",
                            reference = "Fasting (<100)",
                            icon = Icons.Default.Bloodtype,
                            color = MedicalAmber,
                            modifier = Modifier.weight(1f)
                        )
                        VitalDetailCard(
                            title = "Body Weight",
                            value = "${latest?.weightKg ?: 68.5}",
                            unit = "kg",
                            reference = "BMI Normal Range",
                            icon = Icons.Default.Scale,
                            color = VioletPrimary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Vitals Log History
            item {
                Spacer(modifier = Modifier.height(20.dp))
                SectionHeader(title = "Recent Logs History")
            }

            if (state.metricsList.isEmpty()) {
                item {
                    Text(
                        text = "No recorded logs yet. Tap '+ Log Vitals' to add your first reading.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
                    )
                }
            } else {
                items(state.metricsList) { metric ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Vitals Entry (${metric.date})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "HR: ${metric.heartRate ?: "-"} bpm • BP: ${metric.bloodPressureSys ?: "-"}/${metric.bloodPressureDia ?: "-"} • Sugar: ${metric.bloodSugar ?: "-"} mg/dL",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = VioletContainer
                            ) {
                                Text(
                                    text = "${metric.steps ?: 0} steps",
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VioletPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showLogDialog) {
        LogVitalsDialog(
            isSaving = state.isSaving,
            onDismiss = { showLogDialog = false },
            onConfirm = { hr, sys, dia, sugar, sleep, steps, water, weight ->
                viewModel.logVitals(hr, sys, dia, sugar, sleep, steps, water, weight) {
                    showLogDialog = false
                }
            }
        )
    }
}

@Composable
private fun GoalProgressBar(
    title: String,
    current: Int,
    target: Int,
    unit: String,
    displayValue: String? = null,
    color: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector
) {
    val progress = (current.toFloat() / target.toFloat()).coerceIn(0f, 1f)
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Text(
                text = displayValue ?: "$current / $target $unit",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Medium
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(CircleShape),
            color = color,
            trackColor = color.copy(alpha = 0.15f)
        )
    }
}

@Composable
private fun VitalDetailCard(
    title: String,
    value: String,
    unit: String,
    reference: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    color: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(color.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = unit,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = reference,
                style = MaterialTheme.typography.labelSmall,
                color = color,
                fontSize = 10.sp
            )
        }
    }
}

@Composable
fun LogVitalsDialog(
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (
        heartRate: Int?,
        sys: Int?,
        dia: Int?,
        sugar: Int?,
        sleep: Double?,
        steps: Int?,
        water: Int?,
        weight: Double?
    ) -> Unit
) {
    var hrText by remember { mutableStateOf("74") }
    var sysText by remember { mutableStateOf("120") }
    var diaText by remember { mutableStateOf("80") }
    var sugarText by remember { mutableStateOf("96") }
    var sleepText by remember { mutableStateOf("8.0") }
    var stepsText by remember { mutableStateOf("6500") }
    var waterText by remember { mutableStateOf("2000") }
    var weightText by remember { mutableStateOf("68.0") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Log New Vitals", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = hrText,
                        onValueChange = { hrText = it },
                        label = { Text("Heart Rate (bpm)") },
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = sugarText,
                        onValueChange = { sugarText = it },
                        label = { Text("Sugar (mg/dL)") },
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = sysText,
                        onValueChange = { sysText = it },
                        label = { Text("BP Systolic") },
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = diaText,
                        onValueChange = { diaText = it },
                        label = { Text("BP Diastolic") },
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = stepsText,
                        onValueChange = { stepsText = it },
                        label = { Text("Steps") },
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = sleepText,
                        onValueChange = { sleepText = it },
                        label = { Text("Sleep (hours)") },
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = waterText,
                        onValueChange = { waterText = it },
                        label = { Text("Water (ml)") },
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = weightText,
                        onValueChange = { weightText = it },
                        label = { Text("Weight (kg)") },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(
                        hrText.toIntOrNull(),
                        sysText.toIntOrNull(),
                        diaText.toIntOrNull(),
                        sugarText.toIntOrNull(),
                        sleepText.toDoubleOrNull(),
                        stepsText.toIntOrNull(),
                        waterText.toIntOrNull(),
                        weightText.toDoubleOrNull()
                    )
                },
                enabled = !isSaving,
                colors = ButtonDefaults.buttonColors(containerColor = VioletPrimary)
            ) {
                if (isSaving) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.White)
                } else {
                    Text("Save to Cloud")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
