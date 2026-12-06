package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.Appointment
import com.example.data.model.HealthMetric
import com.example.data.model.HealthRecord
import com.example.data.repository.FirestoreRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

data class RecordsState(
    val records: List<HealthRecord> = emptyList(),
    val appointments: List<Appointment> = emptyList(),
    val recentMetrics: List<HealthMetric> = emptyList(),
    val selectedCategory: String = "All",
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val errorMessage: String? = null
)

class RecordsViewModel(
    private val userId: String,
    private val firestoreRepository: FirestoreRepository
) : ViewModel() {

    private var observeJob: Job? = null

    private val _uiState = MutableStateFlow(RecordsState(isLoading = true))
    val uiState: StateFlow<RecordsState> = _uiState.asStateFlow()

    init {
        observeData()
    }

    private fun observeData() {
        observeJob?.cancel()
        observeJob = viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)

            launch {
                firestoreRepository.observeRecords(userId)
                    .catch { error ->
                        _uiState.value = _uiState.value.copy(
                            isLoading = false,
                            errorMessage = error.localizedMessage ?: "Failed to load health records."
                        )
                    }
                    .collect { list ->
                        _uiState.value = _uiState.value.copy(
                            records = list,
                            isLoading = false
                        )
                    }
            }

            launch {
                firestoreRepository.observeAppointments(userId)
                    .catch { error ->
                        _uiState.value = _uiState.value.copy(
                            isLoading = false,
                            errorMessage = error.localizedMessage
                        )
                    }
                    .collect { appts ->
                        _uiState.value = _uiState.value.copy(
                            appointments = appts,
                            isLoading = false
                        )
                    }
            }

            launch {
                firestoreRepository.observeMetrics(userId)
                    .catch { /* Non-fatal for diagnostics summary */ }
                    .collect { metrics ->
                        _uiState.value = _uiState.value.copy(recentMetrics = metrics.take(6))
                    }
            }
        }
    }

    fun refresh() {
        observeData()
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
            _uiState.value = _uiState.value.copy(isSaving = true, errorMessage = null)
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
                _uiState.value = _uiState.value.copy(isSaving = false)
                onSuccess()
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isSaving = false,
                    errorMessage = e.localizedMessage ?: "Failed to save health record."
                )
            }
        }
    }

    fun deleteHealthRecord(recordId: String) {
        if (recordId.isBlank()) return
        viewModelScope.launch {
            try {
                firestoreRepository.deleteRecord(recordId)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    errorMessage = e.localizedMessage ?: "Failed to delete health record."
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
            _uiState.value = _uiState.value.copy(isSaving = true, errorMessage = null)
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
