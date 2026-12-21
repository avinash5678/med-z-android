package com.example.ui.screens.home

import com.example.ui.components.ink
import com.example.ui.components.glassClick
import com.example.ui.components.glass
import com.example.ui.components.GlassButton
import com.example.ui.components.FrostedBackdrop
import com.example.ui.components.recordBackdrop
import com.example.ui.components.rememberGlassBackdrop
import com.example.ui.components.Glass
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.HighlightOff
import androidx.compose.material.icons.outlined.Medication
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.Mood
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.outlined.Watch
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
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
import com.example.data.model.Prescription
import com.example.data.repository.SharedHealthState
import com.example.ui.components.AnimatedVitalNumber
import com.example.ui.components.BentoTile
import com.example.ui.components.ErrorRetryCard
import com.example.ui.components.Icon3DName
import com.example.ui.components.LogSymptomBottomSheet
import com.example.ui.components.MedZBrandLogo
import com.example.ui.components.MedZCard
import com.example.ui.components.RoundIconButton
import com.example.ui.components.SkeletonBox
import com.example.ui.components.SourceBadge
import com.example.ui.components.UserAvatar
import com.example.ui.components.motionAllowed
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlinx.coroutines.flow.StateFlow

private val HomeInsetCorner = MedZRadii.card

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
    val appSettings = appPreferences?.state?.collectAsState()?.value

    val todayFormatted by androidx.compose.runtime.produceState("") {
        while (true) {
            value = SimpleDateFormat("EEEE, MMM d", Locale.getDefault()).format(Date())
            kotlinx.coroutines.delay(60_000 - System.currentTimeMillis() % 60_000)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.backgroundBrush)
    ) {
        HomeIosHeader(
            firstName = state.firstName,
            dateSubtitle = todayFormatted,
            photoUrl = state.authPhotoUrl,
            fullDisplayName = state.fullDisplayName,
            hasNotificationDot = hasNotificationDot,
            onNavigateToProfile = onNavigateToProfile,
            onToggleTheme = onToggleTheme,
            onOpenNotifications = { showNotificationsSheet = true },
            topRightProfileAction = topRightProfileAction
        )
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .testTag("home_screen_list"),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = 12.dp,
                bottom = 116.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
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
                            text = "Heart Health",
                            style = MaterialTheme.typography.headlineLarge,
                            color = colors.inkPrimary
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SmartwatchStatusChip(
                            baseSummary = watchStatusSummary,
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
                                    .glassClick(Glass.Clear) { showSymptomSheet = true }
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

            // Critical Out-of-Range Vital Alert Banner (real values only)
            if (outOfRangeAlert != null) {
                item(key = "home_out_of_range") {
                    MedZCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_out_of_range_alert"),
                        glassVariant = Glass.Alert,
                        cornerRadius = HomeInsetCorner,
                        border = BorderStroke(0.75.dp, colors.danger.copy(alpha = 0.4f))
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Outlined.WarningAmber,
                                    contentDescription = "Out of range vital alert",
                                    tint = Glass.Alert.ink,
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
                            GlassButton(
                                variant = Glass.Alert,
                                onClick = { onCallEmergency(emergencyNum ?: "112") },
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
                            .height(366.dp),
                        cornerRadius = MedZRadii.hero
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
                        hrUpdatedLabel = hrUpdatedLabel,
                        hrSourceLabel = hrSourceLabel,
                        bpSys = latestBpSys,
                        bpDia = latestBpDia,
                        bpUpdatedLabel = bpUpdatedLabel,
                        computedHrvMs = computedHrv,
                        stress = remember(appSettings?.symptomLogs) {
                            SymptomJournalParser.latestStress(appSettings?.symptomLogs.orEmpty())
                        },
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
                                subtitle = "Read prescription",
                                icon = Icon3DName.SCAN_RX,
                                containerColor = colors.bentoMint,
                                onClick = onNavigateToScan,
                                modifier = Modifier.weight(1f)
                            )
                            BentoTile(
                                title = "Track Health",
                                subtitle = "Vitals & trends",
                                icon = Icon3DName.TRACK_HEALTH,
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
                                icon = Icon3DName.MEDICINES,
                                containerColor = colors.bentoButter,
                                onClick = onNavigateToMedicines,
                                modifier = Modifier.weight(1f)
                            )
                            BentoTile(
                                title = "Lab Tests",
                                subtitle = "Labs & doctors",
                                icon = Icon3DName.LAB_TESTS,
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
                    item(key = "home_todays_meds_$todayFormatted") {
                        TodaysMedicationsCard(
                            scheduledMedications = state.activeSchedule(appSettings?.scheduledMedications.orEmpty()),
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
                                .glassClick(Glass.Clear, onClick = onNavigateToPrescriptionHistory)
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
                            glassVariant = Glass.Alert,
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
                                    color = Glass.Alert.ink,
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
        }
    }
}

/**
 * Isolated leaf composable: reads ticking live BPM without recomposing HomeScreen headline or scroll list.
 */
@Composable
private fun SmartwatchStatusChip(
    baseSummary: String,
    liveWatchBpmFlow: StateFlow<Int?>?,
    onClick: () -> Unit
) {
    val colors = MedZTheme.colors
    val liveBpm by liveWatchBpmFlow?.collectAsState() ?: remember { mutableStateOf(null) }
    val label = remember(baseSummary, liveBpm) {
        when {
            liveBpm != null -> "Live ${liveBpm} bpm"
            else -> baseSummary
        }
    }
    Row(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .glassClick(Glass.Clear, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp)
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

internal fun heartScale(phase: Double, hasReading: Boolean): Float {
    fun peak(start: Double, width: Double) =
        if (phase in start..start + width) (1 - cos(2 * PI * (phase - start) / width)) / 2 else 0.0
    return (1 + if (hasReading) .037 * peak(0.0, .24) + .019 * peak(.27, .19) else .016 * peak(0.0, 1.0)).toFloat()
}

@Composable
private fun HeartHeroStage(
    heartRate: Int?,
    liveWatchBpmFlow: StateFlow<Int?>?,
    hrUpdatedLabel: String?,
    hrSourceLabel: String?,
    bpSys: Int?,
    bpDia: Int?,
    bpUpdatedLabel: String?,
    computedHrvMs: Int?,
    stress: String,
    overallStatusLabel: String,
    overallStatusSeverity: ClinicalSeverity,
    onMeasureClick: () -> Unit,
    onHealthClick: () -> Unit
) {
    val colors = MedZTheme.colors
    val pastel = colors.visualTheme == MedZVisualTheme.PASTEL
    val heart = painterResource(R.drawable.img_heart_hero_1796569738601)
    val live by liveWatchBpmFlow?.collectAsState() ?: remember { mutableStateOf(null) }
    val rate by rememberUpdatedState(live ?: heartRate)
    var visible by remember { mutableStateOf(false) }
    val visibility = Modifier.onGloballyPositioned { visible = !it.boundsInWindow().isEmpty }
    val animate = motionAllowed() && visible
    var scale by remember(animate) { mutableFloatStateOf(1f) }
    if (animate) LaunchedEffect(Unit) {
        var previous = withInfiniteAnimationFrameNanos { it }
        var phase = 0.0
        var tempo = rate?.coerceIn(40, 108)?.toDouble() ?: 12.0
        while (true) {
            val now = withInfiniteAnimationFrameNanos { it }
            val seconds = ((now - previous) / 1e9).coerceAtMost(.05)
            previous = now
            val bpm = rate?.takeIf { it > 0 }?.coerceIn(40, 108)
            tempo += ((bpm ?: 12) - tempo) * seconds * 4
            phase = (phase + seconds * tempo / 60) % 1
            scale = heartScale(phase, bpm != null)
        }
    }
    val filter = remember(pastel) {
        val matrix = ColorMatrix()
        if (pastel) {
            matrix.setToSaturation(0f)
            for (i in 0..2) matrix[i, 4] = 60f
        } else {
            // Keep the red model opaque while hiding the JPEG's gray backdrop.
            matrix[3, 0] = 10f
            matrix[3, 1] = -10f
            matrix[3, 3] = 0f
            matrix[3, 4] = -20f
        }
        ColorFilter.colorMatrix(matrix)
    }
    val statusColor = when (overallStatusSeverity) {
        ClinicalSeverity.GOOD -> colors.statusGood
        ClinicalSeverity.CAUTION -> colors.statusCaution
        ClinicalSeverity.ALERT -> colors.danger
        ClinicalSeverity.NEUTRAL -> colors.inkSecondary
    }

    val heroBackdrop = rememberGlassBackdrop(!pastel)
    val pulseButton: @Composable () -> Unit = {
        Box(Modifier.minimumInteractiveComponentSize()) {
            heroBackdrop?.let { FrostedBackdrop(it, Modifier.matchParentSize(), 14.dp, 1.6f) }
            Text("Tap Pulse", style = MaterialTheme.typography.labelLarge, color = Glass.Primary.ink,
                modifier = Modifier.glassClick(Glass.Primary, onClick = onMeasureClick)
                    .padding(horizontal = 15.dp, vertical = 8.dp).testTag("home_measure_ecg_button"))
        }
    }
    val status: @Composable () -> Unit = {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).background(statusColor, CircleShape))
            Spacer(Modifier.width(6.dp))
            Text(overallStatusLabel, style = MaterialTheme.typography.bodySmall, color = colors.inkPrimary)
        }
    }

    Column(Modifier.fillMaxWidth().testTag("home_heart_hero_stage")) {
        if (pastel) {
            Row(
                Modifier.fillMaxWidth().background(colors.bentoMint, RoundedCornerShape(MedZRadii.hero)).padding(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f).padding(horizontal = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.size(48.dp).background(Color.White, CircleShape), contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.FavoriteBorder, null)
                    }
                    Text("Health", style = MaterialTheme.typography.headlineSmall, color = Color(0xFF1C2A14))
                    status()
                    pulseButton()
                }
                Image(heart, "Anatomical heart", contentScale = ContentScale.Fit, colorFilter = filter,
                    modifier = Modifier.weight(1f).height(192.dp).clip(RoundedCornerShape(MedZRadii.tile))
                        .background(Color.White).then(visibility).graphicsLayer { scaleX = 1.66f * scale; scaleY = scaleX })
            }
            Spacer(Modifier.height(12.dp))
        }
        Box(Modifier.fillMaxWidth()) {
            if (!pastel) {
                Box(Modifier.fillMaxWidth().height(304.dp).clipToBounds().then(visibility)) {
                    val art = Modifier.fillMaxSize().graphicsLayer {
                        scaleX = 2.12f * scale
                        scaleY = 1.75f * scale
                        rotationZ = 12f
                        translationX = 16.dp.toPx()
                    }
                    Image(heart, "Anatomical heart", Modifier.recordBackdrop(heroBackdrop).then(art), contentScale = ContentScale.Fit, colorFilter = filter)
                    Image(heart, null, Modifier.matchParentSize().drawWithContent {
                        val middle = size.width / 2
                        clipRect(right = middle - 6.dp.toPx(), top = 232.dp.toPx()) { this@drawWithContent.drawContent() }
                        clipRect(left = middle + 6.dp.toPx(), top = 198.dp.toPx()) { this@drawWithContent.drawContent() }
                    }.blur(20.dp).then(art), contentScale = ContentScale.Fit, colorFilter = filter)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        status()
                        pulseButton()
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = if (pastel) 0.dp else 198.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Left floating card: Isolated Live Watch BPM Leaf + ECG sparkline
                MedZCard(
                    modifier = Modifier.weight(1f).padding(top = if (pastel) 0.dp else 34.dp).heightIn(min = 134.dp),
                    containerColor = if (pastel) colors.cardNeutral else colors.cardGlass,
                    cornerRadius = MedZRadii.tile,
                    onClick = onHealthClick
                ) {
                    HomeLiveHeartRateCardBody(
                        fallbackHeartRate = heartRate,
                        liveWatchBpmFlow = liveWatchBpmFlow,
                        hrUpdatedLabel = hrUpdatedLabel,
                        hrSourceLabel = hrSourceLabel,
                    )
                }

                // Right floating card: Real HRV (when >=3 real readings) OR Real BP OR Empty CTA
                MedZCard(
                    modifier = Modifier.weight(1f).heightIn(min = 134.dp),
                    containerColor = if (pastel) colors.cardNeutral else colors.cardGlass,
                    cornerRadius = MedZRadii.tile,
                    onClick = onHealthClick
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (computedHrvMs == null && bpSys != null && bpDia != null) "Blood pressure" else "Heart rate\nvariability",
                                style = MaterialTheme.typography.titleSmall,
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
                            Text(
                                text = "Stress · $stress",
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
}

/**
 * Leaf composable isolating live smartwatch BPM updates so Home Dashboard cards never re-render on 3s ticks.
 */
@Composable
private fun HomeLiveHeartRateCardBody(
    fallbackHeartRate: Int?,
    liveWatchBpmFlow: StateFlow<Int?>?,
    hrUpdatedLabel: String?,
    hrSourceLabel: String?,
) {
    val colors = MedZTheme.colors
    val liveTickBpm by liveWatchBpmFlow?.collectAsState() ?: remember { mutableStateOf(null) }
    val activeHeartRate = liveTickBpm ?: fallbackHeartRate
    val activeSourceLabel = when {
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
                    containerColor = colors.iconButtonBg,
                    contentColor = colors.inkPrimary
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
                    text = "No reading",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.inkMuted,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
private fun DoctorStripCard(
    appointment: Appointment?,
    onChatClick: () -> Unit,
    onOpenRecords: () -> Unit
) {
    val colors = MedZTheme.colors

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
                    size = 40.dp
                )
                Spacer(modifier = Modifier.width(6.dp))
                RoundIconButton(
                    icon = Icons.Outlined.CalendarToday,
                    contentDescription = "View appointment details",
                    onClick = onOpenRecords,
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
                        .glassClick(Glass.Primary, onClick = onOpenRecords)
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Schedule Visit",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = Glass.Primary.ink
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
                    .glassClick(Glass.Primary, onClick = onCtaClick)
                    .padding(horizontal = 16.dp, vertical = 9.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = ctaLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = Glass.Primary.ink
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
                            ) {
                                slotMeds.forEachIndexed { idx, med ->
                                    if (idx > 0) {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(start = 52.dp),
                                            thickness = 0.75.dp,
                                            color = colors.divider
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

                                    val checkBg = if (isTaken) colors.statusGood else Color.Transparent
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
                                                    .glassClick(if (isMissed) Glass.Butter else Glass.Clear) {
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
                                                    color = if (isMissed) Glass.Butter.ink else colors.inkPrimary
                                                )
                                            }

                                            Box(
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .glassClick(Glass.Clear) { onRemoveMedication(med.id) }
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
