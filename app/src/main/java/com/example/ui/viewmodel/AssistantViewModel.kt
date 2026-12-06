package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.ChatMessage
import com.example.data.repository.AiRepository
import com.example.data.repository.FirestoreRepository
import com.example.data.repository.HealthStore
import com.example.util.AppPreferences
import com.example.util.EmergencyDetector
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

data class AssistantChatState(
    val messages: List<ChatMessage> = emptyList(),
    val isStreaming: Boolean = false,
    val streamingPartialText: String = "",
    val emergencyAlertMessage: String? = null,
    val errorMessage: String? = null
)

private const val TAG = "AssistantViewModel"
private const val MIN_SEND_INTERVAL_MS = 1500L

class AssistantViewModel(
    private val userId: String,
    private val aiRepository: AiRepository,
    private val firestoreRepository: FirestoreRepository,
    private val healthStore: HealthStore,
    private val appPreferences: AppPreferences
) : ViewModel() {

    private val _uiState = MutableStateFlow(AssistantChatState())
    val uiState: StateFlow<AssistantChatState> = _uiState.asStateFlow()

    private var lastSentTimeMs = 0L

    init {
        observeHistory()
    }

    private fun observeHistory() {
        viewModelScope.launch {
            firestoreRepository.observeChatMessages(userId)
                .catch { error ->
                    Log.e(TAG, "Error loading chat history")
                    _uiState.value = _uiState.value.copy(errorMessage = error.localizedMessage)
                }
                .collect { history ->
                    _uiState.value = _uiState.value.copy(messages = history)
                }
        }
    }

    fun sendMessage(userText: String) {
        val trimmed = userText.trim()
        val now = System.currentTimeMillis()
        if (trimmed.isBlank() || _uiState.value.isStreaming) return
        if (now - lastSentTimeMs < MIN_SEND_INTERVAL_MS) return
        lastSentTimeMs = now

        // Immediate emergency red-flag check
        val emergencyWarning = EmergencyDetector.detectEmergency(trimmed)

        val userMessage = ChatMessage(
            userId = userId,
            role = "user",
            content = trimmed
        )

        viewModelScope.launch {
            try {
                firestoreRepository.saveChatMessage(userMessage)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to save user message")
            }

            _uiState.value = _uiState.value.copy(
                isStreaming = true,
                streamingPartialText = "",
                emergencyAlertMessage = emergencyWarning,
                errorMessage = null
            )

            // Only attach user's real vitals/allergies/medications if user explicitly opted in
            val enrichedPrompt = buildPromptWithOptionalContext(trimmed)

            val fullResponse = StringBuilder()
            try {
                aiRepository.streamHealthAdvice(enrichedPrompt).collect { partialText ->
                    fullResponse.clear()
                    fullResponse.append(partialText)
                    _uiState.value = _uiState.value.copy(streamingPartialText = partialText)
                }

                val modelMessage = ChatMessage(
                    userId = userId,
                    role = "model",
                    content = fullResponse.toString()
                )
                firestoreRepository.saveChatMessage(modelMessage)

                _uiState.value = _uiState.value.copy(
                    isStreaming = false,
                    streamingPartialText = ""
                )
            } catch (e: TimeoutCancellationException) {
                _uiState.value = _uiState.value.copy(
                    isStreaming = false,
                    errorMessage = "Response timed out after 60 seconds. Please try asking again."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isStreaming = false,
                    errorMessage = e.localizedMessage ?: "Med Z could not reach AI servers. Please check your connection."
                )
            }
        }
    }

    private fun buildPromptWithOptionalContext(userQuery: String): String {
        if (!appPreferences.state.value.aiShareHealthContext) return userQuery
        val shared = healthStore.state.value
        val parts = mutableListOf<String>()
        shared.userProfile?.age?.let { parts.add("Age: $it") }
        shared.userProfile?.allergies?.takeIf { it.isNotBlank() }?.let { parts.add("Allergies: $it") }
        shared.latestHeartRateMetric?.heartRate?.let { parts.add("Latest Heart Rate: $it bpm") }
        shared.latestBpMetric?.let { m ->
            if (m.bloodPressureSys != null && m.bloodPressureDia != null) {
                parts.add("Latest Blood Pressure: ${m.bloodPressureSys}/${m.bloodPressureDia} mmHg")
            }
        }
        shared.latestGlucoseMetric?.bloodSugar?.let { parts.add("Latest Blood Glucose: $it mg/dL") }
        val activeMeds = shared.activePrescriptions.mapNotNull { it.medicationsSummary?.takeIf { s -> s.isNotBlank() } }
        if (activeMeds.isNotEmpty()) {
            parts.add("Active Prescriptions: ${activeMeds.joinToString("; ")}")
        }
        if (parts.isEmpty()) return userQuery
        return "User-shared real health context (reference only if relevant):\n${parts.joinToString(" | ")}\n\nUser question: $userQuery"
    }

    fun clearChatHistory() {
        viewModelScope.launch {
            try {
                firestoreRepository.clearChatHistory()
                _uiState.value = _uiState.value.copy(emergencyAlertMessage = null)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    errorMessage = e.localizedMessage ?: "Failed to clear chat history."
                )
            }
        }
    }

    fun dismissEmergencyBanner() {
        _uiState.value = _uiState.value.copy(emergencyAlertMessage = null)
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(errorMessage = null)
    }
}
