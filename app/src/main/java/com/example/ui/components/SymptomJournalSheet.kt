package com.example.ui.components

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Mood
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.SentimentDissatisfied
import androidx.compose.material.icons.outlined.SentimentNeutral
import androidx.compose.material.icons.outlined.SentimentSatisfied
import androidx.compose.material.icons.outlined.SentimentVerySatisfied
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.MedZRadii
import com.example.ui.theme.MedZTheme
import com.example.util.MoodLevel
import com.example.util.SymptomJournalPresets
import com.example.util.SymptomLogEntry
import com.example.util.SymptomSeverity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LogSymptomBottomSheet(
    onDismiss: () -> Unit,
    onSave: (SymptomLogEntry) -> Unit
) {
    val colors = MedZTheme.colors
    val context = LocalContext.current

    var selectedTags by remember { mutableStateOf(setOf<String>()) }
    var customTags by remember { mutableStateOf(listOf<String>()) }
    var customTagInput by remember { mutableStateOf("") }
    var selectedSeverity by remember { mutableStateOf(SymptomSeverity.MILD) }
    var selectedMood by remember { mutableStateOf(MoodLevel.OKAY) }
    var noteText by remember { mutableStateOf("") }
    var selectedTimestampMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var datePresetIndex by remember { mutableIntStateOf(0) } // 0 = Now, 1 = Yesterday, 2 = 2d ago, 3 = Custom

    val allTags = remember(customTags) {
        (SymptomJournalPresets.TAGS + customTags).distinct()
    }
    val formattedDateTime = remember(selectedTimestampMs) {
        SimpleDateFormat("EEE, MMM d • h:mm a", Locale.getDefault()).format(Date(selectedTimestampMs))
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.cardSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 22.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.Mood,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "Quick Symptom & Mood",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = colors.inkPrimary
                    )
                    Text(
                        text = "10-second check-in overlaid on your Health charts",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary
                    )
                }
            }

            // 1. Multi-select Symptom Tags
            Text(
                text = "Symptoms (optional multi-select)",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = colors.inkPrimary
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                allTags.forEach { tag ->
                    val isSelected = tag in selectedTags
                    PillChip(
                        label = tag,
                        selected = isSelected,
                        onClick = {
                            selectedTags = if (isSelected) selectedTags - tag else selectedTags + tag
                        },
                        modifier = Modifier.testTag("symptom_tag_${tag.lowercase().replace(" ", "_")}")
                    )
                }
            }

            // Custom Tag Input
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = customTagInput,
                    onValueChange = { customTagInput = it },
                    placeholder = { Text("Add custom symptom...", color = colors.inkMuted) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.accent,
                        unfocusedBorderColor = colors.divider
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("symptom_custom_tag_input")
                )
                Row(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(MedZRadii.chip))
                        .background(if (customTagInput.isNotBlank()) colors.tabActiveBg else colors.iconButtonBg)
                        .clickable(enabled = customTagInput.isNotBlank()) {
                            val clean = customTagInput.trim()
                            if (clean.isNotBlank()) {
                                customTags = (customTags + clean).distinct()
                                selectedTags = selectedTags + clean
                                customTagInput = ""
                            }
                        }
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .testTag("symptom_add_custom_tag_button"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Add custom tag",
                        tint = if (customTagInput.isNotBlank()) colors.tabActiveIcon else colors.inkMuted,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Add",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (customTagInput.isNotBlank()) colors.tabActiveIcon else colors.inkMuted
                    )
                }
            }

            // 2. Severity Selector
            Text(
                text = "Severity",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = colors.inkPrimary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SymptomSeverity.entries.forEach { sev ->
                    val active = selectedSeverity == sev
                    val activeBg = when (sev) {
                        SymptomSeverity.MILD -> colors.statusGood.copy(alpha = 0.22f)
                        SymptomSeverity.MODERATE -> colors.statusCaution.copy(alpha = 0.22f)
                        SymptomSeverity.SEVERE -> colors.danger.copy(alpha = 0.22f)
                    }
                    val activeFg = when (sev) {
                        SymptomSeverity.MILD -> colors.statusGood
                        SymptomSeverity.MODERATE -> colors.statusCaution
                        SymptomSeverity.SEVERE -> colors.danger
                    }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(MedZRadii.chip))
                            .background(if (active) activeBg else colors.iconButtonBg)
                            .clickable { selectedSeverity = sev }
                            .padding(vertical = 10.dp)
                            .testTag("symptom_severity_${sev.name.lowercase()}"),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = sev.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            color = if (active) activeFg else colors.inkSecondary
                        )
                    }
                }
            }

            // 3. Mood / Energy Scale
            Text(
                text = "Mood & Energy",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = colors.inkPrimary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MoodLevel.entries.forEach { mood ->
                    val active = selectedMood == mood
                    val icon = when (mood) {
                        MoodLevel.LOW -> Icons.Outlined.SentimentDissatisfied
                        MoodLevel.OKAY -> Icons.Outlined.SentimentNeutral
                        MoodLevel.GOOD -> Icons.Outlined.SentimentSatisfied
                        MoodLevel.GREAT -> Icons.Outlined.SentimentVerySatisfied
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (active) colors.accent.copy(alpha = 0.16f) else colors.iconButtonBg)
                            .clickable { selectedMood = mood }
                            .padding(vertical = 8.dp)
                            .testTag("symptom_mood_${mood.name.lowercase()}"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = mood.label,
                            tint = if (active) colors.accent else colors.inkSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = mood.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            color = if (active) colors.accent else colors.inkSecondary
                        )
                    }
                }
            }

            // 4. Date / Time Picker (Defaults to Now)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.Schedule,
                            contentDescription = null,
                            tint = colors.inkSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = formattedDateTime,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.inkPrimary
                        )
                    }
                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(MedZRadii.chip))
                            .background(colors.iconButtonBg)
                            .clickable {
                                val cal = Calendar.getInstance().apply { timeInMillis = selectedTimestampMs }
                                DatePickerDialog(
                                    context,
                                    { _, year, month, day ->
                                        cal.set(Calendar.YEAR, year)
                                        cal.set(Calendar.MONTH, month)
                                        cal.set(Calendar.DAY_OF_MONTH, day)
                                        TimePickerDialog(
                                            context,
                                            { _, hour, minute ->
                                                cal.set(Calendar.HOUR_OF_DAY, hour)
                                                cal.set(Calendar.MINUTE, minute)
                                                selectedTimestampMs = cal.timeInMillis
                                                datePresetIndex = 3
                                            },
                                            cal.get(Calendar.HOUR_OF_DAY),
                                            cal.get(Calendar.MINUTE),
                                            false
                                        ).show()
                                    },
                                    cal.get(Calendar.YEAR),
                                    cal.get(Calendar.MONTH),
                                    cal.get(Calendar.DAY_OF_MONTH)
                                ).apply {
                                    datePicker.maxDate = System.currentTimeMillis()
                                }.show()
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CalendarToday,
                            contentDescription = "Pick date and time",
                            tint = colors.accent,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Pick date & time",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = colors.accent
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Now" to 0, "Yesterday" to 1, "2d ago" to 2).forEach { (label, daysBack) ->
                        PillChip(
                            label = label,
                            selected = datePresetIndex == daysBack,
                            onClick = {
                                datePresetIndex = daysBack
                                selectedTimestampMs = System.currentTimeMillis() - daysBack * 24L * 60L * 60L * 1000L
                            }
                        )
                    }
                }
            }

            // 5. Optional Short Note
            OutlinedTextField(
                value = noteText,
                onValueChange = { noteText = it },
                label = { Text("Short note (optional)") },
                placeholder = { Text("e.g., started after afternoon screen time") },
                singleLine = false,
                maxLines = 2,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = colors.accent,
                    unfocusedBorderColor = colors.divider
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("symptom_note_input")
            )

            Button(
                onClick = {
                    val entry = SymptomLogEntry(
                        timestampMs = selectedTimestampMs,
                        symptoms = selectedTags.toList(),
                        severity = selectedSeverity,
                        mood = selectedMood,
                        note = noteText.trim()
                    )
                    onSave(entry)
                },
                shape = RoundedCornerShape(MedZRadii.chip),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.tabActiveBg,
                    contentColor = colors.tabActiveIcon
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_symptom_log_button")
            ) {
                Text(
                    text = "Save Symptom & Mood Log",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
