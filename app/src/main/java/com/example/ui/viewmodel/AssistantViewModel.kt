package com.example.ui.viewmodel

import com.example.data.repository.aiErrorMessage

import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.ChatMessage
import com.example.data.repository.AiRepository
import com.example.data.repository.HealthDataRepository
import com.example.data.repository.HealthStore
import com.example.util.AppPreferences
import com.example.util.AssistantContextBuilder
import com.example.util.AttachableContextItem
import com.example.util.EmergencyDetector
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

@Immutable
data class AssistantMessageUi(
    val stableId: String,
    val isUser: Boolean,
    val content: String,
    val contextSummary: String? = null,
    val contextLabels: List<String> = emptyList()
)

@Immutable
data class AssistantChatState(
    val messages: List<AssistantMessageUi> = emptyList(),
    val isStreaming: Boolean = false,
    val emergencyAlertMessage: String? = null,
    val errorMessage: String? = null,
    val availableContextItems: List<AttachableContextItem> = emptyList(),
    val selectedContextIds: Set<String> = emptySet()
) {
    val selectedContextItems: List<AttachableContextItem>
        get() = availableContextItems.filter { it.id in selectedContextIds }

    val dynamicSuggestions: List<String>
        get() = AssistantContextBuilder.suggestFollowUpPrompts(selectedContextItems)
}

private const val TAG = "AssistantViewModel"
private const val MIN_SEND_INTERVAL_MS = 1200L
internal const val STREAM_FLUSH_INTERVAL_MS = 50L

/**
 * Pure frame-batching helper so streaming tokens flush at ~50ms cadence rather than on every tiny chunk.
 */
internal class StreamFrameBatcher(
    private val intervalMs: Long = STREAM_FLUSH_INTERVAL_MS,
    private val nowProvider: () -> Long = { SystemClock.uptimeMillis() }
) {
    private var lastFlushMs = 0L
    private var latestBuffered = ""

    fun onChunk(accumulatedText: String, onFlush: (String) -> Unit) {
        latestBuffered = accumulatedText
        val now = nowProvider()
        if (lastFlushMs == 0L || now - lastFlushMs >= intervalMs) {
            lastFlushMs = now
            onFlush(latestBuffered)
        }
    }

    fun flushRemaining(onFlush: (String) -> Unit) {
        if (latestBuffered.isNotEmpty()) {
            onFlush(latestBuffered)
        }
    }

    fun reset() {
        lastFlushMs = 0L
        latestBuffered = ""
    }
}

class AssistantViewModel(
    private val userId: String,
    private val aiRepository: AiRepository,
    private val firestoreRepository: HealthDataRepository,
    private val healthStore: HealthStore,
    private val appPreferences: AppPreferences
) : ViewModel() {

    private val _uiState = MutableStateFlow(AssistantChatState())
    val uiState: StateFlow<AssistantChatState> = _uiState.asStateFlow()

    // Isolated from AssistantChatState so streaming flushes NEVER trigger recompositions on completed messages or header
    private val _streamingText = MutableStateFlow("")
    val streamingText: StateFlow<String> = _streamingText.asStateFlow()

    private var lastSentTimeMs = 0L
    private var retryPrompt: String? = null
    private var activeStreamJob: Job? = null
    private var currentPartialAccumulated = ""

    init {
        observeHistory()
        observeAvailableContext()
    }

    private fun observeHistory() {
        viewModelScope.launch {
            firestoreRepository.observeChatMessages(userId)
                .catch { error ->
                    Log.e(TAG, "Error loading chat history")
                    _uiState.value = _uiState.value.copy(errorMessage = error.localizedMessage)
                }
                .collect { history ->
                    val stableList = history.mapIndexed { index, msg ->
                        val fallbackKey = "msg_${index}_${msg.role}_${msg.createdAt?.seconds ?: msg.content.hashCode()}"
                        AssistantMessageUi(
                            stableId = msg.id.ifBlank { fallbackKey },
                            isUser = msg.role == "user",
                            content = msg.content,
                            contextSummary = msg.contextSummary,
                            contextLabels = msg.contextLabels
                        )
                    }
                    _uiState.value = _uiState.value.copy(messages = stableList)
                }
        }
    }

    private fun observeAvailableContext() {
        viewModelScope.launch {
            combine(healthStore.state, appPreferences.state) { shared, settings ->
                AssistantContextBuilder.buildAvailableItems(shared, settings)
            }.collect { items ->
                val validIds = items.map { it.id }.toSet()
                _uiState.value = _uiState.value.copy(
                    availableContextItems = items,
                    selectedContextIds = _uiState.value.selectedContextIds.intersect(validIds)
                )
            }
        }
    }

    fun toggleContextItem(id: String) {
        val current = _uiState.value.selectedContextIds
        val updated = if (id in current) current - id else current + id
        _uiState.value = _uiState.value.copy(selectedContextIds = updated)
    }

    fun removeContextItem(id: String) {
        _uiState.value = _uiState.value.copy(
            selectedContextIds = _uiState.value.selectedContextIds - id
        )
    }

    fun clearSelectedContext() {
        _uiState.value = _uiState.value.copy(selectedContextIds = emptySet())
    }

    fun sendMessage(userText: String) {
        val trimmed = userText.trim()
        val now = System.currentTimeMillis()
        if (trimmed.isBlank() || _uiState.value.isStreaming) return
        if (now - lastSentTimeMs < MIN_SEND_INTERVAL_MS) return
        lastSentTimeMs = now

        val emergencyWarning = EmergencyDetector.detectEmergency(trimmed)

        val attachedItems = _uiState.value.selectedContextItems
        val contextLabels = attachedItems.map { it.chipLabel }
        val contextSummary = attachedItems.takeIf { it.isNotEmpty() }
            ?.joinToString("\n") { "• ${it.chipLabel}: ${it.subtitle}" }

        val userMessage = ChatMessage(
            userId = userId,
            role = "user",
            content = trimmed,
            contextSummary = contextSummary,
            contextLabels = contextLabels
        )

        val prompt = AssistantContextBuilder.buildPromptWithAttachedContext(
            userQuery = trimmed,
            attachedItems = attachedItems
        )
        _uiState.value = _uiState.value.copy(
            emergencyAlertMessage = emergencyWarning,
            selectedContextIds = emptySet()
        )
        requestReply(prompt, userMessage)
    }

    fun retryReply() {
        val prompt = retryPrompt ?: return clearError()
        if (!_uiState.value.isStreaming) requestReply(prompt, null)
    }

    private fun requestReply(enrichedPrompt: String, userMessage: ChatMessage?) {
        activeStreamJob?.cancel()
        retryPrompt = enrichedPrompt
        currentPartialAccumulated = ""
        _streamingText.value = ""
        _uiState.value = _uiState.value.copy(isStreaming = true, errorMessage = null)
        activeStreamJob = viewModelScope.launch {
            if (userMessage != null) launch {
                try {
                    firestoreRepository.saveChatMessage(userMessage)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    Log.e(TAG, "Failed to save user message")
                }
            }
            val batcher = StreamFrameBatcher()
            try {
                aiRepository.streamHealthAdvice(enrichedPrompt).collect { partialText ->
                    currentPartialAccumulated = partialText
                    batcher.onChunk(partialText) { flushed ->
                        _streamingText.value = flushed
                    }
                }
                batcher.flushRemaining { flushed ->
                    _streamingText.value = flushed
                }

                check(currentPartialAccumulated.isNotBlank()) { "No response received. Please retry." }
                retryPrompt = null
                run {
                    val modelMessage = ChatMessage(
                        userId = userId,
                        role = "model",
                        content = currentPartialAccumulated
                    )
                    firestoreRepository.saveChatMessage(modelMessage)
                }

                _streamingText.value = ""
                currentPartialAccumulated = ""
                _uiState.value = _uiState.value.copy(isStreaming = false)
            } catch (e: TimeoutCancellationException) {
                _streamingText.value = ""
                _uiState.value = _uiState.value.copy(
                    isStreaming = false,
                    errorMessage = "Response timed out. Please try asking again."
                )
            } catch (e: CancellationException) {
                // Handled gracefully when user taps Stop or exits screen
                throw e
            } catch (e: Exception) {
                _streamingText.value = ""
                _uiState.value = _uiState.value.copy(
                    isStreaming = false,
                    errorMessage = e.aiErrorMessage("Med Z could not reach AI servers. Please check your connection.")
                )
            }
        }
    }

    fun stopGeneration() {
        retryPrompt = null
        val job = activeStreamJob ?: return
        val partialToKeep = currentPartialAccumulated.trim()
        job.cancel()
        activeStreamJob = null
        currentPartialAccumulated = ""
        _streamingText.value = ""
        _uiState.value = _uiState.value.copy(isStreaming = false)

        if (partialToKeep.isNotBlank()) {
            viewModelScope.launch {
                runCatching {
                    firestoreRepository.saveChatMessage(
                        ChatMessage(
                            userId = userId,
                            role = "model",
                            content = "$partialToKeep\n\n*(Stopped)*"
                        )
                    )
                }
            }
        }
    }

    fun clearChatHistory() {
        retryPrompt = null
        activeStreamJob?.cancel()
        activeStreamJob = null
        currentPartialAccumulated = ""
        _streamingText.value = ""
        viewModelScope.launch {
            try {
                firestoreRepository.clearChatHistory()
                _uiState.value = _uiState.value.copy(
                    isStreaming = false,
                    emergencyAlertMessage = null
                )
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

    override fun onCleared() {
        activeStreamJob?.cancel()
        super.onCleared()
    }
}
