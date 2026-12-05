package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.CapturedLocation
import com.example.data.model.EmergencyContact
import com.example.data.model.SafePlace
import com.example.data.model.SafePlaceType
import com.example.data.model.SafetyPreferences
import com.example.data.model.SafetyValidation
import com.example.data.model.SosEvent
import com.example.data.model.SosStatus
import com.example.data.repository.SafetyRepository
import com.example.notifications.Stage7AlertNotifications
import com.example.utils.ForegroundLocationHelper
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SafetySosUiState(
    val patientUid: String = "",
    val patientName: String = "",
    val isPatientOwner: Boolean = true,
    val emergencyContacts: List<EmergencyContact> = emptyList(),
    val safePlaces: List<SafePlace> = emptyList(),
    val safetyPreferences: SafetyPreferences = SafetyPreferences(),
    val sosEvents: List<SosEvent> = emptyList(),
    val isLoading: Boolean = false,
    val isSubmitting: Boolean = false,
    val isCapturingLocation: Boolean = false,
    val snackbarMessage: String? = null,
    val errorMessage: String? = null
) {
    val activeSosEvent: SosEvent?
        get() = sosEvents.firstOrNull { it.isOpen }

    val activeUnacknowledgedCount: Int
        get() = sosEvents.count { it.parsedStatus == SosStatus.ACTIVE }

    val primaryContact: EmergencyContact?
        get() = emergencyContacts.firstOrNull { it.isPrimary } ?: emergencyContacts.firstOrNull()
}

class SafetySosViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = SafetyRepository(application.applicationContext)
    private val _uiState = MutableStateFlow(SafetySosUiState())
    val uiState: StateFlow<SafetySosUiState> = _uiState.asStateFlow()

    private var contactsJob: Job? = null
    private var placesJob: Job? = null
    private var prefsJob: Job? = null
    private var sosJob: Job? = null
    private var hasHydratedSosSnapshot = false
    private var lastObservedSosStatuses: Map<String, SosStatus> = emptyMap()

    fun bindScope(
        patientUid: String,
        patientName: String,
        isPatientOwner: Boolean
    ) {
        val current = _uiState.value
        if (current.patientUid == patientUid &&
            current.isPatientOwner == isPatientOwner &&
            current.patientName == patientName &&
            sosJob != null
        ) {
            return
        }

        cancelObservers()
        hasHydratedSosSnapshot = false
        lastObservedSosStatuses = emptyMap()

        if (patientUid.isBlank()) {
            _uiState.value = SafetySosUiState(isPatientOwner = isPatientOwner)
            return
        }

        _uiState.value = SafetySosUiState(
            patientUid = patientUid,
            patientName = patientName,
            isPatientOwner = isPatientOwner,
            safetyPreferences = SafetyPreferences(patientUid = patientUid),
            isLoading = true
        )

        contactsJob = viewModelScope.launch {
            repository.observeEmergencyContacts(patientUid).collect { result ->
                result.onSuccess { list ->
                    _uiState.update { it.copy(emergencyContacts = list, isLoading = false) }
                }.onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = err.localizedMessage ?: "Could not load emergency contacts."
                        )
                    }
                }
            }
        }

        placesJob = viewModelScope.launch {
            repository.observeSafePlaces(patientUid).collect { result ->
                result.onSuccess { list ->
                    _uiState.update { it.copy(safePlaces = list) }
                }.onFailure { err ->
                    _uiState.update {
                        it.copy(errorMessage = err.localizedMessage ?: "Could not load safe places.")
                    }
                }
            }
        }

        prefsJob = viewModelScope.launch {
            repository.observeSafetyPreferences(patientUid).collect { result ->
                result.onSuccess { prefs ->
                    _uiState.update { it.copy(safetyPreferences = prefs) }
                }
            }
        }

        sosJob = viewModelScope.launch {
            repository.observeSosEvents(patientUid).collect { result ->
                result.onSuccess { events ->
                    dispatchLiveSosNotifications(events, isPatientOwner)
                    _uiState.update { it.copy(sosEvents = events, isLoading = false) }
                }.onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = err.localizedMessage ?: "Could not load SOS alerts."
                        )
                    }
                }
            }
        }
    }

    private fun dispatchLiveSosNotifications(events: List<SosEvent>, isPatientOwner: Boolean) {
        val ctx = getApplication<Application>().applicationContext
        if (!hasHydratedSosSnapshot) {
            hasHydratedSosSnapshot = true
            lastObservedSosStatuses = events.associate { it.sosId to it.parsedStatus }
            // If caregiver opens app while an ACTIVE SOS is already waiting, surface alert once
            if (!isPatientOwner) {
                events.filter { it.parsedStatus == SosStatus.ACTIVE }.forEach { active ->
                    Stage7AlertNotifications.showSosAlertForCaregiver(
                        context = ctx,
                        sosId = active.sosId,
                        patientName = active.patientName.ifBlank { _uiState.value.patientName }
                    )
                }
            }
            return
        }

        events.forEach { event ->
            val previous = lastObservedSosStatuses[event.sosId]
            if (!isPatientOwner && event.parsedStatus == SosStatus.ACTIVE && previous != SosStatus.ACTIVE) {
                Stage7AlertNotifications.showSosAlertForCaregiver(
                    context = ctx,
                    sosId = event.sosId,
                    patientName = event.patientName.ifBlank { _uiState.value.patientName }
                )
            }
            if (isPatientOwner && event.parsedStatus == SosStatus.ACKNOWLEDGED && previous != SosStatus.ACKNOWLEDGED) {
                Stage7AlertNotifications.showSosAcknowledgedForPatient(
                    context = ctx,
                    sosId = event.sosId,
                    caregiverName = event.acknowledgedByName.ifBlank { "Your caregiver" }
                )
            }
        }
        lastObservedSosStatuses = events.associate { it.sosId to it.parsedStatus }
    }

    // --- Emergency Contacts Actions ---

    fun saveEmergencyContact(
        existing: EmergencyContact?,
        name: String,
        relationship: String,
        phoneNumber: String,
        email: String,
        setAsPrimary: Boolean,
        onComplete: () -> Unit = {}
    ) {
        val state = _uiState.value
        if (!state.isPatientOwner || state.patientUid.isBlank()) return
        val validationError = SafetyValidation.validateEmergencyContact(name, relationship, phoneNumber, email)
        if (validationError != null) {
            _uiState.update { it.copy(snackbarMessage = validationError) }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            repository.saveEmergencyContact(
                patientUid = state.patientUid,
                existing = existing,
                allContacts = state.emergencyContacts,
                name = name,
                relationship = relationship,
                phoneNumber = phoneNumber,
                email = email,
                setAsPrimary = setAsPrimary
            ).onSuccess {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        snackbarMessage = if (existing == null) "Emergency contact saved." else "Emergency contact updated."
                    )
                }
                onComplete()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        snackbarMessage = err.localizedMessage ?: "Failed to save emergency contact."
                    )
                }
            }
        }
    }

    fun setPrimaryContact(contact: EmergencyContact) {
        val state = _uiState.value
        if (!state.isPatientOwner) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            repository.setPrimaryContact(contact, state.emergencyContacts)
                .onSuccess {
                    _uiState.update {
                        it.copy(isSubmitting = false, snackbarMessage = "${contact.name} is now your Primary Emergency Contact.")
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(isSubmitting = false, snackbarMessage = err.localizedMessage ?: "Could not update primary contact.")
                    }
                }
        }
    }

    fun deleteEmergencyContact(contact: EmergencyContact) {
        if (!_uiState.value.isPatientOwner) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            repository.deleteEmergencyContact(contact.contactId)
                .onSuccess {
                    _uiState.update {
                        it.copy(isSubmitting = false, snackbarMessage = "Removed ${contact.name} from emergency contacts.")
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(isSubmitting = false, snackbarMessage = err.localizedMessage ?: "Could not delete contact.")
                    }
                }
        }
    }

    // --- Safety & Privacy Preferences ---

    fun updateSafetyPreferences(
        sosNotifyCaregiverUids: List<String> = _uiState.value.safetyPreferences.sosNotifyCaregiverUids,
        shareLocationOnSos: Boolean = _uiState.value.safetyPreferences.shareLocationOnSos,
        saveVoiceHistory: Boolean = _uiState.value.safetyPreferences.saveVoiceHistory,
        allowAiAssistant: Boolean = _uiState.value.safetyPreferences.allowAiAssistant,
        confirmationText: String? = null
    ) {
        val state = _uiState.value
        if (!state.isPatientOwner || state.patientUid.isBlank()) return
        val updated = SafetyPreferences(
            patientUid = state.patientUid,
            sosNotifyCaregiverUids = sosNotifyCaregiverUids,
            shareLocationOnSos = shareLocationOnSos,
            saveVoiceHistory = saveVoiceHistory,
            allowAiAssistant = allowAiAssistant,
            updatedAt = System.currentTimeMillis()
        )
        _uiState.update { it.copy(safetyPreferences = updated) }
        viewModelScope.launch {
            repository.saveSafetyPreferences(updated)
                .onSuccess {
                    if (!confirmationText.isNullOrBlank()) {
                        _uiState.update { it.copy(snackbarMessage = confirmationText) }
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(snackbarMessage = err.localizedMessage ?: "Could not save privacy setting.")
                    }
                }
        }
    }

    // --- Safe Places CRUD ---

    fun captureCurrentLocationForForm(onCaptured: (CapturedLocation?) -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isCapturingLocation = true) }
            val captured = ForegroundLocationHelper.captureCurrentLocationOnce(
                getApplication<Application>().applicationContext
            )
            _uiState.update {
                it.copy(
                    isCapturingLocation = false,
                    snackbarMessage = if (captured != null) {
                        "Current location captured."
                    } else {
                        "Location unavailable right now. You can enter the address manually."
                    }
                )
            }
            onCaptured(captured)
        }
    }

    fun saveSafePlace(
        existing: SafePlace?,
        placeName: String,
        placeType: SafePlaceType,
        address: String,
        latitude: Double?,
        longitude: Double?,
        notes: String,
        onComplete: () -> Unit = {}
    ) {
        val state = _uiState.value
        if (!state.isPatientOwner || state.patientUid.isBlank()) return
        val validationError = SafetyValidation.validateSafePlace(placeName, address, latitude, longitude)
        if (validationError != null) {
            _uiState.update { it.copy(snackbarMessage = validationError) }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            repository.saveSafePlace(
                patientUid = state.patientUid,
                existing = existing,
                placeName = placeName,
                placeType = placeType,
                address = address,
                latitude = latitude,
                longitude = longitude,
                notes = notes
            ).onSuccess {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        snackbarMessage = if (existing == null) "Safe Place saved." else "Safe Place updated."
                    )
                }
                onComplete()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        snackbarMessage = err.localizedMessage ?: "Could not save Safe Place."
                    )
                }
            }
        }
    }

    fun deleteSafePlace(place: SafePlace) {
        if (!_uiState.value.isPatientOwner) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            repository.deleteSafePlace(place.placeId)
                .onSuccess {
                    _uiState.update {
                        it.copy(isSubmitting = false, snackbarMessage = "Deleted ${place.placeName}.")
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(isSubmitting = false, snackbarMessage = err.localizedMessage ?: "Could not delete Safe Place.")
                    }
                }
        }
    }

    // --- Emergency SOS Lifecycle ---

    fun activateEmergencySos(
        allConsentedCaregiverUids: List<String>,
        notes: String = ""
    ) {
        val state = _uiState.value
        if (!state.isPatientOwner || state.patientUid.isBlank()) return

        if (!SafetyValidation.canActivateNewSos(state.sosEvents, System.currentTimeMillis())) {
            _uiState.update {
                it.copy(snackbarMessage = "An SOS alert is already active. You can view its status or call an emergency contact below.")
            }
            return
        }

        val configuredUids = state.safetyPreferences.sosNotifyCaregiverUids
            .filter { it in allConsentedCaregiverUids }
        val targetCaregivers = configuredUids.ifEmpty { allConsentedCaregiverUids }

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }

            // Consent-based foreground-only location capture; NEVER blocks SOS if unavailable
            val location = if (state.safetyPreferences.shareLocationOnSos) {
                ForegroundLocationHelper.captureCurrentLocationOnce(
                    context = getApplication<Application>().applicationContext,
                    timeoutMs = 5_000L
                )
            } else {
                null
            }

            repository.activateSosEvent(
                patientUid = state.patientUid,
                patientName = state.patientName,
                notifiedCaregiverUids = targetCaregivers,
                capturedLocation = location,
                notes = notes
            ).onSuccess {
                val locInfo = if (location != null) " with current location attached" else ""
                val caregiverInfo = if (targetCaregivers.isEmpty()) {
                    " Please use Emergency Contacts below to call directly."
                } else {
                    " ${targetCaregivers.size} authorized caregiver${if (targetCaregivers.size == 1) "" else "s"} notified."
                }
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        snackbarMessage = "Emergency SOS activated$locInfo.$caregiverInfo"
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        snackbarMessage = err.localizedMessage ?: "Could not send SOS alert. Please call your emergency contact directly."
                    )
                }
            }
        }
    }

    fun cancelOrResolveSosByPatient(
        event: SosEvent,
        newStatus: SosStatus,
        notes: String = event.notes
    ) {
        val state = _uiState.value
        if (!state.isPatientOwner) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            repository.updateSosStatusByPatient(
                sosId = event.sosId,
                patientUid = state.patientUid,
                newStatus = newStatus,
                notes = notes
            ).onSuccess {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        snackbarMessage = if (newStatus == SosStatus.CANCELLED) "SOS alert cancelled." else "SOS marked as resolved."
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(isSubmitting = false, snackbarMessage = err.localizedMessage ?: "Could not update SOS status.")
                }
            }
        }
    }

    fun acknowledgeSosByCaregiver(
        event: SosEvent,
        caregiverUid: String,
        caregiverName: String,
        notes: String = event.notes
    ) {
        if (_uiState.value.isPatientOwner) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            repository.acknowledgeSosByCaregiver(
                event = event,
                caregiverUid = caregiverUid,
                caregiverName = caregiverName,
                notes = notes
            ).onSuccess {
                _uiState.update {
                    it.copy(isSubmitting = false, snackbarMessage = "SOS acknowledged. Patient has been notified.")
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(isSubmitting = false, snackbarMessage = err.localizedMessage ?: "Could not acknowledge SOS.")
                }
            }
        }
    }

    fun resolveSosByCaregiver(
        event: SosEvent,
        caregiverUid: String,
        caregiverName: String,
        notes: String = event.notes
    ) {
        if (_uiState.value.isPatientOwner) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            repository.resolveSosByCaregiver(
                event = event,
                caregiverUid = caregiverUid,
                caregiverName = caregiverName,
                notes = notes
            ).onSuccess {
                _uiState.update {
                    it.copy(isSubmitting = false, snackbarMessage = "SOS alert marked as resolved.")
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(isSubmitting = false, snackbarMessage = err.localizedMessage ?: "Could not resolve SOS.")
                }
            }
        }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null, errorMessage = null) }
    }

    private fun cancelObservers() {
        contactsJob?.cancel()
        placesJob?.cancel()
        prefsJob?.cancel()
        sosJob?.cancel()
        contactsJob = null
        placesJob = null
        prefsJob = null
        sosJob = null
    }

    override fun onCleared() {
        super.onCleared()
        cancelObservers()
    }
}
