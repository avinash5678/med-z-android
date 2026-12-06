package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.Appointment
import com.example.data.model.HealthMetric
import com.example.data.model.HealthRecord
import com.example.data.model.Prescription
import com.example.data.model.UserProfile
import com.example.data.repository.FirestoreRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeDashboardData(
    val userProfile: UserProfile? = null,
    val latestMetric: HealthMetric? = null,
    val recentPrescriptions: List<Prescription> = emptyList(),
    val upcomingAppointments: List<Appointment> = emptyList(),
    val recentRecords: List<HealthRecord> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

class HomeViewModel(
    private val userId: String,
    private val firestoreRepository: FirestoreRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeDashboardData(isLoading = true))
    val uiState: StateFlow<HomeDashboardData> = _uiState.asStateFlow()

    init {
        loadDashboard()
    }

    private fun loadDashboard() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)

            // Seed initial sample data if this user has a fresh collection
            firestoreRepository.seedSampleDataIfEmpty(userId)

            // Listen to User Profile
            launch {
                firestoreRepository.observeUserProfile(userId)
                    .catch { error ->
                        logError("Profile listener error", error)
                    }
                    .collect { profile ->
                        _uiState.value = _uiState.value.copy(userProfile = profile)
                    }
            }

            // Listen to Health Metrics
            launch {
                firestoreRepository.observeMetrics(userId)
                    .catch { error ->
                        logError("Metrics listener error", error)
                    }
                    .collect { metrics ->
                        _uiState.value = _uiState.value.copy(
                            latestMetric = metrics.firstOrNull(),
                            isLoading = false
                        )
                    }
            }

            // Listen to Prescriptions
            launch {
                firestoreRepository.observePrescriptions(userId)
                    .catch { error ->
                        logError("Prescriptions listener error", error)
                    }
                    .collect { rxList ->
                        _uiState.value = _uiState.value.copy(
                            recentPrescriptions = rxList.take(3),
                            isLoading = false
                        )
                    }
            }

            // Listen to Appointments
            launch {
                firestoreRepository.observeAppointments(userId)
                    .catch { error ->
                        logError("Appointments listener error", error)
                    }
                    .collect { appts ->
                        _uiState.value = _uiState.value.copy(
                            upcomingAppointments = appts.filter { it.status == "upcoming" }.take(2),
                            isLoading = false
                        )
                    }
            }

            // Listen to Records
            launch {
                firestoreRepository.observeRecords(userId)
                    .catch { error ->
                        logError("Records listener error", error)
                    }
                    .collect { records ->
                        _uiState.value = _uiState.value.copy(
                            recentRecords = records.take(3),
                            isLoading = false
                        )
                    }
            }
        }
    }

    private fun logError(tag: String, error: Throwable) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        _uiState.value = _uiState.value.copy(
            errorMessage = firestoreError?.message ?: error.localizedMessage,
            isLoading = false
        )
    }

    fun refresh() {
        loadDashboard()
    }
}
