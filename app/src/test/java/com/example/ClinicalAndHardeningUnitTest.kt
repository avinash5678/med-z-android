package com.example

import com.example.data.model.HealthMetric
import com.example.util.AllergyConflictChecker
import com.example.util.ClinicalEvaluator
import com.example.util.ClinicalReferenceConfig
import com.example.util.ClinicalSeverity
import com.example.util.EmergencyDetector
import com.example.util.ExternalUrlHelper
import com.example.util.GlucoseUnit
import com.example.util.UnitConverter
import com.example.util.VitalsValidator
import com.example.util.WeightUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ClinicalAndHardeningUnitTest {
    @Test
    fun privateGeminiKeyIsNotCompiledIntoBuildConfig() {
        assertTrue(BuildConfig::class.java.declaredFields.none { it.name == "GEMINI_API_KEY" })
    }


    @Test
    fun clinicalRanges_evaluateBloodPressureAccurately() {
        assertEquals(ClinicalSeverity.NEUTRAL, ClinicalEvaluator.evaluateBloodPressure(null, null).severity)
        assertEquals("Optimal", ClinicalEvaluator.evaluateBloodPressure(116, 74).label)
        assertEquals("Elevated", ClinicalEvaluator.evaluateBloodPressure(125, 76).label)
        assertEquals("Stage 1 High", ClinicalEvaluator.evaluateBloodPressure(134, 84).label)
        assertEquals(ClinicalSeverity.ALERT, ClinicalEvaluator.evaluateBloodPressure(158, 98).severity)
        assertEquals("Low", ClinicalEvaluator.evaluateBloodPressure(82, 55).label)
    }

    @Test
    fun clinicalRanges_evaluateHeartRateSpO2TempAndBmi() {
        assertEquals(ClinicalSeverity.NEUTRAL, ClinicalEvaluator.evaluateHeartRate(null).severity)
        assertEquals("Optimal", ClinicalEvaluator.evaluateHeartRate(72, age = 32).label)
        assertEquals(ClinicalSeverity.ALERT, ClinicalEvaluator.evaluateHeartRate(140, age = 32).severity)

        assertEquals("Normal", ClinicalReferenceConfig.evaluateSpO2(98).label)
        assertEquals(ClinicalSeverity.ALERT, ClinicalReferenceConfig.evaluateSpO2(88).severity)

        assertEquals("Normal", ClinicalReferenceConfig.evaluateTemperatureC(36.7).label)
        assertEquals("Fever", ClinicalReferenceConfig.evaluateTemperatureC(38.5).label)

        val bmiResult = ClinicalReferenceConfig.evaluateBmi(weightKg = 70.0, heightCm = 175.0)
        assertNotNull(bmiResult)
        assertEquals("Normal", bmiResult!!.second.label)
        assertEquals(22.86, bmiResult.first, 0.05)
    }

    @Test
    fun unitConversions_roundTripWithinTolerance() {
        val lb = UnitConverter.kgToLb(70.0)
        assertEquals(154.32, lb, 0.1)
        assertEquals(70.0, UnitConverter.lbToKg(lb), 0.05)

        val mmol = UnitConverter.mgDlToMmol(90)
        assertEquals(5.0, mmol, 0.05)
        assertEquals(90, UnitConverter.mmolToMgDl(mmol))

        assertEquals(98.6, UnitConverter.cToF(37.0), 0.05)
        assertEquals(37.0, UnitConverter.fToC(98.6), 0.05)
    }

    @Test
    fun vitalsValidator_rejectsImpossibleAndIncompleteInputs() {
        val empty = VitalsValidator.validate("", "", "", "", GlucoseUnit.MG_DL, "", "", "", "", WeightUnit.KG)
        assertFalse(empty.isValid)

        val badHr = VitalsValidator.validate("450", "", "", "", GlucoseUnit.MG_DL, "", "", "", "", WeightUnit.KG)
        assertFalse(badHr.isValid)

        val missingDia = VitalsValidator.validate("", "120", "", "", GlucoseUnit.MG_DL, "", "", "", "", WeightUnit.KG)
        assertFalse(missingDia.isValid)

        val invertedBp = VitalsValidator.validate("", "80", "120", "", GlucoseUnit.MG_DL, "", "", "", "", WeightUnit.KG)
        assertFalse(invertedBp.isValid)

        val validImperial = VitalsValidator.validate(
            hrRaw = "70",
            sysRaw = "118",
            diaRaw = "76",
            glucoseRaw = "5.2",
            glucoseUnit = GlucoseUnit.MMOL_L,
            sleepRaw = "7.5",
            stepsRaw = "8400",
            waterRaw = "2100",
            weightRaw = "154.3",
            weightUnit = WeightUnit.LB
        )
        assertTrue(validImperial.isValid)
        assertEquals(70, validImperial.heartRate)
        assertEquals(94, validImperial.bloodSugarMgDl)
        assertEquals(70.0, validImperial.weightKg!!, 0.1)
    }

    @Test
    fun streakRequiresThreeRealLogsAndCountsDistinctLocalDays() {
        val day = java.util.Calendar.getInstance()
        val today = HealthMetric(heartRate = 70, recordedAtMs = day.timeInMillis)
        day.add(java.util.Calendar.DAY_OF_YEAR, -1)
        val yesterday = today.copy(recordedAtMs = day.timeInMillis)
        assertEquals(0, ClinicalEvaluator.computeLoggingStreakDays(listOf(today, yesterday)))
        assertEquals(2, ClinicalEvaluator.computeLoggingStreakDays(listOf(today, yesterday, today.copy(heartRate = 72))))
    }

    @Test
    fun hrvRequiresThreeMeasuredIntervalLogs() {
        val manual = HealthMetric(heartRate = 70)
        assertNull(ClinicalEvaluator.computeInsightMessage(emptyList()))
        assertNull(ClinicalEvaluator.computeHrvSdnnMs(List(3) { manual }))
        val logs = listOf(800, 820, 840).map {
            manual.copy(source = "ble_watch", rrIntervalsMs = listOf(it))
        }
        assertNull(ClinicalEvaluator.computeHrvSdnnMs(logs.take(2) + manual))
        assertEquals(20, ClinicalEvaluator.computeHrvSdnnMs(logs))
        assertEquals(0, ClinicalEvaluator.computeHrvSdnnMs(List(3) { logs.first() }))
        assertTrue(ClinicalEvaluator.computeInsightMessage(logs)!!.contains("20 ms"))
    }

    @Test
    fun emptyVitals_neverReportNormalOrLogged() {
        val status = ClinicalEvaluator.overallVitalsStatus(null, null, null, null)
        assertEquals("No data yet", status.label)
        assertEquals(ClinicalSeverity.NEUTRAL, status.severity)
        assertNull(ClinicalEvaluator.detectOutOfRangeAlert(null, null, null, null))
        assertNotNull(ClinicalEvaluator.detectOutOfRangeAlert(null, 185, 122, null))
    }

    @Test
    fun emergencyDetectorAndAllergyChecker_catchCriticalRisks() {
        assertNotNull(EmergencyDetector.detectEmergency("I have severe chest pain right now"))
        assertNull(EmergencyDetector.detectEmergency("What is a healthy resting heart rate?"))

        val direct = AllergyConflictChecker.findConflicts("Amoxicillin 500mg twice daily", "Penicillin")
        assertTrue(direct.isNotEmpty())

        val safe = AllergyConflictChecker.findConflicts("Cetirizine 10mg once daily", "Penicillin")
        assertTrue(safe.isEmpty())
    }

    @Test
    fun sourceCodeGuard_containsNoBannedDemoOrSampleStrings() {
        val bannedTokens = listOf(
            "Jane Doe",
            "Dr. Robert Vance",
            "St. Jude Diagnostic",
            "(Sample Record)",
            "Comprehensive Metabolic Panel (Sample)",
            "555-0199"
        )

        val candidates = listOf(
            File("src/main/java"),
            File("app/src/main/java")
        )
        val srcRoot = candidates.firstOrNull { it.exists() && it.isDirectory }
        assertNotNull("Could not locate main source directory", srcRoot)

        val violations = mutableListOf<String>()
        srcRoot!!.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            // SampleDataMigration explicitly matches legacy Firestore documents to delete them
            .filter { it.name != "SampleDataMigration.kt" }
            .forEach { file ->
                val text = file.readText()
                for (token in bannedTokens) {
                    if (text.contains(token, ignoreCase = true)) {
                        violations.add("${file.name} contains banned placeholder \"$token\"")
                    }
                }
            }

        assertTrue(
            "Banned demo/sample strings found in source:\n${violations.joinToString("\n")}",
            violations.isEmpty()
        )
    }

    @Test
    fun externalUrlHelper_allowsOnlyValidHttpAndHttpsUrls() {
        assertEquals(
            "https://www.1mg.com/search/all?name=Dolo%20650",
            ExternalUrlHelper.sanitizeWebUrl("  https://www.1mg.com/search/all?name=Dolo%20650  ")
        )
        assertEquals(
            "http://example.org/clinic",
            ExternalUrlHelper.sanitizeWebUrl("http://example.org/clinic")
        )

        assertNull(ExternalUrlHelper.sanitizeWebUrl(null))
        assertNull(ExternalUrlHelper.sanitizeWebUrl(""))
        assertNull(ExternalUrlHelper.sanitizeWebUrl("javascript:alert(1)"))
        assertNull(ExternalUrlHelper.sanitizeWebUrl("file:///sdcard/secret.txt"))
        assertNull(ExternalUrlHelper.sanitizeWebUrl("intent://scan/#Intent;end"))
        assertNull(ExternalUrlHelper.sanitizeWebUrl("data:text/html,<script>alert(1)</script>"))
        assertNull(ExternalUrlHelper.sanitizeWebUrl("https:///missing-host"))
        assertNull(ExternalUrlHelper.sanitizeWebUrl("https://evil.example/a b"))
    }
}
