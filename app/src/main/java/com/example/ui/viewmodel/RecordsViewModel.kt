package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.Appointment
import com.example.data.model.HealthRecord
import com.example.data.repository.FirestoreRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

data class RecordsState(
    val records: List<HealthRecord> = emptyList(),
    val appointments: List<Appointment> = emptyList(),
    val selectedCategory: String = "All",
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val errorMessage: String? = null
)

class RecordsViewModel(
    private val userId: String,
    private val firestoreRepository: FirestoreRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(RecordsState(isLoading = true))
    val uiState: StateFlow<RecordsState> = _uiState.asStateFlow()

    init {
        observeData()
    }

    private fun observeData() {
        viewModelScope.launch {
            // Records listener
            launch {
                firestoreRepository.observeRecords(userId)
                    .catch { error ->
                        _uiState.value = _uiState.value.copy(errorMessage = error.localizedMessage)
                    }
                    .collect { list ->
                        _uiState.value = _uiState.value.copy(
                            records = list,
                            isLoading = false
                        )
                    }
            }

            // Appointments listener
            launch {
                firestoreRepository.observeAppointments(userId)
                    .catch { error ->
                        _uiState.value = _uiState.value.copy(errorMessage = error.localizedMessage)
                    }
                    .collect { appts ->
                        _uiState.value = _uiState.value.copy(
                            appointments = appts,
                            isLoading = false
                        )
                    }
            }
        }
    }

    fun setCategoryFilter(category: String) {
        _uiState.value = _uiState.value.copy(selectedCategory = category)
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
            _uiState.value = _uiState.value.copy(isSaving = true)
            val record = HealthRecord(
                userId = userId,
                title = title,
                category = category,
                date = date,
                doctorOrLab = doctorOrLab,
                notes = notes,
                keyFindings = keyFindings
            )

            try {
                firestoreRepository.addRecord(record)
                _uiState.value = _uiState.value.copy(isSaving = false)
                onSuccess()
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isSaving = false,
                    errorMessage = e.localizedMessage ?: "Failed to upload health record."
                )
            }
        }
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
            _uiState.value = _uiState.value.copy(isSaving = true)
            val appt = Appointment(
                userId = userId,
                doctorName = doctorName,
                specialty = specialty,
                clinicName = clinicName,
                date = date,
                time = time,
                type = type,
                notes = notes,
                status = "upcoming"
            )

            try {
                firestoreRepository.bookAppointment(appt)
                _uiState.value = _uiState.value.copy(isSaving = false)
                onSuccess()
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isSaving = false,
                    errorMessage = e.localizedMessage ?: "Failed to book appointment."
                )
            }
        }
    }

    fun cancelAppointment(appointmentId: String) {
        viewModelScope.launch {
            try {
                firestoreRepository.cancelAppointment(appointmentId)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(errorMessage = e.localizedMessage)
            }
        }
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(errorMessage = null)
    }
}
