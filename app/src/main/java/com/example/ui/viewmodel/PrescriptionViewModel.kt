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
                .catch { error ->
                    Log.e(TAG, "Error fetching prescriptions", error)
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
                Log.e(TAG, "Image analysis error", e)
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
                Log.e(TAG, "Text analysis error", e)
                _scanState.value = PrescriptionScanState(
                    isAnalyzing = false,
                    errorMessage = e.localizedMessage ?: "Failed to analyze prescription text."
                )
            }
        }
    }

    fun saveAnalyzedPrescription(result: PrescriptionAnalysisResult, onSuccess: (String) -> Unit) {
        viewModelScope.launch {
            _scanState.value = _scanState.value.copy(isAnalyzing = true)

            val summaryBuilder = StringBuilder()
            result.medications.forEach { med ->
                summaryBuilder.append("${med.name} ${med.dosage} (${med.frequency}, ${med.timing}) - ${med.duration}\n")
            }

            val prescription = Prescription(
                userId = userId,
                doctorName = result.doctorName.ifBlank { "Doctor" },
                date = result.date.ifBlank { "2026-11-07" },
                diagnosis = result.diagnosis,
                notes = "${result.generalAdvice}\nFollow-up: ${result.followUp}".trim(),
                medicationsSummary = summaryBuilder.toString().trim(),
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
                Log.e(TAG, "Failed to toggle status", e)
            }
        }
    }

    fun resetScan() {
        _scanState.value = PrescriptionScanState()
    }
}
