package com.example.ui.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.Prescription
import com.example.data.repository.AiRepository
import com.example.data.repository.FirestoreRepository
import com.example.data.repository.PrescriptionAnalysisResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class PrescriptionScanState(
    val isAnalyzing: Boolean = false,
    val analysisResult: PrescriptionAnalysisResult? = null,
    val savedPrescriptionId: String? = null,
    val errorMessage: String? = null
)

private const val TAG = "PrescriptionViewModel"

class PrescriptionViewModel(
    private val userId: String,
    private val aiRepository: AiRepository,
    private val firestoreRepository: FirestoreRepository
) : ViewModel() {

    private val _scanState = MutableStateFlow(PrescriptionScanState())
    val scanState: StateFlow<PrescriptionScanState> = _scanState.asStateFlow()

    private val _prescriptions = MutableStateFlow<List<Prescription>>(emptyList())
    val prescriptions: StateFlow<List<Prescription>> = _prescriptions.asStateFlow()

    init {
        observePrescriptions()
    }

    private fun observePrescriptions() {
        viewModelScope.launch {
            firestoreRepository.observePrescriptions(userId)
                .catch {
                    Log.e(TAG, "Error fetching prescriptions")
                }
                .collect { list ->
                    _prescriptions.value = list
                }
        }
    }

    fun analyzeImage(bitmap: Bitmap, notes: String = "") {
        viewModelScope.launch {
            _scanState.value = PrescriptionScanState(isAnalyzing = true)
            try {
                val result = aiRepository.analyzePrescriptionImage(bitmap, notes)
                _scanState.value = PrescriptionScanState(
                    isAnalyzing = false,
                    analysisResult = result
                )
            } catch (e: Exception) {
                Log.e(TAG, "Image analysis error")
                _scanState.value = PrescriptionScanState(
                    isAnalyzing = false,
                    errorMessage = e.localizedMessage ?: "AI could not parse the prescription image."
                )
            }
        }
    }

    fun analyzeText(prescriptionText: String) {
        viewModelScope.launch {
            _scanState.value = PrescriptionScanState(isAnalyzing = true)
            try {
                val result = aiRepository.analyzePrescriptionText(prescriptionText)
                _scanState.value = PrescriptionScanState(
                    isAnalyzing = false,
                    analysisResult = result
                )
            } catch (e: Exception) {
                Log.e(TAG, "Text analysis error")
                _scanState.value = PrescriptionScanState(
                    isAnalyzing = false,
                    errorMessage = e.localizedMessage ?: "Failed to analyze prescription text."
                )
            }
        }
    }

    /**
     * Saves user-reviewed and user-edited prescription fields. Never auto-saves raw AI output.
     */
    fun saveEditedPrescription(
        doctorName: String,
        date: String,
        diagnosis: String,
        medicationsSummary: String,
        notes: String,
        onSuccess: (String) -> Unit
    ) {
        viewModelScope.launch {
            _scanState.value = _scanState.value.copy(isAnalyzing = true, errorMessage = null)

            val todayUtc = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }.format(Date())

            val prescription = Prescription(
                userId = userId,
                doctorName = doctorName.trim().ifBlank { "Clinician" },
                date = date.trim().ifBlank { todayUtc },
                diagnosis = diagnosis.trim().ifBlank { null },
                notes = notes.trim().ifBlank { null },
                medicationsSummary = medicationsSummary.trim().ifBlank { null },
                status = "active"
            )

            try {
                val newId = firestoreRepository.addPrescription(prescription)
                _scanState.value = _scanState.value.copy(
                    isAnalyzing = false,
                    savedPrescriptionId = newId
                )
                onSuccess(newId)
            } catch (e: Exception) {
                _scanState.value = _scanState.value.copy(
                    isAnalyzing = false,
                    errorMessage = e.localizedMessage ?: "Failed to save prescription to cloud."
                )
            }
        }
    }

    fun togglePrescriptionStatus(prescriptionId: String, currentStatus: String) {
        viewModelScope.launch {
            val newStatus = if (currentStatus == "active") "completed" else "active"
            try {
                firestoreRepository.updatePrescriptionStatus(prescriptionId, newStatus)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to toggle prescription status")
            }
        }
    }

    fun resetScan() {
        _scanState.value = PrescriptionScanState()
    }
}
