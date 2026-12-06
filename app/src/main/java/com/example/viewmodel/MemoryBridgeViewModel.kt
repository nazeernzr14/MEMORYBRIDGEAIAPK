package com.example.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.model.CareSpace
import com.example.data.model.CaregiverConnection
import com.example.data.model.CaregiverInvitation
import com.example.data.model.ConnectionStatus
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.data.repository.MemoryBridgeRepository
import com.example.firebase.unwrapFirestoreError
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface SessionUiState {
    data object Loading : SessionUiState
    data object NeedsProfileSetup : SessionUiState
    data class Ready(
        val profile: UserProfile,
        val careSpace: CareSpace?,
        val connections: List<CaregiverConnection>,
        val sentInvitations: List<CaregiverInvitation> = emptyList(),
        val incomingInvitations: List<CaregiverInvitation> = emptyList()
    ) : SessionUiState

    data class Error(val message: String) : SessionUiState
}

data class MemoryBridgeUiState(
    val sessionState: SessionUiState = SessionUiState.Loading,
    val selectedPatientUid: String = "",
    val isSubmitting: Boolean = false,
    val snackbarMessage: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class MemoryBridgeViewModel(
    private val repository: MemoryBridgeRepository,
    private val uid: String,
    private val authEmail: String
) : ViewModel() {

    private var sessionObservationJob: Job? = null

    private val _uiState = MutableStateFlow(MemoryBridgeUiState())
    val uiState: StateFlow<MemoryBridgeUiState> = _uiState.asStateFlow()

    init {
        observeSession()
    }

    private fun observeSession() {
        sessionObservationJob?.cancel()
        sessionObservationJob = viewModelScope.launch {
            val profileFlow = repository.observeUserProfile(uid)
            val connectionsFlow = repository.observeConnectionsForUser(uid)
                .catch { error ->
                    emit(emptyList())
                    showMessage(mapFriendlyError(error))
                }

            combine(profileFlow, connectionsFlow) { profile, connections ->
                profile to connections
            }
                .flatMapLatest { (profile, connections) ->
                    if (profile == null) {
                        flowOf<SessionUiState>(SessionUiState.NeedsProfileSetup)
                    } else {
                        val effectiveRole = profile.parsedRole
                        val sentInvitationsFlow = if (effectiveRole == UserRole.PATIENT) {
                            repository.observeSentInvitations(uid).catch { emit(emptyList()) }
                        } else {
                            flowOf(emptyList())
                        }
                        val targetEmail = authEmail.ifBlank { profile.email }
                        val incomingInvitationsFlow = if (effectiveRole == UserRole.CAREGIVER && targetEmail.isNotBlank()) {
                            repository.observeIncomingInvitations(targetEmail).catch { emit(emptyList()) }
                        } else {
                            flowOf(emptyList())
                        }

                        val approvedConnections = connections.filter {
                            it.caregiverUid == uid &&
                                it.parsedStatus == ConnectionStatus.ACCEPTED &&
                                it.patientConsent
                        }
                        val currentSelected = _uiState.value.selectedPatientUid
                        val activeCaregiverConnection = approvedConnections.firstOrNull {
                            it.patientUid == currentSelected
                        } ?: approvedConnections.firstOrNull()

                        if (effectiveRole == UserRole.CAREGIVER) {
                            val nextSelected = activeCaregiverConnection?.patientUid.orEmpty()
                            if (nextSelected != currentSelected) {
                                _uiState.update { it.copy(selectedPatientUid = nextSelected) }
                            }
                        }

                        val effectiveCareSpaceId = when (effectiveRole) {
                            UserRole.PATIENT -> profile.careSpaceId
                            UserRole.CAREGIVER -> activeCaregiverConnection?.careSpaceId.orEmpty()
                            null -> ""
                        }

                        val careSpaceFlow = if (effectiveCareSpaceId.isBlank()) {
                            flowOf<CareSpace?>(null)
                        } else {
                            repository.observeCareSpace(effectiveCareSpaceId).catch { emit(null) }
                        }

                        combine(careSpaceFlow, sentInvitationsFlow, incomingInvitationsFlow) { careSpace, sent, incoming ->
                            SessionUiState.Ready(
                                profile = profile,
                                careSpace = careSpace,
                                connections = connections,
                                sentInvitations = sent,
                                incomingInvitations = incoming
                            ) as SessionUiState
                        }
                    }
                }
                .catch { error ->
                    _uiState.update {
                        it.copy(
                            sessionState = SessionUiState.Error(mapFriendlyError(error)),
                            isSubmitting = false
                        )
                    }
                }
                .collect { nextState ->
                    _uiState.update { it.copy(sessionState = nextState) }
                }
        }
    }

    fun selectConnectedPatient(patientUid: String) {
        _uiState.update { it.copy(selectedPatientUid = patientUid) }
    }

    fun retrySessionLoad() {
        _uiState.update { it.copy(sessionState = SessionUiState.Loading) }
        observeSession()
    }

    fun registerAsPatient(
        fullName: String,
        email: String,
        profileImageUrl: String,
        emailVerified: Boolean,
        emergencyContactName: String,
        emergencyContactPhone: String
    ) {
        if (_uiState.value.isSubmitting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            repository.registerPatientProfile(
                uid = uid,
                fullName = fullName,
                email = email,
                profileImageUrl = profileImageUrl,
                emailVerified = emailVerified,
                emergencyContactName = emergencyContactName,
                emergencyContactPhone = emergencyContactPhone
            ).onSuccess {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        snackbarMessage = "Patient profile created. Your Care Code is ready."
                    )
                }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(isSubmitting = false, snackbarMessage = mapFriendlyError(error))
                }
            }
        }
    }

    fun registerAsCaregiver(
        fullName: String,
        email: String,
        profileImageUrl: String,
        emailVerified: Boolean,
        optionalCareCode: String,
        optionalRequestMessage: String = ""
    ) {
        if (_uiState.value.isSubmitting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            repository.registerCaregiverProfile(
                uid = uid,
                fullName = fullName,
                email = email,
                profileImageUrl = profileImageUrl,
                emailVerified = emailVerified,
                optionalCareCode = optionalCareCode,
                optionalRequestMessage = optionalRequestMessage
            ).onSuccess {
                val msg = if (optionalCareCode.isNotBlank()) {
                    "Caregiver profile created and connection request sent for patient approval."
                } else {
                    "Caregiver profile created. You can connect with a patient anytime."
                }
                _uiState.update { it.copy(isSubmitting = false, snackbarMessage = msg) }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(isSubmitting = false, snackbarMessage = mapFriendlyError(error))
                }
            }
        }
    }

    fun requestCaregiverConnection(
        caregiverProfile: UserProfile,
        careCode: String,
        requestMessage: String
    ) {
        if (_uiState.value.isSubmitting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            repository.requestCaregiverConnection(
                caregiverProfile = caregiverProfile,
                rawCareCode = careCode,
                requestMessage = requestMessage
            ).onSuccess { record ->
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        snackbarMessage = "Connection request sent to ${record.patientName}. Waiting for patient consent."
                    )
                }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(isSubmitting = false, snackbarMessage = mapFriendlyError(error))
                }
            }
        }
    }

    fun sendCaregiverInvitation(
        patientProfile: UserProfile,
        caregiverEmail: String,
        inviteMessage: String,
        canEditMemories: Boolean
    ) {
        if (_uiState.value.isSubmitting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            repository.sendCaregiverInvitation(
                patientProfile = patientProfile,
                caregiverEmail = caregiverEmail,
                inviteMessage = inviteMessage,
                canEditMemories = canEditMemories
            ).onSuccess {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        snackbarMessage = "Invitation sent to ${caregiverEmail.trim()}. They will see it once they sign in."
                    )
                }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(isSubmitting = false, snackbarMessage = mapFriendlyError(error))
                }
            }
        }
    }

    fun cancelCaregiverInvitation(invitation: CaregiverInvitation) {
        if (_uiState.value.isSubmitting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            repository.cancelCaregiverInvitation(invitation)
                .onSuccess {
                    _uiState.update {
                        it.copy(isSubmitting = false, snackbarMessage = "Invitation cancelled.")
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(isSubmitting = false, snackbarMessage = mapFriendlyError(error))
                    }
                }
        }
    }

    fun acceptCaregiverInvitation(
        caregiverProfile: UserProfile,
        invitation: CaregiverInvitation
    ) {
        if (_uiState.value.isSubmitting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            repository.acceptCaregiverInvitation(caregiverProfile, invitation)
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            selectedPatientUid = invitation.patientUid,
                            snackbarMessage = "Connected with ${invitation.patientName}. Memory Book synced."
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(isSubmitting = false, snackbarMessage = mapFriendlyError(error))
                    }
                }
        }
    }

    fun declineCaregiverInvitation(invitation: CaregiverInvitation) {
        if (_uiState.value.isSubmitting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            repository.declineCaregiverInvitation(invitation)
                .onSuccess {
                    _uiState.update {
                        it.copy(isSubmitting = false, snackbarMessage = "Invitation declined.")
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(isSubmitting = false, snackbarMessage = mapFriendlyError(error))
                    }
                }
        }
    }

    fun approveCaregiverConnection(
        patientProfile: UserProfile,
        connection: CaregiverConnection,
        canEditMemories: Boolean = false
    ) {
        if (_uiState.value.isSubmitting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            repository.approveCaregiverConnection(
                patientUid = uid,
                patientName = patientProfile.fullName,
                connection = connection,
                canEditMemories = canEditMemories
            ).onSuccess {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        snackbarMessage = "Consent granted. ${connection.caregiverName} is now connected."
                    )
                }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(isSubmitting = false, snackbarMessage = mapFriendlyError(error))
                }
            }
        }
    }

    fun updateCaregiverEditPermission(
        connection: CaregiverConnection,
        canEditMemories: Boolean
    ) {
        if (_uiState.value.isSubmitting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            repository.updateCaregiverEditPermission(
                patientUid = uid,
                connection = connection,
                canEditMemories = canEditMemories
            ).onSuccess {
                val status = if (canEditMemories) "can now edit memories" else "can view and add memories only"
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        snackbarMessage = "${connection.caregiverName} $status."
                    )
                }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(isSubmitting = false, snackbarMessage = mapFriendlyError(error))
                }
            }
        }
    }

    fun updateCaregiverSchedulePermission(
        connection: CaregiverConnection,
        canManageMedicineSchedules: Boolean
    ) {
        if (_uiState.value.isSubmitting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            repository.updateCaregiverSchedulePermission(
                patientUid = uid,
                connection = connection,
                canManageMedicineSchedules = canManageMedicineSchedules
            ).onSuccess {
                val status = if (canManageMedicineSchedules) {
                    "can adjust reminder times (dosage and instructions remain locked)"
                } else {
                    "has read-only access to medicine schedules"
                }
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        snackbarMessage = "${connection.caregiverName} $status."
                    )
                }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(isSubmitting = false, snackbarMessage = mapFriendlyError(error))
                }
            }
        }
    }

    fun rejectCaregiverConnection(connection: CaregiverConnection) {
        if (_uiState.value.isSubmitting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            repository.rejectCaregiverConnection(patientUid = uid, connection = connection)
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            snackbarMessage = "Connection request from ${connection.caregiverName} declined."
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(isSubmitting = false, snackbarMessage = mapFriendlyError(error))
                    }
                }
        }
    }

    fun revokeCaregiverConnection(connection: CaregiverConnection) {
        if (_uiState.value.isSubmitting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            repository.revokeCaregiverConnection(actorUid = uid, connection = connection)
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            snackbarMessage = "Connection access has been revoked."
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(isSubmitting = false, snackbarMessage = mapFriendlyError(error))
                    }
                }
        }
    }

    fun cancelPendingConnection(connection: CaregiverConnection) {
        if (_uiState.value.isSubmitting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            repository.cancelPendingConnection(caregiverUid = uid, connection = connection)
                .onSuccess {
                    _uiState.update {
                        it.copy(isSubmitting = false, snackbarMessage = "Pending request cancelled.")
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(isSubmitting = false, snackbarMessage = mapFriendlyError(error))
                    }
                }
        }
    }

    fun updateAccountProfile(
        profile: UserProfile,
        fullName: String,
        profileImageUrl: String,
        emailVerified: Boolean,
        emergencyContactName: String,
        emergencyContactPhone: String
    ) {
        if (_uiState.value.isSubmitting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            repository.updateAccountProfile(
                profile = profile,
                fullName = fullName,
                profileImageUrl = profileImageUrl,
                emailVerified = emailVerified,
                emergencyContactName = emergencyContactName,
                emergencyContactPhone = emergencyContactPhone
            ).onSuccess {
                _uiState.update {
                    it.copy(isSubmitting = false, snackbarMessage = "Account profile saved to Cloud Firestore.")
                }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(isSubmitting = false, snackbarMessage = mapFriendlyError(error))
                }
            }
        }
    }

    fun syncEmailVerifiedStatus(verified: Boolean) {
        viewModelScope.launch {
            repository.syncEmailVerifiedStatus(uid = uid, verified = verified)
        }
    }

    fun deleteAccountDataThenAuth(
        profile: UserProfile,
        connections: List<CaregiverConnection>,
        onProceedToAuthDelete: suspend () -> Result<Unit>
    ) {
        if (_uiState.value.isSubmitting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            val cleanupResult = repository.deleteUserFirestoreRecords(profile, connections)
            if (cleanupResult.isFailure) {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        snackbarMessage = mapFriendlyError(cleanupResult.exceptionOrNull()!!)
                    )
                }
                return@launch
            }
            val authResult = onProceedToAuthDelete()
            authResult.onFailure { error ->
                _uiState.update {
                    it.copy(isSubmitting = false, snackbarMessage = mapFriendlyError(error))
                }
            }
        }
    }

    fun showMessage(message: String) {
        _uiState.update { it.copy(snackbarMessage = message) }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    private fun mapFriendlyError(error: Throwable): String {
        val firestoreError = unwrapFirestoreError(error)
        return when (firestoreError?.code) {
            FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                "Access denied by Firebase security rules. Patient consent or account ownership is required."
            FirebaseFirestoreException.Code.UNAVAILABLE ->
                "Unable to reach Cloud Firestore right now. Check your internet connection and try again."
            FirebaseFirestoreException.Code.NOT_FOUND ->
                "The requested record could not be found."
            else -> error.localizedMessage ?: "Something went wrong. Please try again."
        }
    }

    companion object {
        fun factory(
            context: Context,
            uid: String,
            authEmail: String
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                MemoryBridgeViewModel(
                    repository = MemoryBridgeRepository(context.applicationContext),
                    uid = uid,
                    authEmail = authEmail
                )
            }
        }
    }
}
