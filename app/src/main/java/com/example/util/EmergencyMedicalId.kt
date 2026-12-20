package com.example.util

import android.content.Context
import com.example.data.repository.SharedHealthState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

data class EmergencyContactEntry(
    val name: String = "",
    val phone: String = ""
) {
    val cleanPhone: String
        get() = phone.filter { it.isDigit() || it == '+' }

    val hasValidPhone: Boolean
        get() = cleanPhone.count { it.isDigit() } >= 3
}

data class EmergencyMedicalIdData(
    val profileId: String = FamilyProfile.DEFAULT_SELF_ID,
    val relationship: String = "Self",
    val fullName: String = "",
    val ageOrDob: String = "",
    val bloodGroup: String = "",
    val allergies: String = "",
    val chronicConditions: String = "",
    val activeMedications: String = "",
    val emergencyContacts: List<EmergencyContactEntry> = emptyList(),
    val lastSavedAtMs: Long = 0L
) {
    val isEmpty: Boolean
        get() = fullName.isBlank() &&
            bloodGroup.isBlank() &&
            allergies.isBlank() &&
            chronicConditions.isBlank() &&
            activeMedications.isBlank() &&
            emergencyContacts.isEmpty()
}

object EmergencyIdSerializer {

    fun toJsonString(data: EmergencyMedicalIdData): String {
        val contactsArr = JSONArray().apply {
            data.emergencyContacts.forEach { c ->
                put(
                    JSONObject().apply {
                        put("name", c.name)
                        put("phone", c.phone)
                    }
                )
            }
        }
        return JSONObject().apply {
            put("profileId", data.profileId)
            put("relationship", data.relationship)
            put("fullName", data.fullName)
            put("ageOrDob", data.ageOrDob)
            put("bloodGroup", data.bloodGroup)
            put("allergies", data.allergies)
            put("chronicConditions", data.chronicConditions)
            put("activeMedications", data.activeMedications)
            put("emergencyContacts", contactsArr)
            put("lastSavedAtMs", data.lastSavedAtMs)
        }.toString()
    }

    fun fromJsonString(raw: String?, fallbackProfileId: String = FamilyProfile.DEFAULT_SELF_ID): EmergencyMedicalIdData? {
        if (raw.isNullOrBlank()) return null
        return try {
            val o = JSONObject(raw)
            val contactsArr = o.optJSONArray("emergencyContacts") ?: JSONArray()
            val contacts = buildList {
                for (i in 0 until contactsArr.length()) {
                    val item = contactsArr.optJSONObject(i) ?: continue
                    val name = item.optString("name", "").trim()
                    val phone = item.optString("phone", "").trim()
                    if (name.isNotBlank() || phone.isNotBlank()) {
                        add(EmergencyContactEntry(name = name, phone = phone))
                    }
                }
            }
            EmergencyMedicalIdData(
                profileId = o.optString("profileId", fallbackProfileId).ifBlank { fallbackProfileId },
                relationship = o.optString("relationship", "Self").ifBlank { "Self" },
                fullName = o.optString("fullName", "").trim(),
                ageOrDob = o.optString("ageOrDob", "").trim(),
                bloodGroup = o.optString("bloodGroup", "").trim(),
                allergies = o.optString("allergies", "").trim(),
                chronicConditions = o.optString("chronicConditions", "").trim(),
                activeMedications = o.optString("activeMedications", "").trim(),
                emergencyContacts = contacts,
                lastSavedAtMs = o.optLong("lastSavedAtMs", 0L)
            )
        } catch (_: Exception) {
            null
        }
    }

    fun parseContactsString(raw: String?): List<EmergencyContactEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(";", "\n")
            .mapNotNull { chunk ->
                val clean = chunk.trim()
                if (clean.isBlank()) return@mapNotNull null
                val phoneMatch = Regex("(\\+?[0-9][0-9\\s\\-()]{5,})").find(clean)
                if (phoneMatch != null) {
                    val phone = phoneMatch.value.trim()
                    val name = clean.replace(phone, "")
                        .replace("•", "")
                        .replace("-", "")
                        .trim()
                    EmergencyContactEntry(name = name.ifBlank { "Emergency Contact" }, phone = phone)
                } else {
                    EmergencyContactEntry(name = clean, phone = "")
                }
            }
    }

    fun formatContactsSummary(contacts: List<EmergencyContactEntry>): String {
        return contacts.filter { it.name.isNotBlank() || it.phone.isNotBlank() }
            .joinToString("; ") { c ->
                when {
                    c.name.isNotBlank() && c.phone.isNotBlank() -> "${c.name} - ${c.phone}"
                    c.phone.isNotBlank() -> c.phone
                    else -> c.name
                }
            }
    }

    /**
     * Generates a concise, plain-text payload embedded directly inside the QR code
     * so any smartphone camera can inspect it offline without Med Z or internet.
     */
    fun buildQrPlainTextPayload(data: EmergencyMedicalIdData): String {
        val sb = StringBuilder()
        sb.appendLine("EMERGENCY MEDICAL ID")
        sb.appendLine("Name: ${data.fullName.ifBlank { data.relationship }}")
        if (data.ageOrDob.isNotBlank()) sb.appendLine("Age/DOB: ${data.ageOrDob}")
        sb.appendLine("Blood Group: ${data.bloodGroup.ifBlank { "Not specified" }}")
        sb.appendLine("Allergies: ${data.allergies.ifBlank { "None listed" }}")
        if (data.chronicConditions.isNotBlank()) {
            sb.appendLine("Conditions: ${data.chronicConditions.take(120)}")
        }
        sb.appendLine("Key Meds: ${data.activeMedications.ifBlank { "None listed" }.take(150)}")
        val primaryContact = data.emergencyContacts.firstOrNull { it.phone.isNotBlank() || it.name.isNotBlank() }
        if (primaryContact != null) {
            val contactStr = listOf(primaryContact.name, primaryContact.phone)
                .filter { it.isNotBlank() }
                .joinToString(" ")
            sb.appendLine("ICE Contact: $contactStr")
        } else {
            sb.appendLine("ICE Contact: Not listed")
        }
        sb.append("Ref only - Med Z")
        return sb.toString().take(650)
    }
}

/**
 * Offline-first per-profile cache for the Emergency Medical ID.
 * Loads instantaneously from local SharedPreferences with zero internet required.
 */
class EmergencyIdCache(
    context: Context,
    private val authUserId: String,
    private val profile: FamilyProfile
) {
    private val prefs = context.applicationContext.getSharedPreferences(
        prefsName(authUserId, profile.id),
        Context.MODE_PRIVATE
    )

    private val _state = MutableStateFlow(loadInitial())
    val state: StateFlow<EmergencyMedicalIdData> = _state.asStateFlow()

    private fun loadInitial(): EmergencyMedicalIdData {
        val cached = EmergencyIdSerializer.fromJsonString(
            raw = prefs.getString(KEY_DATA_JSON, null),
            fallbackProfileId = profile.id
        )
        return cached ?: EmergencyMedicalIdData(
            profileId = profile.id,
            relationship = profile.relationship,
            fullName = if (profile.isDefault) "" else profile.name,
            ageOrDob = profile.dob?.takeIf { it.isNotBlank() } ?: profile.age?.let { "$it yrs" } ?: "",
            bloodGroup = profile.bloodGroup.orEmpty()
        )
    }

    fun save(updated: EmergencyMedicalIdData) {
        val stamped = updated.copy(
            profileId = profile.id,
            relationship = profile.relationship,
            lastSavedAtMs = System.currentTimeMillis()
        )
        prefs.edit().putString(KEY_DATA_JSON, EmergencyIdSerializer.toJsonString(stamped)).apply()
        _state.value = stamped
    }

    /**
     * Merges live profile/medication state into the offline cache whenever available,
     * preserving user-entered chronic conditions, DOB, and secondary contacts.
     */
    fun syncFromLiveState(
        sharedState: SharedHealthState,
        scheduledMedications: List<ScheduledMedication>
    ) {
        val current = _state.value
        val up = sharedState.userProfile
        val liveName = up?.fullName?.takeIf { it.isNotBlank() && !it.equals("Med Z Member", ignoreCase = true) }
            ?: if (!profile.isDefault) profile.name else ""
        val liveAgeOrDob = profile.dob?.takeIf { it.isNotBlank() }
            ?: up?.age?.let { "$it yrs" }
            ?: profile.age?.let { "$it yrs" }
            ?: ""
        val liveBlood = up?.bloodGroup?.takeIf { it.isNotBlank() }
            ?: profile.bloodGroup
            ?: ""
        val liveAllergies = up?.allergies?.takeIf { it.isNotBlank() } ?: ""
        val liveContacts = EmergencyIdSerializer.parseContactsString(up?.emergencyContact)

        val liveMedsSummary = buildList {
            scheduledMedications.forEach { add(it.displayTitle) }
            sharedState.activePrescriptions.forEach { rx ->
                rx.medicationsSummary?.takeIf { it.isNotBlank() }?.let { add(it) }
            }
        }.distinct().joinToString(", ")

        val merged = current.copy(
            profileId = profile.id,
            relationship = profile.relationship,
            fullName = liveName.ifBlank { current.fullName },
            ageOrDob = liveAgeOrDob.ifBlank { current.ageOrDob },
            bloodGroup = liveBlood.ifBlank { current.bloodGroup },
            allergies = liveAllergies.ifBlank { current.allergies },
            activeMedications = liveMedsSummary.ifBlank { current.activeMedications },
            emergencyContacts = if (liveContacts.isNotEmpty() && current.emergencyContacts.isEmpty()) {
                liveContacts
            } else if (liveContacts.isNotEmpty() && current.emergencyContacts.firstOrNull()?.phone != liveContacts.firstOrNull()?.phone) {
                (liveContacts + current.emergencyContacts.drop(1)).distinctBy { it.cleanPhone.ifBlank { it.name } }
            } else {
                current.emergencyContacts
            },
            lastSavedAtMs = if (current.lastSavedAtMs > 0L) current.lastSavedAtMs else System.currentTimeMillis()
        )

        if (merged != current || prefs.getString(KEY_DATA_JSON, null) == null) {
            prefs.edit().putString(KEY_DATA_JSON, EmergencyIdSerializer.toJsonString(merged)).apply()
            _state.value = merged
        }
    }

    companion object {
        private const val KEY_DATA_JSON = "emergency_id_json"

        fun prefsName(authUserId: String, profileId: String): String {
            return "medz_emergency_id_${authUserId}_$profileId"
        }
    }
}
