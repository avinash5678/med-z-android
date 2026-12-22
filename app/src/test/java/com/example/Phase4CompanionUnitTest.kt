package com.example

import androidx.test.core.app.ApplicationProvider
import com.example.data.model.ChatMessage
import com.example.data.model.HealthMetric
import com.example.data.model.HealthRecord
import com.example.data.model.Prescription
import com.example.data.repository.LocalFamilyDataRepository
import com.example.data.repository.SharedHealthState
import com.example.ui.navigation.BottomNavItems
import com.example.ui.navigation.Screen
import com.example.util.DoseSlot
import com.example.util.EmergencyContactEntry
import com.example.util.EmergencyIdCache
import com.example.util.EmergencyIdSerializer
import com.example.util.EmergencyMedicalIdData
import com.example.util.EmergencyQrHelper
import com.example.util.FamilyProfile
import com.example.util.FamilyProfileManager
import com.example.util.ScheduledMedication
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Phase4CompanionUnitTest {
    @Test
    fun accountCleanupClearsAllDependentStoresAndEmergencyIdsOnlyForThatAccount() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val uid = "delete_${System.nanoTime()}"
        val manager = FamilyProfileManager(context, uid)
        val member = manager.addMember("Test", "Parent", null, null, null)
        val stores = listOf(
            FamilyProfileManager.prefsKeyForProfileVault(uid, member.id),
            FamilyProfileManager.prefsKeyForProfileApp(uid, member.id),
            EmergencyIdCache.prefsName(uid, member.id),
            EmergencyIdCache.prefsName(uid, FamilyProfile.DEFAULT_SELF_ID)
        ).map { context.getSharedPreferences(it, 0) }
        val other = context.getSharedPreferences(EmergencyIdCache.prefsName("other", member.id), 0)
        (stores + other).forEach { it.edit().putBoolean("exists", true).apply() }

        manager.clearAllFamilyData()

        assertTrue(stores.all { it.all.isEmpty() })
        assertTrue(other.contains("exists"))
        assertEquals(1, FamilyProfileManager(context, uid).state.value.profiles.size)
    }

    @Test
    fun scheduledAdherenceCountsOnlyCurrentSlotsForThisProfile() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val prefs = com.example.util.AppPreferences(context, "schedule_" + System.nanoTime())
        val med = com.example.util.ScheduledMedication(name = "A", prescriptionId = "rx", slots = listOf(DoseSlot.MORNING, DoseSlot.NIGHT))
        prefs.addScheduledMedications(listOf(med))
        prefs.setDoseLogStatus(med.id, DoseSlot.NIGHT, com.example.util.DoseLogStatus.TAKEN)
        assertEquals(50, prefs.getMedicationAdherencePercent("rx"))
        assertEquals(null, prefs.getMedicationAdherencePercent("other"))
    }


    @Test
    fun familyProfileManager_migratesLegacySelfSafelyAndCrudIsolatesDependents() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val authUid = "test_user_family_${System.nanoTime()}"

        val manager = FamilyProfileManager(context, authUid)
        val initial = manager.state.value
        assertEquals(1, initial.profiles.size)
        assertEquals(FamilyProfile.DEFAULT_SELF_ID, initial.activeProfileId)
        assertTrue(initial.legacyMigratedToSelf)
        assertFalse(initial.isViewingDependent)
        assertEquals(authUid, FamilyProfileManager.appPreferencesStorageId(authUid, FamilyProfile.DEFAULT_SELF_ID))

        // Add Mom and switch automatically
        val mom = manager.addMember(
            name = "Sunita",
            relationship = "Mom",
            age = 58,
            dob = "1968-04-12",
            bloodGroup = "O+"
        )
        assertEquals(2, manager.state.value.profiles.size)
        assertEquals(mom.id, manager.state.value.activeProfileId)
        assertTrue(manager.state.value.isViewingDependent)

        // Update Mom
        manager.updateMember(
            profileId = mom.id,
            name = "Sunita Sharma",
            relationship = "Mom",
            age = 59,
            dob = "1967-04-12",
            bloodGroup = "B+"
        )
        assertEquals("Sunita Sharma", manager.state.value.activeProfile.name)
        assertEquals("B+", manager.state.value.activeProfile.bloodGroup)

        // Self cannot be deleted
        manager.deleteMember(FamilyProfile.DEFAULT_SELF_ID)
        assertTrue(manager.state.value.profiles.any { it.isDefault })

        // Deleting Mom switches cleanly back to Self and wipes Mom's storage
        val momVaultPrefs = context.getSharedPreferences(
            FamilyProfileManager.prefsKeyForProfileVault(authUid, mom.id),
            android.content.Context.MODE_PRIVATE
        )
        momVaultPrefs.edit().putString("metrics_json", "[{\"id\":\"m1\"}]").commit()

        manager.deleteMember(mom.id)
        assertEquals(1, manager.state.value.profiles.size)
        assertEquals(FamilyProfile.DEFAULT_SELF_ID, manager.state.value.activeProfileId)
        assertTrue(momVaultPrefs.all.isEmpty())
    }

    @Test
    fun localFamilyRepository_startsCompletelyEmptyAndIsolatesBetweenProfiles() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val authUid = "test_user_repo_${System.nanoTime()}"

        val mom = FamilyProfile.createMember("Mom", "Mom", age = 60, dob = null, bloodGroup = "A+")
        val dad = FamilyProfile.createMember("Dad", "Dad", age = 63, dob = null, bloodGroup = "O+")

        val momRepo = LocalFamilyDataRepository(context, authUid, mom)
        val dadRepo = LocalFamilyDataRepository(context, authUid, dad)

        // Strict real-data rule: every new family profile starts 100% empty
        assertTrue(momRepo.observeMetrics(authUid).first().isEmpty())
        assertTrue(momRepo.observePrescriptions(authUid).first().isEmpty())
        assertTrue(momRepo.observeRecords(authUid).first().isEmpty())
        assertTrue(momRepo.observeAppointments(authUid).first().isEmpty())
        assertTrue(momRepo.observeChatMessages(authUid).first().isEmpty())

        // Write records exclusively to Mom
        momRepo.logMetric(HealthMetric(heartRate = 76, source = "ble_watch", rrIntervalsMs = listOf(780, 792), recordedAtMs = 123456789L, date = "1970-01-02"))
        val reloaded = LocalFamilyDataRepository(context, authUid, mom).observeMetrics(authUid).first().single()
        assertEquals(listOf(780, 792), reloaded.measuredIntervals)
        assertEquals(123456789L, reloaded.effectiveRecordedAtMs)
        momRepo.addPrescription(Prescription(doctorName = "Dr. Rao", date = "2026-12-19", medicationsSummary = "Amlodipine 5mg"))
        momRepo.addRecord(HealthRecord(title = "Lipid Panel", category = "Lab", date = "2026-12-19"))
        momRepo.saveChatMessage(ChatMessage(role = "user", content = "Check Mom's cholesterol"))

        assertEquals(1, momRepo.observeMetrics(authUid).first().size)
        assertEquals(1, momRepo.observePrescriptions(authUid).first().size)
        assertEquals(1, momRepo.observeRecords(authUid).first().size)
        assertEquals(1, momRepo.observeChatMessages(authUid).first().size)

        // Dad's profile remains completely unaffected & empty
        assertTrue(dadRepo.observeMetrics(authUid).first().isEmpty())
        assertTrue(dadRepo.observePrescriptions(authUid).first().isEmpty())
        assertTrue(dadRepo.observeRecords(authUid).first().isEmpty())
        assertTrue(dadRepo.observeAppointments(authUid).first().isEmpty())
        assertTrue(dadRepo.observeChatMessages(authUid).first().isEmpty())
    }

    @Test
    fun emergencyIdCache_persistsOfflineAndBuildsConciseQrPayload() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val authUid = "test_user_emergency_${System.nanoTime()}"
        val selfProfile = FamilyProfile.createDefaultSelf()

        val cache = EmergencyIdCache(context, authUid, selfProfile)
        val emptyPayload = EmergencyIdSerializer.buildQrPlainTextPayload(cache.state.value)
        assertFalse(emptyPayload.contains("Name:"))
        assertFalse(emptyPayload.contains("Allergies:"))
        val savedData = EmergencyMedicalIdData(
            profileId = selfProfile.id,
            relationship = "Self",
            fullName = "Aarav Mehta",
            ageOrDob = "1992-08-14",
            bloodGroup = "AB+",
            allergies = "Penicillin, Peanuts",
            chronicConditions = "Mild Asthma",
            activeMedications = "Budesonide Inhaler",
            emergencyContacts = listOf(
                EmergencyContactEntry("Priya Mehta", "+91 98200 11223")
            )
        )
        cache.save(savedData)

        // Recreate cache to confirm instant offline SharedPreferences reload
        val reloaded = EmergencyIdCache(context, authUid, selfProfile).state.value
        assertEquals("Aarav Mehta", reloaded.fullName)
        assertEquals("AB+", reloaded.bloodGroup)
        assertEquals("Penicillin, Peanuts", reloaded.allergies)
        assertEquals("Mild Asthma", reloaded.chronicConditions)
        assertEquals("+919820011223", reloaded.emergencyContacts.first().cleanPhone)

        // Sync active meds & check plain-text QR payload
        cache.syncFromLiveState(
            sharedState = SharedHealthState(),
            scheduledMedications = listOf(
                ScheduledMedication(
                    id = "med1",
                    name = "Metformin",
                    dosage = "500mg",
                    slots = listOf(DoseSlot.MORNING)
                )
            )
        )
        val payload = EmergencyIdSerializer.buildQrPlainTextPayload(cache.state.value)
        assertTrue(payload.contains("EMERGENCY MEDICAL ID"))
        assertTrue(payload.contains("Name: Aarav Mehta"))
        assertTrue(payload.contains("Blood Group: AB+"))
        assertTrue(payload.contains("Allergies: Penicillin, Peanuts"))
        assertTrue(payload.contains("ICE Contact: Priya Mehta +91 98200 11223"))
        assertTrue(payload.length <= 650)
    }

    @Test
    fun emergencyQrHelper_encodesValidScannableBitMatrixOffline() {
        val svg = EmergencyQrHelper.emergencyCardSvg("Private <ID> & contact")
        assertFalse(svg.contains("Private"))
        assertTrue(svg.contains("h1v1h-1z"))
        val matrix = EmergencyQrHelper.encodeQrBitMatrix(
            payload = "EMERGENCY MEDICAL ID\nName: Sunita\nBlood: O+\nICE: +919811112222",
            sizePx = 256
        )
        assertTrue(matrix.width >= 256)
        assertTrue(matrix.height >= 256)
        var darkModules = 0
        for (y in 0 until matrix.height) {
            for (x in 0 until matrix.width) {
                if (matrix.get(x, y)) darkModules++
            }
        }
        assertTrue("QR code matrix should contain encoded dark modules", darkModules > 200)
    }

    @Test
    fun nextVisitSkipsElapsedAndInvalidTimesAndOrdersByLocalTime() {
        val now = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.ENGLISH)
            .parse("2026-12-23 08:00")!!.time
        val visit = com.example.data.model.Appointment(date = "2026-12-23", time = "9:00 AM")
        assertEquals(visit, com.example.ui.screens.home.nextVisit(listOf(
            visit.copy(time = "07:00"), visit.copy(time = "1:30 PM"), visit.copy(time = "invalid"), visit
        ), now))
    }

    @Test
    fun bottomNavItems_hasFiveTabsAndNinePublicRoutes() {
        assertEquals(
            listOf("Home", "Health", "Meds", "Watch", "Ask AI"),
            BottomNavItems.map { it.title }
        )
        assertEquals(
            listOf("/", "/health", "/medicines", "/watch", "/ask", "/scan-rx", "/labs", "/vault", "/profile"),
            Screen.entries.map { it.route }.filter { it.startsWith("/") }
        )
        assertEquals("emergency_id", Screen.EmergencyId.route)
    }
}
