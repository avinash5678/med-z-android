package com.example.ui.screens.prescriptions

import com.example.ui.navigation.TabBottomPadding
import androidx.compose.foundation.lazy.LazyListState
import java.util.Locale
import com.example.util.ScheduledMedication
import com.example.util.DoseSlot
import com.example.util.DoseLogStatus
import com.example.ui.components.MedZCard
import com.example.data.repository.SharedHealthState
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.outlined.Medication
import androidx.compose.material.icons.outlined.HighlightOff
import androidx.compose.material.icons.outlined.Close
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Spring
import com.example.ui.components.glassClick
import com.example.ui.components.ink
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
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
import androidx.compose.runtime.mutableIntStateOf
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
    var adherenceRefreshTick by remember { mutableIntStateOf(0) }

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
                GlassButton(onClick = onNavigateToScan, modifier = Modifier.weight(1f).testTag("scan_new_rx_button")) {
                    Text("Scan New Rx")
                }
                GlassButton(onClick = onOpenGuide, variant = Glass.Clear, modifier = Modifier.weight(1f)) {
                    Text("Drug Reference Guide", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
        item {
            TodaysMedicationsCard(
                scheduledMedications = state.activeSchedule(appSettings.scheduledMedications),
                doseLogRevision = appSettings.doseLogRevision,
                userAllergies = userAllergies,
                getDoseStatus = appPreferences::getDoseLogStatus,
                onSetDoseStatus = appPreferences::setDoseLogStatus,
                onRemoveMedication = appPreferences::removeScheduledMedication,
                onScanRx = onNavigateToScan
            )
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
                val adherencePct = remember(prescription.id, adherenceRefreshTick, appSettings.doseLogRevision, appSettings.scheduledMedications) {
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
                    hasSchedule = appSettings.scheduledMedications.any { it.prescriptionId == prescription.id },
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
    onBookLabTests: (List<String>) -> Unit = {},
    hasSchedule: Boolean,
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

            // Daily Taken / Skipped Adherence Controls for Active Prescriptions
            if (isActive && hasSchedule) {
                Text("Mark individual doses in Today’s Medications above.", style = MaterialTheme.typography.bodySmall)
            } else if (isActive && resolvedMedications.isNotEmpty() && prescription.id.isNotBlank()) {
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GlassButton(
                        variant = if (todayDoseStatus == "taken") Glass.Primary else Glass.Clear,
                        onClick = onMarkTaken,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (todayDoseStatus == "taken") "Taken Today" else "Mark Taken")
                    }
                    GlassButton(
                        variant = if (todayDoseStatus == "skipped") Glass.Primary else Glass.Clear,
                        onClick = onMarkSkipped,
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
            .testTag("todays_medications_card"),
        containerColor = colors.cardSurface,
        cornerRadius = MedZRadii.card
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
