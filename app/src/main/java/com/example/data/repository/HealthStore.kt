package com.example.data.repository

import com.example.data.model.Appointment
import com.example.data.model.HealthMetric
import com.example.data.model.HealthRecord
import com.example.data.model.Prescription
import com.example.data.model.UserProfile
import com.example.util.ClinicalEvaluator
import com.example.util.ScheduledMedication
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

/**
 * Single Source of Truth for all real user health data across Home, Health, Records,
 * Assistant, and Profile. Ensures identical values, ranges, and timestamps everywhere.
 */
data class SharedHealthState(
    val userProfile: UserProfile? = null,
    val authDisplayName: String? = null,
    val authEmail: String? = null,
    val authPhotoUrl: String? = null,
    val metrics: List<HealthMetric> = emptyList(),
    val prescriptions: List<Prescription> = emptyList(),
    val appointments: List<Appointment> = emptyList(),
    val records: List<HealthRecord> = emptyList(),
    val isLoading: Boolean = true,
    val errorMessage: String? = null
) {
    val firstName: String
        get() {
            val raw = userProfile?.fullName?.takeIf { it.isNotBlank() }
                ?: authDisplayName?.takeIf { it.isNotBlank() }
                ?: "there"
            return raw.trim().split(Regex("\\s+")).firstOrNull().orEmpty().ifBlank { "there" }
        }

    val fullDisplayName: String
        get() = userProfile?.fullName?.takeIf { it.isNotBlank() }
            ?: authDisplayName?.takeIf { it.isNotBlank() }
            ?: ""

    // Per-metric newest readings resolved strictly by actual measurement timestamp across all sources
    val latestHeartRateMetric: HealthMetric? get() = metrics.filter { it.heartRate != null }.maxByOrNull { it.effectiveRecordedAtMs }
    val latestBpMetric: HealthMetric? get() = metrics.filter { it.bloodPressureSys != null && it.bloodPressureDia != null }.maxByOrNull { it.effectiveRecordedAtMs }
    val latestGlucoseMetric: HealthMetric? get() = metrics.filter { it.bloodSugar != null }.maxByOrNull { it.effectiveRecordedAtMs }
    val latestSleepMetric: HealthMetric? get() = metrics.filter { it.sleepHours != null }.maxByOrNull { it.effectiveRecordedAtMs }
    val latestStepsMetric: HealthMetric? get() = metrics.filter { it.steps != null }.maxByOrNull { it.effectiveRecordedAtMs }
    val latestWeightMetric: HealthMetric? get() = metrics.filter { it.weightKg != null }.maxByOrNull { it.effectiveRecordedAtMs }
    val latestWaterMetric: HealthMetric? get() = metrics.filter { it.waterMl != null }.maxByOrNull { it.effectiveRecordedAtMs }

    val upcomingAppointments: List<Appointment>
        get() = appointments.filter { it.status == "upcoming" }

    val activePrescriptions: List<Prescription>
        get() = prescriptions.filter { it.status == "active" }

    fun activeSchedule(items: List<ScheduledMedication>, day: String = com.example.util.doseDay()): List<ScheduledMedication> {
        val activeIds = activePrescriptions.map { it.id }.toSet()
        return items.filter { it.activeOn(day) && it.slots.isNotEmpty() && (it.prescriptionId == null || it.prescriptionId in activeIds) }
    }

    fun metricsInRange(days: Int): List<HealthMetric> = ClinicalEvaluator.filterMetricsByDays(metrics, days)

    fun toExportJson(): String {
        val root = JSONObject()
        root.put("format", "MedZ-HealthExport-v1")
        root.put("exportedAtUtc", java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", java.util.Locale.US).apply {
            timeZone = java.util.TimeZone.getTimeZone("UTC")
        }.format(java.util.Date()))

        val profileObj = JSONObject().apply {
            put("fullName", fullDisplayName)
            put("email", userProfile?.email ?: authEmail ?: "")
            put("age", userProfile?.age)
            put("gender", userProfile?.gender ?: "")
            put("bloodGroup", userProfile?.bloodGroup ?: "")
            put("allergies", userProfile?.allergies ?: "")
            put("emergencyContact", userProfile?.emergencyContact ?: "")
        }
        root.put("profile", profileObj)

        val metricsArr = JSONArray()
        metrics.forEach { m ->
            metricsArr.put(
                JSONObject().apply {
                    put("date", m.date)
                    put("heartRateBpm", m.heartRate)
                    put("rrIntervalsMs", org.json.JSONArray(m.measuredIntervals))
                    put("bloodPressureSysMmHg", m.bloodPressureSys)
                    put("bloodPressureDiaMmHg", m.bloodPressureDia)
                    put("bloodGlucoseMgDl", m.bloodSugar)
                    put("sleepHours", m.sleepHours)
                    put("steps", m.steps)
                    put("waterMl", m.waterMl)
                    put("weightKg", m.weightKg)
                    put("source", m.source ?: "manual")
                    put("sourceDevice", m.sourceDevice ?: "")
                    put("recordedAtMs", m.effectiveRecordedAtMs)
                }
            )
        }
        root.put("vitals", metricsArr)

        val rxArr = JSONArray()
        prescriptions.forEach { rx ->
            rxArr.put(
                JSONObject().apply {
                    put("doctorName", rx.doctorName)
                    put("date", rx.date)
                    put("diagnosis", rx.diagnosis ?: "")
                    put("medications", rx.medicationsSummary ?: "")
                    put("status", rx.status)
                }
            )
        }
        root.put("prescriptions", rxArr)

        val recArr = JSONArray()
        records.forEach { r ->
            recArr.put(
                JSONObject().apply {
                    put("title", r.title)
                    put("category", r.category)
                    put("date", r.date)
                    put("clinicOrLab", r.doctorOrLab ?: "")
                    put("keyFindings", r.keyFindings ?: "")
                    put("notes", r.notes ?: "")
                }
            )
        }
        root.put("records", recArr)

        val apptArr = JSONArray()
        appointments.forEach { a ->
            apptArr.put(
                JSONObject().apply {
                    put("doctorName", a.doctorName)
                    put("specialty", a.specialty ?: "")
                    put("clinicName", a.clinicName ?: "")
                    put("date", a.date)
                    put("time", a.time)
                    put("status", a.status)
                }
            )
        }
        root.put("appointments", apptArr)

        return root.toString(2)
    }
}

class HealthStore(
    private val userId: String,
    private val firestoreRepository: HealthDataRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var listenJob: Job? = null

    private val _state = MutableStateFlow(SharedHealthState())
    val state: StateFlow<SharedHealthState> = _state.asStateFlow()

    init {
        start()
    }

    fun refresh() {
        start()
    }

    private fun start() {
        listenJob?.cancel()
        listenJob = scope.launch {
            val owner = if (firestoreRepository is LocalFamilyDataRepository) null
                else Firebase.auth.currentUser?.takeIf { it.uid == userId }
            _state.value = _state.value.copy(
                isLoading = true,
                errorMessage = null,
                authDisplayName = owner?.displayName,
                authEmail = owner?.email,
                authPhotoUrl = owner?.photoUrl?.toString()
            )


            launch {
                firestoreRepository.observeUserProfile(userId)
                    .catch { handleError(it) }
                    .collect { profile ->
                        _state.value = _state.value.copy(userProfile = profile)
                    }
            }

            launch {
                firestoreRepository.observeMetrics(userId)
                    .catch { handleError(it) }
                    .collect { metrics ->
                        _state.value = _state.value.copy(metrics = metrics, isLoading = false)
                    }
            }

            launch {
                firestoreRepository.observePrescriptions(userId)
                    .catch { handleError(it) }
                    .collect { rx ->
                        _state.value = _state.value.copy(prescriptions = rx, isLoading = false)
                    }
            }

            launch {
                firestoreRepository.observeAppointments(userId)
                    .catch { handleError(it) }
                    .collect { appts ->
                        _state.value = _state.value.copy(appointments = appts, isLoading = false)
                    }
            }

            launch {
                firestoreRepository.observeRecords(userId)
                    .catch { handleError(it) }
                    .collect { records ->
                        _state.value = _state.value.copy(records = records, isLoading = false)
                    }
            }
        }
    }

    private fun handleError(error: Throwable) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        _state.value = _state.value.copy(
            isLoading = false,
            errorMessage = firestoreError?.message ?: error.localizedMessage ?: "Unable to sync data. Check your connection."
        )
    }

    fun close() {
        scope.cancel()
    }
}
