package com.example.util

import android.content.Context
import com.example.data.model.MedicationItem
import com.example.data.model.RecommendedLabTest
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
    val privacyConsentAccepted: Boolean = false,
    val watchAutoSyncEnabled: Boolean = true,
    val watchSyncIntervalMinutes: Int = 30,
    val watchSyncOnOpenEnabled: Boolean = true,
    val watchLastSyncMs: Long = 0L,
    val watchLastSyncError: String? = null,
    val watchLastHrCount: Int = 0,
    val watchLastStepsSynced: Int? = null,
    val pairedBleAddress: String? = null,
    val pairedBleName: String? = null,
    val watchSyncHeartRate: Boolean = true,
    val watchSyncHrv: Boolean = true,
    val watchSyncSteps: Boolean = true,
    val watchSyncSleep: Boolean = true,
    val watchSyncSpO2Ecg: Boolean = true,
    val doseAlerts: Boolean = false,
    val scheduledMedications: List<ScheduledMedication> = emptyList(),
    val doseLogRevision: Int = 0,
    val careLocationLabel: String? = null,
    val careLocationLat: Double? = null,
    val careLocationLng: Double? = null,
    val careLocationIsManual: Boolean = false,
    val symptomLogs: List<SymptomLogEntry> = emptyList(),
    val preferredPharmacy: IndianPharmacy = IndianPharmacy.TATA_1MG,
    val prescriptionExtrasCache: Map<String, StoredPrescriptionExtras> = emptyMap()
)

class AppPreferences(
    context: Context,
    private val userId: String = "global",
    private val defaultOnboardingCompleted: Boolean = false
) {
    private val prefs = context.applicationContext.getSharedPreferences(
        "medz_app_prefs_$userId",
        Context.MODE_PRIVATE
    )

    private val _state = MutableStateFlow(readState())
    val state: StateFlow<AppSettingsState> = _state.asStateFlow()

    private fun safeBoolean(key: String, default: Boolean): Boolean =
        runCatching { prefs.getBoolean(key, default) }.getOrDefault(default)

    private fun safeInt(key: String, default: Int): Int =
        runCatching { prefs.getInt(key, default) }.getOrDefault(default)

    private fun safeLong(key: String, default: Long): Long =
        runCatching { prefs.getLong(key, default) }.getOrDefault(default)

    private fun safeString(key: String, default: String? = null): String? =
        runCatching { prefs.getString(key, default) }.getOrDefault(default)

    private fun safeStringSet(key: String): Set<String> =
        runCatching { prefs.getStringSet(key, emptySet()) }.getOrNull().orEmpty()

    private fun readState(): AppSettingsState {
        val weight = WeightUnit.entries.firstOrNull {
            it.name == safeString("weight_unit", WeightUnit.KG.name)
        } ?: WeightUnit.KG
        val glucose = GlucoseUnit.entries.firstOrNull {
            it.name == safeString("glucose_unit", GlucoseUnit.MG_DL.name)
        } ?: GlucoseUnit.MG_DL
        val temp = TempUnit.entries.firstOrNull {
            it.name == safeString("temp_unit", TempUnit.C.name)
        } ?: TempUnit.C

        return AppSettingsState(
            weightUnit = weight,
            glucoseUnit = glucose,
            tempUnit = temp,
            aiShareHealthContext = safeBoolean("ai_share_context", false),
            screenshotProtection = safeBoolean("screenshot_protection", false),
            hasAppPin = !safeString("pin_hash").isNullOrBlank(),
            onboardingCompleted = safeBoolean("onboarding_completed", defaultOnboardingCompleted),
            privacyConsentAccepted = safeBoolean("privacy_consent_accepted", defaultOnboardingCompleted),
            watchAutoSyncEnabled = safeBoolean("watch_auto_sync_enabled", true),
            watchSyncIntervalMinutes = safeInt("watch_sync_interval_minutes", 30)
                .takeIf { it in listOf(15, 30, 60, 240) } ?: 30,
            watchSyncOnOpenEnabled = safeBoolean("watch_sync_on_open_enabled", true),
            watchLastSyncMs = safeLong("watch_last_sync_ms", 0L),
            watchLastSyncError = safeString("watch_last_sync_error"),
            watchLastHrCount = safeInt("watch_last_hr_count", 0),
            watchLastStepsSynced = if (runCatching { prefs.contains("watch_last_steps_synced") }.getOrDefault(false)) {
                runCatching { prefs.getInt("watch_last_steps_synced", 0) }.getOrNull()
            } else null,
            pairedBleAddress = safeString("paired_ble_address"),
            pairedBleName = safeString("paired_ble_name"),
            watchSyncHeartRate = safeBoolean("watch_sync_hr", true),
            watchSyncHrv = safeBoolean("watch_sync_hrv", true),
            watchSyncSteps = safeBoolean("watch_sync_steps", true),
            watchSyncSleep = safeBoolean("watch_sync_sleep", true),
            watchSyncSpO2Ecg = safeBoolean("watch_sync_spo2_ecg", true),
            doseAlerts = safeBoolean("dose_alerts", false),
            scheduledMedications = MedicationScheduleParser.fromJsonString(
                safeString("scheduled_medications_json")
            ),
            careLocationLabel = safeString("care_location_label")?.takeIf { it.isNotBlank() },
            careLocationLat = safeString("care_location_lat")?.toDoubleOrNull()
                ?.takeIf { it.isFinite() },
            careLocationLng = safeString("care_location_lng")?.toDoubleOrNull()
                ?.takeIf { it.isFinite() },
            careLocationIsManual = safeBoolean("care_location_is_manual", false),
            symptomLogs = SymptomJournalParser.fromJsonString(
                safeString("symptom_journal_json")
            ),
            preferredPharmacy = IndianPharmacy.fromId(safeString("preferred_pharmacy")),
            prescriptionExtrasCache = PrescriptionExtrasCodec.parseExtrasMap(
                safeString("prescription_extras_json")
            )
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
        val stored = safeString("pin_hash") ?: return true
        val salt = "medz_pin_$userId"
        return stored == sha256("$salt:$pin")
    }

    // Medication daily adherence logs (stored locally per user & prescription ID & date)
    fun logMedicationDose(prescriptionId: String, status: String) {
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val key = "med_log_${prescriptionId}_$today"
        prefs.edit().putString(key, status).apply()
        val indexSet = safeStringSet("med_log_keys_$prescriptionId").toMutableSet()
        indexSet.add(today)
        prefs.edit().putStringSet("med_log_keys_$prescriptionId", indexSet).apply()
    }

    fun getTodayMedicationStatus(prescriptionId: String): String? {
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        return safeString("med_log_${prescriptionId}_$today")
    }

    /**
     * Computes real adherence percentage (0..100) from actual logged doses; returns null if 0 doses logged.
     */
    fun getMedicationAdherencePercent(prescriptionId: String): Int? {
        val scheduled = state.value.scheduledMedications.filter { it.prescriptionId == prescriptionId && it.activeOn(doseDay()) }
        val total = scheduled.sumOf { it.slots.size }
        if (total > 0) {
            val taken = scheduled.sumOf { med -> med.slots.count { getDoseLogStatus(med.id, it) == DoseLogStatus.TAKEN } }
            return (taken * 100.0 / total).roundToInt()
        }
        val days = safeStringSet("med_log_keys_$prescriptionId")
        if (days.isEmpty()) return null
        val taken = days.count { day -> safeString("med_log_${prescriptionId}_$day") == "taken" }
        return ((taken.toDouble() / days.size.toDouble()) * 100.0).roundToInt()
    }

    fun setWatchAutoSyncEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("watch_auto_sync_enabled", enabled).apply()
        _state.value = _state.value.copy(watchAutoSyncEnabled = enabled)
    }

    fun setWatchSyncIntervalMinutes(minutes: Int) {
        val valid = minutes.takeIf { it in listOf(15, 30, 60, 240) } ?: 30
        prefs.edit().putInt("watch_sync_interval_minutes", valid).apply()
        _state.value = _state.value.copy(watchSyncIntervalMinutes = valid)
    }

    fun setWatchSyncOnOpenEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("watch_sync_on_open_enabled", enabled).apply()
        _state.value = _state.value.copy(watchSyncOnOpenEnabled = enabled)
    }

    fun recordWatchSyncSuccess(syncTimeMs: Long, hrCount: Int, stepsSynced: Int?) {
        val editor = prefs.edit()
            .putLong("watch_last_sync_ms", syncTimeMs)
            .remove("watch_last_sync_error")
            .putInt("watch_last_hr_count", hrCount)
        if (stepsSynced != null) {
            editor.putInt("watch_last_steps_synced", stepsSynced)
        } else {
            editor.remove("watch_last_steps_synced")
        }
        editor.apply()
        _state.value = _state.value.copy(
            watchLastSyncMs = syncTimeMs,
            watchLastSyncError = null,
            watchLastHrCount = hrCount,
            watchLastStepsSynced = stepsSynced
        )
    }

    fun recordWatchSyncError(message: String) {
        prefs.edit().putString("watch_last_sync_error", message).apply()
        _state.value = _state.value.copy(watchLastSyncError = message)
    }

    fun setPairedBleDevice(address: String, name: String) {
        prefs.edit()
            .putString("paired_ble_address", address)
            .putString("paired_ble_name", name)
            .apply()
        _state.value = _state.value.copy(pairedBleAddress = address, pairedBleName = name)
    }

    fun clearPairedBleDevice() {
        prefs.edit()
            .remove("paired_ble_address")
            .remove("paired_ble_name")
            .apply()
        _state.value = _state.value.copy(pairedBleAddress = null, pairedBleName = null)
    }

    fun setWatchSyncHeartRate(enabled: Boolean) {
        prefs.edit().putBoolean("watch_sync_hr", enabled).apply()
        _state.value = _state.value.copy(watchSyncHeartRate = enabled)
    }

    fun setWatchSyncHrv(enabled: Boolean) {
        prefs.edit().putBoolean("watch_sync_hrv", enabled).apply()
        _state.value = _state.value.copy(watchSyncHrv = enabled)
    }

    fun setWatchSyncSteps(enabled: Boolean) {
        prefs.edit().putBoolean("watch_sync_steps", enabled).apply()
        _state.value = _state.value.copy(watchSyncSteps = enabled)
    }

    fun setWatchSyncSleep(enabled: Boolean) {
        prefs.edit().putBoolean("watch_sync_sleep", enabled).apply()
        _state.value = _state.value.copy(watchSyncSleep = enabled)
    }

    fun setWatchSyncSpO2Ecg(enabled: Boolean) {
        prefs.edit().putBoolean("watch_sync_spo2_ecg", enabled).apply()
        _state.value = _state.value.copy(watchSyncSpO2Ecg = enabled)
    }

    fun setDoseAlerts(enabled: Boolean) {
        prefs.edit().putBoolean("dose_alerts", enabled).apply()
        _state.value = _state.value.copy(doseAlerts = enabled)
    }

    fun updateMedication(item: ScheduledMedication) {
        require(item.scheduleReady && item.name.isNotBlank())
        persistScheduledMedications(_state.value.scheduledMedications.map { if (it.id == item.id) item else it })
    }

    // Scheduled Medications (local daily plan from Scan Rx)
    fun addScheduledMedications(newItems: List<ScheduledMedication>) {
        if (newItems.isEmpty()) return
        val current = _state.value.scheduledMedications.toMutableList()
        newItems.forEach { incoming ->
            val exists = current.any {
                it.id == incoming.id || (it.prescriptionId == incoming.prescriptionId && it.activeOn(doseDay()) &&
                    it.name.trim().equals(incoming.name.trim(), ignoreCase = true))
            }
            if (!exists) current.add(0, incoming)
        }
        persistScheduledMedications(current)
    }

    fun removeScheduledMedication(id: String) {
        val updated = _state.value.scheduledMedications.filterNot { it.id == id }
        persistScheduledMedications(updated)
    }

    private fun persistScheduledMedications(items: List<ScheduledMedication>) {
        prefs.edit().putString("scheduled_medications_json", MedicationScheduleParser.toJsonString(items)).apply()
        _state.value = _state.value.copy(
            scheduledMedications = items,
            doseLogRevision = _state.value.doseLogRevision + 1
        )
    }

    fun loggedTime(id: String, slot: DoseSlot): String? =
        safeString("dose_status_${id}_${slot.name}_${doseDay()}_at")

    fun setDoseLogStatus(medicationId: String, slot: DoseSlot, status: DoseLogStatus?) {
        val key = "dose_status_${medicationId}_${slot.name}_${doseDay()}"
        if (DoseLogStatus.fromName(safeString(key)) == status) return
        val editor = prefs.edit()
        if (status == DoseLogStatus.TAKEN) {
            editor.putString("${key}_at", SimpleDateFormat("HH:mm", Locale.US).format(Date()))
        } else editor.remove("${key}_at")
        if (status == null) {
            editor.remove(key)
        } else {
            editor.putString(key, status.name)
        }
        editor.apply()
        _state.value = _state.value.copy(doseLogRevision = _state.value.doseLogRevision + 1)
    }

    fun getDoseLogStatus(medicationId: String, slot: DoseSlot): DoseLogStatus? {
        val key = "dose_status_${medicationId}_${slot.name}_${doseDay()}"
        return DoseLogStatus.fromName(safeString(key))
    }

    fun setCareLocationDetected(label: String, lat: Double, lng: Double) {
        prefs.edit()
            .putString("care_location_label", label)
            .putString("care_location_lat", lat.toString())
            .putString("care_location_lng", lng.toString())
            .putBoolean("care_location_is_manual", false)
            .apply()
        _state.value = _state.value.copy(
            careLocationLabel = label,
            careLocationLat = lat,
            careLocationLng = lng,
            careLocationIsManual = false
        )
    }

    fun setCareLocationManual(label: String) {
        val clean = label.trim()
        prefs.edit()
            .putString("care_location_label", clean)
            .remove("care_location_lat")
            .remove("care_location_lng")
            .putBoolean("care_location_is_manual", true)
            .apply()
        _state.value = _state.value.copy(
            careLocationLabel = clean,
            careLocationLat = null,
            careLocationLng = null,
            careLocationIsManual = true
        )
    }

    fun addSymptomLog(entry: SymptomLogEntry) {
        val updated = (_state.value.symptomLogs.filterNot { it.id == entry.id } + entry)
            .sortedByDescending { it.timestampMs }
        prefs.edit().putString("symptom_journal_json", SymptomJournalParser.toJsonString(updated)).apply()
        _state.value = _state.value.copy(symptomLogs = updated)
    }

    fun deleteSymptomLog(entryId: String) {
        val updated = _state.value.symptomLogs.filterNot { it.id == entryId }
        prefs.edit().putString("symptom_journal_json", SymptomJournalParser.toJsonString(updated)).apply()
        _state.value = _state.value.copy(symptomLogs = updated)
    }

    fun setPreferredPharmacy(pharmacy: IndianPharmacy) {
        prefs.edit().putString("preferred_pharmacy", pharmacy.id).apply()
        _state.value = _state.value.copy(preferredPharmacy = pharmacy)
    }

    fun savePrescriptionExtras(
        prescriptionId: String,
        medications: List<MedicationItem>,
        recommendedLabTests: List<RecommendedLabTest>
    ) {
        if (prescriptionId.isBlank()) return
        val updated = _state.value.prescriptionExtrasCache.toMutableMap().apply {
            put(
                prescriptionId,
                StoredPrescriptionExtras(
                    medications = medications,
                    recommendedLabTests = recommendedLabTests
                )
            )
        }
        prefs.edit()
            .putString("prescription_extras_json", PrescriptionExtrasCodec.serializeExtrasMap(updated))
            .apply()
        _state.value = _state.value.copy(prescriptionExtrasCache = updated)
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
