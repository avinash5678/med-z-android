package com.example.ui.screens.prescriptions

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.ui.components.MedZCard
import com.example.ui.theme.MedZTheme
import com.example.util.*
import java.util.Calendar
import kotlinx.coroutines.delay

@Composable
internal fun DoseAlertSwitch(prefs: AppPreferences) {
    val context = LocalContext.current
    val settings by prefs.state.collectAsState()
    var allowed by remember { mutableStateOf(DoseAlerts.allowed(context)) }
    var denied by remember { mutableStateOf(false) }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        allowed = DoseAlerts.allowed(context)
        denied = !allowed
        prefs.setDoseAlerts(allowed)
    }
    LifecycleResumeEffect(Unit) {
        allowed = DoseAlerts.allowed(context)
        if (allowed) denied = false
        onPauseOrDispose { }
    }
    Column(Modifier.fillMaxWidth().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Medicine reminders", fontWeight = FontWeight.SemiBold, color = MedZTheme.colors.inkPrimary)
                Text("For the selected profile on this device. Android may delay alerts.",
                    style = MaterialTheme.typography.bodySmall, color = MedZTheme.colors.inkSecondary)
            }
            Switch(checked = settings.doseAlerts && allowed, onCheckedChange = { enabled ->
                when {
                    !enabled -> prefs.setDoseAlerts(false)
                    DoseAlerts.allowed(context) -> prefs.setDoseAlerts(true)
                    Build.VERSION.SDK_INT >= 33 -> request.launch(Manifest.permission.POST_NOTIFICATIONS)
                    else -> denied = true
                }
            }, modifier = Modifier.testTag("medicine_reminders"))
        }
        if (!allowed && (denied || settings.doseAlerts)) {
            TextButton(onClick = {
                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:${context.packageName}"))
                context.startActivity(intent)
            }) { Text("Notifications blocked · Open settings") }
        }
    }
}

@Composable
internal fun DoseTimes(item: ScheduledMedication, update: (ScheduledMedication) -> Unit) {
    val context = LocalContext.current
    DoseSlot.entries.forEach { slot ->
        val selected = slot in item.slots
        val time = item.minutes[slot]
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            FilterChip(
                selected = selected,
                onClick = {
                    val slots = if (selected) item.slots - slot else (item.slots + slot).sortedBy { it.sortOrder }
                    update(item.copy(slots = slots, minutes = item.minutes - slot))
                },
                label = { Text(slot.label) }, modifier = Modifier.testTag("schedule_${slot.name}")
            )
            Spacer(Modifier.weight(1f))
            if (selected) TextButton(onClick = {
                val initial = time ?: listOf(480, 780, 1200)[slot.sortOrder]
                TimePickerDialog(context, { _, hour, minute ->
                    update(item.copy(minutes = item.minutes + (slot to (hour * 60 + minute))))
                }, initial / 60, initial % 60, true).show()
            }) { Text(time?.let(::clockLabel) ?: "Set time") }
        }
    }
    if (item.slots.isNotEmpty() && !item.scheduleReady) {
        Text("Set a different time for each selected dose, earliest first.", style = MaterialTheme.typography.bodySmall)
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = {
            val date = Calendar.getInstance()
            DatePickerDialog(context, { _, y, m, d ->
                date.set(y, m, d)
                update(item.copy(through = doseDay(date.timeInMillis)))
            }, date.get(Calendar.YEAR), date.get(Calendar.MONTH), date.get(Calendar.DAY_OF_MONTH)).apply {
                datePicker.minDate = System.currentTimeMillis()
            }.show()
        }) { Text(if (item.through.isBlank()) "Set last day · currently ongoing" else "Through ${item.through}") }
        if (item.through.isNotBlank()) TextButton(onClick = { update(item.copy(through = "")) }) { Text("Clear") }
    }
}

internal fun List<ScheduledMedication>.hasSameMedicine(item: ScheduledMedication) =
    any { it.id != item.id && it.name.trim().equals(item.name.trim(), ignoreCase = true) }

@Composable
internal fun MedicineEditor(
    original: ScheduledMedication,
    active: List<ScheduledMedication>,
    prefs: AppPreferences,
    close: () -> Unit
) {
    var item by remember(original) { mutableStateOf(original) }
    val editing = active.any { it.id == original.id }
    val duplicate = active.hasSameMedicine(item)
    var removing by remember { mutableStateOf(false) }
    BackHandler(enabled = !removing, onBack = close)
    if (removing) {
        AlertDialog(onDismissRequest = { removing = false }, title = { Text("Remove from daily schedule?") },
            text = { Text("Reminders for ${item.displayTitle} will stop. Saved prescriptions stay in your records.") },
            confirmButton = { TextButton(onClick = { prefs.removeScheduledMedication(item.id); close() }) { Text("Remove") } },
            dismissButton = { TextButton(onClick = { removing = false }) { Text("Cancel") } })
    }
    Surface(Modifier.fillMaxSize().imePadding(), color = MedZTheme.colors.cardSurface) {
        Column(Modifier.widthIn(max = 540.dp).fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(if (editing) "Edit medicine" else "Add medicine", Modifier.weight(1f),
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                TextButton(onClick = close) { Text("Cancel") }
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(item.name, { item = item.copy(name = it) }, label = { Text("Medicine and strength") },
                    singleLine = true, enabled = !editing, modifier = Modifier.fillMaxWidth().testTag("medicine_name"))
                if (duplicate) Text("Already scheduled. Edit the existing medicine instead.", color = MaterialTheme.colorScheme.error)
                OutlinedTextField(item.dosage, { item = item.copy(dosage = it) }, label = { Text("Dose as prescribed") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(item.instructions, { item = item.copy(instructions = it) }, label = { Text("Instructions") }, modifier = Modifier.fillMaxWidth())
                Text("Daily times", fontWeight = FontWeight.Bold)
                Text("Match your prescription. For non-daily or as-needed medicines, keep the prescription in the vault only.")
                DoseTimes(item) { item = it }
                if (editing) TextButton(onClick = { removing = true }) { Text("Remove from schedule") }
            }
            Button(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp).heightIn(min = 52.dp),
                enabled = !duplicate && item.name.isNotBlank() && item.scheduleReady, onClick = {
                val clean = item.copy(name = item.name.trim(), dosage = item.dosage.trim(), instructions = item.instructions.trim())
                if (editing) prefs.updateMedication(clean) else prefs.addScheduledMedications(listOf(clean))
                close()
            }) { Text("Save schedule") }
        }
    }
}

@Composable
internal fun DailyPlan(items: List<ScheduledMedication>, prefs: AppPreferences, allergies: String?, edit: (ScheduledMedication) -> Unit) {
    val settings by prefs.state.collectAsState()
    val colors = MedZTheme.colors
    var day by remember { mutableStateOf(doseDay()) }
    LaunchedEffect(Unit) {
        while (true) { delay(15_000); day = doseDay() }
    }
    val rows = items.filter { it.activeOn(day) }.flatMap { med -> med.slots.map { PlannedDose(med, it) } }
        .sortedBy { it.medicine.minutes[it.slot] ?: (1440 + it.slot.sortOrder) }
    val statuses = remember(rows, day, settings.doseLogRevision) {
        rows.associateWith { prefs.getDoseLogStatus(it.medicine.id, it.slot) }
    }
    val taken = statuses.values.count { it == DoseLogStatus.TAKEN }
    var selected by remember(day) { mutableStateOf<PlannedDose?>(null) }
    val intent = LocalActivity.current?.intent
    LaunchedEffect(items, day) {
        val key = intent?.getStringExtra(DoseAlerts.REVIEW) ?: return@LaunchedEffect
        val match = plannedDoses(items).find { it.key(day) == key } ?: return@LaunchedEffect
        intent.removeExtra(DoseAlerts.REVIEW)
        selected = match
    }
    MedZCard(modifier = Modifier.fillMaxWidth().testTag("todays_medications_card"), containerColor = colors.cardSurface) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Today's Medications", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = colors.inkPrimary)
            if (rows.isEmpty()) Text("Add a medicine or review a prescription to start a daily plan.", color = colors.inkSecondary)
            else {
                Text("$taken of ${rows.size} doses marked taken · $day", color = colors.inkSecondary)
                LinearProgressIndicator(progress = { taken.toFloat() / rows.size }, modifier = Modifier.fillMaxWidth())
                Text("This log can’t verify what you took. If unsure, check with your pharmacist before taking another dose.",
                    style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary)
            }
            rows.forEach { dose ->
                val med = dose.medicine
                val slot = dose.slot
                val status = statuses[dose]
                HorizontalDivider(color = colors.divider)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(if (slot in med.minutes) "${med.timeLabel(slot)} · ${slot.label}" else "${slot.label} · Set time",
                            color = colors.accent, fontWeight = FontWeight.SemiBold)
                        Text(med.displayTitle, color = colors.inkPrimary, fontWeight = FontWeight.Bold)
                    }
                    TextButton(onClick = { edit(med) }) { Text("Edit") }
                }
                if (med.instructions.isNotBlank()) Text(med.instructions, style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary)
                if (med.through.isNotBlank()) Text("Last day ${med.through}", style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary)
                AllergyConflictChecker.findDetailedConflicts(med.displayTitle, allergies).firstOrNull()?.let {
                    Text(it.message, color = MaterialTheme.colorScheme.error)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (status == null) {
                        Button(onClick = { selected = dose }, modifier = Modifier.testTag("dose_taken_${med.id}_${slot.name.lowercase()}")) { Text("Mark taken") }
                        TextButton(onClick = { if (day == doseDay() && prefs.getDoseLogStatus(med.id, slot) == null)
                            prefs.setDoseLogStatus(med.id, slot, DoseLogStatus.MISSED) },
                            modifier = Modifier.testTag("dose_missed_${med.id}_${slot.name.lowercase()}")) { Text("Missed") }
                    } else {
                        val time = prefs.loggedTime(med.id, slot)
                        Text(if (status == DoseLogStatus.TAKEN) "Taken" + (time?.let { " · logged $it" } ?: "") else "Missed",
                            modifier = Modifier.weight(1f), color = colors.inkPrimary, fontWeight = FontWeight.Bold)
                        TextButton(onClick = { selected = dose }) { Text("Correct log") }
                    }
                }
            }
            if (settings.doseAlerts && items.any { !it.scheduleReady })
                Text("Edit medicines without times to enable their reminders.", color = colors.inkSecondary)
            HorizontalDivider(color = colors.divider)
            DoseAlertSwitch(prefs)
        }
    }
    selected?.takeIf { it in rows }?.let { dose ->
        val med = dose.medicine
        val slot = dose.slot
        val status = statuses[dose]
        val previous = DoseSlot.entries.filter {
            it != slot && prefs.getDoseLogStatus(med.id, it) == DoseLogStatus.TAKEN
        }.joinToString { previousSlot -> prefs.loggedTime(med.id, previousSlot) ?: previousSlot.label }
        AlertDialog(onDismissRequest = { selected = null },
            title = { Text(if (status == null) "Already taken this dose?" else "Clear this entry?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${med.displayTitle} · ${med.timeLabel(slot)}", fontWeight = FontWeight.Bold)
                    if (previous.isNotEmpty()) Text("Other doses logged today: $previous.")
                    Text(if (status == null) "Only confirm if you already took this dose."
                        else "Clear only an incorrect entry. This does not mean another dose is due.")
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (day == doseDay() && prefs.getDoseLogStatus(med.id, slot) == status)
                        prefs.setDoseLogStatus(med.id, slot, if (status == null) DoseLogStatus.TAKEN else null)
                    selected = null
                }) { Text(if (status == null) "Yes, taken" else "Clear entry") }
            }, dismissButton = { TextButton(onClick = { selected = null }) { Text("Cancel") } })
    }
}
