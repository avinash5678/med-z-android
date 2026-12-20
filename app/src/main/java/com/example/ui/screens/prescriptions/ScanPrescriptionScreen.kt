package com.example.ui.screens.prescriptions

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Biotech
import androidx.compose.material.icons.outlined.Medication
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.MedicationItem
import com.example.data.model.RecommendedLabTest
import com.example.ui.components.PrescriptionFulfillmentSection
import com.example.ui.theme.MedZRadii
import com.example.ui.theme.MedZTheme
import com.example.ui.viewmodel.PrescriptionViewModel
import com.example.util.AllergyConflictChecker
import com.example.util.AppPreferences
import com.example.util.AppSettingsState
import com.example.util.DoseSlot
import com.example.util.IndianPharmacy
import com.example.util.MedicationScheduleParser
import com.example.util.PrescriptionExtrasCodec
import com.example.util.ScheduledMedication
import com.example.util.StoredPrescriptionExtras
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class EditableMedicineDraft(
    val name: String = "",
    val strength: String = "",
    val dosage: String = "",
    val frequency: String = "",
    val duration: String = "",
    val timing: String = "",
    val instructions: String = ""
) {
    fun toModel(): MedicationItem = MedicationItem(
        name = name.trim(),
        strength = strength.trim(),
        dosage = dosage.trim(),
        frequency = frequency.trim(),
        duration = duration.trim(),
        timing = timing.trim(),
        instructions = instructions.trim()
    )
}

private data class EditableLabTestDraft(
    val testName: String = "",
    val notes: String = ""
) {
    fun toModel(): RecommendedLabTest = RecommendedLabTest(
        testName = testName.trim(),
        notes = notes.trim()
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScanPrescriptionScreen(
    viewModel: PrescriptionViewModel,
    userAllergies: String? = null,
    appPreferences: AppPreferences? = null,
    onSavedSuccessfully: () -> Unit,
    onBookLabTests: (List<String>) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val state by viewModel.scanState.collectAsState()
    val appSettings = appPreferences?.state?.collectAsState()?.value ?: AppSettingsState()
    val colors = MedZTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var selectedPages by remember { mutableStateOf<List<Bitmap>>(emptyList()) }
    var selectedPdfLabel by remember { mutableStateOf<String?>(null) }
    var prescriptionTextInput by remember { mutableStateOf("") }
    var showTextInput by remember { mutableStateOf(false) }

    // Android zero-permission Photo Picker (compliant with Google Play Policy)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            selectedPdfLabel = null
            scope.launch {
                val bitmap = loadScaledPrescriptionBitmap(context.contentResolver, uri)
                if (bitmap != null) {
                    selectedBitmap = bitmap
                    selectedPages = listOf(bitmap)
                    viewModel.analyzeImage(bitmap)
                } else {
                    showTextInput = true
                }
            }
        }
    }

    // Zero-permission SAF PDF picker rendered locally to Bitmaps via PdfRenderer
    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val pages = withContext(Dispatchers.IO) {
                    renderPdfPagesToBitmaps(context.contentResolver, uri, maxPages = 3)
                }
                if (pages.isNotEmpty()) {
                    selectedBitmap = pages.first()
                    selectedPages = pages
                    selectedPdfLabel = "PDF attached (${pages.size} page${if (pages.size > 1) "s" else ""})"
                    viewModel.analyzePages(pages)
                } else {
                    showTextInput = true
                }
            }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(colors.backgroundBrush)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Prescription Scanner",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold,
                color = colors.inkPrimary
            )
            Text(
                text = "Scan a prescription photo or PDF to extract medicines and advised lab tests — review every item before saving.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.inkSecondary
            )
        }

        // Upload Area Card (Image + PDF options)
        if (state.savedPrescription == null) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(MedZRadii.card))
                        .clickable {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                        .testTag("prescription_upload_card"),
                    shape = RoundedCornerShape(MedZRadii.card),
                    colors = CardDefaults.cardColors(containerColor = colors.cardSurface)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (selectedBitmap != null) {
                            Image(
                                bitmap = selectedBitmap!!.asImageBitmap(),
                                contentDescription = "Selected Prescription",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(180.dp)
                                    .clip(RoundedCornerShape(16.dp))
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = selectedPdfLabel ?: "Tap to choose different photo",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.accent
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(60.dp)
                                    .clip(CircleShape)
                                    .background(colors.bentoMint),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AddPhotoAlternate,
                                    contentDescription = "Add Photo",
                                    tint = colors.inkPrimary,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Select Prescription Photo",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.inkPrimary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Supports clinic slips, discharge notes, pharmacy labels, and PDF prescriptions",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.inkSecondary,
                                textAlign = TextAlign.Center
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                shape = RoundedCornerShape(MedZRadii.chip),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("prescription_pick_photo_button")
                            ) {
                                Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Photo")
                            }
                            OutlinedButton(
                                onClick = { pdfPickerLauncher.launch(arrayOf("application/pdf")) },
                                shape = RoundedCornerShape(MedZRadii.chip),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("prescription_pick_pdf_button")
                            ) {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Upload PDF")
                            }
                        }
                    }
                }
            }

            // Alternative: Paste / Type Prescription text
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Or analyze via text / clinical note",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary
                    )
                    OutlinedButton(
                        onClick = { showTextInput = !showTextInput },
                        shape = RoundedCornerShape(MedZRadii.chip),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text(if (showTextInput) "Hide text input" else "Enter text")
                    }
                }

                if (showTextInput) {
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = prescriptionTextInput,
                        onValueChange = { prescriptionTextInput = it },
                        placeholder = {
                            Text("Paste medicines, dosages, duration, and any advised lab tests (e.g., CBC, HbA1c)...")
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("prescription_text_field"),
                        shape = RoundedCornerShape(16.dp),
                        minLines = 3
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = {
                            if (prescriptionTextInput.isNotBlank()) {
                                viewModel.analyzeText(prescriptionTextInput)
                            }
                        },
                        enabled = prescriptionTextInput.isNotBlank() && !state.isAnalyzing,
                        shape = RoundedCornerShape(MedZRadii.chip),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.tabActiveBg,
                            contentColor = colors.tabActiveIcon
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                    ) {
                        Icon(imageVector = Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Extract Draft with Med Z AI")
                    }
                }
            }
        }

        // Loading Indicator
        if (state.isAnalyzing) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(MedZRadii.tile),
                    colors = CardDefaults.cardColors(containerColor = colors.cardSurface)
                ) {
                    Row(
                        modifier = Modifier.padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            color = colors.accent,
                            modifier = Modifier.size(28.dp),
                            strokeWidth = 3.dp
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Column {
                            Text(
                                text = "Parsing medicines & lab tests...",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = colors.inkPrimary
                            )
                            Text(
                                text = "You will review and confirm every item before anything is saved",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.inkSecondary
                            )
                        }
                    }
                }
            }
        }

        // Error Banner with Retry affordance
        if (state.errorMessage != null) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.errorContainer
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(imageVector = Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = state.errorMessage ?: "Analysis failed",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                        if (selectedPages.isNotEmpty() || prescriptionTextInput.isNotBlank()) {
                            TextButton(
                                onClick = {
                                    if (selectedPages.isNotEmpty()) {
                                        viewModel.analyzePages(selectedPages)
                                    } else if (prescriptionTextInput.isNotBlank()) {
                                        viewModel.analyzeText(prescriptionTextInput)
                                    }
                                },
                                modifier = Modifier.testTag("scan_retry_button")
                            ) {
                                Text(
                                    text = "Retry",
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }

        // POST-SAVE CONFIRMED SUMMARY: Buy Medicines + Book Recommended Lab Tests
        val savedRx = state.savedPrescription
        if (savedRx != null) {
            item {
                val resolvedMeds = remember(savedRx, appSettings.prescriptionExtrasCache) {
                    PrescriptionExtrasCodec.resolveMedications(
                        savedRx,
                        appSettings.prescriptionExtrasCache[savedRx.id]
                    )
                }
                val resolvedLabs = remember(savedRx, appSettings.prescriptionExtrasCache) {
                    PrescriptionExtrasCodec.resolveRecommendedLabTests(
                        savedRx,
                        appSettings.prescriptionExtrasCache[savedRx.id]
                    )
                }

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("prescription_confirmed_summary_card"),
                    shape = RoundedCornerShape(MedZRadii.card),
                    colors = CardDefaults.cardColors(containerColor = colors.cardSurface)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(colors.statusGood.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = "Saved",
                                    tint = colors.statusGood,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Prescription Saved",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.inkPrimary
                                )
                                Text(
                                    text = "${savedRx.doctorName} • ${savedRx.date}" +
                                        (savedRx.diagnosis?.takeIf { it.isNotBlank() }?.let { " • $it" } ?: ""),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.inkSecondary
                                )
                            }
                        }

                        HorizontalDivider(color = colors.divider)

                        PrescriptionFulfillmentSection(
                            medications = resolvedMeds,
                            recommendedLabTests = resolvedLabs,
                            preferredPharmacy = appSettings.preferredPharmacy,
                            onSelectPharmacy = { pharmacy: IndianPharmacy ->
                                appPreferences?.setPreferredPharmacy(pharmacy)
                            },
                            onBookLabTests = onBookLabTests
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = onSavedSuccessfully,
                                shape = RoundedCornerShape(MedZRadii.chip),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.tabActiveBg,
                                    contentColor = colors.tabActiveIcon
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("confirmed_open_rx_vault_button")
                            ) {
                                Text("Open Rx Vault", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = {
                                    selectedBitmap = null
                                    selectedPages = emptyList()
                                    selectedPdfLabel = null
                                    prescriptionTextInput = ""
                                    viewModel.resetScan()
                                },
                                shape = RoundedCornerShape(MedZRadii.chip),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("scan_another_rx_button")
                            ) {
                                Text("Scan Another", color = colors.inkPrimary, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        } else {
            // MANDATORY HUMAN-IN-THE-LOOP CONFIRMATION SCREEN (never auto-saves AI output!)
            val result = state.analysisResult
            if (result != null) {
                item {
                    val today = remember { SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date()) }
                    val initialNotes = remember(result) {
                        buildString {
                            if (result.generalAdvice.isNotBlank()) append(result.generalAdvice.trim())
                            if (result.followUp.isNotBlank()) {
                                if (isNotEmpty()) append("\n")
                                append("Follow-up: ${result.followUp.trim()}")
                            }
                        }
                    }

                    var doctorEdit by remember(result) { mutableStateOf(result.doctorName) }
                    var dateEdit by remember(result) { mutableStateOf(result.date.ifBlank { today }) }
                    var diagnosisEdit by remember(result) { mutableStateOf(result.diagnosis) }
                    var notesEdit by remember(result) { mutableStateOf(initialNotes) }

                    val medicineDrafts = remember(result) {
                        mutableStateListOf<EditableMedicineDraft>().apply {
                            if (result.medications.isNotEmpty()) {
                                result.medications.forEach { med ->
                                    add(
                                        EditableMedicineDraft(
                                            name = med.name,
                                            strength = med.strength,
                                            dosage = med.dosage,
                                            frequency = med.frequency,
                                            duration = med.duration,
                                            timing = med.timing,
                                            instructions = med.instructions
                                        )
                                    )
                                }
                            } else {
                                add(EditableMedicineDraft())
                            }
                        }
                    }

                    val labTestDrafts = remember(result) {
                        mutableStateListOf<EditableLabTestDraft>().apply {
                            result.recommendedLabTests.forEach { test ->
                                add(EditableLabTestDraft(testName = test.testName, notes = test.notes))
                            }
                        }
                    }

                    val currentMedModels = medicineDrafts.map { it.toModel() }.filter { it.name.isNotBlank() }
                    val currentLabModels = labTestDrafts.map { it.toModel() }.filter { it.testName.isNotBlank() }
                    val medsSummaryForCheck = remember(currentMedModels) {
                        PrescriptionExtrasCodec.formatMedicationsSummary(currentMedModels)
                    }

                    val initialScheduleItems = remember(result) {
                        result.medications.map { med ->
                            val instructions = listOf(med.frequency, med.timing, med.duration)
                                .filter { it.isNotBlank() }
                                .joinToString(" • ")
                            ScheduledMedication(
                                name = listOf(med.name.trim(), med.strength.trim()).filter { it.isNotBlank() }.joinToString(" "),
                                dosage = med.dosage.trim(),
                                instructions = instructions,
                                slots = MedicationScheduleParser.parseSlots(med.frequency, med.timing, med.name)
                            )
                        }.filter { it.name.isNotBlank() }
                    }
                    var scheduleDrafts by remember(result) { mutableStateOf(initialScheduleItems) }

                    val allergyConflicts = remember(medsSummaryForCheck, userAllergies) {
                        AllergyConflictChecker.findDetailedConflicts(medsSummaryForCheck, userAllergies)
                    }
                    val conflictSignature = remember(allergyConflicts) {
                        allergyConflicts.joinToString("|") { it.allergyName.lowercase() }
                    }
                    var allergyAcknowledged by remember(conflictSignature) { mutableStateOf(false) }
                    val canSave = (currentMedModels.isNotEmpty() || currentLabModels.isNotEmpty()) &&
                        !state.isAnalyzing &&
                        (allergyConflicts.isEmpty() || allergyAcknowledged)

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("prescription_editable_review_card"),
                        shape = RoundedCornerShape(MedZRadii.card),
                        colors = CardDefaults.cardColors(containerColor = colors.cardSurface)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Review & Edit Before Saving",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.inkPrimary
                            )

                            // Honest AI Verification Notice
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = colors.bentoButter,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Warning,
                                        contentDescription = "Verify AI draft",
                                        tint = colors.accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "AI-extracted draft — verify every medicine, strength, and lab test against your prescription.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.inkPrimary
                                    )
                                }
                            }

                            // Automatic Allergy Cross-Check across all extracted/edited medicines
                            if (allergyConflicts.isNotEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = colors.statusCaution.copy(alpha = 0.16f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("scan_allergy_conflict_banner")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Default.Warning,
                                                contentDescription = "Allergy conflict warning",
                                                tint = colors.statusCaution,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = "Allergy Safety Check",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = colors.inkPrimary
                                            )
                                        }
                                        allergyConflicts.forEach { conflict ->
                                            Text(
                                                text = conflict.message,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = colors.inkPrimary
                                            )
                                        }
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable { allergyAcknowledged = !allergyAcknowledged }
                                                .padding(vertical = 2.dp)
                                                .testTag("allergy_confirm_checkbox_row"),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Checkbox(
                                                checked = allergyAcknowledged,
                                                onCheckedChange = { allergyAcknowledged = it },
                                                colors = CheckboxDefaults.colors(
                                                    checkedColor = colors.statusCaution,
                                                    checkmarkColor = Color.Black
                                                ),
                                                modifier = Modifier.testTag("allergy_confirm_checkbox")
                                            )
                                            Text(
                                                text = "I understand and will verify with my doctor or pharmacist before saving.",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = colors.inkPrimary
                                            )
                                        }
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = doctorEdit,
                                onValueChange = { doctorEdit = it },
                                label = { Text("Prescribing Clinician") },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = dateEdit,
                                    onValueChange = { dateEdit = it },
                                    label = { Text("Date") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = diagnosisEdit,
                                    onValueChange = { diagnosisEdit = it },
                                    label = { Text("Diagnosis") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            HorizontalDivider(color = colors.divider)

                            // SECTION A: PRESCRIBED MEDICINES (Editable, Add/Remove)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Outlined.Medication, contentDescription = null, tint = colors.accent, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Prescribed Medicines (${medicineDrafts.size})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.inkPrimary
                                    )
                                }
                                TextButton(
                                    onClick = { medicineDrafts.add(EditableMedicineDraft()) },
                                    modifier = Modifier.testTag("add_medicine_draft_button")
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Add Medicine", fontWeight = FontWeight.Bold)
                                }
                            }

                            medicineDrafts.forEachIndexed { idx, draft ->
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = colors.iconButtonBg.copy(alpha = 0.65f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("editable_medicine_row_$idx")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "Medicine ${idx + 1}",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = colors.accent
                                            )
                                            IconButton(
                                                onClick = {
                                                    if (medicineDrafts.size > 1) {
                                                        medicineDrafts.removeAt(idx)
                                                    } else {
                                                        medicineDrafts[0] = EditableMedicineDraft()
                                                    }
                                                },
                                                modifier = Modifier.testTag("remove_medicine_draft_$idx")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.DeleteOutline,
                                                    contentDescription = "Remove medicine ${idx + 1}",
                                                    tint = colors.danger,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }

                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedTextField(
                                                value = draft.name,
                                                onValueChange = { medicineDrafts[idx] = draft.copy(name = it) },
                                                label = { Text("Medicine Name *") },
                                                placeholder = { Text("e.g., Dolo") },
                                                singleLine = true,
                                                shape = RoundedCornerShape(14.dp),
                                                modifier = Modifier
                                                    .weight(1.4f)
                                                    .testTag("med_name_input_$idx")
                                            )
                                            OutlinedTextField(
                                                value = draft.strength,
                                                onValueChange = { medicineDrafts[idx] = draft.copy(strength = it) },
                                                label = { Text("Strength") },
                                                placeholder = { Text("650mg") },
                                                singleLine = true,
                                                shape = RoundedCornerShape(14.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("med_strength_input_$idx")
                                            )
                                        }

                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedTextField(
                                                value = draft.dosage,
                                                onValueChange = { medicineDrafts[idx] = draft.copy(dosage = it) },
                                                label = { Text("Dosage") },
                                                placeholder = { Text("1 tablet") },
                                                singleLine = true,
                                                shape = RoundedCornerShape(14.dp),
                                                modifier = Modifier.weight(1f)
                                            )
                                            OutlinedTextField(
                                                value = draft.frequency,
                                                onValueChange = { medicineDrafts[idx] = draft.copy(frequency = it) },
                                                label = { Text("Frequency") },
                                                placeholder = { Text("1-0-1 / Twice") },
                                                singleLine = true,
                                                shape = RoundedCornerShape(14.dp),
                                                modifier = Modifier.weight(1f)
                                            )
                                            OutlinedTextField(
                                                value = draft.duration,
                                                onValueChange = { medicineDrafts[idx] = draft.copy(duration = it) },
                                                label = { Text("Duration") },
                                                placeholder = { Text("5 days") },
                                                singleLine = true,
                                                shape = RoundedCornerShape(14.dp),
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }
                            }

                            HorizontalDivider(color = colors.divider)

                            // SECTION B: RECOMMENDED LAB TESTS (Editable, Add/Remove)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Outlined.Biotech, contentDescription = null, tint = colors.accent, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Recommended Lab Tests (${labTestDrafts.size})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.inkPrimary
                                    )
                                }
                                TextButton(
                                    onClick = { labTestDrafts.add(EditableLabTestDraft()) },
                                    modifier = Modifier.testTag("add_lab_test_draft_button")
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Add Lab Test", fontWeight = FontWeight.Bold)
                                }
                            }

                            if (labTestDrafts.isEmpty()) {
                                Text(
                                    text = "No lab tests detected on this prescription. Tap \"Add Lab Test\" if your doctor advised any.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.inkMuted
                                )
                            } else {
                                labTestDrafts.forEachIndexed { idx, testDraft ->
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = colors.bentoSky.copy(alpha = 0.45f),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("editable_lab_test_row_$idx")
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "Lab Test ${idx + 1}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = colors.inkPrimary
                                                )
                                                IconButton(
                                                    onClick = { labTestDrafts.removeAt(idx) },
                                                    modifier = Modifier.testTag("remove_lab_test_draft_$idx")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.DeleteOutline,
                                                        contentDescription = "Remove lab test ${idx + 1}",
                                                        tint = colors.danger,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }

                                            OutlinedTextField(
                                                value = testDraft.testName,
                                                onValueChange = { labTestDrafts[idx] = testDraft.copy(testName = it) },
                                                label = { Text("Test Name *") },
                                                placeholder = { Text("e.g., CBC, HbA1c, Lipid Profile") },
                                                singleLine = true,
                                                shape = RoundedCornerShape(14.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("lab_test_name_input_$idx")
                                            )

                                            OutlinedTextField(
                                                value = testDraft.notes,
                                                onValueChange = { labTestDrafts[idx] = testDraft.copy(notes = it) },
                                                label = { Text("Preparation Notes") },
                                                placeholder = { Text("e.g., Fasting required, Morning sample") },
                                                singleLine = true,
                                                shape = RoundedCornerShape(14.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("lab_test_notes_input_$idx")
                                            )
                                        }
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = notesEdit,
                                onValueChange = { notesEdit = it },
                                label = { Text("Precautions & Follow-up") },
                                minLines = 2,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            )

                            // Editable Daily Dose Schedule Chips (auto-parsed from frequency/timing)
                            if (scheduleDrafts.isNotEmpty()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(colors.iconButtonBg)
                                        .padding(14.dp)
                                        .testTag("scan_dose_schedule_editor"),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.Schedule,
                                            contentDescription = "Daily dose schedule",
                                            tint = colors.accent,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Daily Dose Times (Tap to edit)",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.inkPrimary
                                        )
                                    }
                                    scheduleDrafts.forEachIndexed { idx, draft ->
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(
                                                text = draft.displayTitle,
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = colors.inkPrimary
                                            )
                                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                DoseSlot.entries.forEach { slot ->
                                                    val selected = slot in draft.slots
                                                    Surface(
                                                        shape = RoundedCornerShape(MedZRadii.chip),
                                                        color = if (selected) colors.tabActiveBg else colors.cardSurface,
                                                        modifier = Modifier
                                                            .minimumInteractiveComponentSize()
                                                            .clickable {
                                                                val nextSlots = if (selected && draft.slots.size > 1) {
                                                                    draft.slots - slot
                                                                } else if (selected) {
                                                                    draft.slots
                                                                } else {
                                                                    (draft.slots + slot).sortedBy { it.sortOrder }
                                                                }
                                                                scheduleDrafts = scheduleDrafts.toMutableList().also {
                                                                    it[idx] = draft.copy(slots = nextSlots)
                                                                }
                                                            }
                                                            .testTag("dose_chip_${idx}_${slot.name.lowercase()}")
                                                    ) {
                                                        Text(
                                                            text = slot.label,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = if (selected) colors.tabActiveIcon else colors.inkSecondary,
                                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // Primary one-tap: Save & Add to Daily Schedule
                            Button(
                                onClick = {
                                    val editedMeds = currentMedModels
                                    val editedLabs = currentLabModels
                                    val summary = PrescriptionExtrasCodec.formatMedicationsSummary(editedMeds)
                                    val syncedSchedule = buildSyncedSchedule(editedMeds, scheduleDrafts)
                                    viewModel.saveEditedPrescription(
                                        doctorName = doctorEdit,
                                        date = dateEdit,
                                        diagnosis = diagnosisEdit,
                                        medicationsSummary = summary,
                                        notes = notesEdit,
                                        medications = editedMeds,
                                        recommendedLabTests = editedLabs
                                    ) { newPrescriptionId ->
                                        appPreferences?.savePrescriptionExtras(
                                            prescriptionId = newPrescriptionId,
                                            medications = editedMeds,
                                            recommendedLabTests = editedLabs
                                        )
                                        appPreferences?.addScheduledMedications(
                                            syncedSchedule.map { it.copy(prescriptionId = newPrescriptionId) }
                                        )
                                    }
                                },
                                enabled = canSave && appPreferences != null,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .testTag("save_and_schedule_button"),
                                shape = RoundedCornerShape(MedZRadii.chip),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.tabActiveBg,
                                    contentColor = colors.tabActiveIcon
                                )
                            ) {
                                Icon(imageVector = Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Confirm, Save & Add to Schedule", fontWeight = FontWeight.Bold)
                            }

                            // Secondary: Save to Vault without modifying daily schedule
                            OutlinedButton(
                                onClick = {
                                    val editedMeds = currentMedModels
                                    val editedLabs = currentLabModels
                                    val summary = PrescriptionExtrasCodec.formatMedicationsSummary(editedMeds)
                                    viewModel.saveEditedPrescription(
                                        doctorName = doctorEdit,
                                        date = dateEdit,
                                        diagnosis = diagnosisEdit,
                                        medicationsSummary = summary,
                                        notes = notesEdit,
                                        medications = editedMeds,
                                        recommendedLabTests = editedLabs
                                    ) { newPrescriptionId ->
                                        appPreferences?.savePrescriptionExtras(
                                            prescriptionId = newPrescriptionId,
                                            medications = editedMeds,
                                            recommendedLabTests = editedLabs
                                        )
                                    }
                                },
                                enabled = canSave,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("save_prescription_button"),
                                shape = RoundedCornerShape(MedZRadii.chip)
                            ) {
                                Icon(imageVector = Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Confirm & Save Only", fontWeight = FontWeight.SemiBold, color = colors.inkPrimary)
                            }
                        }
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(40.dp))
        }
    }
}

private fun buildSyncedSchedule(
    editedMeds: List<MedicationItem>,
    existingScheduleDrafts: List<ScheduledMedication>
): List<ScheduledMedication> {
    if (editedMeds.isEmpty()) return emptyList()
    return editedMeds.mapIndexed { idx, med ->
        val displayName = listOf(med.name, med.strength).filter { it.isNotBlank() }.joinToString(" ")
        val instructions = listOf(med.frequency, med.timing, med.duration).filter { it.isNotBlank() }.joinToString(" • ")
        val existingSlots = existingScheduleDrafts.getOrNull(idx)?.slots
        ScheduledMedication(
            name = displayName,
            dosage = med.dosage,
            instructions = instructions,
            slots = existingSlots ?: MedicationScheduleParser.parseSlots(med.frequency, med.timing, med.name)
        )
    }
}

private fun renderPdfPagesToBitmaps(
    contentResolver: android.content.ContentResolver,
    uri: Uri,
    maxPages: Int
): List<Bitmap> {
    val bitmaps = mutableListOf<Bitmap>()
    runCatching {
        contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                val count = renderer.pageCount.coerceAtMost(maxPages)
                for (i in 0 until count) {
                    renderer.openPage(i).use { page ->
                        val scale = 2
                        val bmp = Bitmap.createBitmap(
                            (page.width * scale).coerceIn(600, 1800),
                            (page.height * scale).coerceIn(800, 2400),
                            Bitmap.Config.ARGB_8888
                        )
                        bmp.eraseColor(android.graphics.Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bitmaps.add(bmp)
                    }
                }
            }
        }
    }
    return bitmaps
}

private suspend fun loadScaledPrescriptionBitmap(
    contentResolver: android.content.ContentResolver,
    uri: Uri
): Bitmap? = withContext(Dispatchers.IO) {
    runCatching {
        val raw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        } else {
            contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            }
        } ?: return@withContext null

        val maxDim = 1600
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
