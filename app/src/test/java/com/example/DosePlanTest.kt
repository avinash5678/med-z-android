package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.Prescription
import com.example.data.repository.SharedHealthState
import com.example.ui.screens.prescriptions.hasSameMedicine
import com.example.util.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DosePlanTest {
    private val morning = DoseSlot.MORNING
    private val night = DoseSlot.NIGHT
    private val medicine = ScheduledMedication(name = "Sample", slots = listOf(morning, night),
        minutes = mapOf(morning to 485, night to 1250), createdAtMs = 0)

    @Test fun timesPersistAndLegacySchedulesNeedConfirmation() {
        val json = MedicationScheduleParser.toJsonString(listOf(medicine.copy(through = "2030-05-10")))
        val restored = MedicationScheduleParser.fromJsonString(json).single()
        assertEquals(medicine.copy(through = "2030-05-10"), restored)
        assertEquals("08:05", restored.timeLabel(morning))
        assertTrue(restored.activeOn("2030-05-10"))
        assertFalse(restored.activeOn("2030-05-11"))
        val old = MedicationScheduleParser.fromJsonString("""[{"name":"Example","slots":["MORNING"]}]""").single()
        assertFalse(old.scheduleReady)
        assertTrue(plannedDoses(listOf(old)).isEmpty())
        assertFalse(medicine.copy(minutes = mapOf(morning to 500, night to 500)).scheduleReady)
        assertFalse(medicine.copy(minutes = mapOf(morning to 500, night to 1440)).scheduleReady)
    }

    @Test fun onlyPendingDosesAlertInTheirOwnWindow() {
        val dose = plannedDoses(listOf(medicine)).first()
        val at = dose.time(Calendar.getInstance())
        assertTrue(dose.due(at, at, at, null, false))
        assertFalse(dose.due(at - 1, at, 0, null, false))
        assertFalse(dose.due(at, at, at + 1, null, false))
        assertFalse(dose.due(at + DoseAlerts.HOUR, at, 0, null, false))
        assertFalse(dose.due(at, at, 0, null, true))
        DoseLogStatus.entries.forEach { assertFalse(dose.due(at, at, 0, it, false)) }
        assertNotEquals(dose.key("2030-05-10"), dose.key("2030-05-11"))
    }

    @Test fun noDuplicateLoggingAndIndependentProfiles() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val scope = "meds-" + System.nanoTime()
        val prefs = AppPreferences(context, scope)
        prefs.addScheduledMedications(listOf(medicine, medicine.copy(id = "other", name = " sample ")))
        assertEquals(1, prefs.state.value.scheduledMedications.size)
        assertTrue(listOf(medicine).hasSameMedicine(medicine.copy(id = "second")))
        prefs.setDoseLogStatus(medicine.id, morning, DoseLogStatus.TAKEN)
        val revision = prefs.state.value.doseLogRevision
        prefs.setDoseLogStatus(medicine.id, morning, DoseLogStatus.TAKEN)
        assertEquals(revision, prefs.state.value.doseLogRevision)
        assertNotNull(prefs.loggedTime(medicine.id, morning))
        prefs.updateMedication(medicine.copy(minutes = mapOf(morning to 495, night to 1250)))
        assertEquals(DoseLogStatus.TAKEN, AppPreferences(context, scope).getDoseLogStatus(medicine.id, morning))
        assertNull(prefs.getDoseLogStatus(medicine.id, night))
        assertNull(AppPreferences(context, scope + "-other").getDoseLogStatus(medicine.id, morning))
        prefs.setDoseLogStatus(medicine.id, morning, null)
        assertNull(prefs.loggedTime(medicine.id, morning))
        prefs.removeScheduledMedication(medicine.id)
        assertTrue(prefs.state.value.scheduledMedications.isEmpty())
    }

    @Test fun completedAndExpiredPrescriptionsAreExcluded() {
        val rx = Prescription(id = "rx", status = "completed")
        val state = SharedHealthState(prescriptions = listOf(rx))
        val list = listOf(medicine, medicine.copy(prescriptionId = "rx"), medicine.copy(through = "2020-01-01"))
        assertEquals(listOf(medicine), state.activeSchedule(list, "2030-01-01"))
        for (text in listOf("PRN daily", "weekly morning", "every other day", "as needed at night"))
            assertTrue(MedicationScheduleParser.parseSlots(text).isEmpty())
    }
}
