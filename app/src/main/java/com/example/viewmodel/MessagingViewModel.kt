package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.ChatMessage
import com.example.data.model.Conversation
import com.example.data.model.UserRole
import com.example.data.repository.MessagingRepository
import com.example.notifications.Stage7AlertNotifications
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MessagingUiState(
    val currentUserUid: String = "",
    val activePatientUid: String = "",
    val activeCaregiverUid: String = "",
    val conversations: List<Conversation> = emptyList(),
    val messages: List<ChatMessage> = emptyList(),
    val isLoading: Boolean = false,
    val isSending: Boolean = false,
    val snackbarMessage: String? = null
) {
    val unreadCountInActiveThread: Int
        get() = messages.count { it.receiverUid == currentUserUid && !it.isRead }
}

class MessagingViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = MessagingRepository(application.applicationContext)
    private val _uiState = MutableStateFlow(MessagingUiState())
    val uiState: StateFlow<MessagingUiState> = _uiState.asStateFlow()

    private var conversationsJob: Job? = null
    private var messagesJob: Job? = null
    private var hasHydratedMessages = false
    private var knownMessageIds = emptySet<String>()

    fun bindUser(userUid: String, role: UserRole) {
        if (userUid == _uiState.value.currentUserUid && conversationsJob != null) return
        conversationsJob?.cancel()
        _uiState.update { it.copy(currentUserUid = userUid) }

        if (userUid.isBlank()) return
        conversationsJob = viewModelScope.launch {
            val flow = if (role == UserRole.PATIENT) {
                repository.observeConversationsForPatient(userUid)
            } else {
                repository.observeConversationsForCaregiver(userUid)
            }
            flow.collect { result ->
                result.onSuccess { list ->
                    _uiState.update { it.copy(conversations = list) }
                }
            }
        }
    }

    fun bindActiveThread(
        patientUid: String,
        caregiverUid: String,
        partnerDisplayName: String,
        isChatVisible: Boolean = false
    ) {
        val current = _uiState.value
        if (current.activePatientUid == patientUid &&
            current.activeCaregiverUid == caregiverUid &&
            messagesJob != null
        ) {
            if (isChatVisible) {
                markActiveThreadRead()
            }
            return
        }

        messagesJob?.cancel()
        hasHydratedMessages = false
        knownMessageIds = emptySet()

        if (patientUid.isBlank() || caregiverUid.isBlank()) {
            _uiState.update {
                it.copy(
                    activePatientUid = "",
                    activeCaregiverUid = "",
                    messages = emptyList(),
                    isLoading = false
                )
            }
            return
        }

        _uiState.update {
            it.copy(
                activePatientUid = patientUid,
                activeCaregiverUid = caregiverUid,
                isLoading = true
            )
        }

        messagesJob = viewModelScope.launch {
            repository.observeMessages(patientUid, caregiverUid).collect { result ->
                result.onSuccess { list ->
                    val uid = _uiState.value.currentUserUid
                    if (!hasHydratedMessages) {
                        hasHydratedMessages = true
                        knownMessageIds = list.map { it.messageId }.toSet()
                    } else {
                        val incomingNew = list.filter {
                            it.messageId !in knownMessageIds && it.receiverUid == uid
                        }
                        if (incomingNew.isNotEmpty()) {
                            val latest = incomingNew.last()
                            Stage7AlertNotifications.showNewMessageNotification(
                                context = getApplication<Application>().applicationContext,
                                messageId = latest.messageId,
                                senderName = partnerDisplayName.ifBlank { "Care Partner" }
                            )
                        }
                        knownMessageIds = list.map { it.messageId }.toSet()
                    }

                    _uiState.update { it.copy(messages = list, isLoading = false) }
                }.onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            snackbarMessage = err.localizedMessage ?: "Could not load conversation."
                        )
                    }
                }
            }
        }
    }

    fun markActiveThreadRead() {
        val state = _uiState.value
        if (state.currentUserUid.isBlank()) return
        val unread = state.messages.filter { it.receiverUid == state.currentUserUid && !it.isRead }
        if (unread.isEmpty()) return
        viewModelScope.launch {
            repository.markMessagesAsRead(unread, state.currentUserUid)
        }
    }

    fun sendMessage(
        patientUid: String,
        caregiverUid: String,
        patientName: String,
        caregiverName: String,
        senderUid: String,
        senderName: String,
        receiverUid: String,
        messageText: String,
        onSent: () -> Unit = {}
    ) {
        val trimmed = messageText.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSending = true) }
            repository.sendMessage(
                patientUid = patientUid,
                caregiverUid = caregiverUid,
                patientName = patientName,
                caregiverName = caregiverName,
                senderUid = senderUid,
                senderName = senderName,
                receiverUid = receiverUid,
                messageText = trimmed
            ).onSuccess {
                _uiState.update { it.copy(isSending = false) }
                onSent()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isSending = false,
                        snackbarMessage = err.localizedMessage ?: "Could not send message. Please check connection and consent status."
                    )
                }
            }
        }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    override fun onCleared() {
        super.onCleared()
        conversationsJob?.cancel()
        messagesJob?.cancel()
    }
}
