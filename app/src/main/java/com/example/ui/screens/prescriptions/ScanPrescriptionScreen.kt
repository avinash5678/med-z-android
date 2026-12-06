package com.example.ui.screens.prescriptions

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.ui.theme.MedZRadii
import com.example.ui.theme.MedZTheme
import com.example.ui.viewmodel.PrescriptionViewModel
import com.example.util.AllergyConflictChecker
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ScanPrescriptionScreen(
    viewModel: PrescriptionViewModel,
    userAllergies: String? = null,
    onSavedSuccessfully: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.scanState.collectAsState()
    val colors = MedZTheme.colors
    val context = LocalContext.current
    var selectedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var prescriptionTextInput by remember { mutableStateOf("") }
    var showTextInput by remember { mutableStateOf(false) }

    // Android zero-permission Photo Picker (compliant with Google Play Policy)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val source = ImageDecoder.createSource(context.contentResolver, uri)
                    ImageDecoder.decodeBitmap(source)
                } else {
                    @Suppress("DEPRECATION")
                    MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                }
                selectedBitmap = bitmap
                viewModel.analyzeImage(bitmap)
            } catch (e: Exception) {
                showTextInput = true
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
                text = "Scan or paste a prescription to extract a draft — review and edit every dosage before saving.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.inkSecondary
            )
        }

        // Upload Area Card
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
                        .padding(24.dp),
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
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Tap to choose different photo",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.accent
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(colors.bentoMint),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.AddPhotoAlternate,
                                contentDescription = "Add Photo",
                                tint = colors.inkPrimary,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "Select Prescription Photo",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.inkPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Supports clinic slips, hospital discharge notes, and pharmacy labels",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkSecondary,
                            textAlign = TextAlign.Center
                        )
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
                    shape = RoundedCornerShape(MedZRadii.chip)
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
                        Text("Paste medication instructions, dosages, frequency, and duration...")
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
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(imageVector = Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Extract Draft with Med Z AI")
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
                                text = "Parsing prescription draft...",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = colors.inkPrimary
                            )
                            Text(
                                text = "You will review and edit every field before anything is saved",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.inkSecondary
                            )
                        }
                    }
                }
            }
        }

        // Error Banner
        if (state.errorMessage != null) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.errorContainer
                ) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(imageVector = Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = state.errorMessage ?: "Analysis failed",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }
        }

        // Editable Review Screen (never auto-saves AI output!)
        val result = state.analysisResult
        if (result != null) {
            item {
                val today = remember { SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date()) }
                val initialMeds = remember(result) {
                    result.medications.joinToString("\n") { med ->
                        "${med.name} ${med.dosage} (${med.frequency}, ${med.timing}) - ${med.duration}".trim()
                    }
                }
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
                var medsEdit by remember(result) { mutableStateOf(initialMeds) }
                var notesEdit by remember(result) { mutableStateOf(initialNotes) }

                val allergyConflicts = remember(medsEdit, userAllergies) {
                    AllergyConflictChecker.findConflicts(medsEdit, userAllergies)
                }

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
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Review & Edit Before Saving",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.inkPrimary
                            )
                        }

                        // Honest AI Confidence / Human Verification Notice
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
                                    text = "AI-extracted draft — verify every drug name, strength, and schedule against your physical prescription.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.inkPrimary
                                )
                            }
                        }

                        // Real Allergy Conflict Check against User's Profile Allergies
                        if (allergyConflicts.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = colors.danger.copy(alpha = 0.14f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("scan_allergy_conflict_banner")
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = "Allergy Conflict Warning",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.danger
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    allergyConflicts.forEach { warning ->
                                        Text(
                                            text = "• $warning",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.inkPrimary
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Confirm with your pharmacist or doctor before taking this medication.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.danger
                                    )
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

                        OutlinedTextField(
                            value = medsEdit,
                            onValueChange = { medsEdit = it },
                            label = { Text("Medications & Dosages *") },
                            minLines = 3,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = notesEdit,
                            onValueChange = { notesEdit = it },
                            label = { Text("Precautions & Follow-up") },
                            minLines = 2,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Button(
                            onClick = {
                                viewModel.saveEditedPrescription(
                                    doctorName = doctorEdit,
                                    date = dateEdit,
                                    diagnosis = diagnosisEdit,
                                    medicationsSummary = medsEdit,
                                    notes = notesEdit
                                ) {
                                    onSavedSuccessfully()
                                }
                            },
                            enabled = medsEdit.isNotBlank() && !state.isAnalyzing,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("save_prescription_button"),
                            shape = RoundedCornerShape(MedZRadii.chip),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.tabActiveBg,
                                contentColor = colors.tabActiveIcon
                            )
                        ) {
                            Icon(imageVector = Icons.Default.Check, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Confirm & Save Prescription", fontWeight = FontWeight.Bold)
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
