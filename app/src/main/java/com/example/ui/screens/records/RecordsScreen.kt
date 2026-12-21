package com.example.ui.screens.records

import com.example.ui.components.glassClick
import com.example.ui.components.glass
import com.example.ui.components.ink
import com.example.ui.components.GlassButton
import com.example.ui.components.Glass
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.CalendarContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Biotech
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Medication
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Vaccines
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.Appointment
import com.example.data.model.HealthMetric
import com.example.data.model.HealthRecord
import com.example.data.model.Prescription
import com.example.data.repository.LabReportAnalysisResult
import com.example.ui.components.AnimatedVitalNumber
import com.example.ui.components.SparklineCanvas
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorRetryCard
import com.example.ui.components.Icon3D
import com.example.ui.components.Icon3DName
import com.example.ui.components.LabTrendsCard
import com.example.ui.components.MedZCard
import com.example.ui.components.PillChip
import com.example.ui.components.PrescriptionFulfillmentSection
import com.example.ui.components.ResultsCard
import com.example.ui.components.RoundIconButton
import com.example.ui.components.SegmentedMetricStrip
import com.example.ui.components.SkeletonBox
import com.example.ui.components.SourceBadge
import com.example.ui.components.UserAvatar
import com.example.ui.theme.MedZRadii
import com.example.ui.theme.MedZTheme
import com.example.ui.viewmodel.AppointmentPrefill
import com.example.ui.viewmodel.RecordsViewModel
import com.example.ui.viewmodel.VaultFilterHelper
import com.example.util.AppPreferences
import com.example.util.ClinicalEvaluator
import com.example.util.EmergencyQrHelper
import com.example.util.IndianPharmacy
import com.example.util.LabBiomarkerAnalyzer
import com.example.util.PrescriptionExtrasCodec
import com.example.util.StoredPrescriptionExtras
import com.example.util.SymptomJournalParser
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val VaultCardCorner = MedZRadii.card

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordsScreen(
    viewModel: RecordsViewModel,
    onNavigateToScan: () -> Unit = {},
    onNavigateToAssistant: () -> Unit = {},
    onNavigateToEcg: () -> Unit = {},
    onNavigateToLabsAndDoctors: () -> Unit = {},
    onNavigateToDrugLabGuides: () -> Unit = {},
    onNavigateToPrescriptionHistory: () -> Unit = {},
    onBookLabTests: (List<String>) -> Unit = {},
    openAddRecordSignal: Int = 0,
    onAddRecordSignalConsumed: () -> Unit = {},
    topRightProfileAction: @Composable () -> Unit = {},
    appPreferences: AppPreferences? = null,
    modifier: Modifier = Modifier
) {
    val state by viewModel.sharedState.collectAsState()
    val controls by viewModel.controls.collectAsState()
    val appSettings = appPreferences?.state?.collectAsState()?.value
    val colors = MedZTheme.colors
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current

    var showAddRecordSheet by remember { mutableStateOf(false) }
    var addRecordDefaultCategory by remember { mutableStateOf("Lab") }
    var showBookAppointmentSheet by remember { mutableStateOf(false) }
    var showVisitBriefSheet by remember { mutableStateOf(false) }
    var editingAppointment by remember { mutableStateOf<Appointment?>(null) }
    var prefillDraft by remember { mutableStateOf<AppointmentPrefill?>(null) }
    val pendingPrefill by viewModel.pendingAppointmentPrefill.collectAsState()

    LaunchedEffect(openAddRecordSignal) {
        if (openAddRecordSignal > 0) {
            addRecordDefaultCategory = "Lab"
            showAddRecordSheet = true
            onAddRecordSignalConsumed()
        }
    }

    LaunchedEffect(pendingPrefill) {
        val incoming = pendingPrefill ?: return@LaunchedEffect
        editingAppointment = null
        prefillDraft = incoming
        showBookAppointmentSheet = true
        viewModel.clearAppointmentPrefill()
    }

    val upcomingAppointments = state.upcomingAppointments
    val vaultPrescriptions = state.activePrescriptions.ifEmpty { state.prescriptions }

    // Filtered using 150ms debounced query to ensure zero keystroke lag
    val filteredRecords = remember(state.records, controls.selectedCategory, controls.debouncedQuery) {
        VaultFilterHelper.filterRecords(
            records = state.records,
            selectedCategory = controls.selectedCategory,
            query = controls.debouncedQuery
        )
    }

    val filteredPrescriptions = remember(vaultPrescriptions, controls.debouncedQuery) {
        VaultFilterHelper.filterPrescriptions(
            prescriptions = vaultPrescriptions,
            query = controls.debouncedQuery
        )
    }

    // Real biomarker trend series extracted strictly from saved records (zero fabricated data)
    val biomarkerSeries = remember(state.records) {
        LabBiomarkerAnalyzer.extractSeries(state.records)
    }

    val latestHrMetric = state.latestHeartRateMetric
    val isPrescriptionsFilter = controls.selectedCategory == "Prescriptions"

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.backgroundBrush)
    ) {
        // 1. Sticky Frosted-Glass iOS Header (Title + Actions + Isolated Search + Snap Categories)
        VaultStickyHeader(
            selectedCategory = controls.selectedCategory,
            initialSearchQuery = controls.searchQuery,
            onSearchQueryChange = viewModel::setSearchQuery,
            onSelectCategory = viewModel::setCategoryFilter,
            onScheduleVisitClick = {
                editingAppointment = null
                showBookAppointmentSheet = true
            },
            onAddRecordClick = {
                addRecordDefaultCategory = if (controls.selectedCategory == "Imaging") "Imaging"
                else if (controls.selectedCategory == "Vaccines") "Vaccine"
                else "Lab"
                showAddRecordSheet = true
            },
            topRightProfileAction = topRightProfileAction
        )

        // 2. Smooth 60fps Scrollable Body
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .testTag("records_screen_list"),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 116.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Undo Delete Banner
            if (controls.lastDeletedRecord != null) {
                item(key = "undo_banner", contentType = "banner") {
                    MedZCard(
                        modifier = Modifier.fillMaxWidth(),
                        glassVariant = Glass.Clear,
                        cornerRadius = 18.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Deleted \"${controls.lastDeletedRecord?.title}\"",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.inkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            GlassButton(variant = Glass.Clear, onClick = { viewModel.undoDeleteRecord() }) {
                                Text("Undo", color = colors.inkPrimary, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            val err = controls.actionError ?: state.errorMessage
            if (err != null) {
                item(key = "error_banner", contentType = "banner") {
                    ErrorRetryCard(
                        message = err,
                        onRetry = {
                            viewModel.clearError()
                            viewModel.refresh()
                        }
                    )
                }
            }

            if (state.isLoading && state.records.isEmpty() && state.appointments.isEmpty()) {
                item(key = "skeleton_1", contentType = "skeleton") {
                    SkeletonBox(modifier = Modifier.fillMaxWidth().height(156.dp), cornerRadius = VaultCardCorner)
                }
                item(key = "skeleton_2", contentType = "skeleton") {
                    SkeletonBox(modifier = Modifier.fillMaxWidth().height(132.dp), cornerRadius = VaultCardCorner)
                }
            } else {
                // Top Doctor Visit Brief CTA & Quick Vault Hub (shown on "All")
                if (controls.selectedCategory == "All") {
                    item(key = "doctor_visit_brief_banner", contentType = "action_banner") {
                        DoctorVisitBriefBanner(
                            onClick = { showVisitBriefSheet = true }
                        )
                    }

                    item(key = "quick_vault_hub", contentType = "hub_strip") {
                        QuickVaultHubRow(
                            onNavigateToLabsAndDoctors = onNavigateToLabsAndDoctors,
                            onNavigateToDrugLabGuides = onNavigateToDrugLabGuides,
                            onNavigateToScan = onNavigateToScan
                        )
                    }
                }

                // Lab Trends Section (shown on "All" and "Lab Reports")
                if (controls.selectedCategory == "All" || controls.selectedCategory == "Lab Reports") {
                    item(key = "lab_trends", contentType = "lab_trends") {
                        LabTrendsCard(
                            seriesList = biomarkerSeries,
                            onAddLabReportClick = {
                                addRecordDefaultCategory = "Lab"
                                showAddRecordSheet = true
                            }
                        )
                    }
                }

                // Diagnostics & Appointments (shown on "All" when not actively filtering by text)
                if (controls.selectedCategory == "All" && controls.debouncedQuery.isBlank()) {
                    item(key = "diagnostics_pair", contentType = "diagnostics") {
                        DiagnosticsSnapshotPair(
                            latestHrMetric = latestHrMetric,
                            allMetrics = state.metrics,
                            reportedStress = remember(appSettings?.symptomLogs) {
                                SymptomJournalParser.latestStress(appSettings?.symptomLogs.orEmpty())
                            },
                            onOpenEcg = onNavigateToEcg
                        )
                    }

                    item(key = "appointments_header", contentType = "section_header") {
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
                            GlassButton(
                                variant = Glass.Clear,
                                onClick = {
                                    editingAppointment = null
                                    showBookAppointmentSheet = true
                                }
                            ) {
                                Text("Schedule", color = colors.inkPrimary, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    if (upcomingAppointments.isEmpty()) {
                        item(key = "appointments_empty", contentType = "empty_card") {
                            EmptyStateCard(
                                title = "No upcoming appointments",
                                subtitle = "Add your next clinic or telehealth visit and sync it to your calendar.",
                                actionLabel = "Schedule Visit",
                                onActionClick = {
                                    editingAppointment = null
                                    showBookAppointmentSheet = true
                                },
                                showIllustration = false
                            )
                        }
                    } else {
                        items(
                            items = upcomingAppointments,
                            key = { "appt_${it.id.ifBlank { it.hashCode() }}" },
                            contentType = { "appointment_card" }
                        ) { appt ->
                            MintAppointmentCard(
                                appointment = appt,
                                onChatClick = onNavigateToAssistant,
                                onEditClick = {
                                    editingAppointment = appt
                                    showBookAppointmentSheet = true
                                },
                                onAddToCalendarClick = {
                                    val calIntent = Intent(Intent.ACTION_INSERT).apply {
                                        data = CalendarContract.Events.CONTENT_URI
                                        putExtra(CalendarContract.Events.TITLE, "Doctor Visit: ${appt.doctorName}")
                                        putExtra(CalendarContract.Events.EVENT_LOCATION, appt.clinicName ?: "")
                                        putExtra(
                                            CalendarContract.Events.DESCRIPTION,
                                            listOfNotNull(
                                                appt.specialty,
                                                appt.notes,
                                                "Scheduled in Med Z (${appt.date} ${appt.time})"
                                            ).joinToString("\n")
                                        )
                                    }
                                    runCatching { context.startActivity(calIntent) }
                                },
                                onCancelClick = { viewModel.cancelAppointment(appt.id) }
                            )
                        }
                    }
                }

                // Saved Prescriptions Section (Buy Medicines & Book Advised Lab Tests)
                if ((controls.selectedCategory == "All" || isPrescriptionsFilter) && filteredPrescriptions.isNotEmpty()) {
                    item(key = "prescriptions_header", contentType = "section_header") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Saved Prescriptions",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = colors.inkPrimary
                            )
                            GlassButton(
                                variant = Glass.Clear,
                                onClick = onNavigateToPrescriptionHistory,
                                modifier = Modifier.testTag("vault_view_all_rx_button")
                            ) {
                                Text("Rx Vault", color = colors.inkPrimary, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    val displayedRx = if (isPrescriptionsFilter) filteredPrescriptions else filteredPrescriptions.take(2)
                    items(
                        items = displayedRx,
                        key = { "vault_rx_${it.id.ifBlank { it.hashCode() }}" },
                        contentType = { "prescription_card" }
                    ) { rx ->
                        val cachedExtras = appSettings?.prescriptionExtrasCache?.get(rx.id)
                        SavedPrescriptionVaultCard(
                            rx = rx,
                            cachedExtras = cachedExtras,
                            preferredPharmacy = appSettings?.preferredPharmacy ?: IndianPharmacy.TATA_1MG,
                            onSelectPharmacy = { pharmacy -> appPreferences?.setPreferredPharmacy(pharmacy) },
                            onManageClick = onNavigateToPrescriptionHistory,
                            onBookLabTests = onBookLabTests
                        )
                    }
                } else if (isPrescriptionsFilter && filteredPrescriptions.isEmpty()) {
                    item(key = "prescriptions_empty", contentType = "empty_card") {
                        EmptyStateCard(
                            title = if (controls.debouncedQuery.isNotBlank()) "No matching prescriptions" else "No saved prescriptions yet",
                            subtitle = "Scan an Indian prescription to extract medicines, dosage slots, pharmacy order links, and lab tests.",
                            actionLabel = "Scan Rx",
                            onActionClick = onNavigateToScan,
                            showIllustration = false
                        )
                    }
                }

                // Clinical Documents Section (hidden only when viewing Prescriptions-only filter and no matching docs)
                if (!isPrescriptionsFilter) {
                    item(key = "documents_header", contentType = "section_header") {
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
                                    text = "${filteredRecords.size} • Swipe to delete",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = colors.inkMuted
                                )
                            }
                        }
                    }

                    if (filteredRecords.isEmpty()) {
                        item(key = "records_empty", contentType = "empty_card") {
                            EmptyStateCard(
                                title = if (controls.debouncedQuery.isNotBlank()) {
                                    "No matching records"
                                } else if (controls.selectedCategory == "All") {
                                    "No medical records yet"
                                } else {
                                    "No ${controls.selectedCategory} saved"
                                },
                                subtitle = "Upload lab reports, imaging summaries, or vaccine cards to keep your health vault organized.",
                                actionLabel = "Add Record",
                                onActionClick = {
                                    addRecordDefaultCategory = if (controls.selectedCategory == "Imaging") "Imaging"
                                    else if (controls.selectedCategory == "Vaccines") "Vaccine"
                                    else "Lab"
                                    showAddRecordSheet = true
                                },
                                showIllustration = true
                            )
                        }
                    } else {
                        items(
                            items = filteredRecords,
                            key = { "rec_${it.id.ifBlank { it.hashCode() }}" },
                            contentType = { "health_record_row" }
                        ) { record ->
                            SwipeableRecordRow(
                                record = record,
                                onDelete = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    viewModel.deleteHealthRecord(record)
                                },
                                onShare = {
                                    val shareBody = buildString {
                                        appendLine("Med Z Health Record")
                                        appendLine("Title: ${record.title}")
                                        appendLine("Category: ${record.category} | Date: ${record.date}")
                                        if (!record.doctorOrLab.isNullOrBlank()) appendLine("Provider/Lab: ${record.doctorOrLab}")
                                        if (!record.keyFindings.isNullOrBlank()) appendLine("Findings: ${record.keyFindings}")
                                        if (!record.notes.isNullOrBlank()) appendLine("Notes: ${record.notes}")
                                    }
                                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, record.title)
                                        putExtra(Intent.EXTRA_TEXT, shareBody)
                                    }
                                    runCatching { context.startActivity(Intent.createChooser(sendIntent, "Share Health Record")) }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddRecordSheet) {
        AddRecordBottomSheet(
            initialCategory = addRecordDefaultCategory,
            isSaving = controls.isSaving,
            isExtractingLab = controls.isExtractingLab,
            extractionError = controls.actionError,
            onDismiss = {
                viewModel.clearError()
                showAddRecordSheet = false
            },
            onOpenScanner = {
                viewModel.clearError()
                showAddRecordSheet = false
                onNavigateToScan()
            },
            onExtractLabBitmap = { bitmap, onExtracted ->
                viewModel.extractLabReportFromBitmap(bitmap, onExtracted)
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
        val currentEdit = editingAppointment
        val currentPrefill = prefillDraft
        ScheduleAppointmentBottomSheet(
            existing = currentEdit,
            prefill = if (currentEdit == null) currentPrefill else null,
            isSaving = controls.isSaving,
            onDismiss = {
                showBookAppointmentSheet = false
                editingAppointment = null
                prefillDraft = null
            },
            onSave = { doctor, specialty, clinic, date, time, type, notes ->
                if (currentEdit != null) {
                    viewModel.rescheduleAppointment(
                        existing = currentEdit,
                        doctorName = doctor,
                        specialty = specialty,
                        clinicName = clinic,
                        date = date,
                        time = time,
                        type = type,
                        notes = notes,
                        onSuccess = {
                            showBookAppointmentSheet = false
                            editingAppointment = null
                            prefillDraft = null
                        }
                    )
                } else {
                    viewModel.bookAppointment(
                        doctorName = doctor,
                        specialty = specialty,
                        clinicName = clinic,
                        date = date,
                        time = time,
                        type = type,
                        notes = notes,
                        onSuccess = {
                            showBookAppointmentSheet = false
                            prefillDraft = null
                        }
                    )
                }
            }
        )
    }

    if (showVisitBriefSheet) {
        val scheduledMeds = appSettings?.scheduledMedications.orEmpty()
        val symptomLogs = appSettings?.symptomLogs.orEmpty()
        val recentSymptomsCount = remember(symptomLogs) {
            SymptomJournalParser.filterRecent(symptomLogs, days = 14).size
        }
        val briefText = remember(state, scheduledMeds, symptomLogs) {
            SymptomJournalParser.buildDoctorVisitBriefText(
                sharedState = state,
                scheduledMeds = scheduledMeds,
                symptomLogs = symptomLogs
            )
        }
        DoctorVisitBriefBottomSheet(
            briefText = briefText,
            symptomCount14Days = recentSymptomsCount,
            onDismiss = { showVisitBriefSheet = false },
            onShare = {
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "Med Z Doctor Visit Brief")
                    putExtra(Intent.EXTRA_TEXT, briefText)
                }
                runCatching { context.startActivity(Intent.createChooser(sendIntent, "Share Doctor Visit Brief")) }
            }
        )
    }
}

@Composable
private fun VaultStickyHeader(
    selectedCategory: String,
    initialSearchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onSelectCategory: (String) -> Unit,
    onScheduleVisitClick: () -> Unit,
    onAddRecordClick: () -> Unit,
    topRightProfileAction: @Composable () -> Unit
) {
    val colors = MedZTheme.colors
    val categoryRowState = rememberLazyListState()
    val snapFling = rememberSnapFlingBehavior(lazyListState = categoryRowState)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = colors.canvasTop.copy(alpha = 0.96f),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(top = 10.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Vault",
                    style = MaterialTheme.typography.headlineLarge,
                    color = colors.inkPrimary
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RoundIconButton(
                        icon = Icons.Outlined.CalendarToday,
                        contentDescription = "Schedule appointment",
                        onClick = onScheduleVisitClick,
                        modifier = Modifier.testTag("records_book_appointment_button")
                    )
                    RoundIconButton(
                        icon = Icons.Rounded.Add,
                        contentDescription = "Add health record",
                        onClick = onAddRecordClick,
                        variant = Glass.Primary,
                        modifier = Modifier.testTag("records_add_record_button")
                    )
                    topRightProfileAction()
                }
            }

            VaultSearchBar(
                initialQuery = initialSearchQuery,
                onQueryChange = onSearchQueryChange
            )

            LazyRow(
                modifier = Modifier.glass(Glass.Track).padding(3.dp),
                state = categoryRowState,
                flingBehavior = snapFling,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(VaultFilterHelper.Categories, key = { it }) { category ->
                    PillChip(
                        label = category,
                        selected = selectedCategory == category,
                        onClick = { onSelectCategory(category) },
                        modifier = Modifier.testTag("filter_chip_${category.lowercase().replace(" ", "_")}")
                    )
                }
            }
        }
    }
    HorizontalDivider(thickness = 0.75.dp, color = colors.divider)
}

/**
 * Isolated child input composable: keystrokes update local state instantaneously without forcing
 * parent header or LazyColumn recomposition while typing.
 */
@Composable
private fun VaultSearchBar(
    initialQuery: String,
    onQueryChange: (String) -> Unit
) {
    val colors = MedZTheme.colors
    var localQuery by remember { mutableStateOf(initialQuery) }
    LaunchedEffect(initialQuery) {
        if (initialQuery.isEmpty() && localQuery.isNotEmpty()) {
            localQuery = ""
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(MedZRadii.chip))
            .background(colors.cardSurface)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Outlined.Search,
            contentDescription = "Search vault",
            tint = colors.inkMuted,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart
        ) {
            if (localQuery.isEmpty()) {
                Text(
                    text = "Search labs, Rx, clinics, biomarkers...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            BasicTextField(
                value = localQuery,
                onValueChange = { updated ->
                    localQuery = updated
                    onQueryChange(updated)
                },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.inkPrimary),
                cursorBrush = SolidColor(colors.accent),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("records_search_input")
            )
        }
        if (localQuery.isNotEmpty()) {
            RoundIconButton(
                icon = Icons.Rounded.Close,
                contentDescription = "Clear search",
                onClick = {
                    localQuery = ""
                    onQueryChange("")
                },
                size = 32.dp
            )
        }
    }
}

@Composable
private fun DoctorVisitBriefBanner(onClick: () -> Unit) {
    val colors = MedZTheme.colors
    val interactions = remember { MutableInteractionSource() }
    MedZCard(
        interactionSource = interactions,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("records_visit_brief_button"),
        glassVariant = Glass.Primary,
        cornerRadius = VaultCardCorner,
        border = null,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon3D(Icon3DName.DOCTOR_VISIT_BRIEF, Modifier.size(48.dp), interactions = interactions)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Doctor Visit Brief",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Glass.Primary.ink
                    )
                    Text(
                        text = "1-tap summary of vitals, meds, labs & symptoms",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Row(
                modifier = Modifier
                    .glass(Glass.Clear)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Export",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = Glass.Clear.ink
                )
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = Glass.Clear.ink,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun QuickVaultHubRow(
    onNavigateToLabsAndDoctors: () -> Unit,
    onNavigateToDrugLabGuides: () -> Unit,
    onNavigateToScan: () -> Unit
) {
    val rowState = rememberLazyListState()
    val snapFling = rememberSnapFlingBehavior(lazyListState = rowState)

    LazyRow(
        state = rowState,
        flingBehavior = snapFling,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            QuickHubPill(
                label = "Labs & Doctors",
                icon = Icons.Outlined.Biotech,
                testTag = "vault_labs_doctors_button",
                onClick = onNavigateToLabsAndDoctors
            )
        }
        item {
            QuickHubPill(
                label = "Drug & Lab Guides",
                icon = Icons.Outlined.Medication,
                testTag = "vault_drug_guides_button",
                onClick = onNavigateToDrugLabGuides
            )
        }
        item {
            QuickHubPill(
                label = "Scan Rx",
                icon = Icons.Outlined.DocumentScanner,
                testTag = "vault_scan_rx_button",
                onClick = onNavigateToScan
            )
        }
    }
}

@Composable
private fun QuickHubPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    testTag: String,
    onClick: () -> Unit
) {
    val colors = MedZTheme.colors
    Row(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .glassClick(Glass.Clear, role = Role.Button, onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 9.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = colors.inkPrimary, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = colors.inkPrimary
        )
    }
}

@Composable
private fun SavedPrescriptionVaultCard(
    rx: Prescription,
    cachedExtras: StoredPrescriptionExtras?,
    preferredPharmacy: IndianPharmacy,
    onSelectPharmacy: (IndianPharmacy) -> Unit,
    onManageClick: () -> Unit,
    onBookLabTests: (List<String>) -> Unit
) {
    val colors = MedZTheme.colors
    val resolvedMeds = remember(rx, cachedExtras) {
        PrescriptionExtrasCodec.resolveMedications(rx, cachedExtras)
    }
    val resolvedLabs = remember(rx, cachedExtras) {
        PrescriptionExtrasCodec.resolveRecommendedLabTests(rx, cachedExtras)
    }

    MedZCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("vault_prescription_card_${rx.id}"),
        containerColor = colors.cardSurface,
        cornerRadius = VaultCardCorner
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = rx.doctorName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = colors.inkPrimary
                    )
                    Text(
                        text = listOfNotNull(
                            rx.date.takeIf { it.isNotBlank() },
                            rx.diagnosis?.takeIf { it.isNotBlank() }
                        ).joinToString(" • "),
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = colors.inkSecondary
                    )
                }
                GlassButton(variant = Glass.Clear, onClick = onManageClick) {
                    Text("Manage", color = colors.inkPrimary, fontWeight = FontWeight.SemiBold)
                }
            }

            if (resolvedMeds.isNotEmpty() || resolvedLabs.isNotEmpty()) {
                PrescriptionFulfillmentSection(
                    medications = resolvedMeds,
                    recommendedLabTests = resolvedLabs,
                    preferredPharmacy = preferredPharmacy,
                    onSelectPharmacy = onSelectPharmacy,
                    onBookLabTests = onBookLabTests
                )
            } else if (!rx.medicationsSummary.isNullOrBlank()) {
                Text(
                    text = rx.medicationsSummary,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSecondary
                )
            }
        }
    }
}

@Composable
private fun SwipeableRecordRow(
    record: HealthRecord,
    onDelete: () -> Unit,
    onShare: () -> Unit
) {
    val colors = MedZTheme.colors
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) {
                onDelete()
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
                    .clip(RoundedCornerShape(VaultCardCorner))
                    .glass(Glass.Clear, RoundedCornerShape(VaultCardCorner))
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = "Delete record",
                    tint = colors.danger,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    ) {
        HealthRecordCard(
            record = record,
            onShare = onShare
        )
    }
}

@Composable
private fun DiagnosticsSnapshotPair(
    latestHrMetric: HealthMetric?,
    allMetrics: List<HealthMetric>,
    reportedStress: String,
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
            cornerRadius = VaultCardCorner,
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
                                text = "Heartbeat",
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
            cornerRadius = VaultCardCorner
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
        val variability = remember(allMetrics) { ClinicalEvaluator.computeHrvSdnnMs(allMetrics) }
        ResultsCard(
            summary = variability?.let { "R-R variability (SDNN) · $it ms" } ?: "Need 3+ BLE logs with R-R intervals.",
            stress = reportedStress
        )
    }
}

@Composable
private fun MintAppointmentCard(
    appointment: Appointment,
    onChatClick: () -> Unit,
    onEditClick: () -> Unit,
    onAddToCalendarClick: () -> Unit,
    onCancelClick: () -> Unit
) {
    val colors = MedZTheme.colors
    val buttonBg = Color.White

    MedZCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = colors.bentoMint,
        cornerRadius = VaultCardCorner
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                UserAvatar(
                    photoUrl = null,
                    displayName = appointment.doctorName,
                    size = 46.dp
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
                    icon = Icons.Outlined.Event,
                    contentDescription = "Add to calendar",
                    onClick = onAddToCalendarClick,
                    size = 38.dp
                )
                Spacer(modifier = Modifier.width(4.dp))
                RoundIconButton(
                    icon = Icons.Outlined.Edit,
                    contentDescription = "Reschedule appointment",
                    onClick = onEditClick,
                    size = 38.dp
                )
                Spacer(modifier = Modifier.width(4.dp))
                RoundIconButton(
                    icon = Icons.Outlined.ChatBubbleOutline,
                    contentDescription = "Ask Med Z",
                    onClick = onChatClick,
                    size = 38.dp
                )
                Spacer(modifier = Modifier.width(4.dp))
                RoundIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = "Cancel appointment",
                    onClick = onCancelClick,
                    size = 38.dp
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(buttonBg.copy(alpha = 0.65f))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${appointment.date} • ${appointment.time}",
                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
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
private fun HealthRecordCard(
    record: HealthRecord,
    onShare: () -> Unit
) {
    val colors = MedZTheme.colors
    val badgeBg = when (record.category.lowercase()) {
        "lab", "lab reports" -> colors.bentoSky
        "imaging" -> colors.bentoButter
        "vaccine", "vaccines" -> colors.bentoMint
        else -> colors.iconButtonBg
    }
    val categoryIcon = when (record.category.lowercase()) {
        "lab", "lab reports" -> Icons.Outlined.Science
        "imaging" -> Icons.Outlined.Biotech
        "vaccine", "vaccines" -> Icons.Outlined.Vaccines
        else -> Icons.Outlined.Description
    }

    MedZCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("record_card_${record.id}"),
        containerColor = colors.cardSurface,
        cornerRadius = VaultCardCorner
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(badgeBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = categoryIcon,
                        contentDescription = record.category,
                        tint = colors.inkPrimary,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = record.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = colors.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = listOfNotNull(
                            record.category,
                            record.date.takeIf { it.isNotBlank() },
                            record.doctorOrLab?.takeIf { it.isNotBlank() }
                        ).joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = colors.inkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                RoundIconButton(
                    icon = Icons.Outlined.Share,
                    contentDescription = "Share record",
                    onClick = onShare,
                    size = 38.dp
                )
            }
            if (!record.keyFindings.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.iconButtonBg.copy(alpha = 0.65f))
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = record.keyFindings,
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = colors.inkPrimary
                    )
                }
            }
            if (!record.notes.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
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
    initialCategory: String = "Lab",
    isSaving: Boolean,
    isExtractingLab: Boolean,
    extractionError: String? = null,
    onDismiss: () -> Unit,
    onOpenScanner: () -> Unit,
    onExtractLabBitmap: (Bitmap, (LabReportAnalysisResult) -> Unit) -> Unit,
    onSave: (String, String, String, String?, String?, String?) -> Unit
) {
    val colors = MedZTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val today = remember { SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date()) }
    var title by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(initialCategory) }
    var date by remember { mutableStateOf(today) }
    var doctorOrLab by remember { mutableStateOf("") }
    var keyFindings by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var attachedUri by remember { mutableStateOf<Uri?>(null) }
    var decodeError by remember { mutableStateOf<String?>(null) }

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

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassButton(
                    variant = Glass.Clear,
                    onClick = onOpenScanner,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Icon(Icons.Outlined.DocumentScanner, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Scan Rx")
                }
                GlassButton(
                    variant = Glass.Clear,
                    onClick = {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (attachedUri != null) "Photo Attached" else "Upload Photo")
                }
            }

            if (attachedUri != null) {
                GlassButton(
                    variant = Glass.Sky,
                    onClick = {
                        val uri = attachedUri ?: return@GlassButton
                        decodeError = null
                        scope.launch {
                            val bmp = loadScaledBitmap(context, uri)
                            if (bmp == null) {
                                decodeError = "Could not load selected image. Try another photo or enter values manually."
                                return@launch
                            }
                            onExtractLabBitmap(bmp) { extracted ->
                                selectedCategory = "Lab"
                                if (extracted.reportTitle.isNotBlank()) title = extracted.reportTitle
                                if (extracted.labName.isNotBlank()) doctorOrLab = extracted.labName
                                date = extracted.reportDate
                                if (extracted.biomarkersSummary.isNotBlank()) keyFindings = extracted.biomarkersSummary
                                if (extracted.clinicalNotes.isNotBlank()) notes = extracted.clinicalNotes
                            }
                        }
                    },
                    enabled = !isExtractingLab,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("extract_lab_biomarkers_button")
                ) {
                    if (isExtractingLab) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), color = colors.accent, strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Extracting Lab Biomarkers...", fontWeight = FontWeight.Bold)
                    } else {
                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = colors.accent, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Extract Lab Biomarkers (AI)", fontWeight = FontWeight.Bold)
                    }
                }
            }

            val inlineErr = decodeError ?: extractionError
            if (!inlineErr.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = inlineErr,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp)
                    )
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
                label = { Text("Key Findings / Biomarkers") },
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

            GlassButton(
                onClick = {
                    val finalNotes = buildString {
                        if (notes.isNotBlank()) append(notes.trim())
                        if (attachedUri != null) {
                            if (isNotEmpty()) append("\n")
                            append("Attached document image selected on device.")
                        }
                    }
                    onSave(title.trim(), selectedCategory, date.trim(), doctorOrLab, keyFindings, finalNotes)
                },
                enabled = title.isNotBlank() && date.isNotBlank() && !isSaving,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
            ) {
                if (isSaving) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Glass.Primary.ink, strokeWidth = 2.dp)
                } else {
                    Text("Save Record", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

private suspend fun loadScaledBitmap(context: Context, uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
    runCatching {
        val raw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        } else {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            }
        } ?: return@withContext null

        val maxDim = 1400
        if (raw.width <= maxDim && raw.height <= maxDim) {
            raw
        } else {
            val ratio = minOf(maxDim.toFloat() / raw.width, maxDim.toFloat() / raw.height)
            Bitmap.createScaledBitmap(
                raw,
                (raw.width * ratio).toInt().coerceAtLeast(1),
                (raw.height * ratio).toInt().coerceAtLeast(1),
                true
            )
        }
    }.getOrNull()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ScheduleAppointmentBottomSheet(
    existing: Appointment?,
    prefill: AppointmentPrefill? = null,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, String, String) -> Unit
) {
    val colors = MedZTheme.colors
    val today = remember { SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date()) }
    var doctor by remember(existing, prefill) { mutableStateOf(existing?.doctorName ?: prefill?.doctorName ?: "") }
    var specialty by remember(existing, prefill) { mutableStateOf(existing?.specialty ?: prefill?.specialty ?: "") }
    var clinic by remember(existing, prefill) { mutableStateOf(existing?.clinicName ?: prefill?.clinicName ?: "") }
    var date by remember(existing, prefill) { mutableStateOf(existing?.date ?: today) }
    var time by remember(existing, prefill) { mutableStateOf(existing?.time ?: "10:00 AM") }
    var visitType by remember(existing, prefill) { mutableStateOf(existing?.type ?: "in-person") }
    var notes by remember(existing, prefill) { mutableStateOf(existing?.notes ?: prefill?.notes ?: "") }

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
                text = if (existing != null) "Reschedule Visit" else "Schedule Visit",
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
                label = { Text("Doctor / Lab & Test *") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = specialty,
                onValueChange = { specialty = it },
                label = { Text("Specialty") },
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

            GlassButton(
                onClick = {
                    onSave(
                        doctor.trim(),
                        specialty.trim(),
                        clinic.trim(),
                        date.trim().ifBlank { today },
                        time.trim().ifBlank { "10:00 AM" },
                        visitType,
                        notes.trim()
                    )
                },
                enabled = doctor.isNotBlank() && !isSaving,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
            ) {
                if (isSaving) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Glass.Primary.ink, strokeWidth = 2.dp)
                } else {
                    Text(if (existing != null) "Update Appointment" else "Save Appointment", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DoctorVisitBriefBottomSheet(
    briefText: String,
    symptomCount14Days: Int,
    onDismiss: () -> Unit,
    onShare: () -> Unit
) {
    val context = LocalContext.current
    val colors = MedZTheme.colors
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
                text = "Doctor Visit Brief",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = colors.inkPrimary
            )
            Text(
                text = if (symptomCount14Days > 0) {
                    "Compiled from confirmed vitals, active medications, lab reports, and $symptomCount14Days recent symptom log(s) (last 14 days)."
                } else {
                    "Compiled from your confirmed vitals, active medications, and lab reports."
                },
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkSecondary
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(colors.iconButtonBg.copy(alpha = 0.7f))
                    .padding(16.dp)
            ) {
                Text(
                    text = briefText,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkPrimary,
                    modifier = Modifier.testTag("doctor_visit_brief_preview_text")
                )
            }
            GlassButton(
                variant = Glass.Clear,
                onClick = { EmergencyQrHelper.printVisitBrief(context, briefText) },
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Icon(Icons.Outlined.Print, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Print Visit Brief")
            }
            GlassButton(
                onClick = onShare,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("share_visit_brief_button")
            ) {
                Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Share Visit Brief", fontWeight = FontWeight.Bold)
            }
        }
    }
}
