package com.example.ui.screens.prescriptions

import androidx.compose.foundation.lazy.LazyListState
import com.example.ui.components.RecommendedLabTestsCard
import androidx.core.content.FileProvider
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.layout.PaddingValues
import java.io.File
import android.widget.Toast
import com.example.ui.components.glassClick
import com.example.ui.components.GlassButton
import com.example.ui.components.GlassIconButton
import com.example.ui.components.Glass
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.example.ui.theme.MedZRadii
import com.example.ui.theme.MedZTheme
import com.example.ui.viewmodel.PrescriptionViewModel
import com.example.util.AllergyConflictChecker
import com.example.util.AppPreferences
import com.example.util.AppSettingsState
import com.example.util.DoseSlot
import com.example.util.MedicationScheduleParser
import com.example.util.PrescriptionExtrasCodec
import com.example.util.ScheduledMedication
import java.util.Date
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
    var showSource by remember(state.analysisResult) { mutableStateOf(false) }

    fun analyzePhoto(uri: Uri, temporary: File? = null) {
        selectedPdfLabel = null
        scope.launch {
            try {
                val bitmap = loadScaledPrescriptionBitmap(context.contentResolver, uri)
                if (bitmap != null) {
                    selectedBitmap = bitmap
                    selectedPages = listOf(bitmap)
                    viewModel.analyzeImage(bitmap)
                } else {
                    showTextInput = true
                    Toast.makeText(context, "Could not read photo", Toast.LENGTH_SHORT).show()
                }
            } finally {
                temporary?.delete()
            }
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) {
        if (it != null) analyzePhoto(it)
    }
    var capture by rememberSaveable { mutableStateOf<String?>(null) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        val file = capture?.let { File(it) } ?: return@rememberLauncherForActivityResult
        capture = null
        if (saved) analyzePhoto(Uri.fromFile(file), file) else file.delete()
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
        state = remember(state.analysisResult, state.savedPrescriptionId) { LazyListState() },
        modifier = modifier
            .fillMaxSize()
            .background(colors.backgroundBrush)
            .navigationBarsPadding()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 116.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(10.dp))
            if (state.savedPrescription == null) Text(
                text = "Scan a prescription photo or PDF to extract medicines and advised lab tests. Review every item before saving.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.inkSecondary
            )
        }

        // Upload Area Card (Image + PDF options)
        if (state.savedPrescription == null && state.analysisResult != null) {
            item {
                GlassButton(variant = Glass.Clear, onClick = { showSource = !showSource }) {
                    Text(if (showSource) "Hide source" else "View or replace source")
                }
            }
        }
        if (state.savedPrescription == null && (state.analysisResult == null || showSource)) {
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
                        GlassButton(
                            onClick = {
                                try {
                                    val directory = File(context.cacheDir, "prescriptions").apply { mkdirs() }
                                    val file = File.createTempFile("rx-", ".jpg", directory)
                                    capture = file.path
                                    camera.launch(FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file))
                                } catch (e: Exception) {
                                    capture?.let { File(it).delete() }
                                    capture = null
                                    Toast.makeText(context, "Camera unavailable. Choose a photo instead.", Toast.LENGTH_LONG).show()
                                }
                            },
                            enabled = !state.isAnalyzing,
                            modifier = Modifier.fillMaxWidth().testTag("capture_prescription")
                        ) { Text("Take Photo") }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            GlassButton(
                                variant = Glass.Clear,
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("prescription_pick_photo_button")
                            ) {
                                Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Photo")
                            }
                            GlassButton(
                                variant = Glass.Clear,
                                onClick = { pdfPickerLauncher.launch(arrayOf("application/pdf")) },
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
                        text = "Or analyze a text note",
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary
                    )
                    GlassButton(
                        variant = Glass.Clear,
                        onClick = { showTextInput = !showTextInput },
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
                    GlassButton(
                        onClick = {
                            if (prescriptionTextInput.isNotBlank()) {
                                viewModel.analyzeText(prescriptionTextInput)
                            }
                        },
                        enabled = prescriptionTextInput.isNotBlank() && !state.isAnalyzing,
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
                            GlassButton(
                                variant = Glass.Clear,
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

                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            GlassButton(
                                onClick = onSavedSuccessfully,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("confirmed_open_rx_vault_button")
                            ) {
                                Text("Order / Manage Medicines", fontWeight = FontWeight.Bold)
                            }
                            if (resolvedLabs.isNotEmpty()) {
                                RecommendedLabTestsCard(
                                    labTests = resolvedLabs,
                                    onBookTest = { onBookLabTests(listOf(it)) },
                                    onBookAllTests = onBookLabTests
                                )
                            }
                            GlassButton(
                                variant = Glass.Clear,
                                onClick = {
                                    selectedBitmap = null
                                    selectedPages = emptyList()
                                    selectedPdfLabel = null
                                    prescriptionTextInput = ""
                                    viewModel.resetScan()
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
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
                    var dateEdit by remember(result) { mutableStateOf(result.date) }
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

                    var scheduleDrafts by remember(currentMedModels) {
                        mutableStateOf(buildSyncedSchedule(currentMedModels))
                    }

                    val allergyConflicts = remember(medsSummaryForCheck, userAllergies) {
                        AllergyConflictChecker.findDetailedConflicts(medsSummaryForCheck, userAllergies)
                    }
                    val conflictSignature = remember(allergyConflicts) {
                        allergyConflicts.joinToString("|") { it.allergyName.lowercase() }
                    }
                    var allergyAcknowledged by remember(conflictSignature) { mutableStateOf(false) }
                    val canSave = doctorEdit.isNotBlank() && dateEdit.isNotBlank() && (currentMedModels.isNotEmpty() || currentLabModels.isNotEmpty()) &&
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
                                label = { Text("Prescribing clinician (required)") },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = dateEdit,
                                    onValueChange = { dateEdit = it },
                                    label = { Text("Date (required)") },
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
                                GlassButton(
                                    variant = Glass.Clear,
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
                                            GlassIconButton(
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
                                                singleLine = true,
                                                shape = RoundedCornerShape(14.dp),
                                                modifier = Modifier.weight(1f)
                                            )
                                            OutlinedTextField(
                                                value = draft.frequency,
                                                onValueChange = { medicineDrafts[idx] = draft.copy(frequency = it) },
                                                label = { Text("Frequency") },
                                                singleLine = true,
                                                shape = RoundedCornerShape(14.dp),
                                                modifier = Modifier.weight(1f)
                                            )
                                            OutlinedTextField(
                                                value = draft.duration,
                                                onValueChange = { medicineDrafts[idx] = draft.copy(duration = it) },
                                                label = { Text("Duration") },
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
                                GlassButton(
                                    variant = Glass.Clear,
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
                                                GlassIconButton(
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
                                                        color = Color.Transparent,
                                                        modifier = Modifier
                                                            .minimumInteractiveComponentSize()
                                                            .glassClick(if (selected) Glass.Thumb else Glass.Track) {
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
                                                            color = colors.inkPrimary,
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
                            GlassButton(
                                onClick = {
                                    val editedMeds = currentMedModels
                                    val editedLabs = currentLabModels
                                    val summary = PrescriptionExtrasCodec.formatMedicationsSummary(editedMeds)
                                    val syncedSchedule = scheduleDrafts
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
                                enabled = canSave && appPreferences != null && scheduleDrafts.isNotEmpty() && scheduleDrafts.all { it.slots.isNotEmpty() },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .testTag("save_and_schedule_button"),
                            ) {
                                Icon(imageVector = Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Confirm, Save & Add to Schedule", fontWeight = FontWeight.Bold)
                            }

                            // Secondary: Save to Vault without modifying daily schedule
                            GlassButton(
                                variant = Glass.Clear,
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

    }
}

private fun buildSyncedSchedule(
    editedMeds: List<MedicationItem>
): List<ScheduledMedication> {
    if (editedMeds.isEmpty()) return emptyList()
    return editedMeds.map { med ->
        val displayName = listOf(med.name, med.strength).filter { it.isNotBlank() }.joinToString(" ")
        val instructions = listOf(med.frequency, med.timing, med.duration).filter { it.isNotBlank() }.joinToString(" • ")
        ScheduledMedication(
            name = displayName,
            dosage = med.dosage,
            instructions = instructions,
            slots = MedicationScheduleParser.parseSlots(med.frequency, med.timing)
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
