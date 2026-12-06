package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.Appointment
import com.example.data.model.HealthRecord
import com.example.data.repository.FirestoreRepository
import com.example.data.repository.HealthStore
import com.example.data.repository.SharedHealthState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class RecordsUiControls(
    val selectedCategory: String = "All",
    val searchQuery: String = "",
    val isSaving: Boolean = false,
    val lastDeletedRecord: HealthRecord? = null,
    val actionError: String? = null
)

class RecordsViewModel(
    private val userId: String,
    private val firestoreRepository: FirestoreRepository,
    private val healthStore: HealthStore
) : ViewModel() {

    val sharedState: StateFlow<SharedHealthState> = healthStore.state

    private val _controls = MutableStateFlow(RecordsUiControls())
    val controls: StateFlow<RecordsUiControls> = _controls.asStateFlow()

    fun refresh() {
        healthStore.refresh()
    }

    fun setCategoryFilter(category: String) {
        _controls.value = _controls.value.copy(selectedCategory = category)
    }

    fun setSearchQuery(query: String) {
        _controls.value = _controls.value.copy(searchQuery = query)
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
            } catch (e: Exception) {
                _controls.value = _controls.value.copy(actionError = e.localizedMessage)
            }
        }
    }

    fun clearError() {
        _controls.value = _controls.value.copy(actionError = null)
    }
}
