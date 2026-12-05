package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.model.AssistantTurn
import com.example.data.model.VoiceHistoryEntry
import com.example.voice.ConversationalAiProvider
import com.example.voice.MemoryBridgeGeminiAssistant
import com.example.voice.PendingVoiceAction
import com.example.voice.VoiceCommandOutcome
import com.example.voice.VoiceCommandRouter
import com.example.voice.VoiceContextSnapshot
import com.example.voice.VoiceHistoryStore
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class VoiceAssistantUiState(
    val patientUid: String = "",
    val conversation: List<AssistantTurn> = emptyList(),
    val history: List<VoiceHistoryEntry> = emptyList(),
    val isThinking: Boolean = false,
    val streamingReply: String = "",
    val readResponsesAloud: Boolean = true,
    val pendingAction: PendingVoiceAction? = null,
    val pendingNavigationRoute: String? = null,
    val lastSpokenMessage: String? = null,
    val lastSpokenNonce: Long = 0L
)

class VoiceAssistantViewModel(
    application: Application,
    private val aiProvider: ConversationalAiProvider = MemoryBridgeGeminiAssistant(),
    private val historyStore: VoiceHistoryStore = VoiceHistoryStore(application)
) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(VoiceAssistantUiState())
    val uiState: StateFlow<VoiceAssistantUiState> = _uiState.asStateFlow()

    private var activeAiJob: Job? = null

    fun bindPatient(patientUid: String) {
        if (patientUid == _uiState.value.patientUid) return
        activeAiJob?.cancel()
        _uiState.value = VoiceAssistantUiState(
            patientUid = patientUid,
            history = historyStore.loadHistory(patientUid)
        )
    }

    fun setReadResponsesAloud(enabled: Boolean) {
        _uiState.update { it.copy(readResponsesAloud = enabled) }
    }

    fun submitQuery(
        rawQuery: String,
        contextSnapshot: VoiceContextSnapshot,
        allowAiAssistant: Boolean,
        saveVoiceHistory: Boolean
    ) {
        val cleanQuery = rawQuery.trim()
        if (cleanQuery.isEmpty()) return

        activeAiJob?.cancel()
        _uiState.update { it.copy(pendingAction = null) }

        when (val outcome = VoiceCommandRouter.parseAndResolve(cleanQuery, contextSnapshot)) {
            is VoiceCommandOutcome.Handled -> {
                recordTurn(
                    query = cleanQuery,
                    response = outcome.spokenResponse,
                    isAiGenerated = false,
                    isError = false,
                    saveHistory = saveVoiceHistory,
                    navigateToRoute = outcome.navigateToRoute,
                    pendingAction = outcome.pendingAction
                )
            }

            is VoiceCommandOutcome.Unmatched -> {
                if (!allowAiAssistant) {
                    recordTurn(
                        query = cleanQuery,
                        response = outcome.politeFallbackResponse,
                        isAiGenerated = false,
                        isError = false,
                        saveHistory = saveVoiceHistory
                    )
                } else {
                    askGeminiAssistant(
                        query = cleanQuery,
                        saveHistory = saveVoiceHistory
                    )
                }
            }
        }
    }

    private fun askGeminiAssistant(
        query: String,
        saveHistory: Boolean
    ) {
        activeAiJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isThinking = true,
                    streamingReply = ""
                )
            }

            val result = aiProvider.askStream(
                userPrompt = query,
                onPartialText = { partial ->
                    _uiState.update { it.copy(streamingReply = partial) }
                }
            )

            result.onSuccess { reply ->
                _uiState.update { it.copy(isThinking = false, streamingReply = "") }
                recordTurn(
                    query = query,
                    response = reply,
                    isAiGenerated = true,
                    isError = false,
                    saveHistory = saveHistory
                )
            }.onFailure { error ->
                val errorMessage = error.message?.takeIf { it.isNotBlank() }
                    ?: "AI Assistant is unavailable right now. Built-in voice commands like Show my memories or What medicines do I need to take still work."
                _uiState.update { it.copy(isThinking = false, streamingReply = "") }
                recordTurn(
                    query = query,
                    response = errorMessage,
                    isAiGenerated = false,
                    isError = true,
                    saveHistory = false
                )
            }
        }
    }

    private fun recordTurn(
        query: String,
        response: String,
        isAiGenerated: Boolean,
        isError: Boolean,
        saveHistory: Boolean,
        navigateToRoute: String? = null,
        pendingAction: PendingVoiceAction? = null
    ) {
        val turn = AssistantTurn(
            userText = query,
            assistantText = response,
            isAiGenerated = isAiGenerated,
            isError = isError
        )
        val uid = _uiState.value.patientUid
        val updatedHistory = if (saveHistory && uid.isNotBlank() && !isError) {
            historyStore.appendEntry(
                patientUid = uid,
                entry = VoiceHistoryEntry(
                    spokenQuery = query,
                    assistantResponse = response,
                    wasAiGenerated = isAiGenerated,
                    timestampMillis = turn.timestampMillis
                )
            )
        } else {
            _uiState.value.history
        }

        _uiState.update { state ->
            state.copy(
                conversation = (state.conversation + turn).takeLast(30),
                history = updatedHistory,
                pendingAction = pendingAction,
                pendingNavigationRoute = navigateToRoute,
                lastSpokenMessage = if (state.readResponsesAloud) response else null,
                lastSpokenNonce = if (state.readResponsesAloud) System.nanoTime() else state.lastSpokenNonce
            )
        }
    }

    fun consumePendingNavigation() {
        _uiState.update { it.copy(pendingNavigationRoute = null) }
    }

    fun dismissPendingAction() {
        _uiState.update { it.copy(pendingAction = null) }
    }

    fun deleteHistoryEntry(entryId: String) {
        val uid = _uiState.value.patientUid
        if (uid.isBlank()) return
        val updated = historyStore.deleteEntry(uid, entryId)
        _uiState.update { it.copy(history = updated) }
    }

    fun clearAllHistory() {
        val uid = _uiState.value.patientUid
        if (uid.isBlank()) return
        historyStore.clearHistory(uid)
        _uiState.update { it.copy(history = emptyList()) }
    }

    fun clearSessionConversation() {
        activeAiJob?.cancel()
        _uiState.update {
            it.copy(
                conversation = emptyList(),
                isThinking = false,
                streamingReply = "",
                pendingAction = null
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        activeAiJob?.cancel()
    }

    companion object {
        fun factory(
            application: Application,
            aiProvider: ConversationalAiProvider = MemoryBridgeGeminiAssistant()
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return VoiceAssistantViewModel(application, aiProvider) as T
            }
        }
    }
}
