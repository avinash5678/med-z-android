package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.Appointment
import com.example.data.model.HealthMetric
import com.example.data.model.HealthRecord
import com.example.data.model.Prescription
import com.example.data.model.UserProfile
import com.example.data.repository.FirestoreRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

data class HomeDashboardData(
    val userProfile: UserProfile? = null,
    val authDisplayName: String? = null,
    val authPhotoUrl: String? = null,
    val latestMetric: HealthMetric? = null,
    val allMetrics: List<HealthMetric> = emptyList(),
    val recentPrescriptions: List<Prescription> = emptyList(),
    val upcomingAppointments: List<Appointment> = emptyList(),
    val recentRecords: List<HealthRecord> = emptyList(),
    val isLoading: Boolean = false,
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
            ?: "Med Z Member"
}

class HomeViewModel(
    private val userId: String,
    private val firestoreRepository: FirestoreRepository
) : ViewModel() {

    private val currentUser = Firebase.auth.currentUser
    private var dashboardJob: Job? = null

    private val _uiState = MutableStateFlow(
        HomeDashboardData(
            authDisplayName = currentUser?.displayName,
            authPhotoUrl = currentUser?.photoUrl?.toString(),
            isLoading = true
        )
    )
    val uiState: StateFlow<HomeDashboardData> = _uiState.asStateFlow()

    init {
        loadDashboard()
    }

    private fun loadDashboard() {
        dashboardJob?.cancel()
        dashboardJob = viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isLoading = true,
                errorMessage = null,
                authDisplayName = Firebase.auth.currentUser?.displayName,
                authPhotoUrl = Firebase.auth.currentUser?.photoUrl?.toString()
            )

            launch {
                firestoreRepository.observeUserProfile(userId)
                    .catch { error -> logError(error) }
                    .collect { profile ->
                        _uiState.value = _uiState.value.copy(userProfile = profile)
                    }
            }

            launch {
                firestoreRepository.observeMetrics(userId)
                    .catch { error -> logError(error) }
                    .collect { metrics ->
                        _uiState.value = _uiState.value.copy(
                            allMetrics = metrics,
                            latestMetric = metrics.firstOrNull(),
                            isLoading = false
                        )
                    }
            }

            launch {
                firestoreRepository.observePrescriptions(userId)
                    .catch { error -> logError(error) }
                    .collect { rxList ->
                        _uiState.value = _uiState.value.copy(
                            recentPrescriptions = rxList.take(3),
                            isLoading = false
                        )
                    }
            }

            launch {
                firestoreRepository.observeAppointments(userId)
                    .catch { error -> logError(error) }
                    .collect { appts ->
                        _uiState.value = _uiState.value.copy(
                            upcomingAppointments = appts.filter { it.status == "upcoming" }.take(2),
                            isLoading = false
                        )
                    }
            }

            launch {
                firestoreRepository.observeRecords(userId)
                    .catch { error -> logError(error) }
                    .collect { records ->
                        _uiState.value = _uiState.value.copy(
                            recentRecords = records.take(3),
                            isLoading = false
                        )
                    }
            }
        }
    }

    private fun logError(error: Throwable) {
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
