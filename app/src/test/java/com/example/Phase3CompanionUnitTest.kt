package com.example

import com.example.data.model.HealthMetric
import com.example.data.model.HealthRecord
import com.example.data.model.Prescription
import com.example.data.model.UserProfile
import com.example.data.repository.SharedHealthState
import com.example.ui.components.TrendMetricType
import com.example.ui.components.VitalsTrendSeriesBuilder
import com.example.util.AppSettingsState
import com.example.util.AssistantContextBuilder
import com.example.util.ContextCategory
import com.example.util.DoseSlot
import com.example.util.MoodLevel
import com.example.util.ScheduledMedication
import com.example.util.SymptomJournalParser
import com.example.util.SymptomJournalPresets
import com.example.util.SymptomLogEntry
import com.example.util.SymptomSeverity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Phase3CompanionUnitTest {
    @Test
    fun stressRequiresThreeExplicitJournalEntries() {
        val log = SymptomLogEntry(symptoms = listOf("Stress/Anxiety"), severity = SymptomSeverity.MODERATE)
        assertEquals("—", SymptomJournalParser.latestStress(listOf(log, log.copy(id = "2"), log.copy(symptoms = listOf("Headache")))))
        val entries = (1..3).map { log.copy(id = it.toString()) }
        assertEquals("Moderate", SymptomJournalParser.latestStress(entries))
        val series = VitalsTrendSeriesBuilder.buildDailySeries(emptyList(), entries, 7, TrendMetricType.STRESS)
        assertEquals(3f, series.last().value)
    }


    @Test
    fun symptomJournalParser_roundTripsJsonSortsAndFilters() {
        val now = 1_750_000_000_000L
        val dayMs = 24L * 60L * 60L * 1000L
        val recentHeadache = SymptomLogEntry(
            id = "sym_1",
            timestampMs = now - dayMs,
            symptoms = listOf("Headache", "Fatigue"),
            severity = SymptomSeverity.MODERATE,
            mood = MoodLevel.LOW,
            note = "After screen work"
        )
        val oldFever = SymptomLogEntry(
            id = "sym_2",
            timestampMs = now - 20 * dayMs,
            symptoms = listOf("Fever"),
            severity = SymptomSeverity.SEVERE,
            mood = MoodLevel.LOW,
            note = "Resolved"
        )

        val json = SymptomJournalParser.toJsonString(listOf(oldFever, recentHeadache))
        val parsed = SymptomJournalParser.fromJsonString(json)
        assertEquals(2, parsed.size)
        // Sorted newest-first
        assertEquals("sym_1", parsed.first().id)
        assertEquals(listOf("Headache", "Fatigue"), parsed.first().symptoms)
        assertEquals(SymptomSeverity.MODERATE, parsed.first().severity)
        assertEquals(MoodLevel.LOW, parsed.first().mood)

        val recent7 = SymptomJournalParser.filterRecent(parsed, days = 7, nowMillis = now)
        assertEquals(1, recent7.size)
        assertEquals("sym_1", recent7.first().id)

        val recent14 = SymptomJournalParser.filterRecent(parsed, days = 14, nowMillis = now)
        assertEquals(1, recent14.size)

        assertTrue(SymptomJournalPresets.TAGS.containsAll(listOf("Headache", "Fatigue", "Fever", "Acidity", "Cough/Cold", "Body Ache", "Dizziness", "Poor Sleep", "Stress/Anxiety")))
    }

    @Test
    fun symptomJournalParser_doctorVisitBriefIncludesRecent14DaySymptomsOnlyWhenPresent() {
        val now = 1_750_000_000_000L
        val dayMs = 24L * 60L * 60L * 1000L
        val shared = SharedHealthState(
            userProfile = UserProfile(fullName = "Aarav Sharma", age = 32, allergies = "Penicillin"),
            metrics = listOf(HealthMetric(id = "m1", heartRate = 74, sleepHours = 7.2, recordedAtMs = now - 3600_000L)),
            isLoading = false
        )
        val meds = listOf(
            ScheduledMedication(
                id = "med1",
                name = "Paracetamol",
                dosage = "500mg",
                slots = listOf(DoseSlot.MORNING, DoseSlot.NIGHT)
            )
        )

        val briefWithoutSymptoms = SymptomJournalParser.buildDoctorVisitBriefText(
            sharedState = shared,
            scheduledMeds = meds,
            symptomLogs = emptyList(),
            nowMillis = now
        )
        assertFalse(briefWithoutSymptoms.contains("RECENT SYMPTOMS (LAST 14 DAYS)"))
        assertTrue(briefWithoutSymptoms.contains("Heart Rate: 74 bpm"))
        assertTrue(briefWithoutSymptoms.contains("Paracetamol 500mg"))

        val logs = listOf(
            SymptomLogEntry(
                id = "s1",
                timestampMs = now - 2 * dayMs,
                symptoms = listOf("Acidity"),
                severity = SymptomSeverity.MILD,
                mood = MoodLevel.OKAY,
                note = "After dinner"
            ),
            SymptomLogEntry(
                id = "s2",
                timestampMs = now - 25 * dayMs,
                symptoms = listOf("Old Cough"),
                severity = SymptomSeverity.MILD,
                mood = MoodLevel.GOOD
            )
        )

        val briefWithSymptoms = SymptomJournalParser.buildDoctorVisitBriefText(
            sharedState = shared,
            scheduledMeds = meds,
            symptomLogs = logs,
            nowMillis = now
        )
        assertTrue(briefWithSymptoms.contains("RECENT SYMPTOMS (LAST 14 DAYS)"))
        assertTrue(briefWithSymptoms.contains("Acidity"))
        assertFalse(briefWithSymptoms.contains("Old Cough"))
    }

    @Test
    fun assistantContextBuilder_strictOptInPrivacyAndRealDataOnly() {
        val now = 1_750_000_000_000L
        val emptyState = SharedHealthState(isLoading = false)
        val emptySettings = AppSettingsState()

        val emptyAvailable = AssistantContextBuilder.buildAvailableItems(emptyState, emptySettings, nowMillis = now)
        assertTrue("Empty vault must not produce any fake attachable context items", emptyAvailable.isEmpty())

        // With vault data present, unattached prompt must remain untouched (strict opt-in privacy)
        val realState = SharedHealthState(
            records = listOf(
                HealthRecord(
                    id = "rec1",
                    title = "CBC Panel",
                    category = "Lab",
                    date = "2026-12-10",
                    doctorOrLab = "Dr Lal PathLabs",
                    keyFindings = "Hemoglobin 13.8 g/dL"
                )
            ),
            prescriptions = listOf(
                Prescription(
                    id = "rx1",
                    doctorName = "Dr. Nair",
                    date = "2026-12-12",
                    diagnosis = "Seasonal Allergy",
                    medicationsSummary = "Cetirizine 10mg"
                )
            ),
            metrics = listOf(
                HealthMetric(id = "m1", heartRate = 76, sleepHours = 6.5, recordedAtMs = now - 3_600_000L)
            ),
            isLoading = false
        )
        val symptom = SymptomLogEntry(
            id = "sym1",
            timestampMs = now - 7_200_000L,
            symptoms = listOf("Fatigue"),
            severity = SymptomSeverity.MILD,
            mood = MoodLevel.OKAY
        )
        val realSettings = AppSettingsState(
            scheduledMedications = listOf(ScheduledMedication(id = "med1", name = "Cetirizine", dosage = "10mg", slots = listOf(DoseSlot.NIGHT))),
            symptomLogs = listOf(symptom)
        )

        val available = AssistantContextBuilder.buildAvailableItems(realState, realSettings, nowMillis = now)
        assertTrue(available.any { it.category == ContextCategory.LAB_REPORTS })
        assertTrue(available.any { it.category == ContextCategory.MEDICATIONS })
        assertTrue(available.any { it.category == ContextCategory.VITALS_7D })
        assertTrue(available.any { it.category == ContextCategory.SYMPTOMS_7D })

        val rawQuery = "What causes afternoon drowsiness?"
        val unattachedPrompt = AssistantContextBuilder.buildPromptWithAttachedContext(rawQuery, emptyList())
        assertEquals("Unattached message must not include vault context", rawQuery, unattachedPrompt)
        assertFalse(unattachedPrompt.contains("Hemoglobin"))
        assertFalse(unattachedPrompt.contains("Cetirizine"))

        // Attach ONLY lab report
        val labOnly = available.filter { it.category == ContextCategory.LAB_REPORTS }
        val attachedPrompt = AssistantContextBuilder.buildPromptWithAttachedContext(rawQuery, labOnly)
        assertTrue(attachedPrompt.contains("Hemoglobin 13.8 g/dL"))
        assertFalse("Unselected meds must not leak into prompt", attachedPrompt.contains("Cetirizine"))

        val labSuggestions = AssistantContextBuilder.suggestFollowUpPrompts(labOnly)
        assertTrue(labSuggestions.size in 2..3)
        assertTrue(labSuggestions.any { it.contains("lab values", ignoreCase = true) })

        val sleepSymptomItems = available.filter {
            it.category == ContextCategory.VITALS_7D || it.category == ContextCategory.SYMPTOMS_7D
        }
        val corrSuggestions = AssistantContextBuilder.suggestFollowUpPrompts(sleepSymptomItems)
        assertTrue(corrSuggestions.size in 2..3)
        assertTrue(corrSuggestions.any { it.contains("sleep and symptoms", ignoreCase = true) })
    }

    @Test
    fun vitalsTrendSeriesBuilder_correlatesSymptomsWithoutFabricatingMissingVitals() {
        val tz = TimeZone.getTimeZone("UTC")
        val now = 1_750_000_000_000L
        val dayMs = 24L * 60L * 60L * 1000L

        val mToday = HealthMetric(id = "m1", heartRate = 78, sleepHours = 7.5, recordedAtMs = now - 1000L)
        val mTwoDaysAgo = HealthMetric(id = "m2", heartRate = 72, recordedAtMs = now - 2 * dayMs)
        val sTwoDaysAgo = SymptomLogEntry(
            id = "s1",
            timestampMs = now - 2 * dayMs + 3600_000L,
            symptoms = listOf("Headache"),
            severity = SymptomSeverity.MODERATE,
            mood = MoodLevel.LOW
        )

        val series = VitalsTrendSeriesBuilder.buildDailySeries(
            metrics = listOf(mToday, mTwoDaysAgo),
            symptomLogs = listOf(sTwoDaysAgo),
            rangeDays = 7,
            metricType = TrendMetricType.HEART_RATE,
            nowMillis = now,
            timeZone = tz
        )

        assertEquals(7, series.size)
        val todayBucket = series.last()
        assertNotNull(todayBucket.value)
        assertEquals(78f, todayBucket.value ?: 0f, 0.01f)
        assertTrue(todayBucket.symptoms.isEmpty())

        val twoDaysAgoBucket = series[series.lastIndex - 2]
        assertNotNull(twoDaysAgoBucket.value)
        assertEquals(72f, twoDaysAgoBucket.value ?: 0f, 0.01f)
        assertEquals(1, twoDaysAgoBucket.symptoms.size)
        assertEquals("Headache", twoDaysAgoBucket.symptoms.first().symptoms.first())

        // Days without data must remain strictly null
        val yesterdayBucket = series[series.lastIndex - 1]
        assertNull(yesterdayBucket.value)
        assertTrue(yesterdayBucket.symptoms.isEmpty())
    }
}
