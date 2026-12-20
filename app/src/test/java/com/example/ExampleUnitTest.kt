package com.example

import com.example.data.model.HealthMetric
import com.example.data.model.MedicationItem
import com.example.data.model.Prescription
import com.example.data.repository.DiscoveryRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun addition_isCorrect() {
        assertEquals(4, 2 + 2)
    }

    @Test
    fun discoveryRepository_loadsMedicinesAndLabTests() {
        val repo = DiscoveryRepository()
        assertFalse(repo.sampleMedicines.isEmpty())
        assertFalse(repo.sampleLabTests.isEmpty())

        // Validate medicine structure
        val amox = repo.sampleMedicines.first { it.id == "med_1" }
        assertEquals("Amoxicillin & Clavulanate", amox.name)
        assertEquals("Antibiotics", amox.category)
        assertTrue(amox.prescriptionRequired)

        // Validate lab test structure
        val cbc = repo.sampleLabTests.first { it.id == "test_cbc" }
        assertEquals("Complete Blood Count (CBC)", cbc.testName)
        assertEquals(0, cbc.fastingHours)
        assertTrue(cbc.priceEstimate.contains("₹"))
    }

    @Test
    fun healthMetric_instantiation_defaults() {
        val metric = HealthMetric(
            userId = "test_user_1",
            date = "2026-11-07",
            heartRate = 72,
            bloodPressureSys = 120,
            bloodPressureDia = 80,
            steps = 8000
        )
        assertEquals("test_user_1", metric.userId)
        assertEquals(72, metric.heartRate)
        assertEquals(120, metric.bloodPressureSys)
        assertEquals(80, metric.bloodPressureDia)
    }

    @Test
    fun prescription_withMedications_dataIntegrity() {
        val med = MedicationItem(
            name = "Metformin",
            dosage = "500mg",
            frequency = "Once daily",
            duration = "Ongoing",
            timing = "With dinner"
        )
        val rx = Prescription(
            userId = "test_user_2",
            doctorName = "Dr. Sarah Jenkins",
            date = "2026-11-07",
            diagnosis = "Type 2 Diabetes Screening",
            medicationsSummary = "${med.name} ${med.dosage}",
            status = "active"
        )
        assertEquals("active", rx.status)
        assertEquals("Dr. Sarah Jenkins", rx.doctorName)
        assertNotNull(rx.medicationsSummary)
    }
}
