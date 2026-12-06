package com.example.ui.screens.records

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.Appointment
import com.example.data.model.HealthMetric
import com.example.data.model.HealthRecord
import com.example.ui.components.AnimatedVitalNumber
import com.example.ui.components.EcgWaveformCanvas
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorRetryCard
import com.example.ui.components.MedZCard
import com.example.ui.components.PillChip
import com.example.ui.components.RoundIconButton
import com.example.ui.components.SegmentedMetricStrip
import com.example.ui.components.SkeletonBox
import com.example.ui.components.UserAvatar
import com.example.ui.theme.MedZRadii
import com.example.ui.theme.MedZTheme
import com.example.ui.viewmodel.RecordsViewModel
import com.example.util.ClinicalEvaluator
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val RecordCategories = listOf("All", "Lab", "Imaging", "Vaccine", "General")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordsScreen(
    viewModel: RecordsViewModel,
    onNavigateToScan: () -> Unit = {},
    onNavigateToAssistant: () -> Unit = {},
    onNavigateToEcg: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsState()
    val colors = MedZTheme.colors
    val haptic = LocalHapticFeedback.current

    var showAddRecordSheet by remember { mutableStateOf(false) }
    var showBookAppointmentSheet by remember { mutableStateOf(false) }

    val upcomingAppointments = remember(state.appointments) {
        state.appointments.filter { it.status == "upcoming" }
    }
    val filteredRecords = remember(state.records, state.selectedCategory) {
        if (state.selectedCategory == "All") state.records
        else state.records.filter { it.category.equals(state.selectedCategory, ignoreCase = true) }
    }
    val latestMetric = state.recentMetrics.firstOrNull()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.backgroundBrush)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .testTag("records_screen_list"),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // 1. Editorial Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Records",
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                        color = colors.inkPrimary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        RoundIconButton(
                            icon = Icons.Outlined.CalendarToday,
                            contentDescription = "Schedule appointment",
                            onClick = { showBookAppointmentSheet = true },
                            modifier = Modifier.testTag("records_book_appointment_button")
                        )
                        RoundIconButton(
                            icon = Icons.Rounded.Add,
                            contentDescription = "Add health record",
                            onClick = { showAddRecordSheet = true },
                            containerColor = colors.tabActiveBg,
                            iconTint = colors.tabActiveIcon,
                            modifier = Modifier.testTag("records_add_record_button")
                        )
                    }
                }
            }

            // 2. Pill-shaped Filter Chips (All, Lab, Imaging, Vaccine, General)
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(RecordCategories) { category ->
                        PillChip(
                            label = category,
                            selected = state.selectedCategory == category,
                            onClick = { viewModel.setCategoryFilter(category) },
                            modifier = Modifier.testTag("filter_chip_${category.lowercase()}")
                        )
                    }
                }
            }

            if (state.errorMessage != null) {
                item {
                    ErrorRetryCard(
                        message = state.errorMessage ?: "Could not load records.",
                        onRetry = { viewModel.refresh() }
                    )
                }
            }

            if (state.isLoading && state.records.isEmpty() && state.appointments.isEmpty()) {
                item {
                    SkeletonBox(modifier = Modifier.fillMaxWidth().height(160.dp), cornerRadius = MedZRadii.card)
                }
                item {
                    SkeletonBox(modifier = Modifier.fillMaxWidth().height(130.dp), cornerRadius = MedZRadii.card)
                }
            } else {
                // 3. Diagnostics Section (Reference 1 Right Screen: Sky Blue ECG Card + Soft Mint Green Metric Card)
                item {
                    DiagnosticsSnapshotPair(
                        latestMetric = latestMetric,
                        recentMetrics = state.recentMetrics,
                        onOpenEcg = onNavigateToEcg
                    )
                }

                // 4. Upcoming Appointment Card in Soft Mint Green
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Appointments",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = colors.inkPrimary
                        )
                    }
                }

                if (upcomingAppointments.isEmpty()) {
                    item {
                        EmptyStateCard(
                            title = "No upcoming appointments",
                            subtitle = "Add your next clinic or telehealth visit to keep schedules handy.",
                            actionLabel = "Schedule Visit",
                            onActionClick = { showBookAppointmentSheet = true },
                            showIllustration = false
                        )
                    }
                } else {
                    items(upcomingAppointments, key = { "appt_${it.id.ifBlank { it.hashCode() }}" }) { appt ->
                        MintAppointmentCard(
                            appointment = appt,
                            onChatClick = onNavigateToAssistant,
                            onCancelClick = { viewModel.cancelAppointment(appt.id) }
                        )
                    }
                }

                // 5. Medical Records List with Swipe-to-Delete
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Clinical Documents",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = colors.inkPrimary
                        )
                        if (filteredRecords.isNotEmpty()) {
                            Text(
                                text = "Swipe to delete",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.inkMuted
                            )
                        }
                    }
                }

                if (filteredRecords.isEmpty()) {
                    item {
                        EmptyStateCard(
                            title = if (state.selectedCategory == "All") "No medical records yet" else "No ${state.selectedCategory} records",
                            subtitle = "Upload lab reports, imaging summaries, or vaccine cards to your cloud vault.",
                            actionLabel = "Add Record",
                            onActionClick = { showAddRecordSheet = true },
                            showIllustration = true
                        )
                    }
                } else {
                    items(filteredRecords, key = { "rec_${it.id.ifBlank { it.hashCode() }}" }) { record ->
                        val dismissState = rememberSwipeToDismissBoxState(
                            confirmValueChange = { value ->
                                if (value == SwipeToDismissBoxValue.EndToStart) {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    viewModel.deleteHealthRecord(record.id)
                                    true
                                } else {
                                    false
                                }
                            }
                        )

                        SwipeToDismissBox(
                            state = dismissState,
                            enableDismissFromStartToEnd = false,
                            backgroundContent = {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(MedZRadii.tile))
                                        .background(colors.danger)
                                        .padding(horizontal = 24.dp),
                                    contentAlignment = Alignment.CenterEnd
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = "Delete record",
                                        tint = Color.White,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                        ) {
                            HealthRecordCard(record = record)
                        }
                    }
                }
            }
        }
    }

    if (showAddRecordSheet) {
        AddRecordBottomSheet(
            isSaving = state.isSaving,
            onDismiss = { showAddRecordSheet = false },
            onOpenScanner = {
                showAddRecordSheet = false
                onNavigateToScan()
            },
            onSave = { title, category, date, doctorOrLab, keyFindings, notes ->
                viewModel.addHealthRecord(
                    title = title,
                    category = category,
                    date = date,
                    doctorOrLab = doctorOrLab,
                    notes = notes,
                    keyFindings = keyFindings,
                    onSuccess = { showAddRecordSheet = false }
                )
            }
        )
    }

    if (showBookAppointmentSheet) {
        ScheduleAppointmentBottomSheet(
            isSaving = state.isSaving,
            onDismiss = { showBookAppointmentSheet = false },
            onSave = { doctor, specialty, clinic, date, time, type, notes ->
                viewModel.bookAppointment(
                    doctorName = doctor,
                    specialty = specialty,
                    clinicName = clinic,
                    date = date,
                    time = time,
                    type = type,
                    notes = notes,
                    onSuccess = { showBookAppointmentSheet = false }
                )
            }
        )
    }
}

@Composable
private fun DiagnosticsSnapshotPair(
    latestMetric: HealthMetric?,
    recentMetrics: List<HealthMetric>,
    onOpenEcg: () -> Unit
) {
    val colors = MedZTheme.colors
    val iconCircle = if (colors.isDark) Color.White.copy(alpha = 0.14f) else Color.White

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Sky Blue Heartbeat Card (Reference 1 Right Screen)
        MedZCard(
            modifier = Modifier.fillMaxWidth(),
            containerColor = colors.bentoSky,
            cornerRadius = MedZRadii.card,
            onClick = onOpenEcg
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(iconCircle),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.MonitorHeart,
                                contentDescription = "Heartbeat",
                                tint = colors.inkPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Heartbeat",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.inkPrimary
                        )
                    }
                    if (latestMetric?.heartRate != null) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(MedZRadii.chip))
                                .background(iconCircle)
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "${latestMetric.heartRate} bpm",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = colors.inkPrimary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(verticalAlignment = Alignment.Bottom) {
                    if (latestMetric?.heartRate != null) {
                        AnimatedVitalNumber(
                            targetValue = latestMetric.heartRate,
                            style = MaterialTheme.typography.displayMedium,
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
                        text = "bpm",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.inkSecondary,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                EcgWaveformCanvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    lineColor = colors.inkPrimary,
                    baselineColor = colors.inkPrimary.copy(alpha = 0.28f),
                    cycles = 2.6f,
                    strokeWidth = 1.6.dp,
                    showBaseline = true
                )
            }
        }

        // Soft Mint Green R-R & Vitals Metric Strip Card (Reference 1 Right Screen)
        val latestRr = ClinicalEvaluator.computeRrIntervalMs(latestMetric?.heartRate)
        val recentRrSegments = remember(recentMetrics) {
            val rrs = recentMetrics.mapNotNull { ClinicalEvaluator.computeRrIntervalMs(it.heartRate) }.take(4)
            if (rrs.isEmpty()) {
                listOf("BP" to false, "Glucose" to false, "Sleep" to false, "Steps" to false)
            } else {
                rrs.mapIndexed { idx, ms -> "${ms} ms" to (idx == 0) }
            }
        }

        MedZCard(
            modifier = Modifier.fillMaxWidth(),
            containerColor = colors.bentoMint,
            cornerRadius = MedZRadii.card
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(iconCircle),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.FavoriteBorder,
                            contentDescription = "R-R interval",
                            tint = colors.inkPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = latestRr?.toString() ?: "—",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = colors.inkPrimary
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "ms",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.inkSecondary,
                                modifier = Modifier.padding(bottom = 2.dp)
                            )
                        }
                        Text(
                            text = if (latestRr != null) "R-R interval from latest heart rate" else "Log heart rate in Health to calculate R-R interval",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkSecondary
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                SegmentedMetricStrip(segments = recentRrSegments)
            }
        }
    }
}

@Composable
private fun MintAppointmentCard(
    appointment: Appointment,
    onChatClick: () -> Unit,
    onCancelClick: () -> Unit
) {
    val colors = MedZTheme.colors
    val buttonBg = if (colors.isDark) Color.White.copy(alpha = 0.14f) else Color.White

    MedZCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = colors.bentoMint,
        cornerRadius = MedZRadii.card
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                UserAvatar(
                    photoUrl = null,
                    displayName = appointment.doctorName,
                    size = 48.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = appointment.doctorName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = appointment.specialty ?: appointment.type.replaceFirstChar { it.uppercase() },
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary
                    )
                }
                RoundIconButton(
                    icon = Icons.Outlined.ChatBubbleOutline,
                    contentDescription = "Ask Med Z",
                    onClick = onChatClick,
                    containerColor = buttonBg,
                    size = 40.dp
                )
                Spacer(modifier = Modifier.width(6.dp))
                RoundIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = "Cancel appointment",
                    onClick = onCancelClick,
                    containerColor = buttonBg,
                    size = 40.dp
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(buttonBg.copy(alpha = 0.65f))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${appointment.date} • ${appointment.time}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.inkPrimary
                )
                if (!appointment.clinicName.isNullOrBlank()) {
                    Text(
                        text = appointment.clinicName,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun HealthRecordCard(record: HealthRecord) {
    val colors = MedZTheme.colors
    val badgeBg = when (record.category.lowercase()) {
        "lab" -> colors.bentoSky
        "imaging" -> colors.bentoButter
        "vaccine" -> colors.bentoMint
        else -> colors.iconButtonBg
    }

    MedZCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("record_card_${record.id}"),
        containerColor = colors.cardSurface,
        cornerRadius = MedZRadii.tile
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(badgeBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Description,
                        contentDescription = record.category,
                        tint = colors.inkPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = record.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = colors.inkPrimary
                    )
                    Text(
                        text = listOfNotNull(record.category, record.date.takeIf { it.isNotBlank() }, record.doctorOrLab?.takeIf { it.isNotBlank() })
                            .joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (!record.keyFindings.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = record.keyFindings,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkPrimary
                )
            }
            if (!record.notes.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = record.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSecondary
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddRecordBottomSheet(
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onOpenScanner: () -> Unit,
    onSave: (String, String, String, String?, String?, String?) -> Unit
) {
    val colors = MedZTheme.colors
    val today = remember { SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date()) }
    var title by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("Lab") }
    var date by remember { mutableStateOf(today) }
    var doctorOrLab by remember { mutableStateOf("") }
    var keyFindings by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var attachedUri by remember { mutableStateOf<Uri?>(null) }

    // Zero-permission Android Photo Picker (Play Policy compliant)
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            attachedUri = uri
            if (title.isBlank()) title = "Uploaded Medical Report"
        }
    }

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
                text = "Add Health Record",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = colors.inkPrimary
            )

            // Quick Scan & Photo Upload options
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onOpenScanner,
                    shape = RoundedCornerShape(MedZRadii.chip),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Outlined.DocumentScanner, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Scan Rx")
                }
                OutlinedButton(
                    onClick = {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    shape = RoundedCornerShape(MedZRadii.chip),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (attachedUri != null) "Attached" else "Upload Photo")
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf("Lab", "Imaging", "Vaccine", "General")) { cat ->
                    PillChip(
                        label = cat,
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat }
                    )
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Record Title *") },
                placeholder = { Text("e.g., Lipid Panel, Chest X-Ray") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = date,
                    onValueChange = { date = it },
                    label = { Text("Date") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = doctorOrLab,
                    onValueChange = { doctorOrLab = it },
                    label = { Text("Clinic / Lab") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                )
            }

            OutlinedTextField(
                value = keyFindings,
                onValueChange = { keyFindings = it },
                label = { Text("Key Findings") },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notes") },
                minLines = 2,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    val finalNotes = buildString {
                        if (notes.isNotBlank()) append(notes.trim())
                        if (attachedUri != null) {
                            if (isNotEmpty()) append("\n")
                            append("Attached document image selected on device.")
                        }
                    }
                    onSave(title.trim(), selectedCategory, date.trim().ifBlank { today }, doctorOrLab, keyFindings, finalNotes)
                },
                enabled = title.isNotBlank() && !isSaving,
                shape = RoundedCornerShape(MedZRadii.chip),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.tabActiveBg,
                    contentColor = colors.tabActiveIcon
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
            ) {
                if (isSaving) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = colors.tabActiveIcon, strokeWidth = 2.dp)
                } else {
                    Text("Save Record", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ScheduleAppointmentBottomSheet(
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, String, String) -> Unit
) {
    val colors = MedZTheme.colors
    val today = remember { SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date()) }
    var doctor by remember { mutableStateOf("") }
    var specialty by remember { mutableStateOf("") }
    var clinic by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(today) }
    var time by remember { mutableStateOf("10:00 AM") }
    var visitType by remember { mutableStateOf("in-person") }
    var notes by remember { mutableStateOf("") }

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
                text = "Schedule Visit",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = colors.inkPrimary
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PillChip(
                    label = "In-Person",
                    selected = visitType == "in-person",
                    onClick = { visitType = "in-person" }
                )
                PillChip(
                    label = "Video",
                    selected = visitType == "video",
                    onClick = { visitType = "video" }
                )
            }

            OutlinedTextField(
                value = doctor,
                onValueChange = { doctor = it },
                label = { Text("Doctor Name *") },
                placeholder = { Text("Enter clinician name") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = specialty,
                onValueChange = { specialty = it },
                label = { Text("Specialty") },
                placeholder = { Text("e.g., Primary Care, Cardiology") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = clinic,
                onValueChange = { clinic = it },
                label = { Text("Clinic / Location") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = date,
                    onValueChange = { date = it },
                    label = { Text("Date") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = time,
                    onValueChange = { time = it },
                    label = { Text("Time") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                )
            }
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notes") },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    onSave(doctor.trim(), specialty.trim(), clinic.trim(), date.trim().ifBlank { today }, time.trim().ifBlank { "10:00 AM" }, visitType, notes.trim())
                },
                enabled = doctor.isNotBlank() && !isSaving,
                shape = RoundedCornerShape(MedZRadii.chip),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.tabActiveBg,
                    contentColor = colors.tabActiveIcon
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
            ) {
                if (isSaving) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = colors.tabActiveIcon, strokeWidth = 2.dp)
                } else {
                    Text("Save Appointment", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
