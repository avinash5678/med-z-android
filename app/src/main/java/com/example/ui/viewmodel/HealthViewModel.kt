package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.HealthMetric
import com.example.data.repository.FirestoreRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class HealthTrackerState(
    val metricsList: List<HealthMetric> = emptyList(),
    val latestMetric: HealthMetric? = null,
    val selectedRangeDays: Int = 7,
    val userAge: Int? = null,
    val firstName: String = "there",
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val saveSuccess: Boolean = false,
    val errorMessage: String? = null
)

class HealthViewModel(
    private val userId: String,
    private val firestoreRepository: FirestoreRepository
) : ViewModel() {

    private var observeJob: Job? = null

    private val _uiState = MutableStateFlow(
        HealthTrackerState(
            firstName = Firebase.auth.currentUser?.displayName
                ?.trim()?.split(Regex("\\s+"))?.firstOrNull().orEmpty().ifBlank { "there" },
            isLoading = true
        )
    )
    val uiState: StateFlow<HealthTrackerState> = _uiState.asStateFlow()

    init {
        observeData()
    }

    private fun observeData() {
        observeJob?.cancel()
        observeJob = viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)

            launch {
                firestoreRepository.observeUserProfile(userId)
                    .catch { /* Non-fatal */ }
                    .collect { profile ->
                        val first = profile?.fullName?.takeIf { it.isNotBlank() }
                            ?.trim()?.split(Regex("\\s+"))?.firstOrNull()
                            ?: Firebase.auth.currentUser?.displayName?.trim()?.split(Regex("\\s+"))?.firstOrNull()
                            ?: "there"
                        _uiState.value = _uiState.value.copy(
                            userAge = profile?.age,
                            firstName = first
                        )
                    }
            }

            launch {
                firestoreRepository.observeMetrics(userId)
                    .catch { error ->
                        _uiState.value = _uiState.value.copy(
                            isLoading = false,
                            errorMessage = error.localizedMessage ?: "Could not load health metrics."
                        )
                    }
                    .collect { metrics ->
                        _uiState.value = _uiState.value.copy(
                            metricsList = metrics,
                            latestMetric = metrics.firstOrNull(),
                            isLoading = false
                        )
                    }
            }
        }
    }

    fun setRangeDays(days: Int) {
        _uiState.value = _uiState.value.copy(selectedRangeDays = days)
    }

    fun refresh() {
        observeData()
    }

    fun logHeartRateReading(bpm: Int, onSuccess: () -> Unit = {}) {
        logVitals(
            heartRate = bpm,
            bpSys = null,
            bpDia = null,
            bloodSugar = null,
            sleepHours = null,
            steps = null,
            waterMl = null,
            weightKg = null,
            onSuccess = onSuccess
        )
    }

    fun logVitals(
        heartRate: Int?,
        bpSys: Int?,
        bpDia: Int?,
        bloodSugar: Int?,
        sleepHours: Double?,
        steps: Int?,
        waterMl: Int?,
        weightKg: Double?,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSaving = true, errorMessage = null)
            val todayStr = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
            val metric = HealthMetric(
                userId = userId,
                date = todayStr,
                heartRate = heartRate,
                bloodPressureSys = bpSys,
                bloodPressureDia = bpDia,
                bloodSugar = bloodSugar,
                sleepHours = sleepHours,
                steps = steps,
                waterMl = waterMl,
                weightKg = weightKg
            )

            try {
                firestoreRepository.logMetric(metric)
                _uiState.value = _uiState.value.copy(isSaving = false, saveSuccess = true)
                onSuccess()
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isSaving = false,
                    errorMessage = e.localizedMessage ?: "Failed to log health vitals."
                )
            }
        }
    }

    fun clearStatus() {
        _uiState.value = _uiState.value.copy(errorMessage = null, saveSuccess = false)
    }
}
