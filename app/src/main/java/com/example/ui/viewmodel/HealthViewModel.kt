package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.HealthMetric
import com.example.data.repository.FirestoreRepository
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
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val saveSuccess: Boolean = false,
    val errorMessage: String? = null
)

class HealthViewModel(
    private val userId: String,
    private val firestoreRepository: FirestoreRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(HealthTrackerState(isLoading = true))
    val uiState: StateFlow<HealthTrackerState> = _uiState.asStateFlow()

    init {
        observeMetrics()
    }

    private fun observeMetrics() {
        viewModelScope.launch {
            firestoreRepository.observeMetrics(userId)
                .catch { error ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        errorMessage = error.localizedMessage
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
