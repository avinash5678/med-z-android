package com.example.util

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

enum class WeightUnit(val label: String) {
    KG("kg"),
    LB("lb")
}

enum class GlucoseUnit(val label: String) {
    MG_DL("mg/dL"),
    MMOL_L("mmol/L")
}

enum class TempUnit(val label: String) {
    C("°C"),
    F("°F")
}

object UnitConverter {
    private const val KG_TO_LB = 2.2046226
    private const val MG_DL_PER_MMOL = 18.0182

    fun kgToLb(kg: Double): Double = kg * KG_TO_LB
    fun lbToKg(lb: Double): Double = lb / KG_TO_LB

    fun mgDlToMmol(mgDl: Int): Double = mgDl / MG_DL_PER_MMOL
    fun mmolToMgDl(mmol: Double): Int = (mmol * MG_DL_PER_MMOL).roundToInt()

    fun cToF(c: Double): Double = (c * 9.0 / 5.0) + 32.0
    fun fToC(f: Double): Double = (f - 32.0) * 5.0 / 9.0

    fun formatWeight(weightKg: Double?, unit: WeightUnit): Pair<String, String> {
        if (weightKg == null) return "—" to ""
        return when (unit) {
            WeightUnit.KG -> String.format(Locale.US, "%.1f", weightKg) to "kg"
            WeightUnit.LB -> String.format(Locale.US, "%.1f", kgToLb(weightKg)) to "lb"
        }
    }

    fun formatGlucose(mgDl: Int?, unit: GlucoseUnit): Pair<String, String> {
        if (mgDl == null) return "—" to ""
        return when (unit) {
            GlucoseUnit.MG_DL -> mgDl.toString() to "mg/dL"
            GlucoseUnit.MMOL_L -> String.format(Locale.US, "%.1f", mgDlToMmol(mgDl)) to "mmol/L"
        }
    }
}

data class AppSettingsState(
    val weightUnit: WeightUnit = WeightUnit.KG,
    val glucoseUnit: GlucoseUnit = GlucoseUnit.MG_DL,
    val tempUnit: TempUnit = TempUnit.C,
    val aiShareHealthContext: Boolean = false,
    val screenshotProtection: Boolean = false,
    val hasAppPin: Boolean = false,
    val onboardingCompleted: Boolean = false,
    val privacyConsentAccepted: Boolean = false
)

class AppPreferences(context: Context, private val userId: String = "global") {
    private val prefs = context.applicationContext.getSharedPreferences(
        "medz_app_prefs_$userId",
        Context.MODE_PRIVATE
    )

    private val _state = MutableStateFlow(readState())
    val state: StateFlow<AppSettingsState> = _state.asStateFlow()

    private fun readState(): AppSettingsState {
        val weight = WeightUnit.entries.firstOrNull {
            it.name == prefs.getString("weight_unit", WeightUnit.KG.name)
        } ?: WeightUnit.KG
        val glucose = GlucoseUnit.entries.firstOrNull {
            it.name == prefs.getString("glucose_unit", GlucoseUnit.MG_DL.name)
        } ?: GlucoseUnit.MG_DL
        val temp = TempUnit.entries.firstOrNull {
            it.name == prefs.getString("temp_unit", TempUnit.C.name)
        } ?: TempUnit.C

        return AppSettingsState(
            weightUnit = weight,
            glucoseUnit = glucose,
            tempUnit = temp,
            aiShareHealthContext = prefs.getBoolean("ai_share_context", false),
            screenshotProtection = prefs.getBoolean("screenshot_protection", false),
            hasAppPin = !prefs.getString("pin_hash", null).isNullOrBlank(),
            onboardingCompleted = prefs.getBoolean("onboarding_completed", false),
            privacyConsentAccepted = prefs.getBoolean("privacy_consent_accepted", false)
        )
    }

    fun setWeightUnit(unit: WeightUnit) {
        prefs.edit().putString("weight_unit", unit.name).apply()
        _state.value = _state.value.copy(weightUnit = unit)
    }

    fun setGlucoseUnit(unit: GlucoseUnit) {
        prefs.edit().putString("glucose_unit", unit.name).apply()
        _state.value = _state.value.copy(glucoseUnit = unit)
    }

    fun setTempUnit(unit: TempUnit) {
        prefs.edit().putString("temp_unit", unit.name).apply()
        _state.value = _state.value.copy(tempUnit = unit)
    }

    fun setAiShareHealthContext(enabled: Boolean) {
        prefs.edit().putBoolean("ai_share_context", enabled).apply()
        _state.value = _state.value.copy(aiShareHealthContext = enabled)
    }

    fun setScreenshotProtection(enabled: Boolean) {
        prefs.edit().putBoolean("screenshot_protection", enabled).apply()
        _state.value = _state.value.copy(screenshotProtection = enabled)
    }

    fun markOnboardingCompleted(consentAccepted: Boolean = true) {
        prefs.edit()
            .putBoolean("onboarding_completed", true)
            .putBoolean("privacy_consent_accepted", consentAccepted)
            .apply()
        _state.value = _state.value.copy(
            onboardingCompleted = true,
            privacyConsentAccepted = consentAccepted
        )
    }

    fun setAppPin(pin: String) {
        val salt = "medz_pin_$userId"
        val hash = sha256("$salt:$pin")
        prefs.edit().putString("pin_hash", hash).apply()
        _state.value = _state.value.copy(hasAppPin = true)
    }

    fun clearAppPin() {
        prefs.edit().remove("pin_hash").apply()
        _state.value = _state.value.copy(hasAppPin = false)
    }

    fun verifyAppPin(pin: String): Boolean {
        val stored = prefs.getString("pin_hash", null) ?: return true
        val salt = "medz_pin_$userId"
        return stored == sha256("$salt:$pin")
    }

    // Medication daily adherence logs (stored locally per user & prescription ID & date)
    fun logMedicationDose(prescriptionId: String, status: String) {
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val key = "med_log_${prescriptionId}_$today"
        prefs.edit().putString(key, status).apply()
        val indexSet = prefs.getStringSet("med_log_keys_$prescriptionId", emptySet())?.toMutableSet() ?: mutableSetOf()
        indexSet.add(today)
        prefs.edit().putStringSet("med_log_keys_$prescriptionId", indexSet).apply()
    }

    fun getTodayMedicationStatus(prescriptionId: String): String? {
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        return prefs.getString("med_log_${prescriptionId}_$today", null)
    }

    /**
     * Computes real adherence percentage (0..100) from actual logged doses; returns null if 0 doses logged.
     */
    fun getMedicationAdherencePercent(prescriptionId: String): Int? {
        val days = prefs.getStringSet("med_log_keys_$prescriptionId", emptySet()).orEmpty()
        if (days.isEmpty()) return null
        val taken = days.count { day -> prefs.getString("med_log_${prescriptionId}_$day", null) == "taken" }
        return ((taken.toDouble() / days.size.toDouble()) * 100.0).roundToInt()
    }

    fun clearAllLocalData() {
        prefs.edit().clear().apply()
        _state.value = readState()
    }

    private fun sha256(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
