package com.example.ui.screens.prescriptions

import com.example.ui.navigation.TabBottomPadding
import androidx.compose.foundation.lazy.LazyListState
import com.example.util.ScheduledMedication
import com.example.data.repository.SharedHealthState
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.material.icons.outlined.Medication
import com.example.ui.components.GlassButton
import com.example.ui.components.Glass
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocalPharmacy
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
fun MedicinesScreen(
    state: SharedHealthState,
    onOpenGuide: () -> Unit,
    viewModel: PrescriptionViewModel,
    appPreferences: AppPreferences,
    userAllergies: String? = null,
    onNavigateToScan: () -> Unit,
    onBookLabTests: (List<String>) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val prescriptions = state.prescriptions
    val appSettings by appPreferences.state.collectAsState()
    val colors = MedZTheme.colors
    var selectedFilter by remember { mutableStateOf("Active") }
    val active = state.activeSchedule(appSettings.scheduledMedications)
    var editor by remember { mutableStateOf<ScheduledMedication?>(null) }
    editor?.let {
        MedicineEditor(it, active, appPreferences) { editor = null }
        return
    }

    val filteredList = when (selectedFilter) {
        "Active" -> prescriptions.filter { it.status == "active" }
        "Completed" -> prescriptions.filter { it.status == "completed" }
        else -> prescriptions
    }

    LazyColumn(
        state = remember { LazyListState() },
        modifier = modifier
            .fillMaxSize()
            .background(colors.backgroundBrush)
            .navigationBarsPadding()
            .testTag("medicines_list")
            .padding(horizontal = 20.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = TabBottomPadding),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassButton(onClick = { editor = ScheduledMedication(name = "") }, modifier = Modifier.weight(1f).testTag("add_medicine")) {
                    Text("Add medicine")
                }
                GlassButton(onClick = onNavigateToScan, variant = Glass.Clear, modifier = Modifier.weight(1f).testTag("scan_new_rx_button")) {
                    Text("Scan Rx")
                }
            }
        }
        item { DailyPlan(active, appPreferences, userAllergies) { editor = it } }
        item {
            GlassButton(onClick = onOpenGuide, variant = Glass.Clear, modifier = Modifier.fillMaxWidth()) {
                Text("Drug Reference Guide")
            }
        }
        item {
            PreferredPharmacySelector(
                selectedPharmacy = appSettings.preferredPharmacy,
                onSelectPharmacy = appPreferences::setPreferredPharmacy
            )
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
                    showIllustration = false
                )
            }
        } else {
            items(filteredList, key = { it.id.ifBlank { it.hashCode() } }) { prescription ->
                val adherencePct = remember(prescription.id, appSettings.doseLogRevision, appSettings.scheduledMedications) {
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
                    onBookLabTests = onBookLabTests,
                    hasSchedule = active.any { it.prescriptionId == prescription.id },
                    adherencePercent = adherencePct,
                    allergyConflicts = conflicts,
                    scheduledNames = active.map { it.name },
                    onSchedule = { editor = it },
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
    onBookLabTests: (List<String>) -> Unit = {},
    hasSchedule: Boolean,
    adherencePercent: Int?,
    allergyConflicts: List<String>,
    scheduledNames: List<String>,
    onSchedule: (ScheduledMedication) -> Unit,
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
                            text = if (hasSchedule) "Today $adherencePercent%" else "Logged days $adherencePercent%",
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

            if (isActive && prescription.id.isNotBlank()) {
                val drafts = buildSyncedSchedule(resolvedMedications)
                drafts.filterNot { draft -> scheduledNames.any { it.equals(draft.name, ignoreCase = true) } }.forEach { draft ->
                    GlassButton(variant = Glass.Clear, modifier = Modifier.fillMaxWidth(),
                        onClick = { onSchedule(draft.copy(prescriptionId = prescription.id)) }) {
                        Text("Schedule ${draft.name}")
                    }
                }
                if (hasSchedule) Text("Log each dose in Today's Medications.", style = MaterialTheme.typography.bodySmall)
            }

            Spacer(modifier = Modifier.height(10.dp))

            GlassButton(
                variant = Glass.Clear,
                onClick = onToggleStatus,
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
