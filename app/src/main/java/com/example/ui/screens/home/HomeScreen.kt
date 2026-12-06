package com.example.ui.screens.home

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bloodtype
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LocalPharmacy
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.NightlightRound
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.components.AppointmentSummaryCard
import com.example.ui.components.PrescriptionSummaryCard
import com.example.ui.components.QuickActionButton
import com.example.ui.components.SectionHeader
import com.example.ui.components.VitalsMetricTile
import com.example.ui.theme.MedicalAmber
import com.example.ui.theme.MedicalBlue
import com.example.ui.theme.MedicalTeal
import com.example.ui.theme.VioletContainer
import com.example.ui.theme.VioletPrimary
import com.example.ui.viewmodel.HomeDashboardData

@Composable
fun HomeScreen(
    dashboardData: HomeDashboardData,
    onNavigateToAssistant: () -> Unit,
    onNavigateToScan: () -> Unit,
    onNavigateToHealth: () -> Unit,
    onNavigateToMedicines: () -> Unit,
    onNavigateToLabTests: () -> Unit,
    onNavigateToRecords: () -> Unit,
    onNavigateToProfile: () -> Unit,
    onNavigateToPrescriptionHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (dashboardData.isLoading && dashboardData.userProfile == null) {
        Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = VioletPrimary)
        }
        return
    }

    val profile = dashboardData.userProfile
    val userName = profile?.fullName?.ifBlank { "Avinash" } ?: "Avinash"
    val latestMetric = dashboardData.latestMetric

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("home_screen_content"),
        contentPadding = PaddingValues(bottom = 32.dp)
    ) {
        // 1. Personalized Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable(onClick = onNavigateToProfile)
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    listOf(VioletPrimary, Color(0xFF9333EA))
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_med_z_fg),
                            contentDescription = "User Avatar",
                            modifier = Modifier.size(36.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Good day,",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MedicalTeal.copy(alpha = 0.12f)
                            ) {
                                Text(
                                    text = "Vitals Normal",
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MedicalTeal,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Text(
                            text = userName,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }

                IconButton(
                    onClick = onNavigateToAssistant,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface)
                        .testTag("home_notifications_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Notifications,
                        contentDescription = "Notifications",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // 2. Prominent AI Assistant Card: "Ask Med Z"
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .clickable(onClick = onNavigateToAssistant)
                    .testTag("ask_med_z_hero_card"),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    VioletPrimary,
                                    Color(0xFF6D28D9),
                                    Color(0xFF4C1D95)
                                )
                            )
                        )
                        .padding(22.dp)
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.2f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AutoAwesome,
                                        contentDescription = "Ask Med Z AI",
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "Ask Med Z",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color.White.copy(alpha = 0.2f)
                            ) {
                                Text(
                                    text = "Gemini 3.1 Flash",
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Text(
                            text = "Need medical guidance, prescription clarity, or symptom check?",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.9f),
                            lineHeight = 20.sp
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        Button(
                            onClick = onNavigateToAssistant,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White,
                                contentColor = VioletPrimary
                            ),
                            elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp),
                            modifier = Modifier.testTag("start_chat_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Start Healthcare Consultation",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
        }

        // 3. Quick Action Grid
        item {
            Spacer(modifier = Modifier.height(12.dp))
            SectionHeader(title = "Quick Actions")

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                QuickActionButton(
                    title = "Scan Rx",
                    subtitle = "Prescription OCR",
                    icon = Icons.Default.CameraAlt,
                    accentColor = VioletPrimary,
                    onClick = onNavigateToScan,
                    modifier = Modifier.weight(1f)
                )
                QuickActionButton(
                    title = "Track Health",
                    subtitle = "Vitals & Stats",
                    icon = Icons.Default.MonitorHeart,
                    accentColor = MedicalTeal,
                    onClick = onNavigateToHealth,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                QuickActionButton(
                    title = "Medicines",
                    subtitle = "Search Catalog",
                    icon = Icons.Default.LocalPharmacy,
                    accentColor = MedicalBlue,
                    onClick = onNavigateToMedicines,
                    modifier = Modifier.weight(1f)
                )
                QuickActionButton(
                    title = "Lab Tests",
                    subtitle = "Diagnostic Labs",
                    icon = Icons.Default.Science,
                    accentColor = MedicalAmber,
                    onClick = onNavigateToLabTests,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 4. Health Overview & Vitals Tiles
        item {
            Spacer(modifier = Modifier.height(16.dp))
            SectionHeader(
                title = "Health Overview",
                actionText = "Log Vitals",
                onActionClick = onNavigateToHealth
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val heartRate = latestMetric?.heartRate?.toString() ?: "72"
                VitalsMetricTile(
                    title = "Heart Rate",
                    value = heartRate,
                    unit = "bpm",
                    statusText = "Resting",
                    icon = Icons.Default.Favorite,
                    accentColor = Color(0xFFEF4444),
                    onClick = onNavigateToHealth,
                    modifier = Modifier.weight(1f)
                )

                val bpSys = latestMetric?.bloodPressureSys ?: 118
                val bpDia = latestMetric?.bloodPressureDia ?: 78
                VitalsMetricTile(
                    title = "Blood Pressure",
                    value = "$bpSys/$bpDia",
                    unit = "mmHg",
                    statusText = "Optimal",
                    icon = Icons.Default.MonitorHeart,
                    accentColor = MedicalTeal,
                    onClick = onNavigateToHealth,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val steps = latestMetric?.steps?.toString() ?: "8,450"
                VitalsMetricTile(
                    title = "Activity Steps",
                    value = steps,
                    unit = "steps",
                    statusText = "Active",
                    icon = Icons.Default.DirectionsWalk,
                    accentColor = VioletPrimary,
                    onClick = onNavigateToHealth,
                    modifier = Modifier.weight(1f)
                )

                val sleep = latestMetric?.sleepHours?.toString() ?: "7.5"
                VitalsMetricTile(
                    title = "Sleep Track",
                    value = sleep,
                    unit = "hrs",
                    statusText = "Deep Rest",
                    icon = Icons.Default.NightlightRound,
                    accentColor = MedicalBlue,
                    onClick = onNavigateToHealth,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 5. Recent Prescriptions Section
        item {
            Spacer(modifier = Modifier.height(16.dp))
            SectionHeader(
                title = "Recent Prescriptions",
                actionText = "View All",
                onActionClick = onNavigateToPrescriptionHistory
            )

            if (dashboardData.recentPrescriptions.isEmpty()) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocalPharmacy,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.outline,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "No prescriptions scanned yet",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = onNavigateToScan,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = VioletPrimary)
                        ) {
                            Text("Scan First Prescription")
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    dashboardData.recentPrescriptions.forEach { rx ->
                        PrescriptionSummaryCard(
                            prescription = rx,
                            onClick = onNavigateToPrescriptionHistory
                        )
                    }
                }
            }
        }

        // 6. Upcoming Appointments Section
        item {
            Spacer(modifier = Modifier.height(16.dp))
            SectionHeader(
                title = "Upcoming Appointments",
                actionText = "All Visits",
                onActionClick = onNavigateToRecords
            )

            if (dashboardData.upcomingAppointments.isEmpty()) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.EventNote,
                            contentDescription = null,
                            tint = MedicalTeal,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "No appointments scheduled",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Book consultations with certified physicians",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    dashboardData.upcomingAppointments.forEach { appt ->
                        AppointmentSummaryCard(
                            appointment = appt,
                            onClick = onNavigateToRecords
                        )
                    }
                }
            }
        }

        // 7. Health Activity & Records Overview
        item {
            Spacer(modifier = Modifier.height(16.dp))
            SectionHeader(
                title = "Health Records & Diagnostic Reports",
                actionText = "Manage",
                onActionClick = onNavigateToRecords
            )

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .clickable(onClick = onNavigateToRecords),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Cloud Medical Records Vault",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = VioletContainer
                        ) {
                            Text(
                                text = "${dashboardData.recentRecords.size} Saved",
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = VioletPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Store lab test results, imaging summaries, immunizations, and doctor notes safely with instant AI insights.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
