package com.example.util

/**
 * Single centralized clinical reference ranges configuration (AHA / ADA / WHO guidelines).
 * All status chips across Home, Health, and Records derive strictly from this config.
 */
object ClinicalReferenceConfig {

    // Heart rate resting ranges (bpm)
    const val HR_PLAUSIBLE_MIN = 30
    const val HR_PLAUSIBLE_MAX = 250
    const val HR_URGENT_LOW = 45
    const val HR_URGENT_HIGH = 135

    // Blood pressure ranges (mmHg, AHA 2017)
    const val BP_SYS_PLAUSIBLE_MIN = 50
    const val BP_SYS_PLAUSIBLE_MAX = 300
    const val BP_DIA_PLAUSIBLE_MIN = 30
    const val BP_DIA_PLAUSIBLE_MAX = 200
    const val BP_CRISIS_SYS = 180
    const val BP_CRISIS_DIA = 120

    // Blood glucose ranges (mg/dL, ADA)
    const val GLUCOSE_PLAUSIBLE_MIN = 20
    const val GLUCOSE_PLAUSIBLE_MAX = 800
    const val GLUCOSE_URGENT_LOW = 55
    const val GLUCOSE_URGENT_HIGH = 300

    // SpO2 (%)
    const val SPO2_NORMAL_MIN = 95
    const val SPO2_CAUTION_MIN = 90

    // Body temperature (°C)
    const val TEMP_NORMAL_MIN_C = 36.1
    const val TEMP_NORMAL_MAX_C = 37.2
    const val TEMP_FEVER_C = 38.0

    // Weight (kg), Sleep (hrs), Steps, Water (mL)
    const val WEIGHT_MIN_KG = 1.0
    const val WEIGHT_MAX_KG = 500.0
    const val SLEEP_MIN_HRS = 0.0
    const val SLEEP_MAX_HRS = 24.0
    const val STEPS_MIN = 0
    const val STEPS_MAX = 100_000
    const val WATER_MIN_ML = 0
    const val WATER_MAX_ML = 15_000

    // Minimum real readings required before computing comparative HRV or insight percentages
    const val MIN_HR_READINGS_FOR_INSIGHTS = 3

    fun restingHeartRateNormalRange(age: Int?): IntRange {
        return when {
            age != null && age < 12 -> 70..115
            age != null && age < 18 -> 60..105
            else -> 60..100
        }
    }

    fun evaluateSpO2(percent: Int?): VitalAssessment {
        if (percent == null) return VitalAssessment("No data", ClinicalSeverity.NEUTRAL)
        return when {
            percent >= SPO2_NORMAL_MIN -> VitalAssessment("Normal", ClinicalSeverity.GOOD)
            percent >= SPO2_CAUTION_MIN -> VitalAssessment("Borderline", ClinicalSeverity.CAUTION)
            else -> VitalAssessment("Low", ClinicalSeverity.ALERT)
        }
    }

    fun evaluateTemperatureC(tempC: Double?): VitalAssessment {
        if (tempC == null) return VitalAssessment("No data", ClinicalSeverity.NEUTRAL)
        return when {
            tempC < 35.5 -> VitalAssessment("Low", ClinicalSeverity.CAUTION)
            tempC <= TEMP_NORMAL_MAX_C -> VitalAssessment("Normal", ClinicalSeverity.GOOD)
            tempC < TEMP_FEVER_C -> VitalAssessment("Elevated", ClinicalSeverity.CAUTION)
            else -> VitalAssessment("Fever", ClinicalSeverity.ALERT)
        }
    }

    fun evaluateGlucose(mgDl: Int?, isPostMeal: Boolean = false): VitalAssessment {
        if (mgDl == null) return VitalAssessment("No data", ClinicalSeverity.NEUTRAL)
        return if (isPostMeal) {
            when {
                mgDl < 70 -> VitalAssessment("Low", ClinicalSeverity.ALERT)
                mgDl < 140 -> VitalAssessment("Normal", ClinicalSeverity.GOOD)
                mgDl <= 199 -> VitalAssessment("Elevated", ClinicalSeverity.CAUTION)
                else -> VitalAssessment("High", ClinicalSeverity.ALERT)
            }
        } else {
            when {
                mgDl < 70 -> VitalAssessment("Low", ClinicalSeverity.ALERT)
                mgDl in 70..99 -> VitalAssessment("Normal", ClinicalSeverity.GOOD)
                mgDl in 100..125 -> VitalAssessment("Borderline", ClinicalSeverity.CAUTION)
                else -> VitalAssessment("High", ClinicalSeverity.ALERT)
            }
        }
    }

    fun evaluateBmi(weightKg: Double?, heightCm: Double?): Pair<Double, VitalAssessment>? {
        if (weightKg == null || heightCm == null || weightKg <= 0 || heightCm <= 0) return null
        val heightM = heightCm / 100.0
        val bmi = weightKg / (heightM * heightM)
        val assessment = when {
            bmi < 18.5 -> VitalAssessment("Underweight", ClinicalSeverity.CAUTION)
            bmi < 25.0 -> VitalAssessment("Normal", ClinicalSeverity.GOOD)
            bmi < 30.0 -> VitalAssessment("Overweight", ClinicalSeverity.CAUTION)
            else -> VitalAssessment("Obese", ClinicalSeverity.ALERT)
        }
        return bmi to assessment
    }
}

data class VitalsValidationResult(
    val isValid: Boolean,
    val errorMessage: String? = null,
    val heartRate: Int? = null,
    val bpSys: Int? = null,
    val bpDia: Int? = null,
    val bloodSugarMgDl: Int? = null,
    val sleepHours: Double? = null,
    val steps: Int? = null,
    val waterMl: Int? = null,
    val weightKg: Double? = null
)

object VitalsValidator {
    fun validate(
        hrRaw: String,
        sysRaw: String,
        diaRaw: String,
        glucoseRaw: String,
        glucoseUnit: GlucoseUnit,
        sleepRaw: String,
        stepsRaw: String,
        waterRaw: String,
        weightRaw: String,
        weightUnit: WeightUnit
    ): VitalsValidationResult {
        val allBlank = listOf(hrRaw, sysRaw, diaRaw, glucoseRaw, sleepRaw, stepsRaw, waterRaw, weightRaw)
            .all { it.isBlank() }
        if (allBlank) {
            return VitalsValidationResult(false, "Enter at least one measurement to log.")
        }

        val hr = if (hrRaw.isNotBlank()) {
            val v = hrRaw.toIntOrNull()
                ?: return VitalsValidationResult(false, "Heart rate must be a whole number.")
            if (v !in ClinicalReferenceConfig.HR_PLAUSIBLE_MIN..ClinicalReferenceConfig.HR_PLAUSIBLE_MAX) {
                return VitalsValidationResult(false, "Heart rate must be between 30 and 250 bpm.")
            }
            v
        } else null

        val hasSys = sysRaw.isNotBlank()
        val hasDia = diaRaw.isNotBlank()
        if (hasSys != hasDia) {
            return VitalsValidationResult(false, "Enter both systolic and diastolic blood pressure.")
        }
        val sys = if (hasSys) {
            val v = sysRaw.toIntOrNull()
                ?: return VitalsValidationResult(false, "Systolic BP must be a whole number.")
            if (v !in ClinicalReferenceConfig.BP_SYS_PLAUSIBLE_MIN..ClinicalReferenceConfig.BP_SYS_PLAUSIBLE_MAX) {
                return VitalsValidationResult(false, "Systolic BP must be between 50 and 300 mmHg.")
            }
            v
        } else null
        val dia = if (hasDia) {
            val v = diaRaw.toIntOrNull()
                ?: return VitalsValidationResult(false, "Diastolic BP must be a whole number.")
            if (v !in ClinicalReferenceConfig.BP_DIA_PLAUSIBLE_MIN..ClinicalReferenceConfig.BP_DIA_PLAUSIBLE_MAX) {
                return VitalsValidationResult(false, "Diastolic BP must be between 30 and 200 mmHg.")
            }
            v
        } else null
        if (sys != null && dia != null && sys <= dia) {
            return VitalsValidationResult(false, "Systolic pressure must be higher than diastolic pressure.")
        }

        val glucoseMgDl = if (glucoseRaw.isNotBlank()) {
            val v = glucoseRaw.toDoubleOrNull()
                ?: return VitalsValidationResult(false, "Glucose must be a valid number.")
            val mgDl = when (glucoseUnit) {
                GlucoseUnit.MG_DL -> v.toInt()
                GlucoseUnit.MMOL_L -> UnitConverter.mmolToMgDl(v)
            }
            if (mgDl !in ClinicalReferenceConfig.GLUCOSE_PLAUSIBLE_MIN..ClinicalReferenceConfig.GLUCOSE_PLAUSIBLE_MAX) {
                val rangeHint = if (glucoseUnit == GlucoseUnit.MG_DL) "20–800 mg/dL" else "1.1–44.4 mmol/L"
                return VitalsValidationResult(false, "Glucose must be within $rangeHint.")
            }
            mgDl
        } else null

        val sleep = if (sleepRaw.isNotBlank()) {
            val v = sleepRaw.toDoubleOrNull()
                ?: return VitalsValidationResult(false, "Sleep duration must be a valid number.")
            if (v < ClinicalReferenceConfig.SLEEP_MIN_HRS || v > ClinicalReferenceConfig.SLEEP_MAX_HRS) {
                return VitalsValidationResult(false, "Sleep hours must be between 0 and 24.")
            }
            v
        } else null

        val steps = if (stepsRaw.isNotBlank()) {
            val v = stepsRaw.toIntOrNull()
                ?: return VitalsValidationResult(false, "Steps must be a whole number.")
            if (v !in ClinicalReferenceConfig.STEPS_MIN..ClinicalReferenceConfig.STEPS_MAX) {
                return VitalsValidationResult(false, "Steps must be between 0 and 100,000.")
            }
            v
        } else null

        val water = if (waterRaw.isNotBlank()) {
            val v = waterRaw.toIntOrNull()
                ?: return VitalsValidationResult(false, "Water intake must be a whole number in mL.")
            if (v !in ClinicalReferenceConfig.WATER_MIN_ML..ClinicalReferenceConfig.WATER_MAX_ML) {
                return VitalsValidationResult(false, "Water intake must be between 0 and 15,000 mL.")
            }
            v
        } else null

        val weightKg = if (weightRaw.isNotBlank()) {
            val v = weightRaw.toDoubleOrNull()
                ?: return VitalsValidationResult(false, "Weight must be a valid number.")
            val kg = when (weightUnit) {
                WeightUnit.KG -> v
                WeightUnit.LB -> UnitConverter.lbToKg(v)
            }
            if (kg < ClinicalReferenceConfig.WEIGHT_MIN_KG || kg > ClinicalReferenceConfig.WEIGHT_MAX_KG) {
                val hint = if (weightUnit == WeightUnit.KG) "1–500 kg" else "2.2–1100 lb"
                return VitalsValidationResult(false, "Weight must be within $hint.")
            }
            kg
        } else null

        return VitalsValidationResult(
            isValid = true,
            heartRate = hr,
            bpSys = sys,
            bpDia = dia,
            bloodSugarMgDl = glucoseMgDl,
            sleepHours = sleep,
            steps = steps,
            waterMl = water,
            weightKg = weightKg
        )
    }
}

object EmergencyDetector {
    private val redFlagPhrases = listOf(
        "chest pain",
        "chest tightness",
        "heart attack",
        "can't breathe",
        "cannot breathe",
        "difficulty breathing",
        "shortness of breath",
        "stroke",
        "facial droop",
        "slurred speech",
        "numbness on one side",
        "severe bleeding",
        "unconscious",
        "passed out",
        "overdose",
        "kill myself",
        "suicidal",
        "suicide",
        "self-harm",
        "self harm",
        "anaphylaxis",
        "throat closing"
    )

    fun detectEmergency(text: String): String? {
        val lower = text.lowercase()
        val matched = redFlagPhrases.firstOrNull { lower.contains(it) } ?: return null
        return "Your message mentions \"$matched\". If this is a medical emergency, call emergency services immediately (112 / 108) or seek urgent in-person care."
    }
}

data class AllergyConflict(
    val allergyName: String,
    val matchedDrug: String,
    val message: String
)

object AllergyConflictChecker {
    private val crossReactivityGroups = mapOf(
        "penicillin" to listOf("penicillin", "amoxicillin", "ampicillin", "augmentin", "clavulanate", "piperacillin"),
        "nsaid" to listOf("ibuprofen", "naproxen", "aspirin", "diclofenac", "ketorolac", "celecoxib", "advil", "motrin"),
        "aspirin" to listOf("aspirin", "acetylsalicylic"),
        "sulfa" to listOf("sulfamethoxazole", "bactrim", "sulfasalazine", "sulfa"),
        "cephalosporin" to listOf("cephalexin", "ceftriaxone", "cefdinir", "cefuroxime")
    )

    fun formatWarningMessage(allergyName: String): String {
        val display = allergyName.trim()
        return "Potential conflict with your listed allergy ($display). Please verify with your doctor or pharmacist before taking."
    }

    /**
     * Checks medication names/summary against the user's real recorded allergies.
     * Returns structured conflict objects including the exact allergy name and required banner message.
     */
    fun findDetailedConflicts(medicationText: String, userAllergies: String?): List<AllergyConflict> {
        if (medicationText.isBlank() || userAllergies.isNullOrBlank()) return emptyList()
        val medLower = medicationText.lowercase()
        val allergyTokens = userAllergies
            .split(',', ';', '\n')
            .map { it.trim() }
            .filter { it.length >= 3 }

        val conflicts = mutableListOf<AllergyConflict>()
        val seenKeys = mutableSetOf<String>()
        for (rawAllergy in allergyTokens) {
            val allergyLower = rawAllergy.lowercase()
            if (medLower.contains(allergyLower)) {
                if (seenKeys.add(allergyLower)) {
                    conflicts.add(
                        AllergyConflict(
                            allergyName = rawAllergy,
                            matchedDrug = rawAllergy,
                            message = formatWarningMessage(rawAllergy)
                        )
                    )
                }
                continue
            }
            for ((groupKey, drugs) in crossReactivityGroups) {
                if (allergyLower.contains(groupKey) || drugs.any { allergyLower.contains(it) }) {
                    val matchedDrug = drugs.firstOrNull { medLower.contains(it) }
                    if (matchedDrug != null && seenKeys.add(allergyLower)) {
                        conflicts.add(
                            AllergyConflict(
                                allergyName = rawAllergy,
                                matchedDrug = matchedDrug,
                                message = formatWarningMessage(rawAllergy)
                            )
                        )
                        break
                    }
                }
            }
        }
        return conflicts
    }

    /**
     * Checks medication names/summary against the user's real recorded allergies.
     * Returns a list of matched allergy warnings, or empty if no conflicts detected.
     */
    fun findConflicts(medicationText: String, userAllergies: String?): List<String> =
        findDetailedConflicts(medicationText, userAllergies).map { it.message }
}
