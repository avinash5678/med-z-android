package com.example.util

import com.example.data.repository.SharedHealthState
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

enum class SymptomSeverity(val label: String) {
    MILD("Mild"),
    MODERATE("Moderate"),
    SEVERE("Severe");

    companion object {
        fun fromName(raw: String?): SymptomSeverity {
            return entries.firstOrNull {
                it.name.equals(raw, ignoreCase = true) || it.label.equals(raw, ignoreCase = true)
            } ?: MILD
        }
    }
}

enum class MoodLevel(val label: String, val score: Int) {
    LOW("Low", 1),
    OKAY("Okay", 2),
    GOOD("Good", 3),
    GREAT("Great", 4);

    companion object {
        fun fromName(raw: String?): MoodLevel {
            return entries.firstOrNull {
                it.name.equals(raw, ignoreCase = true) || it.label.equals(raw, ignoreCase = true)
            } ?: OKAY
        }
    }
}

object SymptomJournalPresets {
    val TAGS: List<String> = listOf(
        "Headache",
        "Fatigue",
        "Fever",
        "Acidity",
        "Cough/Cold",
        "Body Ache",
        "Dizziness",
        "Poor Sleep",
        "Stress/Anxiety"
    )
}

data class SymptomLogEntry(
    val id: String = UUID.randomUUID().toString(),
    val timestampMs: Long = System.currentTimeMillis(),
    val symptoms: List<String> = emptyList(),
    val severity: SymptomSeverity = SymptomSeverity.MILD,
    val mood: MoodLevel = MoodLevel.OKAY,
    val note: String = ""
) {
    fun dateKey(timeZone: TimeZone = TimeZone.getDefault()): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            this.timeZone = timeZone
        }
        return fmt.format(Date(timestampMs))
    }

    fun formattedTimeLabel(): String {
        val fmt = SimpleDateFormat("MMM d, h:mm a", Locale.getDefault())
        return fmt.format(Date(timestampMs))
    }

    fun displayHeadline(): String {
        return if (symptoms.isNotEmpty()) symptoms.joinToString(", ") else "Mood Check-in"
    }
}

object SymptomJournalParser {
    fun latestStress(entries: List<SymptomLogEntry>): String {
        val reported = entries.filter { it.symptoms == listOf("Stress/Anxiety") }
        if (reported.size < 3) return "—"
        return reported.maxBy { it.timestampMs }.severity.label
    }


    fun toJsonString(entries: List<SymptomLogEntry>): String {
        val arr = JSONArray()
        entries.forEach { entry ->
            val obj = JSONObject()
            obj.put("id", entry.id)
            obj.put("timestampMs", entry.timestampMs)
            obj.put("symptoms", JSONArray(entry.symptoms))
            obj.put("severity", entry.severity.name)
            obj.put("mood", entry.mood.name)
            obj.put("note", entry.note)
            arr.put(obj)
        }
        return arr.toString()
    }

    fun fromJsonString(raw: String?): List<SymptomLogEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val ts = obj.optLong("timestampMs", 0L)
                    if (ts <= 0L) continue
                    val symArr = obj.optJSONArray("symptoms") ?: JSONArray()
                    val symptoms = (0 until symArr.length())
                        .mapNotNull { idx -> symArr.optString(idx)?.trim()?.takeIf { it.isNotBlank() } }
                        .distinct()
                    add(
                        SymptomLogEntry(
                            id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                            timestampMs = ts,
                            symptoms = symptoms,
                            severity = SymptomSeverity.fromName(obj.optString("severity")),
                            mood = MoodLevel.fromName(obj.optString("mood")),
                            note = obj.optString("note", "").trim()
                        )
                    )
                }
            }.sortedByDescending { it.timestampMs }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun filterRecent(
        entries: List<SymptomLogEntry>,
        days: Int,
        nowMillis: Long = System.currentTimeMillis()
    ): List<SymptomLogEntry> {
        val cutoff = nowMillis - days * 24L * 60L * 60L * 1000L
        return entries
            .filter { it.timestampMs >= cutoff && it.timestampMs <= nowMillis }
            .sortedByDescending { it.timestampMs }
    }

    fun groupByDateKey(
        entries: List<SymptomLogEntry>,
        days: Int,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): Map<String, List<SymptomLogEntry>> {
        return filterRecent(entries, days, nowMillis).groupBy { it.dateKey(timeZone) }
    }

    fun buildDoctorVisitBriefText(
        sharedState: SharedHealthState,
        scheduledMeds: List<ScheduledMedication>,
        symptomLogs: List<SymptomLogEntry>,
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        val dateStr = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(nowMillis))
        val sb = StringBuilder()
        sb.appendLine("MED Z — DOCTOR VISIT BRIEF ($dateStr)")
        if (sharedState.fullDisplayName.isNotBlank()) sb.appendLine("Patient: ${sharedState.fullDisplayName}")
        sharedState.userProfile?.let { p ->
            val demographics = listOfNotNull(
                p.age?.let { "Age $it" },
                p.gender?.takeIf { it.isNotBlank() },
                p.bloodGroup?.takeIf { it.isNotBlank() }?.let { "Blood Group: $it" }
            )
            if (demographics.isNotEmpty()) sb.appendLine(demographics.joinToString(" • "))
            p.allergies?.takeIf { it.isNotBlank() }?.let { sb.appendLine("Allergies: $it") }
        }

        val vitals = mutableListOf<String>()
        sharedState.latestHeartRateMetric?.heartRate?.let { vitals.add("Heart Rate: $it bpm") }
        val hrv = ClinicalEvaluator.computeHrvSdnnMs(sharedState.metricsInRange(7))
        hrv?.let { vitals.add("7D HRV: $it ms") }
        sharedState.latestBpMetric?.let {
            if (it.bloodPressureSys != null && it.bloodPressureDia != null) {
                vitals.add("BP: ${it.bloodPressureSys}/${it.bloodPressureDia} mmHg")
            }
        }
        sharedState.latestGlucoseMetric?.bloodSugar?.let { vitals.add("Blood Glucose: $it mg/dL") }
        sharedState.latestSleepMetric?.sleepHours?.let {
            vitals.add("Sleep: ${String.format(Locale.US, "%.1f", it)} hrs")
        }
        sharedState.latestStepsMetric?.steps?.let { vitals.add("Steps: $it") }

        if (vitals.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("LATEST VITALS")
            vitals.forEach { sb.appendLine("• $it") }
        }

        val medsLines = mutableListOf<String>()
        sharedState.activeSchedule(scheduledMeds).forEach { m ->
            val slots = m.slots.joinToString("/") { it.label }
            medsLines.add("${m.displayTitle} ($slots)")
        }
        sharedState.activePrescriptions.forEach { rx ->
            val summary = rx.medicationsSummary?.takeIf { it.isNotBlank() } ?: rx.diagnosis
            if (!summary.isNullOrBlank()) {
                medsLines.add("Rx (${rx.date}, ${rx.doctorName}): $summary")
            }
        }
        if (medsLines.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("ACTIVE MEDICATIONS & PRESCRIPTIONS")
            medsLines.distinct().forEach { sb.appendLine("• $it") }
        }

        val labRecords = sharedState.records.filter {
            it.category.equals("Lab", ignoreCase = true) || !it.keyFindings.isNullOrBlank()
        }.take(5)
        if (labRecords.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("RECENT LAB REPORTS")
            labRecords.forEach { r ->
                val detail = r.keyFindings?.takeIf { it.isNotBlank() } ?: r.notes?.takeIf { it.isNotBlank() } ?: "Saved report"
                sb.appendLine("• ${r.title} (${r.date}): $detail")
            }
        }

        val recentSymptoms14 = filterRecent(symptomLogs, days = 14, nowMillis = nowMillis)
        if (recentSymptoms14.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("RECENT SYMPTOMS (LAST 14 DAYS)")
            recentSymptoms14.take(12).forEach { entry ->
                val notePart = entry.note.takeIf { it.isNotBlank() }?.let { " — \"$it\"" } ?: ""
                sb.appendLine("• ${entry.formattedTimeLabel()}: ${entry.displayHeadline()} (${entry.severity.label}, Mood: ${entry.mood.label})$notePart")
            }
        }

        sb.appendLine()
        sb.appendLine("Note: Informational patient-tracked summary prepared via Med Z.")
        return sb.toString().trim()
    }
}
