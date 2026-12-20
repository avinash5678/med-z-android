package com.example.util

import com.example.data.repository.SharedHealthState
import java.util.Locale

enum class ContextCategory(
    val title: String,
    val emptyHint: String
) {
    LAB_REPORTS(
        title = "Lab Reports & Findings",
        emptyHint = "No lab reports saved yet"
    ),
    MEDICATIONS(
        title = "Prescriptions & Active Meds",
        emptyHint = "No prescriptions or scheduled meds saved yet"
    ),
    VITALS_7D(
        title = "Last 7-Day Vitals Snapshot",
        emptyHint = "No vitals logged in the last 7 days"
    ),
    SYMPTOMS_7D(
        title = "Recent Symptom & Mood Logs (7D)",
        emptyHint = "No symptoms or mood logs in the last 7 days"
    )
}

data class AttachableContextItem(
    val id: String,
    val category: ContextCategory,
    val chipLabel: String,
    val subtitle: String,
    val serializedBlock: String
)

object AssistantContextBuilder {

    fun buildAvailableItems(
        sharedState: SharedHealthState,
        settings: AppSettingsState,
        nowMillis: Long = System.currentTimeMillis()
    ): List<AttachableContextItem> {
        val items = mutableListOf<AttachableContextItem>()

        // 1. Lab Reports / Extracted Findings (strictly from real records)
        val labRecords = sharedState.records.filter {
            it.category.equals("Lab", ignoreCase = true) || !it.keyFindings.isNullOrBlank()
        }
        labRecords.forEachIndexed { idx, rec ->
            val findings = rec.keyFindings?.takeIf { it.isNotBlank() }
                ?: rec.notes?.takeIf { it.isNotBlank() }
                ?: "No extracted notes"
            val labSource = rec.doctorOrLab?.takeIf { it.isNotBlank() }?.let { " • $it" } ?: ""
            val labelDate = rec.date.takeIf { it.isNotBlank() } ?: "Saved"
            items.add(
                AttachableContextItem(
                    id = "lab_${rec.id.ifBlank { idx.toString() }}",
                    category = ContextCategory.LAB_REPORTS,
                    chipLabel = "${rec.title.take(24)} ($labelDate)",
                    subtitle = "${rec.category}$labSource — $findings",
                    serializedBlock = "Lab Report: ${rec.title} | Date: $labelDate$labSource | Findings: $findings"
                )
            )
        }

        // 2. Prescriptions & Active Daily Schedule
        if (settings.scheduledMedications.isNotEmpty()) {
            val scheduleSummary = settings.scheduledMedications.joinToString("; ") { med ->
                val slots = med.slots.joinToString("/") { it.label }
                "${med.displayTitle} [$slots]"
            }
            val allergyNote = sharedState.userProfile?.allergies?.takeIf { it.isNotBlank() }
                ?.let { " | Listed Allergies: $it" } ?: ""
            items.add(
                AttachableContextItem(
                    id = "med_daily_schedule",
                    category = ContextCategory.MEDICATIONS,
                    chipLabel = "Daily Meds (${settings.scheduledMedications.size})",
                    subtitle = settings.scheduledMedications.joinToString(", ") { it.name },
                    serializedBlock = "Current Daily Medication Schedule: $scheduleSummary$allergyNote"
                )
            )
        }

        sharedState.prescriptions.forEachIndexed { idx, rx ->
            val medsText = rx.medicationsSummary?.takeIf { it.isNotBlank() }
                ?: rx.notes?.takeIf { it.isNotBlank() }
                ?: "No medication summary"
            val dx = rx.diagnosis?.takeIf { it.isNotBlank() } ?: "Prescription"
            val allergyNote = sharedState.userProfile?.allergies?.takeIf { it.isNotBlank() }
                ?.let { " | Listed Allergies: $it" } ?: ""
            items.add(
                AttachableContextItem(
                    id = "rx_${rx.id.ifBlank { idx.toString() }}",
                    category = ContextCategory.MEDICATIONS,
                    chipLabel = "Rx: ${dx.take(20)} (${rx.date})",
                    subtitle = "${rx.doctorName} • $medsText",
                    serializedBlock = "Saved Prescription ($dx, ${rx.date}, ${rx.doctorName}, Status: ${rx.status}): $medsText$allergyNote"
                )
            )
        }

        // 3. Last 7-Day Vitals Snapshot (strictly from HealthStore real readings)
        val metrics7d = ClinicalEvaluator.filterMetricsByDays(sharedState.metrics, days = 7, nowMillis = nowMillis)
        if (metrics7d.isNotEmpty()) {
            val hrValues = metrics7d.mapNotNull { it.heartRate }
            val bpMetrics = metrics7d.filter { it.bloodPressureSys != null && it.bloodPressureDia != null }
            val sleepValues = metrics7d.mapNotNull { it.sleepHours }
            val stepValues = metrics7d.mapNotNull { it.steps }
            val sugarValues = metrics7d.mapNotNull { it.bloodSugar }
            val hrvMs = ClinicalEvaluator.computeHrvSdnnMs(metrics7d)

            val summaryParts = mutableListOf<String>()
            val subtitleParts = mutableListOf<String>()

            if (hrValues.isNotEmpty()) {
                val avgHr = hrValues.average().toInt()
                summaryParts.add(
                    "Heart Rate (${hrValues.size} logs): latest ${hrValues.first()} bpm, avg $avgHr bpm, range ${hrValues.min()}–${hrValues.max()} bpm"
                )
                subtitleParts.add("HR ${hrValues.first()} bpm")
            }
            if (hrvMs != null) {
                summaryParts.add("HRV (SDNN): $hrvMs ms")
                subtitleParts.add("HRV $hrvMs ms")
            }
            if (bpMetrics.isNotEmpty()) {
                val latestBp = bpMetrics.first()
                summaryParts.add("Blood Pressure (${bpMetrics.size} logs): latest ${latestBp.bloodPressureSys}/${latestBp.bloodPressureDia} mmHg")
                subtitleParts.add("BP ${latestBp.bloodPressureSys}/${latestBp.bloodPressureDia}")
            }
            if (sleepValues.isNotEmpty()) {
                val avgSleep = String.format(Locale.US, "%.1f", sleepValues.average())
                summaryParts.add("Sleep (${sleepValues.size} logs): avg $avgSleep hrs/night, latest ${String.format(Locale.US, "%.1f", sleepValues.first())} hrs")
                subtitleParts.add("Sleep $avgSleep h avg")
            }
            if (stepValues.isNotEmpty()) {
                val avgSteps = stepValues.average().toInt()
                summaryParts.add("Steps (${stepValues.size} logs): latest ${stepValues.first()}, avg $avgSteps/day")
                subtitleParts.add("${stepValues.first()} steps")
            }
            if (sugarValues.isNotEmpty()) {
                summaryParts.add("Blood Glucose (${sugarValues.size} logs): latest ${sugarValues.first()} mg/dL")
            }

            if (summaryParts.isNotEmpty()) {
                items.add(
                    AttachableContextItem(
                        id = "vitals_7d_snapshot",
                        category = ContextCategory.VITALS_7D,
                        chipLabel = "7D Vitals Snapshot",
                        subtitle = subtitleParts.joinToString(" • ").ifBlank { "${metrics7d.size} readings logged" },
                        serializedBlock = "Last 7-Day Real Vitals Snapshot: ${summaryParts.joinToString("; ")}"
                    )
                )
            }
        }

        // 4. Recent Symptom & Mood Logs (last 7 days)
        val recentSymptoms = SymptomJournalParser.filterRecent(settings.symptomLogs, days = 7, nowMillis = nowMillis)
        if (recentSymptoms.isNotEmpty()) {
            if (recentSymptoms.size > 1) {
                val combinedText = recentSymptoms.take(10).joinToString("; ") { entry ->
                    val noteSuffix = entry.note.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: ""
                    "${entry.formattedTimeLabel()}: ${entry.displayHeadline()} [${entry.severity.label}, Mood: ${entry.mood.label}]$noteSuffix"
                }
                items.add(
                    AttachableContextItem(
                        id = "symptoms_7d_summary",
                        category = ContextCategory.SYMPTOMS_7D,
                        chipLabel = "7D Symptoms (${recentSymptoms.size})",
                        subtitle = recentSymptoms.take(3).joinToString(" • ") { it.displayHeadline() },
                        serializedBlock = "Recent Symptom & Mood Logs (Last 7 Days): $combinedText"
                    )
                )
            }
            recentSymptoms.take(5).forEach { entry ->
                val noteSuffix = entry.note.takeIf { it.isNotBlank() }?.let { " — Note: $it" } ?: ""
                items.add(
                    AttachableContextItem(
                        id = "symptom_${entry.id}",
                        category = ContextCategory.SYMPTOMS_7D,
                        chipLabel = "${entry.displayHeadline().take(20)} (${entry.severity.label})",
                        subtitle = "${entry.formattedTimeLabel()} • Mood: ${entry.mood.label}",
                        serializedBlock = "Symptom Log (${entry.formattedTimeLabel()}): ${entry.displayHeadline()} | Severity: ${entry.severity.label} | Mood: ${entry.mood.label}$noteSuffix"
                    )
                )
            }
        }

        return items
    }

    /**
     * Strictly opt-in prompt builder: NOTHING from the user's vault is ever included
     * unless explicitly attached for this specific message.
     */
    fun buildPromptWithAttachedContext(
        userQuery: String,
        attachedItems: List<AttachableContextItem>
    ): String {
        if (attachedItems.isEmpty()) return userQuery
        val contextBlock = attachedItems.joinToString("\n") { "- ${it.serializedBlock}" }
        return """
            |READ-ONLY USER-ATTACHED HEALTH CONTEXT (explicitly shared for this message only):
            |$contextBlock
            |
            |INSTRUCTION: Ground your plain-language informational response in the attached records above when relevant. Do not diagnose or prescribe. Remind the user to confirm medical decisions with their clinician.
            |
            |User question: $userQuery
        """.trimMargin()
    }

    fun suggestFollowUpPrompts(attachedItems: List<AttachableContextItem>): List<String> {
        if (attachedItems.isEmpty()) return emptyList()
        val categories = attachedItems.map { it.category }.toSet()
        val suggestions = linkedSetOf<String>()

        if (ContextCategory.LAB_REPORTS in categories) {
            suggestions.add("Explain these lab values in plain language")
            suggestions.add("What questions should I ask my doctor about this?")
        }
        if (ContextCategory.SYMPTOMS_7D in categories && ContextCategory.VITALS_7D in categories) {
            suggestions.add("Summarize my last 7 days of sleep and symptoms")
            suggestions.add("Help me spot patterns to mention to my doctor")
        } else if (ContextCategory.SYMPTOMS_7D in categories) {
            suggestions.add("Summarize my recent symptoms for a doctor visit")
            suggestions.add("What questions should I ask my doctor about these symptoms?")
        } else if (ContextCategory.VITALS_7D in categories) {
            suggestions.add("Summarize my last 7 days of heart rate, HRV, and sleep")
            suggestions.add("What questions should I ask my doctor about these trends?")
        }
        if (ContextCategory.MEDICATIONS in categories) {
            suggestions.add("Explain how these medicines are typically timed")
            suggestions.add("What precautions or interactions should I confirm with my pharmacist?")
        }

        return suggestions.take(3)
    }
}
