package com.example.data.repository

import android.content.Context
import com.example.data.model.Appointment
import com.example.data.model.ChatMessage
import com.example.data.model.HealthMetric
import com.example.data.model.HealthRecord
import com.example.data.model.MetricSource
import com.example.data.model.Prescription
import com.example.data.model.UserProfile
import com.example.util.FamilyProfile
import com.example.util.FamilyProfileManager
import com.example.util.PrescriptionExtrasCodec
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Isolated offline-first local repository for secondary family profiles.
 * Every new family member starts 100% empty (zero fabricated metrics, prescriptions,
 * appointments, records, or chat messages).
 */
class LocalFamilyDataRepository(
    context: Context,
    private val authUserId: String,
    private val initialMember: FamilyProfile
) : HealthDataRepository {

    private val prefs = context.applicationContext.getSharedPreferences(
        FamilyProfileManager.prefsKeyForProfileVault(authUserId, initialMember.id),
        Context.MODE_PRIVATE
    )

    private val profileFlow = MutableStateFlow<UserProfile?>(readProfile())
    private val metricsFlow = MutableStateFlow(readMetrics())
    private val prescriptionsFlow = MutableStateFlow(readPrescriptions())
    private val appointmentsFlow = MutableStateFlow(readAppointments())
    private val recordsFlow = MutableStateFlow(readRecords())
    private val chatFlow = MutableStateFlow(readChatMessages())

    override fun observeUserProfile(userId: String): Flow<UserProfile?> = profileFlow.asStateFlow()

    override suspend fun saveUserProfile(profile: UserProfile) {
        val current = profileFlow.value
        val updated = profile.copy(
            id = initialMember.id,
            userId = authUserId,
            createdAt = current?.createdAt
        )
        writeProfile(updated)
        profileFlow.value = updated
    }

    override fun observeMetrics(userId: String): Flow<List<HealthMetric>> = metricsFlow.asStateFlow()

    override suspend fun logMetric(metric: HealthMetric) {
        val item = metric.copy(
            id = metric.id.ifBlank { "loc_m_${UUID.randomUUID().toString().take(12)}" },
            userId = authUserId,
            source = metric.source ?: MetricSource.MANUAL,
            recordedAtMs = metric.recordedAtMs ?: System.currentTimeMillis()
        )
        val updated = (listOf(item) + metricsFlow.value).sortedByDescending { it.effectiveRecordedAtMs }
        writeMetrics(updated)
        metricsFlow.value = updated
    }

    override suspend fun upsertMetricByExternalId(metric: HealthMetric): Boolean {
        val extId = metric.externalId?.takeIf { it.isNotBlank() } ?: run {
            logMetric(metric)
            return true
        }
        val existingIdx = metricsFlow.value.indexOfFirst { it.externalId == extId }
        val item = metric.copy(
            id = if (existingIdx >= 0) metricsFlow.value[existingIdx].id else "loc_sw_${UUID.randomUUID().toString().take(10)}",
            userId = authUserId,
            source = metric.source ?: MetricSource.HEALTH_CONNECT,
            recordedAtMs = metric.recordedAtMs ?: System.currentTimeMillis(),
            externalId = extId
        )
        val updated = if (existingIdx >= 0) {
            metricsFlow.value.toMutableList().apply { set(existingIdx, item) }
                .sortedByDescending { it.effectiveRecordedAtMs }
        } else {
            (listOf(item) + metricsFlow.value).sortedByDescending { it.effectiveRecordedAtMs }
        }
        writeMetrics(updated)
        metricsFlow.value = updated
        return existingIdx < 0
    }

    override fun observePrescriptions(userId: String): Flow<List<Prescription>> = prescriptionsFlow.asStateFlow()

    override suspend fun addPrescription(prescription: Prescription): String {
        val newId = "loc_rx_${UUID.randomUUID().toString().take(12)}"
        val item = prescription.copy(id = newId, userId = authUserId)
        val updated = listOf(item) + prescriptionsFlow.value
        writePrescriptions(updated)
        prescriptionsFlow.value = updated
        return newId
    }

    override suspend fun updatePrescriptionStatus(prescriptionId: String, status: String) {
        val updated = prescriptionsFlow.value.map {
            if (it.id == prescriptionId) it.copy(status = status) else it
        }
        writePrescriptions(updated)
        prescriptionsFlow.value = updated
    }

    override fun observeAppointments(userId: String): Flow<List<Appointment>> = appointmentsFlow.asStateFlow()

    override suspend fun bookAppointment(appointment: Appointment) {
        val item = appointment.copy(
            id = appointment.id.ifBlank { "loc_ap_${UUID.randomUUID().toString().take(12)}" },
            userId = authUserId
        )
        val updated = listOf(item) + appointmentsFlow.value
        writeAppointments(updated)
        appointmentsFlow.value = updated
    }

    override suspend fun cancelAppointment(appointmentId: String) {
        val updated = appointmentsFlow.value.map {
            if (it.id == appointmentId) it.copy(status = "cancelled") else it
        }
        writeAppointments(updated)
        appointmentsFlow.value = updated
    }

    override fun observeRecords(userId: String): Flow<List<HealthRecord>> = recordsFlow.asStateFlow()

    override suspend fun addRecord(record: HealthRecord) {
        val item = record.copy(
            id = record.id.ifBlank { "loc_rec_${UUID.randomUUID().toString().take(12)}" },
            userId = authUserId
        )
        val updated = listOf(item) + recordsFlow.value
        writeRecords(updated)
        recordsFlow.value = updated
    }

    override fun observeChatMessages(userId: String): Flow<List<ChatMessage>> = chatFlow.asStateFlow()

    override suspend fun saveChatMessage(message: ChatMessage) {
        val item = message.copy(
            id = message.id.ifBlank { "loc_msg_${UUID.randomUUID().toString().take(12)}" },
            userId = authUserId
        )
        val updated = chatFlow.value + item
        writeChatMessages(updated)
        chatFlow.value = updated
    }

    override suspend fun deleteRecord(recordId: String) {
        val updated = recordsFlow.value.filterNot { it.id == recordId }
        writeRecords(updated)
        recordsFlow.value = updated
    }

    override suspend fun deletePrescription(prescriptionId: String) {
        val updated = prescriptionsFlow.value.filterNot { it.id == prescriptionId }
        writePrescriptions(updated)
        prescriptionsFlow.value = updated
    }

    override suspend fun deleteMetric(metricId: String) {
        val updated = metricsFlow.value.filterNot { it.id == metricId }
        writeMetrics(updated)
        metricsFlow.value = updated
    }

    override suspend fun updateAppointment(appointment: Appointment) {
        val scoped = appointment.copy(userId = authUserId)
        val updated = appointmentsFlow.value.map {
            if (it.id == scoped.id) scoped else it
        }
        writeAppointments(updated)
        appointmentsFlow.value = updated
    }

    override suspend fun clearChatHistory() {
        writeChatMessages(emptyList())
        chatFlow.value = emptyList()
    }

    override suspend fun deleteAllUserData() {
        prefs.edit().clear().apply()
        profileFlow.value = null
        metricsFlow.value = emptyList()
        prescriptionsFlow.value = emptyList()
        appointmentsFlow.value = emptyList()
        recordsFlow.value = emptyList()
        chatFlow.value = emptyList()
    }


    // -------------------------------------------------------------
    // Local JSON Serialization
    // -------------------------------------------------------------
    private fun readProfile(): UserProfile {
        val raw = runCatching { prefs.getString(KEY_PROFILE, null) }.getOrNull()
        if (raw.isNullOrBlank()) {
            return UserProfile(
                id = initialMember.id,
                userId = authUserId,
                fullName = initialMember.name,
                age = initialMember.age,
                bloodGroup = initialMember.bloodGroup
            )
        }
        return try {
            val o = JSONObject(raw)
            UserProfile(
                id = initialMember.id,
                userId = authUserId,
                fullName = o.optString("fullName", initialMember.name).ifBlank { initialMember.name },
                phoneNumber = o.optString("phoneNumber", "").takeIf { it.isNotBlank() },
                age = if (o.has("age") && !o.isNull("age")) o.optInt("age") else initialMember.age,
                gender = o.optString("gender", "").takeIf { it.isNotBlank() },
                bloodGroup = o.optString("bloodGroup", "").takeIf { it.isNotBlank() } ?: initialMember.bloodGroup,
                allergies = o.optString("allergies", "").takeIf { it.isNotBlank() },
                emergencyContact = o.optString("emergencyContact", "").takeIf { it.isNotBlank() }
            )
        } catch (_: Exception) {
            UserProfile(
                id = initialMember.id,
                userId = authUserId,
                fullName = initialMember.name,
                age = initialMember.age,
                bloodGroup = initialMember.bloodGroup
            )
        }
    }

    private fun writeProfile(p: UserProfile) {
        val o = JSONObject().apply {
            put("fullName", p.fullName)
            put("phoneNumber", p.phoneNumber ?: "")
            if (p.age != null) put("age", p.age)
            put("gender", p.gender ?: "")
            put("bloodGroup", p.bloodGroup ?: "")
            put("allergies", p.allergies ?: "")
            put("emergencyContact", p.emergencyContact ?: "")
        }
        prefs.edit().putString(KEY_PROFILE, o.toString()).apply()
    }

    private fun readMetrics(): List<HealthMetric> {
        val raw = runCatching { prefs.getString(KEY_METRICS, null) }.getOrNull() ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        HealthMetric(
                            id = o.optString("id"),
                            userId = authUserId,
                            date = o.optString("date"),
                            heartRate = o.optIntOrNull("heartRate"),
                            rrIntervalsMs = o.optJSONArray("rrIntervalsMs")?.takeIf { it.length() <= 255 }?.let { arr ->
                                List(arr.length()) { arr.optInt(it) }
                            }.orEmpty(),
                            bloodPressureSys = o.optIntOrNull("bloodPressureSys"),
                            bloodPressureDia = o.optIntOrNull("bloodPressureDia"),
                            bloodSugar = o.optIntOrNull("bloodSugar"),
                            sleepHours = o.optDoubleOrNull("sleepHours"),
                            steps = o.optIntOrNull("steps"),
                            waterMl = o.optIntOrNull("waterMl"),
                            weightKg = o.optDoubleOrNull("weightKg"),
                            source = o.optString("source", "").takeIf { it.isNotBlank() },
                            sourceDevice = o.optString("sourceDevice", "").takeIf { it.isNotBlank() },
                            recordedAtMs = o.optLongOrNull("recordedAtMs"),
                            externalId = o.optString("externalId", "").takeIf { it.isNotBlank() }
                        )
                    )
                }
            }.sortedByDescending { it.effectiveRecordedAtMs }
        }.getOrDefault(emptyList())
    }

    private fun writeMetrics(items: List<HealthMetric>) {
        val arr = JSONArray()
        items.forEach { m ->
            arr.put(
                JSONObject().apply {
                    put("id", m.id)
                    put("date", m.date)
                    m.heartRate?.let { put("heartRate", it) }
                    put("rrIntervalsMs", JSONArray(m.measuredIntervals))
                    m.bloodPressureSys?.let { put("bloodPressureSys", it) }
                    m.bloodPressureDia?.let { put("bloodPressureDia", it) }
                    m.bloodSugar?.let { put("bloodSugar", it) }
                    m.sleepHours?.let { put("sleepHours", it) }
                    m.steps?.let { put("steps", it) }
                    m.waterMl?.let { put("waterMl", it) }
                    m.weightKg?.let { put("weightKg", it) }
                    m.source?.let { put("source", it) }
                    m.sourceDevice?.let { put("sourceDevice", it) }
                    m.recordedAtMs?.let { put("recordedAtMs", it) }
                    m.externalId?.let { put("externalId", it) }
                }
            )
        }
        prefs.edit().putString(KEY_METRICS, arr.toString()).apply()
    }

    private fun readPrescriptions(): List<Prescription> {
        val raw = runCatching { prefs.getString(KEY_PRESCRIPTIONS, null) }.getOrNull() ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        Prescription(
                            id = o.optString("id"),
                            userId = authUserId,
                            doctorName = o.optString("doctorName"),
                            date = o.optString("date"),
                            diagnosis = o.optString("diagnosis", "").takeIf { it.isNotBlank() },
                            notes = o.optString("notes", "").takeIf { it.isNotBlank() },
                            medicationsSummary = o.optString("medicationsSummary", "").takeIf { it.isNotBlank() },
                            medications = PrescriptionExtrasCodec.parseMedicationsArray(o.optJSONArray("medications")),
                            recommendedLabTests = PrescriptionExtrasCodec.parseLabTestsArray(o.optJSONArray("recommendedLabTests")),
                            status = o.optString("status", "active")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun writePrescriptions(items: List<Prescription>) {
        val arr = JSONArray()
        items.forEach { rx ->
            arr.put(
                JSONObject().apply {
                    put("id", rx.id)
                    put("doctorName", rx.doctorName)
                    put("date", rx.date)
                    put("diagnosis", rx.diagnosis ?: "")
                    put("notes", rx.notes ?: "")
                    put("medicationsSummary", rx.medicationsSummary ?: "")
                    put("medications", PrescriptionExtrasCodec.medicationsToJsonArray(rx.medications))
                    put("recommendedLabTests", PrescriptionExtrasCodec.labTestsToJsonArray(rx.recommendedLabTests))
                    put("status", rx.status)
                }
            )
        }
        prefs.edit().putString(KEY_PRESCRIPTIONS, arr.toString()).apply()
    }

    private fun readAppointments(): List<Appointment> {
        val raw = runCatching { prefs.getString(KEY_APPOINTMENTS, null) }.getOrNull() ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        Appointment(
                            id = o.optString("id"),
                            userId = authUserId,
                            doctorName = o.optString("doctorName"),
                            specialty = o.optString("specialty", "").takeIf { it.isNotBlank() },
                            clinicName = o.optString("clinicName", "").takeIf { it.isNotBlank() },
                            date = o.optString("date"),
                            time = o.optString("time"),
                            status = o.optString("status", "upcoming"),
                            notes = o.optString("notes", "").takeIf { it.isNotBlank() },
                            type = o.optString("type", "in-person")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun writeAppointments(items: List<Appointment>) {
        val arr = JSONArray()
        items.forEach { a ->
            arr.put(
                JSONObject().apply {
                    put("id", a.id)
                    put("doctorName", a.doctorName)
                    put("specialty", a.specialty ?: "")
                    put("clinicName", a.clinicName ?: "")
                    put("date", a.date)
                    put("time", a.time)
                    put("status", a.status)
                    put("notes", a.notes ?: "")
                    put("type", a.type)
                }
            )
        }
        prefs.edit().putString(KEY_APPOINTMENTS, arr.toString()).apply()
    }

    private fun readRecords(): List<HealthRecord> {
        val raw = runCatching { prefs.getString(KEY_RECORDS, null) }.getOrNull() ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        HealthRecord(
                            id = o.optString("id"),
                            userId = authUserId,
                            title = o.optString("title"),
                            category = o.optString("category", "Lab"),
                            date = o.optString("date"),
                            doctorOrLab = o.optString("doctorOrLab", "").takeIf { it.isNotBlank() },
                            fileUrl = o.optString("fileUrl", "").takeIf { it.isNotBlank() },
                            notes = o.optString("notes", "").takeIf { it.isNotBlank() },
                            keyFindings = o.optString("keyFindings", "").takeIf { it.isNotBlank() }
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun writeRecords(items: List<HealthRecord>) {
        val arr = JSONArray()
        items.forEach { r ->
            arr.put(
                JSONObject().apply {
                    put("id", r.id)
                    put("title", r.title)
                    put("category", r.category)
                    put("date", r.date)
                    put("doctorOrLab", r.doctorOrLab ?: "")
                    put("fileUrl", r.fileUrl ?: "")
                    put("notes", r.notes ?: "")
                    put("keyFindings", r.keyFindings ?: "")
                }
            )
        }
        prefs.edit().putString(KEY_RECORDS, arr.toString()).apply()
    }

    private fun readChatMessages(): List<ChatMessage> {
        val raw = runCatching { prefs.getString(KEY_CHAT, null) }.getOrNull() ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val labelsArr = o.optJSONArray("contextLabels") ?: JSONArray()
                    val labels = (0 until labelsArr.length()).mapNotNull { idx ->
                        labelsArr.optString(idx).takeIf { it.isNotBlank() }
                    }
                    add(
                        ChatMessage(
                            id = o.optString("id"),
                            userId = authUserId,
                            role = o.optString("role"),
                            content = o.optString("content"),
                            contextSummary = o.optString("contextSummary", "").takeIf { it.isNotBlank() },
                            contextLabels = labels
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun writeChatMessages(items: List<ChatMessage>) {
        val arr = JSONArray()
        items.forEach { c ->
            arr.put(
                JSONObject().apply {
                    put("id", c.id)
                    put("role", c.role)
                    put("content", c.content)
                    put("contextSummary", c.contextSummary ?: "")
                    put("contextLabels", JSONArray(c.contextLabels))
                }
            )
        }
        prefs.edit().putString(KEY_CHAT, arr.toString()).apply()
    }

    private fun JSONObject.optIntOrNull(key: String): Int? =
        if (has(key) && !isNull(key)) optInt(key) else null

    private fun JSONObject.optLongOrNull(key: String): Long? =
        if (has(key) && !isNull(key)) optLong(key) else null

    private fun JSONObject.optDoubleOrNull(key: String): Double? =
        if (has(key) && !isNull(key)) optDouble(key) else null

    companion object {
        private const val KEY_PROFILE = "profile_json"
        private const val KEY_METRICS = "metrics_json"
        private const val KEY_PRESCRIPTIONS = "prescriptions_json"
        private const val KEY_APPOINTMENTS = "appointments_json"
        private const val KEY_RECORDS = "records_json"
        private const val KEY_CHAT = "chat_json"
    }
}
