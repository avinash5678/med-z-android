package com.example

import com.example.data.model.HealthRecord
import com.example.data.model.Prescription
import com.example.data.repository.LabReportJsonParser
import com.example.ui.viewmodel.VaultFilterHelper
import com.example.util.BiomarkerStatus
import com.example.util.LabBiomarkerAnalyzer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class VaultLabTrendsUnitTest {

    @Test
    fun labBiomarkerAnalyzer_returnsEmptyWhenNoRealRecordsExist() {
        val series = LabBiomarkerAnalyzer.extractSeries(emptyList())
        assertTrue("Must never fabricate biomarkers from empty records", series.isEmpty())

        val nonLab = listOf(
            HealthRecord(
                id = "r1",
                title = "Knee X-Ray",
                category = "Imaging",
                date = "2026-10-01",
                keyFindings = "No fracture seen"
            )
        )
        assertTrue(LabBiomarkerAnalyzer.extractSeries(nonLab).isEmpty())
    }

    @Test
    fun labBiomarkerAnalyzer_parsesChronologicalSeriesAndEvaluatesStatus() {
        val records = listOf(
            HealthRecord(
                id = "r_new",
                title = "Quarterly Diabetes & Thyroid Check",
                category = "Lab",
                date = "2026-12-10",
                doctorOrLab = "Lal PathLabs",
                keyFindings = "HbA1c: 5.5 %, Hemoglobin: 13.8 g/dL, TSH: 2.4 mIU/L"
            ),
            HealthRecord(
                id = "r_old",
                title = "Baseline Blood Panel",
                category = "Lab",
                date = "2026-09-01",
                doctorOrLab = "Apollo Diagnostics",
                keyFindings = "HbA1c: 6.1 %, Vitamin D: 22.0 ng/mL, Total Cholesterol: 215 mg/dL"
            )
        )

        val series = LabBiomarkerAnalyzer.extractSeries(records)
        val hba1c = series.first { it.definition.id == "hba1c" }
        assertEquals(2, hba1c.points.size)
        // Chronological order: Sep first (6.1 Borderline), Dec second (5.5 Normal)
        assertEquals("2026-09-01", hba1c.points[0].date)
        assertEquals(BiomarkerStatus.BORDERLINE, hba1c.points[0].status)
        assertEquals("2026-12-10", hba1c.points[1].date)
        assertEquals(BiomarkerStatus.NORMAL, hba1c.points[1].status)

        // Ensure "Hb" inside "HbA1c" is NOT mistakenly parsed as Hemoglobin on r_old
        val hb = series.first { it.definition.id == "hemoglobin" }
        assertEquals(1, hb.points.size)
        assertEquals(13.8, hb.latestPoint.value, 0.01)
        assertEquals(BiomarkerStatus.NORMAL, hb.latestPoint.status)

        val vitD = series.first { it.definition.id == "vitamin_d" }
        assertEquals(BiomarkerStatus.BORDERLINE, vitD.latestPoint.status)
    }

    @Test
    fun vaultFilterHelper_mapsFriendlyCategoriesAndSearchesCleanly() {
        val records = listOf(
            HealthRecord(id = "1", title = "Lipid Profile", category = "Lab", date = "2026-11-01", keyFindings = "LDL: 95 mg/dL"),
            HealthRecord(id = "2", title = "Flu Shot", category = "Vaccine", date = "2026-10-15"),
            HealthRecord(id = "3", title = "Chest X-Ray", category = "Imaging", date = "2026-09-20")
        )
        assertEquals(1, VaultFilterHelper.filterRecords(records, "Lab Reports", "").size)
        assertEquals(1, VaultFilterHelper.filterRecords(records, "Vaccines", "").size)
        assertEquals(1, VaultFilterHelper.filterRecords(records, "All", "LDL").size)

        val rxList = listOf(
            Prescription(id = "rx1", doctorName = "Dr. Mehta", diagnosis = "Viral Fever", date = "2026-12-01"),
            Prescription(id = "rx2", doctorName = "Dr. Nair", diagnosis = "Migraine", date = "2026-11-12")
        )
        assertEquals(1, VaultFilterHelper.filterPrescriptions(rxList, "Mehta").size)
        assertEquals(1, VaultFilterHelper.filterPrescriptions(rxList, "Migraine").size)
    }

    @Test
    fun labReportJsonParser_extractsStructuredLabReportFields() {
        val json = """
            {
              "reportTitle": "HbA1c & Thyroid Panel",
              "labName": "Thyrocare",
              "reportDate": "2026-12-15",
              "biomarkersSummary": "HbA1c: 5.8 %, TSH: 3.1 mIU/L",
              "clinicalNotes": "Slightly elevated HbA1c"
            }
        """.trimIndent()
        val parsed = LabReportJsonParser.parse(json)
        assertEquals("HbA1c & Thyroid Panel", parsed.reportTitle)
        assertEquals("Thyrocare", parsed.labName)
        assertEquals("2026-12-15", parsed.reportDate)
        assertEquals("HbA1c: 5.8 %, TSH: 3.1 mIU/L", parsed.biomarkersSummary)
    }
}
