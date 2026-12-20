package com.example.ui.screens.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.HighlightOff
import androidx.compose.material.icons.outlined.Medication
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.Mood
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.outlined.Watch
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.Appointment
import com.example.data.model.MetricSource
import com.example.data.model.Prescription
import com.example.data.repository.SharedHealthState
import com.example.ui.components.AnimatedVitalNumber
import com.example.ui.components.BentoTile
import com.example.ui.components.EcgWaveformCanvas
import com.example.ui.components.ErrorRetryCard
import com.example.ui.components.LogSymptomBottomSheet
import com.example.ui.components.MedZBrandLogo
import com.example.ui.components.MedZCard
import com.example.ui.components.RoundIconButton
import com.example.ui.components.SkeletonBox
import com.example.ui.components.SourceBadge
import com.example.ui.components.UserAvatar
import com.example.ui.theme.MedZRadii
import com.example.ui.theme.MedZTheme
import com.example.ui.theme.MedZVisualTheme
import com.example.util.AllergyConflictChecker
import com.example.util.AppPreferences
import com.example.util.ClinicalEvaluator
import com.example.util.ClinicalSeverity
import com.example.util.DoseLogStatus
import com.example.util.DoseSlot
import com.example.util.ScheduledMedication
import com.example.util.SymptomJournalParser
import kotlinx.coroutines.flow.StateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val HomeInsetCorner = 20.dp

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    state: SharedHealthState,
    onToggleTheme: () -> Unit,
    onRetry: () -> Unit,
    onCallEmergency: (String) -> Unit,
    onNavigateToAssistant: () -> Unit,
    onNavigateToScan: () -> Unit,
    onNavigateToHealth: () -> Unit,
    onNavigateToEcg: () -> Unit,
    onNavigateToMedicines: () -> Unit,
    onNavigateToLabTests: () -> Unit,
    onNavigateToRecords: () -> Unit,
    onNavigateToProfile: () -> Unit,
    onNavigateToPrescriptionHistory: () -> Unit,
    watchStatusSummary: String = "Connect watch",
    onNavigateToSmartwatch: () -> Unit = {},
    appPreferences: AppPreferences? = null,
    isDemoStreamActive: Boolean = false,
    liveWatchBpmFlow: StateFlow<Int?>? = null,
    topRightProfileAction: @Composable () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = MedZTheme.colors
    var showNotificationsSheet by remember { mutableStateOf(false) }
    var showSymptomSheet by remember { mutableStateOf(false) }

    val latestHrMetric = state.latestHeartRateMetric
    val latestBpMetric = state.latestBpMetric
    val latestGlucoseMetric = state.latestGlucoseMetric
    val latestHr = latestHrMetric?.heartRate
    val latestBpSys = latestBpMetric?.bloodPressureSys
    val latestBpDia = latestBpMetric?.bloodPressureDia
    val latestSugar = latestGlucoseMetric?.bloodSugar

    val overallStatus = remember(latestHr, latestBpSys, latestBpDia, latestSugar, state.userProfile?.age) {
        ClinicalEvaluator.overallVitalsStatus(
            latestHr = latestHr,
            latestBpSys = latestBpSys,
            latestBpDia = latestBpDia,
            latestSugar = latestSugar,
            age = state.userProfile?.age
        )
    }
    val outOfRangeAlert = remember(latestHr, latestBpSys, latestBpDia, latestSugar) {
        ClinicalEvaluator.detectOutOfRangeAlert(latestHr, latestBpSys, latestBpDia, latestSugar)
    }
    val computedHrv = remember(state.metrics) {
        ClinicalEvaluator.computeHrvSdnnMs(state.metrics)
    }
    val hrUpdatedLabel = remember(latestHrMetric) {
        latestHrMetric?.let { ClinicalEvaluator.relativeTimeLabel(it) }?.takeIf { it.isNotBlank() }
    }
    val hrSourceLabel = latestHrMetric?.shortSourceLabel
    val bpUpdatedLabel = remember(latestBpMetric) {
        latestBpMetric?.let { ClinicalEvaluator.relativeTimeLabel(it) }?.takeIf { it.isNotBlank() }
    }

    val nextAppointment = state.upcomingAppointments.firstOrNull()
    val recentPrescriptions = state.prescriptions.take(3)
    val hasNotificationDot = nextAppointment != null || state.activePrescriptions.isNotEmpty() || outOfRangeAlert != null
    val hrIsDemo = latestHrMetric?.source == MetricSource.DEMO_STREAM
    val appSettings = appPreferences?.state?.collectAsState()?.value

    val todayFormatted = remember {
        SimpleDateFormat("EEEE, MMM d", Locale.getDefault()).format(Date())
    }
    var headerHeightPx by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val topHeaderPaddingDp = with(density) { headerHeightPx.toDp() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.backgroundBrush)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("home_screen_list"),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = (topHeaderPaddingDp + 12.dp).coerceAtLeast(12.dp),
                bottom = 120.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Editorial Summary Headline & Watch / Symptom Quick Chips
            item(key = "home_headline") {
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MedZBrandLogo(
                            size = 34.dp,
                            cornerRadius = 10.dp,
                            modifier = Modifier.testTag("home_brand_logo")
                        )
                        Text(
                            text = "Summary",
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.5).sp
                            ),
                            color = colors.inkPrimary
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (colors.visualTheme == MedZVisualTheme.PASTEL) {
                            "Pastel Bento • Vitals & daily care"
                        } else {
                            "Minimal Orange • Vitals & daily care"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SmartwatchStatusChip(
                            baseSummary = watchStatusSummary,
                            isDemoStreamActive = isDemoStreamActive,
                            liveWatchBpmFlow = liveWatchBpmFlow,
                            onClick = onNavigateToSmartwatch
                        )

                        if (appPreferences != null) {
                            val recentSymptomCount = remember(appSettings?.symptomLogs) {
                                SymptomJournalParser.filterRecent(appSettings?.symptomLogs.orEmpty(), days = 1).size
                            }
                            Row(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(MedZRadii.chip))
                                    .background(colors.cardSurface)
                                    .border(0.75.dp, colors.divider.copy(alpha = 0.7f), RoundedCornerShape(MedZRadii.chip))
                                    .clickable { showSymptomSheet = true }
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                                    .testTag("home_log_symptom_button"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Mood,
                                    contentDescription = "Log Symptom or Mood",
                                    tint = colors.accent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (recentSymptomCount > 0) {
                                        "Symptom ($recentSymptomCount)"
                                    } else {
                                        "Log Symptom"
                                    },
                                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.inkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Opt-in Demo Stream Active Banner (strictly local-only simulated readings)
            if (isDemoStreamActive) {
                item(key = "home_demo_banner") {
                    MedZCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_demo_stream_banner"),
                        containerColor = colors.statusCaution.copy(alpha = 0.12f),
                        cornerRadius = HomeInsetCorner,
                        border = BorderStroke(0.75.dp, colors.statusCaution.copy(alpha = 0.4f)),
                        onClick = onNavigateToSmartwatch
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Science,
                                contentDescription = "Demo Stream Active",
                                tint = colors.statusCaution,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Demo Stream Active — showing local simulated watch data only.",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.inkPrimary,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Critical Out-of-Range Vital Alert Banner (real values only)
            if (outOfRangeAlert != null) {
                item(key = "home_out_of_range") {
                    MedZCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_out_of_range_alert"),
                        containerColor = colors.danger.copy(alpha = 0.11f),
                        cornerRadius = HomeInsetCorner,
                        border = BorderStroke(0.75.dp, colors.danger.copy(alpha = 0.4f))
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Outlined.WarningAmber,
                                    contentDescription = "Out of range vital alert",
                                    tint = colors.danger,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Out-of-Range Vital Alert",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.danger
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = outOfRangeAlert,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.inkPrimary
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            val emergencyNum = extractPhoneNumber(state.userProfile?.emergencyContact)
                            Button(
                                onClick = { onCallEmergency(emergencyNum ?: "112") },
                                shape = RoundedCornerShape(MedZRadii.chip),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.danger,
                                    contentColor = Color.White
                                ),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Phone,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (emergencyNum != null) "Call Emergency Contact" else "Call 112",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            if (state.errorMessage != null) {
                item(key = "home_error_retry") {
                    ErrorRetryCard(
                        message = state.errorMessage,
                        onRetry = onRetry
                    )
                }
            }

            // Loading Skeleton OR Hero Anatomical 3D Heart + Grouped Inset Cards
            if (state.isLoading && state.metrics.isEmpty() && state.prescriptions.isEmpty()) {
                item(key = "home_skeleton_hero") {
                    SkeletonBox(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(332.dp),
                        cornerRadius = 24.dp
                    )
                }
                item(key = "home_skeleton_bento") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SkeletonBox(modifier = Modifier.weight(1f).height(126.dp), cornerRadius = HomeInsetCorner)
                        SkeletonBox(modifier = Modifier.weight(1f).height(126.dp), cornerRadius = HomeInsetCorner)
                    }
                }
            } else {
                item(key = "home_heart_hero") {
                    HeartHeroStage(
                        heartRate = latestHr,
                        liveWatchBpmFlow = liveWatchBpmFlow,
                        isDemoStreamActive = isDemoStreamActive,
                        hrUpdatedLabel = hrUpdatedLabel,
                        hrSourceLabel = hrSourceLabel,
                        hrIsDemo = hrIsDemo,
                        bpSys = latestBpSys,
                        bpDia = latestBpDia,
                        bpUpdatedLabel = bpUpdatedLabel,
                        computedHrvMs = if (latestHr != null) computedHrv else null,
                        overallStatusLabel = overallStatus.label,
                        overallStatusSeverity = overallStatus.severity,
                        onMeasureClick = onNavigateToEcg,
                        onHealthClick = onNavigateToHealth
                    )
                }

                // Pastel Bento Quick Actions
                item(key = "home_bento_grid") {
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
                                subtitle = "Tracker & guide",
                                icon = Icons.Outlined.Medication,
                                containerColor = colors.bentoButter,
                                onClick = onNavigateToMedicines,
                                modifier = Modifier.weight(1f)
                            )
                            BentoTile(
                                title = "Lab Tests",
                                subtitle = "Labs & doctors",
                                icon = Icons.Outlined.Biotech,
                                containerColor = colors.bentoGray,
                                onClick = onNavigateToLabTests,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Upcoming Doctor Appointment Inset Strip (Real visit OR calm empty CTA)
                item(key = "home_doctor_strip") {
                    DoctorStripCard(
                        appointment = nextAppointment,
                        onChatClick = onNavigateToAssistant,
                        onOpenRecords = onNavigateToRecords
                    )
                }

                // Today's Medications iOS Checklist Card
                if (appPreferences != null) {
                    item(key = "home_todays_meds") {
                        TodaysMedicationsCard(
                            scheduledMedications = appSettings?.scheduledMedications.orEmpty(),
                            doseLogRevision = appSettings?.doseLogRevision ?: 0,
                            userAllergies = state.userProfile?.allergies,
                            getDoseStatus = { medId, slot -> appPreferences.getDoseLogStatus(medId, slot) },
                            onSetDoseStatus = { medId, slot, status -> appPreferences.setDoseLogStatus(medId, slot, status) },
                            onRemoveMedication = { medId -> appPreferences.removeScheduledMedication(medId) },
                            onScanRx = onNavigateToScan
                        )
                    }
                }

                // Recent Prescriptions Header
                item(key = "home_recent_rx_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Recent Prescriptions",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.inkPrimary
                        )
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(MedZRadii.chip))
                                .clickable(onClick = onNavigateToPrescriptionHistory)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "See all",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.accent
                            )
                        }
                    }
                }

                if (recentPrescriptions.isEmpty()) {
                    item(key = "home_empty_rx") {
                        HomeCalmEmptyInsetCard(
                            title = "No prescriptions yet",
                            subtitle = "Scan a prescription slip or note to extract medicines and schedule doses.",
                            ctaLabel = "Scan Prescription",
                            onCtaClick = onNavigateToScan
                        )
                    }
                } else {
                    items(recentPrescriptions, key = { it.id.ifBlank { it.hashCode() } }) { rx ->
                        EditorialPrescriptionRow(
                            prescription = rx,
                            onClick = onNavigateToPrescriptionHistory
                        )
                    }
                }
            }
        }

        // Sticky Frosted-Glass iOS Top Header
        HomeIosHeader(
            firstName = state.firstName,
            dateSubtitle = todayFormatted,
            photoUrl = state.authPhotoUrl,
            fullDisplayName = state.fullDisplayName,
            hasNotificationDot = hasNotificationDot,
            onNavigateToProfile = onNavigateToProfile,
            onToggleTheme = onToggleTheme,
            onOpenNotifications = { showNotificationsSheet = true },
            topRightProfileAction = topRightProfileAction,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .onSizeChanged { headerHeightPx = it.height }
        )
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
                if (nextAppointment == null && state.activePrescriptions.isEmpty() && outOfRangeAlert == null) {
                    Text(
                        text = "You're all caught up. Upcoming appointments, vital alerts, and active prescriptions will appear here.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.inkSecondary
                    )
                } else {
                    if (outOfRangeAlert != null) {
                        MedZCard(
                            containerColor = colors.danger.copy(alpha = 0.14f),
                            cornerRadius = HomeInsetCorner,
                            onClick = {
                                showNotificationsSheet = false
                                onNavigateToHealth()
                            }
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = "Vital Threshold Alert",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.danger,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = outOfRangeAlert,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.inkPrimary
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                    if (nextAppointment != null) {
                        MedZCard(
                            containerColor = colors.bentoMint,
                            cornerRadius = HomeInsetCorner,
                            onClick = {
                                showNotificationsSheet = false
                                onNavigateToRecords()
                            }
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = "Upcoming Visit • ${nextAppointment.date} ${nextAppointment.time}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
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
                    state.activePrescriptions.take(2).forEach { rx ->
                        MedZCard(
                            containerColor = colors.bentoGray,
                            cornerRadius = HomeInsetCorner,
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
private fun HomeIosHeader(
    firstName: String,
    dateSubtitle: String,
    photoUrl: String?,
    fullDisplayName: String,
    hasNotificationDot: Boolean,
    onNavigateToProfile: () -> Unit,
    onToggleTheme: () -> Unit,
    onOpenNotifications: () -> Unit,
    topRightProfileAction: @Composable () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MedZTheme.colors
    val headerBg = colors.tabBarBg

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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(MedZRadii.chip))
                        .clickable(onClick = onNavigateToProfile)
                        .padding(end = 8.dp)
                ) {
                    UserAvatar(
                        photoUrl = photoUrl,
                        displayName = fullDisplayName,
                        size = 40.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Hello, $firstName",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.2).sp
                            ),
                            color = colors.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = dateSubtitle,
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = colors.inkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RoundIconButton(
                        icon = Icons.Outlined.Palette,
                        contentDescription = "Switch visual theme",
                        onClick = onToggleTheme,
                        size = 40.dp,
                        modifier = Modifier.testTag("home_theme_toggle_button")
                    )
                    RoundIconButton(
                        icon = Icons.Outlined.Notifications,
                        contentDescription = "Health reminders",
                        onClick = onOpenNotifications,
                        showNotificationDot = hasNotificationDot,
                        size = 40.dp,
                        modifier = Modifier.testTag("home_notifications_button")
                    )
                    topRightProfileAction()
                }
            }
            HorizontalDivider(thickness = 0.75.dp, color = colors.divider.copy(alpha = 0.85f))
        }
    }
}

/**
 * Isolated leaf composable: reads ticking live BPM without recomposing HomeScreen headline or scroll list.
 */
@Composable
private fun SmartwatchStatusChip(
    baseSummary: String,
    isDemoStreamActive: Boolean,
    liveWatchBpmFlow: StateFlow<Int?>?,
    onClick: () -> Unit
) {
    val colors = MedZTheme.colors
    val liveBpm by liveWatchBpmFlow?.collectAsState() ?: remember { mutableStateOf(null) }
    val label = remember(baseSummary, isDemoStreamActive, liveBpm) {
        when {
            liveBpm != null && isDemoStreamActive -> "Smartwatch • Demo ${liveBpm} bpm"
            liveBpm != null -> "Smartwatch • Live ${liveBpm} bpm"
            else -> "Smartwatch • $baseSummary"
        }
    }
    Row(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(MedZRadii.chip))
            .background(colors.cardSurface)
            .border(0.75.dp, colors.divider.copy(alpha = 0.7f), RoundedCornerShape(MedZRadii.chip))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag("home_smartwatch_shortcut"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Outlined.Watch,
            contentDescription = "Smartwatch status",
            tint = colors.accent,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
            color = colors.inkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.width(4.dp))
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = "Open Smartwatch settings",
            tint = colors.inkMuted,
            modifier = Modifier.size(18.dp)
        )
    }
}

private fun extractPhoneNumber(contact: String?): String? {
    if (contact.isNullOrBlank()) return null
    val digits = contact.filter { it.isDigit() || it == '+' }
    return if (digits.count { it.isDigit() } >= 7) digits else null
}

@Composable
private fun HeartHeroStage(
    heartRate: Int?,
    liveWatchBpmFlow: StateFlow<Int?>?,
    isDemoStreamActive: Boolean,
    hrUpdatedLabel: String?,
    hrSourceLabel: String?,
    hrIsDemo: Boolean = false,
    bpSys: Int?,
    bpDia: Int?,
    bpUpdatedLabel: String?,
    computedHrvMs: Int?,
    overallStatusLabel: String,
    overallStatusSeverity: ClinicalSeverity,
    onMeasureClick: () -> Unit,
    onHealthClick: () -> Unit
) {
    val colors = MedZTheme.colors
    val stageBg = if (colors.visualTheme == MedZVisualTheme.PASTEL) {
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
            .clip(RoundedCornerShape(24.dp))
            .border(0.75.dp, colors.divider.copy(alpha = 0.6f), RoundedCornerShape(24.dp))
            .background(stageBg)
            .testTag("home_heart_hero_stage")
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_heart_hero_1796569738601),
            contentDescription = "3D anatomical heart visual",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = 28.dp)
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to stageBg.copy(alpha = 0.25f),
                        0.55f to Color.Transparent,
                        1f to stageBg.copy(alpha = 0.74f)
                    )
                )
        )

        // Top overlay chips: Computed Status + Tap Pulse button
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
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(MedZRadii.chip))
                    .background(colors.tabActiveBg)
                    .clickable(onClick = onMeasureClick)
                    .padding(horizontal = 14.dp, vertical = 8.dp)
                    .testTag("home_measure_ecg_button"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.FavoriteBorder,
                    contentDescription = "Tap Pulse Timer",
                    tint = colors.tabActiveIcon,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Tap Pulse",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.tabActiveIcon
                )
            }
        }

        // Bottom Floating Inset Glass Cards
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            // Left floating card: Isolated Live Watch BPM Leaf + ECG sparkline
            MedZCard(
                modifier = Modifier.weight(1f),
                containerColor = colors.cardGlass,
                cornerRadius = HomeInsetCorner,
                onClick = onHealthClick
            ) {
                HomeLiveHeartRateCardBody(
                    fallbackHeartRate = heartRate,
                    liveWatchBpmFlow = liveWatchBpmFlow,
                    isDemoStreamActive = isDemoStreamActive,
                    hrUpdatedLabel = hrUpdatedLabel,
                    hrSourceLabel = hrSourceLabel,
                    hrIsDemo = hrIsDemo
                )
            }

            // Right floating card: Real HRV (when >=3 real readings) OR Real BP OR Empty CTA
            MedZCard(
                modifier = Modifier.weight(1f),
                containerColor = colors.cardGlass,
                cornerRadius = HomeInsetCorner,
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
                    if (computedHrvMs != null && heartRate != null) {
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
                            text = bpUpdatedLabel?.let { "${bpAssessment.label} • $it" } ?: bpAssessment.label,
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = colors.inkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = "$bpSys/$bpDia",
                                style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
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
                            text = "No data yet",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.inkMuted
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Log Reading",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = colors.accent
                        )
                    }
                }
            }
        }
    }
}

/**
 * Leaf composable isolating live smartwatch BPM updates so Home Dashboard cards never re-render on 3s ticks.
 */
@Composable
private fun HomeLiveHeartRateCardBody(
    fallbackHeartRate: Int?,
    liveWatchBpmFlow: StateFlow<Int?>?,
    isDemoStreamActive: Boolean,
    hrUpdatedLabel: String?,
    hrSourceLabel: String?,
    hrIsDemo: Boolean
) {
    val colors = MedZTheme.colors
    val liveTickBpm by liveWatchBpmFlow?.collectAsState() ?: remember { mutableStateOf(null) }
    val activeHeartRate = liveTickBpm ?: fallbackHeartRate
    val activeIsDemo = (liveTickBpm != null && isDemoStreamActive) || (liveTickBpm == null && hrIsDemo)
    val activeSourceLabel = when {
        liveTickBpm != null && isDemoStreamActive -> "Demo"
        liveTickBpm != null -> "Watch"
        else -> hrSourceLabel
    }
    val activeUpdatedLabel = if (liveTickBpm != null) "Live" else hrUpdatedLabel

    Column(modifier = Modifier.padding(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Heart Rate",
                style = MaterialTheme.typography.labelMedium,
                color = colors.inkSecondary
            )
            if (activeSourceLabel != null && activeHeartRate != null) {
                SourceBadge(
                    label = activeSourceLabel,
                    containerColor = if (activeIsDemo) {
                        colors.statusCaution.copy(alpha = 0.22f)
                    } else {
                        colors.iconButtonBg
                    },
                    contentColor = if (activeIsDemo) colors.statusCaution else colors.inkPrimary
                )
            }
        }
        Spacer(modifier = Modifier.height(2.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            if (activeHeartRate != null) {
                AnimatedVitalNumber(
                    targetValue = activeHeartRate,
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.inkPrimary
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "bpm",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSecondary,
                    modifier = Modifier.padding(bottom = 3.dp)
                )
                if (activeUpdatedLabel != null) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = activeUpdatedLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = if (liveTickBpm != null) colors.accent else colors.inkMuted,
                        fontWeight = if (liveTickBpm != null) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                }
            } else {
                Text(
                    text = "—",
                    style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = colors.inkPrimary
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "No device",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.inkMuted,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        EcgWaveformCanvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(30.dp),
            lineColor = colors.accent,
            cycles = 1.8f,
            strokeWidth = 1.8.dp,
            isFlatLine = activeHeartRate == null
        )
    }
}

@Composable
private fun DoctorStripCard(
    appointment: Appointment?,
    onChatClick: () -> Unit,
    onOpenRecords: () -> Unit
) {
    val colors = MedZTheme.colors
    val buttonBg = Color.White

    MedZCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_doctor_strip_card"),
        containerColor = if (appointment != null) colors.bentoButter else colors.cardSurface,
        cornerRadius = HomeInsetCorner,
        onClick = onOpenRecords
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (appointment != null) {
                UserAvatar(
                    photoUrl = null,
                    displayName = appointment.doctorName,
                    size = 44.dp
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
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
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
                    size = 40.dp
                )
                Spacer(modifier = Modifier.width(6.dp))
                RoundIconButton(
                    icon = Icons.Outlined.CalendarToday,
                    contentDescription = "View appointment details",
                    onClick = onOpenRecords,
                    containerColor = buttonBg,
                    size = 40.dp
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(colors.iconButtonBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CalendarToday,
                        contentDescription = null,
                        tint = colors.inkSecondary,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "No upcoming visits",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.inkPrimary
                    )
                    Text(
                        text = "Keep track of doctor or lab visits",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary
                    )
                }
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(MedZRadii.chip))
                        .background(colors.accent.copy(alpha = 0.14f))
                        .clickable(onClick = onOpenRecords)
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Schedule Visit",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.accent
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeCalmEmptyInsetCard(
    title: String,
    subtitle: String,
    ctaLabel: String,
    onCtaClick: () -> Unit
) {
    val colors = MedZTheme.colors
    MedZCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = colors.cardSurface,
        cornerRadius = HomeInsetCorner
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = colors.inkPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkSecondary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(MedZRadii.chip))
                    .background(colors.tabActiveBg)
                    .clickable(onClick = onCtaClick)
                    .padding(horizontal = 16.dp, vertical = 9.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = ctaLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = colors.tabActiveIcon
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
        cornerRadius = HomeInsetCorner,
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
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(colors.bentoMint),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Medication,
                    contentDescription = null,
                    tint = colors.inkPrimary,
                    modifier = Modifier.size(19.dp)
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
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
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

@Composable
private fun TodaysMedicationsCard(
    scheduledMedications: List<ScheduledMedication>,
    doseLogRevision: Int,
    userAllergies: String?,
    getDoseStatus: (String, DoseSlot) -> DoseLogStatus?,
    onSetDoseStatus: (String, DoseSlot, DoseLogStatus?) -> Unit,
    onRemoveMedication: (String) -> Unit,
    onScanRx: () -> Unit
) {
    val colors = MedZTheme.colors
    val haptic = LocalHapticFeedback.current
    val totalDoses = remember(scheduledMedications, doseLogRevision) {
        scheduledMedications.sumOf { it.slots.size }
    }
    val takenDoses = remember(scheduledMedications, doseLogRevision) {
        scheduledMedications.sumOf { med ->
            med.slots.count { slot -> getDoseStatus(med.id, slot) == DoseLogStatus.TAKEN }
        }
    }
    val rowGroupBg = Color(0xFFF2F2F7)

    MedZCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_todays_medications_card"),
        containerColor = colors.cardSurface,
        cornerRadius = HomeInsetCorner
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Today's Medications",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.inkPrimary
                    )
                    Text(
                        text = if (totalDoses > 0) {
                            "$takenDoses of $totalDoses doses taken"
                        } else {
                            "Daily schedule from your prescriptions"
                        },
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = colors.inkSecondary
                    )
                }
                if (totalDoses > 0) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(MedZRadii.chip))
                            .background(
                                if (takenDoses == totalDoses) colors.statusGood.copy(alpha = 0.18f)
                                else colors.iconButtonBg
                            )
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "$takenDoses/$totalDoses",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            color = if (takenDoses == totalDoses) colors.statusGood else colors.inkPrimary
                        )
                    }
                }
            }

            if (scheduledMedications.isEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(rowGroupBg)
                        .border(0.75.dp, colors.divider.copy(alpha = 0.65f), RoundedCornerShape(16.dp))
                        .clickable(onClick = onScanRx)
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "No medications scheduled yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Scan Rx",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = colors.accent
                    )
                }
            } else {
                val activeSlots = remember(scheduledMedications) {
                    DoseSlot.entries.filter { slot -> scheduledMedications.any { slot in it.slots } }
                }
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    activeSlots.forEach { slot ->
                        val slotMeds = scheduledMedications.filter { slot in it.slots }
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = slot.label.uppercase(Locale.getDefault()),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.6.sp
                                    ),
                                    color = colors.inkMuted
                                )
                                Text(
                                    text = when (slot) {
                                        DoseSlot.MORNING -> "8:00 AM"
                                        DoseSlot.AFTERNOON -> "1:00 PM"
                                        DoseSlot.NIGHT -> "9:00 PM"
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = colors.inkMuted
                                )
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(rowGroupBg)
                                    .border(0.75.dp, colors.divider.copy(alpha = 0.65f), RoundedCornerShape(16.dp))
                            ) {
                                slotMeds.forEachIndexed { idx, med ->
                                    if (idx > 0) {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(start = 52.dp),
                                            thickness = 0.75.dp,
                                            color = colors.divider.copy(alpha = 0.65f)
                                        )
                                    }
                                    val status = remember(med.id, slot, doseLogRevision) {
                                        getDoseStatus(med.id, slot)
                                    }
                                    val conflicts = remember(med.displayTitle, userAllergies) {
                                        AllergyConflictChecker.findDetailedConflicts(med.displayTitle, userAllergies)
                                    }
                                    val isTaken = status == DoseLogStatus.TAKEN
                                    val isMissed = status == DoseLogStatus.MISSED

                                    val checkBg by animateColorAsState(
                                        targetValue = if (isTaken) colors.statusGood else Color.Transparent,
                                        animationSpec = tween(durationMillis = 180),
                                        label = "dose_check_bg"
                                    )
                                    val checkScale by animateFloatAsState(
                                        targetValue = if (isTaken) 1f else 0.92f,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioMediumBouncy,
                                            stiffness = Spring.StiffnessMedium
                                        ),
                                        label = "dose_check_scale"
                                    )

                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            // iOS Circular Animated Checkmark (48dp touch target)
                                            Box(
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .clip(CircleShape)
                                                    .clickable(role = Role.Checkbox) {
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        onSetDoseStatus(
                                                            med.id,
                                                            slot,
                                                            if (isTaken) null else DoseLogStatus.TAKEN
                                                        )
                                                    }
                                                    .semantics {
                                                        contentDescription = if (isTaken) "Mark ${med.name} untaken" else "Mark ${med.name} taken"
                                                    }
                                                    .testTag("dose_taken_${med.id}_${slot.name.lowercase()}"),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(26.dp)
                                                        .graphicsLayer {
                                                            scaleX = checkScale
                                                            scaleY = checkScale
                                                        }
                                                        .clip(CircleShape)
                                                        .background(checkBg)
                                                        .border(
                                                            width = 1.75.dp,
                                                            color = if (isTaken) colors.statusGood else colors.inkMuted.copy(alpha = 0.55f),
                                                            shape = CircleShape
                                                        ),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    if (isTaken) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Check,
                                                            contentDescription = null,
                                                            tint = Color.White,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                    }
                                                }
                                            }

                                            Spacer(modifier = Modifier.width(6.dp))

                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = med.displayTitle,
                                                    style = MaterialTheme.typography.titleSmall.copy(
                                                        textDecoration = if (isTaken) TextDecoration.LineThrough else TextDecoration.None
                                                    ),
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (isTaken) colors.inkMuted else colors.inkPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (med.instructions.isNotBlank()) {
                                                    Text(
                                                        text = med.instructions,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = colors.inkMuted,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }

                                            Spacer(modifier = Modifier.width(6.dp))

                                            // Compact Missed Toggle Pill
                                            Row(
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .clip(RoundedCornerShape(MedZRadii.chip))
                                                    .background(
                                                        if (isMissed) colors.statusCaution.copy(alpha = 0.2f)
                                                        else colors.iconButtonBg.copy(alpha = 0.7f)
                                                    )
                                                    .clickable {
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        onSetDoseStatus(
                                                            med.id,
                                                            slot,
                                                            if (isMissed) null else DoseLogStatus.MISSED
                                                        )
                                                    }
                                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                                                    .testTag("dose_missed_${med.id}_${slot.name.lowercase()}"),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.HighlightOff,
                                                    contentDescription = "Mark missed",
                                                    tint = if (isMissed) colors.statusCaution else colors.inkMuted,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    text = "Missed",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = if (isMissed) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (isMissed) colors.statusCaution else colors.inkSecondary
                                                )
                                            }

                                            Box(
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .clip(CircleShape)
                                                    .clickable { onRemoveMedication(med.id) }
                                                    .padding(6.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Close,
                                                    contentDescription = "Remove ${med.name} from schedule",
                                                    tint = colors.inkMuted,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                            }
                                        }

                                        if (conflicts.isNotEmpty()) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(start = 36.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(colors.statusCaution.copy(alpha = 0.16f))
                                                    .padding(horizontal = 8.dp, vertical = 5.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.WarningAmber,
                                                    contentDescription = "Allergy conflict",
                                                    tint = colors.statusCaution,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = conflicts.first().message,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = colors.inkPrimary
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
