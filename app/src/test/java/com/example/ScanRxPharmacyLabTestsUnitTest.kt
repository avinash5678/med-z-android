package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.MedicationItem
import com.example.data.model.Prescription
import com.example.data.model.RecommendedLabTest
import com.example.data.repository.PrescriptionJsonParser
import com.example.ui.viewmodel.DiscoveryTab
import com.example.ui.viewmodel.DiscoveryViewModel
import com.example.util.AllergyConflictChecker
import com.example.util.AppPreferences
import com.example.util.IndianPharmacy
import com.example.util.IndianPharmacyHelper
import com.example.util.PrescriptionExtrasCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ScanRxPharmacyLabTestsUnitTest {
    @Test
    fun missingPrescriptionFieldsNeverCreateADailyDose() {
        val parsed = PrescriptionJsonParser.parse("""{"medicines":[{"name":"Test"}]}""")
        assertTrue(parsed.doctorName.isBlank())
        assertTrue(parsed.diagnosis.isBlank())
        assertTrue(parsed.medications.single().frequency.isBlank())
        assertTrue(parsed.medications.single().dosage.isBlank())
        assertTrue(IndianPharmacyHelper.buildMedicineQuery(" ", "500 mg").isEmpty())
    }


    @Test
    fun indianPharmacyHelper_buildsCleanQueryAndAll5VerifiedUrls() {
        val query = IndianPharmacyHelper.buildMedicineQuery("  Amoxicillin  ", " 500mg ")
        assertEquals("Amoxicillin 500mg", query)

        // Avoid duplicating strength when already present in name
        val deduped = IndianPharmacyHelper.buildMedicineQuery("Dolo 650mg", "650mg")
        assertEquals("Dolo 650mg", deduped)

        val expectedPrefixes = mapOf(
            IndianPharmacy.TATA_1MG to "https://www.1mg.com/search/all?name=Amoxicillin%20500mg",
            IndianPharmacy.FLIPKART_HEALTH to "https://www.flipkart.com/search?q=Amoxicillin%20500mg%20medicine",
            IndianPharmacy.PHARMEASY to "https://pharmeasy.in/search/all?name=Amoxicillin%20500mg",
            IndianPharmacy.APOLLO to "https://www.apollopharmacy.in/search-medicines/Amoxicillin%20500mg",
            IndianPharmacy.NETMEDS to "https://www.netmeds.com/products?q=Amoxicillin%20500mg"
        )
        IndianPharmacy.entries.forEach { pharmacy ->
            val url = IndianPharmacyHelper.buildBuyUrl(pharmacy, query)
            assertEquals(expectedPrefixes[pharmacy], url)
        }
    }

    @Test
    fun prescriptionJsonParser_extractsMedicinesAndRecommendedLabTestsAndChecksAllergy() {
        val sampleJson = """
            {
              "doctorName": "Dr. Ananya Sen",
              "diagnosis": "Acute Sinusitis",
              "date": "2026-12-19",
              "medicines": [
                {
                  "name": "Amoxicillin",
                  "strength": "500mg",
                  "dosage": "1 tablet",
                  "frequency": "Twice daily",
                  "duration": "5 days",
                  "timing": "After food",
                  "instructions": "Complete full course"
                },
                {
                  "name": "Paracetamol",
                  "strength": "650mg",
                  "dosage": "1 tablet",
                  "frequency": "SOS",
                  "duration": "3 days"
                }
              ],
              "recommendedLabTests": [
                { "testName": "CBC", "notes": "Morning sample" },
                { "testName": "CRP", "notes": "Fasting not required" }
              ],
              "generalAdvice": "Hydrate well",
              "followUp": "After 5 days"
            }
        """.trimIndent()

        val parsed = PrescriptionJsonParser.parse(sampleJson)
        assertEquals("Dr. Ananya Sen", parsed.doctorName)
        assertEquals(2, parsed.medications.size)
        assertEquals("Amoxicillin 500mg", parsed.medications[0].buyQuery)
        assertEquals(2, parsed.recommendedLabTests.size)
        assertEquals("CBC", parsed.recommendedLabTests[0].testName)
        assertEquals("CRP", parsed.recommendedLabTests[1].testName)

        val conflicts = AllergyConflictChecker.findDetailedConflicts(
            medicationText = parsed.medications[0].name,
            userAllergies = "Penicillin, Peanuts"
        )
        assertTrue("Amoxicillin must cross-check against Penicillin allergy", conflicts.isNotEmpty())
    }

    @Test
    fun appPreferences_persistsPreferredPharmacyAndPrescriptionExtras() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = AppPreferences(context, "test_rx_pharmacy_user_${System.nanoTime()}")

        prefs.setPreferredPharmacy(IndianPharmacy.APOLLO)
        assertEquals(IndianPharmacy.APOLLO, prefs.state.value.preferredPharmacy)

        val meds = listOf(MedicationItem(name = "Metformin", strength = "500mg", frequency = "Morning"))
        val labs = listOf(RecommendedLabTest(testName = "HbA1c", notes = "Fasting preferred"))
        prefs.savePrescriptionExtras("rx_101", meds, labs)

        val loaded = prefs.state.value.prescriptionExtrasCache["rx_101"]
        assertEquals(1, loaded?.medications?.size)
        assertEquals("Metformin", loaded?.medications?.first()?.name)
        assertEquals("HbA1c", loaded?.recommendedLabTests?.first()?.testName)

        // Ensure resolveMedications & resolveRecommendedLabTests fall back cleanly
        val bareRx = Prescription(id = "rx_101", doctorName = "Dr. Rao")
        assertEquals(1, PrescriptionExtrasCodec.resolveMedications(bareRx, loaded).size)
        assertEquals("HbA1c", PrescriptionExtrasCodec.resolveRecommendedLabTests(bareRx, loaded).first().testName)
    }

    @Test
    fun discoveryViewModel_openLabsForTests_setsLabsTabAndBookingTests() {
        val vm = DiscoveryViewModel()
        vm.openLabsForTests(listOf("CBC", "Lipid Profile", "CBC"))
        val state = vm.uiState.value
        assertEquals(DiscoveryTab.LABS, state.activeTab)
        assertEquals(listOf("CBC", "Lipid Profile"), state.bookingLabTests)
    }
}
