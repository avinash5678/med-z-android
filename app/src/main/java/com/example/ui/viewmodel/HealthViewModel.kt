package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.HealthMetric
import com.example.data.repository.HealthDataRepository
import com.example.data.repository.HealthStore
import com.example.data.repository.SharedHealthState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class HealthUiControls(
    val selectedRangeDays: Int = 7,
    val isSaving: Boolean = false,
    val saveSuccess: Boolean = false,
    val actionError: String? = null
)

class HealthViewModel(
    private val userId: String,
    private val firestoreRepository: HealthDataRepository,
    private val healthStore: HealthStore
) : ViewModel() {

    val sharedState: StateFlow<SharedHealthState> = healthStore.state

    private val _controls = MutableStateFlow(HealthUiControls())
    val controls: StateFlow<HealthUiControls> = _controls.asStateFlow()

    fun setRangeDays(days: Int) {
        _controls.value = _controls.value.copy(selectedRangeDays = days)
    }

    fun refresh() {
        healthStore.refresh()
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
            source = com.example.data.model.MetricSource.PULSE_TIMER,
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
        source: String = com.example.data.model.MetricSource.MANUAL,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _controls.value = _controls.value.copy(isSaving = true, actionError = null)
            val nowMs = System.currentTimeMillis()
            // Store date in UTC yyyy-MM-dd while recordedAtMs stores exact measurement UTC instant
            val utcDate = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }.format(Date(nowMs))

            val metric = HealthMetric(
                userId = userId,
                date = utcDate,
                heartRate = heartRate,
                bloodPressureSys = bpSys,
                bloodPressureDia = bpDia,
                bloodSugar = bloodSugar,
                sleepHours = sleepHours,
                steps = steps,
                waterMl = waterMl,
                weightKg = weightKg,
                source = source,
                recordedAtMs = nowMs
            )

            try {
                firestoreRepository.logMetric(metric)
                _controls.value = _controls.value.copy(isSaving = false, saveSuccess = true)
                onSuccess()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _controls.value = _controls.value.copy(
                    isSaving = false,
                    actionError = e.localizedMessage ?: "Failed to save vitals. Please retry."
                )
            }
        }
    }

    fun clearStatus() {
        _controls.value = _controls.value.copy(actionError = null, saveSuccess = false)
    }
}
