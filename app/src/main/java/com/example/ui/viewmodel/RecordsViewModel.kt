package com.example.ui.viewmodel

import com.example.data.repository.aiErrorMessage

import android.graphics.Bitmap
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.Appointment
import com.example.data.model.HealthRecord
import com.example.data.model.Prescription
import com.example.data.repository.AiRepository
import com.example.data.repository.HealthDataRepository
import com.example.data.repository.HealthStore
import com.example.data.repository.LabReportAnalysisResult
import com.example.data.repository.SharedHealthState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

@Immutable
data class AppointmentPrefill(
    val doctorName: String,
    val specialty: String,
    val clinicName: String,
    val notes: String = ""
)

@Immutable
data class RecordsUiControls(
    val selectedCategory: String = "All",
    val searchQuery: String = "",
    val debouncedQuery: String = "",
    val isSaving: Boolean = false,
    val isExtractingLab: Boolean = false,
    val lastDeletedRecord: HealthRecord? = null,
    val actionError: String? = null
)

object VaultFilterHelper {
    val Categories = listOf("All", "Lab Reports", "Prescriptions", "Imaging", "Vaccines", "General")

    fun matchesCategory(record: HealthRecord, selectedCategory: String): Boolean {
        return when (selectedCategory) {
            "All" -> true
            "Lab Reports", "Lab" -> record.category.equals("Lab", ignoreCase = true) ||
                record.category.equals("Lab Reports", ignoreCase = true)
            "Vaccines", "Vaccine" -> record.category.equals("Vaccine", ignoreCase = true) ||
                record.category.equals("Vaccines", ignoreCase = true)
            "Prescriptions", "Prescription" -> record.category.equals("Prescription", ignoreCase = true) ||
                record.category.equals("Prescriptions", ignoreCase = true)
            else -> record.category.equals(selectedCategory, ignoreCase = true)
        }
    }

    fun filterRecords(
        records: List<HealthRecord>,
        selectedCategory: String,
        query: String
    ): List<HealthRecord> {
        val byCat = records.filter { matchesCategory(it, selectedCategory) }
        val q = query.trim()
        if (q.isBlank()) return byCat
        return byCat.filter { r ->
            r.title.contains(q, ignoreCase = true) ||
                (r.doctorOrLab?.contains(q, ignoreCase = true) == true) ||
                (r.keyFindings?.contains(q, ignoreCase = true) == true) ||
                (r.notes?.contains(q, ignoreCase = true) == true)
        }
    }

    fun filterPrescriptions(
        prescriptions: List<Prescription>,
        query: String
    ): List<Prescription> {
        val q = query.trim()
        if (q.isBlank()) return prescriptions
        return prescriptions.filter { rx ->
            rx.doctorName.contains(q, ignoreCase = true) ||
                (rx.diagnosis?.contains(q, ignoreCase = true) == true) ||
                (rx.medicationsSummary?.contains(q, ignoreCase = true) == true) ||
                rx.date.contains(q, ignoreCase = true)
        }
    }
}

@OptIn(FlowPreview::class)
class RecordsViewModel(
    private val userId: String,
    private val firestoreRepository: HealthDataRepository,
    private val healthStore: HealthStore,
    private val aiRepository: AiRepository = AiRepository()
) : ViewModel() {

    val sharedState: StateFlow<SharedHealthState> = healthStore.state

    private val _controls = MutableStateFlow(RecordsUiControls())
    val controls: StateFlow<RecordsUiControls> = _controls.asStateFlow()

    private val searchInputFlow = MutableStateFlow("")

    private val _pendingAppointmentPrefill = MutableStateFlow<AppointmentPrefill?>(null)
    val pendingAppointmentPrefill: StateFlow<AppointmentPrefill?> = _pendingAppointmentPrefill.asStateFlow()

    init {
        viewModelScope.launch {
            searchInputFlow
                .debounce(150L)
                .distinctUntilChanged()
                .collect { debounced ->
                    _controls.value = _controls.value.copy(debouncedQuery = debounced)
                }
        }
    }

    fun requestAppointmentPrefill(
        doctorOrLab: String,
        specialty: String,
        clinicOrAddress: String,
        notes: String = ""
    ) {
        _pendingAppointmentPrefill.value = AppointmentPrefill(
            doctorName = doctorOrLab.trim(),
            specialty = specialty.trim(),
            clinicName = clinicOrAddress.trim(),
            notes = notes.trim()
        )
    }

    fun clearAppointmentPrefill() {
        _pendingAppointmentPrefill.value = null
    }

    fun refresh() {
        healthStore.refresh()
    }

    fun setCategoryFilter(category: String) {
        _controls.value = _controls.value.copy(selectedCategory = category)
    }

    fun setSearchQuery(query: String) {
        _controls.value = _controls.value.copy(searchQuery = query)
        searchInputFlow.value = query
        if (query.isEmpty()) {
            _controls.value = _controls.value.copy(debouncedQuery = "")
        }
    }

    fun extractLabReportFromBitmap(
        bitmap: Bitmap,
        onResult: (LabReportAnalysisResult) -> Unit
    ) {
        viewModelScope.launch {
            _controls.value = _controls.value.copy(isExtractingLab = true, actionError = null)
            try {
                val parsed = aiRepository.extractLabReportFromImage(bitmap)
                _controls.value = _controls.value.copy(isExtractingLab = false)
                onResult(parsed)
            } catch (_: TimeoutCancellationException) {
                _controls.value = _controls.value.copy(
                    isExtractingLab = false,
                    actionError = "Lab report extraction timed out. Please try again with a clearer image."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _controls.value = _controls.value.copy(
                    isExtractingLab = false,
                    actionError = e.aiErrorMessage("Couldn't extract lab report values.")
                )
            }
        }
    }

    fun addHealthRecord(
        title: String,
        category: String,
        date: String,
        doctorOrLab: String?,
        notes: String?,
        keyFindings: String?,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _controls.value = _controls.value.copy(isSaving = true, actionError = null)
            val record = HealthRecord(
                userId = userId,
                title = title,
                category = category,
                date = date,
                doctorOrLab = doctorOrLab?.ifBlank { null },
                notes = notes?.ifBlank { null },
                keyFindings = keyFindings?.ifBlank { null }
            )

            try {
                firestoreRepository.addRecord(record)
                _controls.value = _controls.value.copy(isSaving = false)
                onSuccess()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _controls.value = _controls.value.copy(
                    isSaving = false,
                    actionError = e.localizedMessage ?: "Failed to save health record."
                )
            }
        }
    }

    fun deleteHealthRecord(record: HealthRecord) {
        if (record.id.isBlank()) return
        viewModelScope.launch {
            try {
                firestoreRepository.deleteRecord(record.id)
                _controls.value = _controls.value.copy(lastDeletedRecord = record)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _controls.value = _controls.value.copy(
                    actionError = e.localizedMessage ?: "Failed to delete health record."
                )
            }
        }
    }

    fun undoDeleteRecord() {
        val deleted = _controls.value.lastDeletedRecord ?: return
        _controls.value = _controls.value.copy(lastDeletedRecord = null)
        viewModelScope.launch {
            try {
                firestoreRepository.addRecord(deleted.copy(id = ""))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _controls.value = _controls.value.copy(
                    actionError = e.localizedMessage ?: "Failed to restore record."
                )
            }
        }
    }

    fun clearUndoBanner() {
        _controls.value = _controls.value.copy(lastDeletedRecord = null)
    }

    fun bookAppointment(
        doctorName: String,
        specialty: String,
        clinicName: String,
        date: String,
        time: String,
        type: String,
        notes: String,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _controls.value = _controls.value.copy(isSaving = true, actionError = null)
            val appt = Appointment(
                userId = userId,
                doctorName = doctorName,
                specialty = specialty.ifBlank { null },
                clinicName = clinicName.ifBlank { null },
                date = date,
                time = time,
                type = type,
                notes = notes.ifBlank { null },
                status = "upcoming"
            )

            try {
                firestoreRepository.bookAppointment(appt)
                _controls.value = _controls.value.copy(isSaving = false)
                onSuccess()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _controls.value = _controls.value.copy(
                    isSaving = false,
                    actionError = e.localizedMessage ?: "Failed to schedule appointment."
                )
            }
        }
    }

    fun rescheduleAppointment(
        existing: Appointment,
        doctorName: String,
        specialty: String,
        clinicName: String,
        date: String,
        time: String,
        type: String,
        notes: String,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _controls.value = _controls.value.copy(isSaving = true, actionError = null)
            val updated = existing.copy(
                doctorName = doctorName,
                specialty = specialty.ifBlank { null },
                clinicName = clinicName.ifBlank { null },
                date = date,
                time = time,
                type = type,
                notes = notes.ifBlank { null }
            )
            try {
                firestoreRepository.updateAppointment(updated)
                _controls.value = _controls.value.copy(isSaving = false)
                onSuccess()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _controls.value = _controls.value.copy(
                    isSaving = false,
                    actionError = e.localizedMessage ?: "Failed to reschedule appointment."
                )
            }
        }
    }

    fun cancelAppointment(appointmentId: String) {
        viewModelScope.launch {
            try {
                firestoreRepository.cancelAppointment(appointmentId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _controls.value = _controls.value.copy(actionError = e.localizedMessage)
            }
        }
    }

    fun clearError() {
        _controls.value = _controls.value.copy(actionError = null)
    }
}
