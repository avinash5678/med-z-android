package com.example

import com.example.data.model.HealthMetric
import com.example.data.model.MetricSource
import com.example.data.repository.SharedHealthState
import com.example.util.AllergyConflictChecker
import com.example.util.AppSettingsState
import com.example.util.DoseSlot
import com.example.util.MedicationScheduleParser
import com.example.util.ScheduledMedication
import com.example.wearables.DemoWatchStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Phase1UpgradeUnitTest {

    @Test
    fun parseSlots_handlesStandardPrescriptionFrequencies() {
        assertEquals(listOf(DoseSlot.MORNING), MedicationScheduleParser.parseSlots("OD", "after breakfast"))
        assertEquals(listOf(DoseSlot.MORNING), MedicationScheduleParser.parseSlots("once daily"))
        assertEquals(listOf(DoseSlot.MORNING, DoseSlot.NIGHT), MedicationScheduleParser.parseSlots("BID"))
        assertEquals(listOf(DoseSlot.MORNING, DoseSlot.NIGHT), MedicationScheduleParser.parseSlots("twice daily"))
        assertEquals(
            listOf(DoseSlot.MORNING, DoseSlot.AFTERNOON, DoseSlot.NIGHT),
            MedicationScheduleParser.parseSlots("TID")
        )
        assertEquals(
            listOf(DoseSlot.MORNING, DoseSlot.AFTERNOON, DoseSlot.NIGHT),
            MedicationScheduleParser.parseSlots("three times daily")
        )
        assertEquals(
            listOf(DoseSlot.MORNING, DoseSlot.AFTERNOON, DoseSlot.NIGHT),
            MedicationScheduleParser.parseSlots("QID")
        )
        assertEquals(listOf(DoseSlot.NIGHT), MedicationScheduleParser.parseSlots("HS", "at bedtime"))
        assertEquals(listOf(DoseSlot.MORNING, DoseSlot.NIGHT), MedicationScheduleParser.parseSlots("1-0-1"))
        assertEquals(listOf(DoseSlot.AFTERNOON), MedicationScheduleParser.parseSlots("lunch time"))
    }

    @Test
    fun scheduledMedication_jsonRoundTripPreservesFields() {
        val original = listOf(
            ScheduledMedication(
                id = "med-1",
                prescriptionId = "rx-42",
                name = "Metformin",
                dosage = "500mg",
                instructions = "BID with meals",
                slots = listOf(DoseSlot.MORNING, DoseSlot.NIGHT),
                createdAtMs = 1_700_000_000_000L
            )
        )
        val encoded = MedicationScheduleParser.toJsonString(original)
        val decoded = MedicationScheduleParser.fromJsonString(encoded)
        assertEquals(1, decoded.size)
        assertEquals("med-1", decoded[0].id)
        assertEquals("rx-42", decoded[0].prescriptionId)
        assertEquals("Metformin", decoded[0].name)
        assertEquals("500mg", decoded[0].dosage)
        assertEquals(listOf(DoseSlot.MORNING, DoseSlot.NIGHT), decoded[0].slots)
    }

    @Test
    fun allergyConflictChecker_returnsRequiredBannerMessageForDirectAndCrossReactivity() {
        val direct = AllergyConflictChecker.findDetailedConflicts("Aspirin 81mg daily", "Aspirin")
        assertEquals(1, direct.size)
        assertEquals(
            "Potential conflict with your listed allergy (Aspirin). Please verify with your doctor or pharmacist before taking.",
            direct[0].message
        )

        val cross = AllergyConflictChecker.findDetailedConflicts("Amoxicillin 500mg TID", "Penicillin")
        assertEquals(1, cross.size)
        assertEquals(
            "Potential conflict with your listed allergy (Penicillin). Please verify with your doctor or pharmacist before taking.",
            cross[0].message
        )

        val none = AllergyConflictChecker.findDetailedConflicts("Vitamin D3 1000 IU", "Penicillin")
        assertTrue(none.isEmpty())
    }

    @Test
    fun demoWatchStream_disabledLeavesStateUntouched_enabledTagsReadingsAndRespectsToggles() {
        val realMetric = HealthMetric(
            id = "real-1",
            userId = "u1",
            date = "2026-12-19",
            heartRate = 66,
            source = MetricSource.MANUAL,
            recordedAtMs = 1_700_000_000_000L
        )
        val realState = SharedHealthState(metrics = listOf(realMetric), isLoading = false)
        val defaultSettings = AppSettingsState()

        val untouched = DemoWatchStream.applyOverlay(realState, enabled = false, settings = defaultSettings)
        assertEquals(listOf(realMetric), untouched.metrics)

        val withDemo = DemoWatchStream.applyOverlay(
            realState,
            enabled = true,
            settings = defaultSettings,
            liveDemoBpm = 73,
            nowMs = 1_700_000_500_000L
        )
        assertTrue(withDemo.metrics.size > 1)
        assertTrue(withDemo.metrics.any { it.source == MetricSource.DEMO_STREAM && it.heartRate == 73 })
        assertTrue(withDemo.metrics.any { it.id == "real-1" && it.source == MetricSource.MANUAL })

        val hrDisabledSettings = defaultSettings.copy(watchSyncHeartRate = false, watchSyncSteps = false, watchSyncSleep = true)
        val onlySleepDemo = DemoWatchStream.generateMetrics(hrDisabledSettings, nowMs = 1_700_000_500_000L)
        assertTrue(onlySleepDemo.all { it.heartRate == null && it.steps == null && it.sleepHours != null })
    }
}
