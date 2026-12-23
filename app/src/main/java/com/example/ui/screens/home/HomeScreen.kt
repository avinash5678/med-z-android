package com.example.ui.screens.home

import com.example.data.model.Appointment
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.lazy.rememberLazyListState
import com.example.ui.components.ink
import com.example.ui.components.glassClick
import com.example.ui.components.GlassButton
import com.example.ui.components.FrostedBackdrop
import com.example.ui.components.recordBackdrop
import com.example.ui.components.rememberGlassBackdrop
import com.example.ui.components.Glass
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.outlined.Watch
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.Prescription
import com.example.data.repository.SharedHealthState
import com.example.ui.components.AnimatedVitalNumber
import com.example.ui.components.BentoTile
import com.example.ui.components.ErrorRetryCard
import com.example.ui.components.Icon3DName
import com.example.ui.components.MedZCard
import com.example.ui.components.RoundIconButton
import com.example.ui.components.SkeletonBox
import com.example.ui.components.SourceBadge
import com.example.ui.components.UserAvatar
import com.example.ui.components.motionAllowed
import com.example.ui.theme.MedZRadii
import com.example.ui.theme.MedZTheme
import com.example.ui.theme.MedZVisualTheme
import com.example.util.AppPreferences
import com.example.util.ClinicalEvaluator
import com.example.util.ClinicalSeverity
import com.example.util.DoseSlot
import com.example.util.SymptomJournalParser
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlinx.coroutines.flow.StateFlow

private val HeartArtHeight = 232.dp
private val VitalCardHeight = 134.dp
private val HomeInsetCorner = MedZRadii.card

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    state: SharedHealthState,
    onQuickAction: () -> Unit,
    onRetry: () -> Unit,
    onCallEmergency: (String) -> Unit,
    onNavigateToScan: () -> Unit,
    onNavigateToHealth: () -> Unit,
    onNavigateToEcg: () -> Unit,
    onNavigateToMedicines: () -> Unit,
    onNavigateToLabTests: () -> Unit,
    onNavigateToRecords: () -> Unit,
    onNavigateToProfile: () -> Unit,
    watchStatusSummary: String = "Connect watch",
    onNavigateToSmartwatch: () -> Unit = {},
    appPreferences: AppPreferences,
    liveWatchBpmFlow: StateFlow<Int?>? = null,
    topRightProfileAction: @Composable () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = MedZTheme.colors
    var showNotificationsSheet by remember { mutableStateOf(false) }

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

    val now by androidx.compose.runtime.produceState(System.currentTimeMillis()) {
        while (true) {
            value = System.currentTimeMillis()
            kotlinx.coroutines.delay(60_000 - value % 60_000)
        }
    }
    val todayFormatted = SimpleDateFormat("EEE, d MMM", Locale.getDefault()).format(Date(now))
    val nextAppointment = remember(state.appointments, now) { nextVisit(state.upcomingAppointments, now) }
    val hasNotificationDot = nextAppointment != null || state.activePrescriptions.isNotEmpty() || outOfRangeAlert != null
    val appSettings by appPreferences.state.collectAsState()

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
            onQuickAction = onQuickAction,
            onOpenNotifications = { showNotificationsSheet = true },
            topRightProfileAction = topRightProfileAction
        )
        BoxWithConstraints(Modifier.fillMaxSize().navigationBarsPadding()) {
            val viewport = maxHeight
            LazyColumn(
                state = rememberLazyListState(),
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("home_screen_list"),
                contentPadding = PaddingValues(
                    start = 20.dp,
                    end = 20.dp,
                    top = 12.dp,
                    bottom = 16.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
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
                                .height(HeartArtHeight + VitalCardHeight),
                            cornerRadius = MedZRadii.hero
                        )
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
                            stress = remember(appSettings.symptomLogs) {
                                SymptomJournalParser.latestStress(appSettings.symptomLogs)
                            },
                            overallStatusLabel = overallStatus.label,
                            overallStatusSeverity = overallStatus.severity,
                            onMeasureClick = onNavigateToEcg,
                            onHealthClick = onNavigateToHealth
                        )
                    }
                }

                val schedule = state.activeSchedule(appSettings.scheduledMedications)
                val pending = schedule.flatMap { med ->
                    med.slots.filter { appPreferences.getDoseLogStatus(med.id, it) == null }
                        .map { slot -> (med.minutes[slot] ?: (1440 + slot.sortOrder)) to "${med.timeLabel(slot)} · ${med.displayTitle}" }
                }.minByOrNull { it.first }?.second
                val upNext = pending ?: nextAppointment?.let { "${it.date} · ${it.time} · ${it.doctorName}" }
                if (upNext != null) {
                    item(key = "home_up_next") {
                        MedZCard(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = if (pending != null) onNavigateToMedicines else onNavigateToRecords
                        ) {
                            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(if (pending != null) "Unlogged" else "Up Next", style = MaterialTheme.typography.labelLarge, color = colors.accent)
                                Spacer(Modifier.width(12.dp))
                                Text(upNext, style = MaterialTheme.typography.bodyMedium, color = colors.inkPrimary,
                                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
                item(key = "home_bento_grid") {
                    // Reserve list padding, the hero gap and two row gaps. Extra content scrolls.
                    val hero = if (colors.visualTheme == MedZVisualTheme.PASTEL) 220.dp else HeartArtHeight
                    val tileHeight = ((viewport - hero - VitalCardHeight - 64.dp) / 3)
                        .coerceIn(108.dp, if (upNext == null && outOfRangeAlert == null && state.errorMessage == null) 172.dp else 108.dp)
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            BentoTile("Health Analysis", "Vitals & journal", Icon3DName.TRACK_HEALTH,
                                colors.bentoSky, onNavigateToHealth, Modifier.weight(1f), minHeight = tileHeight)
                            BentoTile("Medicines & Order", "Daily schedule", Icon3DName.MEDICINES,
                                colors.bentoButter, onNavigateToMedicines, Modifier.weight(1f), minHeight = tileHeight)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            BentoTile("Smartwatch", watchStatusSummary, Icon3DName.WATCH,
                                colors.bentoGray, onNavigateToSmartwatch, Modifier.weight(1f), minHeight = tileHeight)
                            BentoTile("Scan Rx", "Read prescription", Icon3DName.SCAN_RX,
                                colors.bentoMint, onNavigateToScan, Modifier.weight(1f), minHeight = tileHeight)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            BentoTile("Labs & Doctors", "Find nearby care", Icon3DName.LAB_TESTS,
                                colors.bentoMint, onNavigateToLabTests, Modifier.weight(1f), minHeight = tileHeight)
                            BentoTile("Medical Vault", "Records & visits", Icon3DName.DOCTOR_VISIT_BRIEF,
                                colors.bentoSky, onNavigateToRecords, Modifier.weight(1f), minHeight = tileHeight)
                        }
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
                                onNavigateToMedicines()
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
private fun HomeIosHeader(
    firstName: String,
    dateSubtitle: String,
    photoUrl: String?,
    fullDisplayName: String,
    hasNotificationDot: Boolean,
    onNavigateToProfile: () -> Unit,
    onQuickAction: () -> Unit,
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
                        .semantics { contentDescription = "Profile & Emergency ID" }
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
                            text = "Hi, $firstName",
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
                        icon = Icons.Outlined.Add,
                        contentDescription = "Quick Actions",
                        onClick = onQuickAction,
                        size = 40.dp,
                        modifier = Modifier.testTag("nav_quick_action_button")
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

internal fun nextVisit(visits: List<Appointment>, now: Long): Appointment? {
    val formats = listOf("yyyy-MM-dd h:mm a", "yyyy-MM-dd HH:mm").map {
        SimpleDateFormat(it, Locale.ENGLISH).apply { isLenient = false }
    }
    return visits.mapNotNull { visit ->
        val text = "${visit.date} ${visit.time}".trim()
        val time = formats.firstNotNullOfOrNull { format ->
            val position = java.text.ParsePosition(0)
            format.parse(text, position)?.time?.takeIf { position.index == text.length }
        }
        time?.takeIf { it >= now }?.let { it to visit }
    }.minByOrNull { it.first }?.second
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
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        status()
                        pulseButton()
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = if (pastel) 0.dp else HeartArtHeight),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Left floating card: latest reading or live watch pulse
                MedZCard(
                    modifier = Modifier.weight(1f).heightIn(min = VitalCardHeight),
                    containerColor = colors.cardNeutral,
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
                    modifier = Modifier.weight(1f).heightIn(min = VitalCardHeight),
                    containerColor = colors.cardNeutral,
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
                text = "Heart rate",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = colors.inkPrimary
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
                    text = "No reading yet",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.inkMuted,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }
        }
        if (activeHeartRate == null) {
            Spacer(Modifier.height(6.dp))
            Text("View vitals", style = MaterialTheme.typography.titleSmall, color = colors.accent)
        }
    }
}
