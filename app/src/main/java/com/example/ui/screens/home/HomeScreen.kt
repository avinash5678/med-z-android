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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Biotech
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Medication
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.Appointment
import com.example.data.model.Prescription
import com.example.ui.components.AnimatedVitalNumber
import com.example.ui.components.BentoTile
import com.example.ui.components.EcgWaveformCanvas
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorRetryCard
import com.example.ui.components.MedZCard
import com.example.ui.components.RoundIconButton
import com.example.ui.components.SkeletonBox
import com.example.ui.components.UserAvatar
import com.example.ui.theme.MedZRadii
import com.example.ui.theme.MedZTheme
import com.example.ui.theme.MedZVisualTheme
import com.example.ui.viewmodel.HomeDashboardData
import com.example.util.ClinicalEvaluator
import com.example.util.ClinicalSeverity

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    dashboardData: HomeDashboardData,
    onToggleTheme: () -> Unit,
    onRetry: () -> Unit,
    onNavigateToAssistant: () -> Unit,
    onNavigateToScan: () -> Unit,
    onNavigateToHealth: () -> Unit,
    onNavigateToEcg: () -> Unit,
    onNavigateToMedicines: () -> Unit,
    onNavigateToLabTests: () -> Unit,
    onNavigateToRecords: () -> Unit,
    onNavigateToProfile: () -> Unit,
    onNavigateToPrescriptionHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MedZTheme.colors
    var showNotificationsSheet by remember { mutableStateOf(false) }

    val latestMetric = dashboardData.latestMetric
    val overallStatus = remember(latestMetric) { ClinicalEvaluator.overallVitalsStatus(latestMetric) }
    val computedHrv = remember(dashboardData.allMetrics) { ClinicalEvaluator.computeHrvSdnnMs(dashboardData.allMetrics) }
    val nextAppointment = dashboardData.upcomingAppointments.firstOrNull()
    val hasNotificationDot = nextAppointment != null || dashboardData.recentPrescriptions.any { it.status == "active" }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.backgroundBrush)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .testTag("home_screen_list"),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // 1. Editorial Header: Avatar + Greeting + Theme Toggle & Bell
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(MedZRadii.chip))
                            .clickable(onClick = onNavigateToProfile)
                            .padding(end = 8.dp)
                    ) {
                        UserAvatar(
                            photoUrl = dashboardData.authPhotoUrl,
                            displayName = dashboardData.fullDisplayName,
                            size = 44.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Hello, ${dashboardData.firstName}!",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        RoundIconButton(
                            icon = Icons.Outlined.Palette,
                            contentDescription = "Switch visual theme",
                            onClick = onToggleTheme,
                            modifier = Modifier.testTag("home_theme_toggle_button")
                        )
                        RoundIconButton(
                            icon = Icons.Outlined.Notifications,
                            contentDescription = "Health reminders",
                            onClick = { showNotificationsSheet = true },
                            showNotificationDot = hasNotificationDot,
                            modifier = Modifier.testTag("home_notifications_button")
                        )
                    }
                }
            }

            // 2. Huge Editorial Headline
            item {
                Column {
                    Text(
                        text = "Tracking\nyour health",
                        style = MaterialTheme.typography.displayMedium,
                        color = colors.inkPrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (colors.visualTheme == MedZVisualTheme.PASTEL) {
                            "Pastel Bento • Tap palette icon to switch style"
                        } else {
                            "Minimal Orange • Tap palette icon to switch style"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary
                    )
                }
            }

            // Friendly error banner with retry
            if (dashboardData.errorMessage != null) {
                item {
                    ErrorRetryCard(
                        message = dashboardData.errorMessage,
                        onRetry = onRetry
                    )
                }
            }

            // 3. Loading Skeleton OR Hero Anatomical 3D Heart with Floating Glass Cards
            if (dashboardData.isLoading && latestMetric == null && dashboardData.recentPrescriptions.isEmpty()) {
                item {
                    SkeletonBox(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(310.dp),
                        cornerRadius = MedZRadii.hero
                    )
                }
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SkeletonBox(modifier = Modifier.weight(1f).height(132.dp), cornerRadius = MedZRadii.card)
                        SkeletonBox(modifier = Modifier.weight(1f).height(132.dp), cornerRadius = MedZRadii.card)
                    }
                }
            } else {
                item {
                    HeartHeroStage(
                        heartRate = latestMetric?.heartRate,
                        bpSys = latestMetric?.bloodPressureSys,
                        bpDia = latestMetric?.bloodPressureDia,
                        computedHrvMs = computedHrv,
                        overallStatusLabel = overallStatus.label,
                        overallStatusSeverity = overallStatus.severity,
                        onMeasureClick = onNavigateToEcg,
                        onHealthClick = onNavigateToHealth
                    )
                }

                // 4. Pastel Bento Grid of Quick Actions (Scan Rx, Track Health, Medicines, Lab Tests)
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            BentoTile(
                                title = "Scan Rx",
                                subtitle = "AI parser",
                                icon = Icons.Outlined.DocumentScanner,
                                containerColor = colors.bentoMint,
                                onClick = onNavigateToScan,
                                modifier = Modifier.weight(1f)
                            )
                            BentoTile(
                                title = "Track Health",
                                subtitle = "Vitals & trends",
                                icon = Icons.Outlined.MonitorHeart,
                                containerColor = colors.bentoSky,
                                onClick = onNavigateToHealth,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            BentoTile(
                                title = "Medicines",
                                subtitle = "Drug guide",
                                icon = Icons.Outlined.Medication,
                                containerColor = colors.bentoButter,
                                onClick = onNavigateToMedicines,
                                modifier = Modifier.weight(1f)
                            )
                            BentoTile(
                                title = "Lab Tests",
                                subtitle = "Diagnostics",
                                icon = Icons.Outlined.Biotech,
                                containerColor = colors.bentoGray,
                                onClick = onNavigateToLabTests,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // 5. Yellow Pill Doctor Strip Card (Real upcoming appointment OR clean empty CTA)
                item {
                    DoctorStripCard(
                        appointment = nextAppointment,
                        onChatClick = onNavigateToAssistant,
                        onOpenRecords = onNavigateToRecords
                    )
                }

                // 6. Recent Prescriptions Section
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Recent Prescriptions",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = colors.inkPrimary
                        )
                        Text(
                            text = "See all",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.accent,
                            modifier = Modifier
                                .clip(RoundedCornerShape(MedZRadii.chip))
                                .clickable(onClick = onNavigateToPrescriptionHistory)
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                if (dashboardData.recentPrescriptions.isEmpty()) {
                    item {
                        EmptyStateCard(
                            title = "No prescriptions yet",
                            subtitle = "Scan a prescription slip or note to extract dosages automatically.",
                            actionLabel = "Scan Prescription",
                            onActionClick = onNavigateToScan,
                            showIllustration = false
                        )
                    }
                } else {
                    items(dashboardData.recentPrescriptions, key = { it.id.ifBlank { it.hashCode() } }) { rx ->
                        EditorialPrescriptionRow(
                            prescription = rx,
                            onClick = onNavigateToPrescriptionHistory
                        )
                    }
                }
            }
        }
    }

    if (showNotificationsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showNotificationsSheet = false },
            containerColor = colors.cardSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 12.dp)
            ) {
                Text(
                    text = "Health Reminders",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.inkPrimary
                )
                Spacer(modifier = Modifier.height(14.dp))
                if (nextAppointment == null && dashboardData.recentPrescriptions.isEmpty()) {
                    Text(
                        text = "You're all caught up. Upcoming appointments and active prescriptions will appear here.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.inkSecondary
                    )
                } else {
                    if (nextAppointment != null) {
                        MedZCard(
                            containerColor = colors.bentoMint,
                            cornerRadius = 20.dp,
                            onClick = {
                                showNotificationsSheet = false
                                onNavigateToRecords()
                            }
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = "Upcoming Visit • ${nextAppointment.date} ${nextAppointment.time}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.inkSecondary
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = nextAppointment.doctorName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.inkPrimary
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                    dashboardData.recentPrescriptions.filter { it.status == "active" }.take(2).forEach { rx ->
                        MedZCard(
                            containerColor = colors.bentoGray,
                            cornerRadius = 20.dp,
                            onClick = {
                                showNotificationsSheet = false
                                onNavigateToPrescriptionHistory()
                            }
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = "Active Prescription",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.accent
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = rx.diagnosis ?: rx.doctorName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.inkPrimary
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun HeartHeroStage(
    heartRate: Int?,
    bpSys: Int?,
    bpDia: Int?,
    computedHrvMs: Int?,
    overallStatusLabel: String,
    overallStatusSeverity: ClinicalSeverity,
    onMeasureClick: () -> Unit,
    onHealthClick: () -> Unit
) {
    val colors = MedZTheme.colors
    val stageBg = if (colors.isDark) {
        colors.cardSurface
    } else if (colors.visualTheme == MedZVisualTheme.PASTEL) {
        colors.bentoMint
    } else {
        Color(0xFFF3F3F5)
    }

    val statusColor = when (overallStatusSeverity) {
        ClinicalSeverity.GOOD -> colors.statusGood
        ClinicalSeverity.CAUTION -> colors.statusCaution
        ClinicalSeverity.ALERT -> colors.danger
        ClinicalSeverity.NEUTRAL -> colors.inkSecondary
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(336.dp)
            .clip(RoundedCornerShape(MedZRadii.hero))
            .background(stageBg)
            .testTag("home_heart_hero_stage")
    ) {
        // 3D Anatomical Heart Studio Render
        Image(
            painter = painterResource(id = R.drawable.img_heart_hero_1796569738601),
            contentDescription = "3D anatomical heart visual",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = 28.dp)
        )

        // Subtle scrim at top and bottom so floating glass cards pop cleanly
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to stageBg.copy(alpha = 0.25f),
                        0.55f to Color.Transparent,
                        1f to stageBg.copy(alpha = 0.72f)
                    )
                )
        )

        // Top overlay chips: Computed Status + Measure Heart Rate action
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(MedZRadii.chip))
                    .background(colors.cardGlass)
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(statusColor)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = overallStatusLabel,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.inkPrimary
                )
            }

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(MedZRadii.chip))
                    .background(colors.tabActiveBg)
                    .clickable(onClick = onMeasureClick)
                    .padding(horizontal = 14.dp, vertical = 8.dp)
                    .testTag("home_measure_ecg_button"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.FavoriteBorder,
                    contentDescription = "Measure ECG",
                    tint = colors.tabActiveIcon,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Measure",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.tabActiveIcon
                )
            }
        }

        // Bottom Floating Translucent Glass Cards (Reference 2 center screen)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            // Left floating glass card: Latest Heart Rate + Mini ECG line
            MedZCard(
                modifier = Modifier.weight(1f),
                containerColor = colors.cardGlass,
                cornerRadius = 22.dp,
                onClick = onMeasureClick
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "ECG",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.inkSecondary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        if (heartRate != null) {
                            AnimatedVitalNumber(
                                targetValue = heartRate,
                                style = MaterialTheme.typography.headlineMedium,
                                color = colors.inkPrimary
                            )
                        } else {
                            Text(
                                text = "—",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.inkPrimary
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "bpm",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkSecondary,
                            modifier = Modifier.padding(bottom = 3.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    EcgWaveformCanvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(32.dp),
                        lineColor = colors.accent,
                        cycles = 1.8f,
                        strokeWidth = 1.8.dp
                    )
                }
            }

            // Right floating glass card: Computed HRV or Blood Pressure
            MedZCard(
                modifier = Modifier.weight(1f),
                containerColor = colors.cardGlass,
                cornerRadius = 22.dp,
                onClick = onHealthClick
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (computedHrvMs != null) "Heart Rate\nVariability" else "Blood\nPressure",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.inkPrimary
                        )
                        Icon(
                            imageVector = Icons.Outlined.MonitorHeart,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    if (computedHrvMs != null) {
                        val stress = ClinicalEvaluator.evaluateStress(heartRate, computedHrvMs)
                        Text(
                            text = "Stress: ${stress.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.inkSecondary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.Bottom) {
                            AnimatedVitalNumber(
                                targetValue = computedHrvMs,
                                style = MaterialTheme.typography.headlineMedium,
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
                    } else if (bpSys != null && bpDia != null) {
                        val bpAssessment = ClinicalEvaluator.evaluateBloodPressure(bpSys, bpDia)
                        Text(
                            text = "Status: ${bpAssessment.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.inkSecondary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = "$bpSys/$bpDia",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = colors.inkPrimary
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "mmHg",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.inkSecondary,
                                modifier = Modifier.padding(bottom = 2.dp)
                            )
                        }
                    } else {
                        Text(
                            text = "Status: Not logged",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.inkSecondary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Tap to log",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.accent
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DoctorStripCard(
    appointment: Appointment?,
    onChatClick: () -> Unit,
    onOpenRecords: () -> Unit
) {
    val colors = MedZTheme.colors
    val buttonBg = if (colors.isDark) Color.White.copy(alpha = 0.14f) else Color.White

    MedZCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_doctor_strip_card"),
        containerColor = colors.bentoButter,
        cornerRadius = MedZRadii.chip,
        onClick = onOpenRecords
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (appointment != null) {
                UserAvatar(
                    photoUrl = null,
                    displayName = appointment.doctorName,
                    size = 46.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = appointment.doctorName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = colors.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${appointment.specialty ?: "Visit"} • ${appointment.date}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                RoundIconButton(
                    icon = Icons.Outlined.ChatBubbleOutline,
                    contentDescription = "Ask Med Z about visit",
                    onClick = onChatClick,
                    containerColor = buttonBg,
                    size = 44.dp
                )
                Spacer(modifier = Modifier.width(8.dp))
                RoundIconButton(
                    icon = Icons.Outlined.Phone,
                    contentDescription = "View appointment details",
                    onClick = onOpenRecords,
                    containerColor = buttonBg,
                    size = 44.dp
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(buttonBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CalendarToday,
                        contentDescription = null,
                        tint = colors.inkPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "No upcoming visits",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = colors.inkPrimary
                    )
                    Text(
                        text = "Schedule a doctor visit in Records",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary
                    )
                }
                RoundIconButton(
                    icon = Icons.Rounded.Add,
                    contentDescription = "Schedule visit",
                    onClick = onOpenRecords,
                    containerColor = buttonBg,
                    size = 44.dp
                )
            }
        }
    }
}

@Composable
private fun EditorialPrescriptionRow(
    prescription: Prescription,
    onClick: () -> Unit
) {
    val colors = MedZTheme.colors
    MedZCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = colors.cardSurface,
        cornerRadius = MedZRadii.tile,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(colors.bentoMint),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Medication,
                    contentDescription = null,
                    tint = colors.inkPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = prescription.diagnosis?.takeIf { it.isNotBlank() } ?: "Prescription",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${prescription.doctorName} • ${prescription.date}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!prescription.medicationsSummary.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = prescription.medicationsSummary,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = "View prescription",
                tint = colors.inkMuted
            )
        }
    }
}
