package com.example.ui.screens.prescriptions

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
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocalPharmacy
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.Prescription
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PillChip
import com.example.ui.components.PreferredPharmacySelector
import com.example.ui.components.PrescriptionFulfillmentSection
import com.example.ui.theme.MedZRadii
import com.example.ui.theme.MedZTheme
import com.example.ui.viewmodel.PrescriptionViewModel
import com.example.util.AllergyConflictChecker
import com.example.util.AppPreferences
import com.example.util.IndianPharmacy
import com.example.util.PrescriptionExtrasCodec

@Composable
fun PrescriptionHistoryScreen(
    viewModel: PrescriptionViewModel,
    appPreferences: AppPreferences,
    userAllergies: String? = null,
    onNavigateToScan: () -> Unit,
    onBookLabTests: (List<String>) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val prescriptions by viewModel.prescriptions.collectAsState()
    val appSettings by appPreferences.state.collectAsState()
    val colors = MedZTheme.colors
    var selectedFilter by remember { mutableStateOf("All") }
    var adherenceRefreshTick by remember { mutableIntStateOf(0) }

    val filteredList = when (selectedFilter) {
        "Active" -> prescriptions.filter { it.status == "active" }
        "Completed" -> prescriptions.filter { it.status == "completed" }
        else -> prescriptions
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(colors.backgroundBrush)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Medications & Rx",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = colors.inkPrimary
                    )
                    Text(
                        text = if (prescriptions.isEmpty()) "No prescriptions recorded yet" else "${prescriptions.size} prescriptions tracked",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary
                    )
                }

                Button(
                    onClick = onNavigateToScan,
                    shape = RoundedCornerShape(MedZRadii.chip),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.tabActiveBg,
                        contentColor = colors.tabActiveIcon
                    ),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("scan_new_rx_button")
                ) {
                    Icon(imageVector = Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Scan Rx")
                }
            }
        }

        // Preferred Indian Pharmacy quick selector
        if (prescriptions.isNotEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(MedZRadii.tile),
                    colors = CardDefaults.cardColors(containerColor = colors.cardSurface)
                ) {
                    PreferredPharmacySelector(
                        selectedPharmacy = appSettings.preferredPharmacy,
                        onSelectPharmacy = { appPreferences.setPreferredPharmacy(it) },
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        }

        // Filter chips
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("All", "Active", "Completed").forEach { filter ->
                    PillChip(
                        label = filter,
                        selected = selectedFilter == filter,
                        onClick = { selectedFilter = filter }
                    )
                }
            }
        }

        if (filteredList.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "No prescriptions in this category",
                    subtitle = "Scan doctor slips to track medications, order medicines, book advised lab tests, and check allergy conflicts.",
                    actionLabel = "Scan Prescription",
                    onActionClick = onNavigateToScan,
                    showIllustration = false
                )
            }
        } else {
            items(filteredList, key = { it.id.ifBlank { it.hashCode() } }) { prescription ->
                val todayStatus = remember(prescription.id, adherenceRefreshTick) {
                    appPreferences.getTodayMedicationStatus(prescription.id)
                }
                val adherencePct = remember(prescription.id, adherenceRefreshTick) {
                    appPreferences.getMedicationAdherencePercent(prescription.id)
                }
                val cachedExtras = appSettings.prescriptionExtrasCache[prescription.id]
                val resolvedMeds = remember(prescription, cachedExtras) {
                    PrescriptionExtrasCodec.resolveMedications(prescription, cachedExtras)
                }
                val resolvedLabs = remember(prescription, cachedExtras) {
                    PrescriptionExtrasCodec.resolveRecommendedLabTests(prescription, cachedExtras)
                }
                val checkText = remember(prescription.medicationsSummary, resolvedMeds) {
                    prescription.medicationsSummary
                        ?: PrescriptionExtrasCodec.formatMedicationsSummary(resolvedMeds)
                }
                val conflicts = remember(checkText, userAllergies) {
                    AllergyConflictChecker.findConflicts(checkText, userAllergies)
                }

                PrescriptionItemCard(
                    prescription = prescription,
                    resolvedMedications = resolvedMeds,
                    resolvedLabTests = resolvedLabs,
                    preferredPharmacy = appSettings.preferredPharmacy,
                    onSelectPharmacy = { appPreferences.setPreferredPharmacy(it) },
                    onBookLabTests = onBookLabTests,
                    todayDoseStatus = todayStatus,
                    adherencePercent = adherencePct,
                    allergyConflicts = conflicts,
                    onMarkTaken = {
                        appPreferences.logMedicationDose(prescription.id, "taken")
                        adherenceRefreshTick += 1
                    },
                    onMarkSkipped = {
                        appPreferences.logMedicationDose(prescription.id, "skipped")
                        adherenceRefreshTick += 1
                    },
                    onToggleStatus = {
                        viewModel.togglePrescriptionStatus(prescription.id, prescription.status)
                    }
                )
            }
        }
    }
}

@Composable
fun PrescriptionItemCard(
    prescription: Prescription,
    resolvedMedications: List<com.example.data.model.MedicationItem> = emptyList(),
    resolvedLabTests: List<com.example.data.model.RecommendedLabTest> = emptyList(),
    preferredPharmacy: IndianPharmacy = IndianPharmacy.TATA_1MG,
    onSelectPharmacy: (IndianPharmacy) -> Unit = {},
    onBookLabTests: (List<String>) -> Unit = {},
    todayDoseStatus: String?,
    adherencePercent: Int?,
    allergyConflicts: List<String>,
    onMarkTaken: () -> Unit,
    onMarkSkipped: () -> Unit,
    onToggleStatus: () -> Unit
) {
    val colors = MedZTheme.colors
    val isActive = prescription.status == "active"

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(MedZRadii.card),
        colors = CardDefaults.cardColors(containerColor = colors.cardSurface)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(if (isActive) colors.bentoMint else colors.iconButtonBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocalPharmacy,
                            contentDescription = null,
                            tint = colors.inkPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = prescription.doctorName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = colors.inkPrimary
                        )
                        Text(
                            text = "Prescribed on ${prescription.date}",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.inkSecondary
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Surface(
                        shape = RoundedCornerShape(MedZRadii.chip),
                        color = if (isActive) colors.statusGood.copy(alpha = 0.14f) else colors.iconButtonBg
                    ) {
                        Text(
                            text = if (isActive) "Active" else "Completed",
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isActive) colors.statusGood else colors.inkSecondary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (adherencePercent != null) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Adherence $adherencePercent%",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.accent,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            if (allergyConflicts.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = colors.statusCaution.copy(alpha = 0.16f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = "Allergy conflict",
                            tint = colors.statusCaution,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = allergyConflicts.first(),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.inkPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            if (!prescription.diagnosis.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Diagnosis: ${prescription.diagnosis}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.inkPrimary
                )
            }

            if (resolvedMedications.isNotEmpty() || resolvedLabTests.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                PrescriptionFulfillmentSection(
                    medications = resolvedMedications,
                    recommendedLabTests = resolvedLabTests,
                    preferredPharmacy = preferredPharmacy,
                    onSelectPharmacy = onSelectPharmacy,
                    onBookLabTests = onBookLabTests
                )
            } else if (!prescription.medicationsSummary.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = colors.iconButtonBg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "Medication Schedule",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = colors.accent
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = prescription.medicationsSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkPrimary
                        )
                    }
                }
            }

            if (!prescription.notes.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = prescription.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSecondary
                )
            }

            // Daily Taken / Skipped Adherence Controls for Active Prescriptions
            if (isActive && prescription.id.isNotBlank()) {
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onMarkTaken,
                        shape = RoundedCornerShape(MedZRadii.chip),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (todayDoseStatus == "taken") colors.statusGood else colors.iconButtonBg,
                            contentColor = if (todayDoseStatus == "taken") Color.White else colors.inkPrimary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (todayDoseStatus == "taken") "Taken Today" else "Mark Taken")
                    }
                    OutlinedButton(
                        onClick = onMarkSkipped,
                        shape = RoundedCornerShape(MedZRadii.chip),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (todayDoseStatus == "skipped") "Skipped" else "Skip Dose")
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedButton(
                onClick = onToggleStatus,
                shape = RoundedCornerShape(MedZRadii.chip),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(
                    imageVector = if (isActive) Icons.Default.CheckCircle else Icons.Default.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (isActive) "Mark as Completed" else "Re-activate Prescription")
            }
        }
    }
}
