package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.ChatMessage
import com.example.data.repository.AiRepository
import com.example.data.repository.FirestoreRepository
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
    val errorMessage: String? = null
)

private const val TAG = "AssistantViewModel"

class AssistantViewModel(
    private val userId: String,
    private val aiRepository: AiRepository,
    private val firestoreRepository: FirestoreRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(AssistantChatState())
    val uiState: StateFlow<AssistantChatState> = _uiState.asStateFlow()

    init {
        observeHistory()
    }

    private fun observeHistory() {
        viewModelScope.launch {
            firestoreRepository.observeChatMessages(userId)
                .catch { error ->
                    Log.e(TAG, "Error loading chat history", error)
                }
                .collect { history ->
                    _uiState.value = _uiState.value.copy(messages = history)
                }
        }
    }

    fun sendMessage(userText: String) {
        if (userText.isBlank() || _uiState.value.isStreaming) return

        val userMessage = ChatMessage(
            userId = userId,
            role = "user",
            content = userText.trim()
        )

        viewModelScope.launch {
            // Save user message to Firestore
            try {
                firestoreRepository.saveChatMessage(userMessage)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to save user message", e)
            }

            _uiState.value = _uiState.value.copy(
                isStreaming = true,
                streamingPartialText = "",
                errorMessage = null
            )

            val fullResponse = StringBuilder()
            try {
                aiRepository.streamHealthAdvice(userText).collect { partialText ->
                    fullResponse.clear()
                    fullResponse.append(partialText)
                    _uiState.value = _uiState.value.copy(streamingPartialText = partialText)
                }

                // Stream finished, persist model response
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
                Log.e(TAG, "AI streaming timed out", e)
                _uiState.value = _uiState.value.copy(
                    isStreaming = false,
                    errorMessage = "Response timed out after 60 seconds. Please try asking again."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI streaming failed", e)
                _uiState.value = _uiState.value.copy(
                    isStreaming = false,
                    errorMessage = e.localizedMessage ?: "Med Z could not reach AI servers. Please check your network connection."
                )
            }
        }
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(errorMessage = null)
    }
}
