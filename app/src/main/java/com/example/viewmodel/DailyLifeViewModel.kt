package com.example.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.CalendarEvent
import com.example.data.model.CareNotificationType
import com.example.data.model.DailyRoutine
import com.example.data.model.DiaryEntry
import com.example.data.model.EntryPrivacy
import com.example.data.model.EventCategory
import com.example.data.model.MoodLevel
import com.example.data.model.MoodRecord
import com.example.data.model.RoutineLog
import com.example.data.model.RoutineLogStatus
import com.example.data.repository.DailyLifeRepository
import com.example.data.repository.FirebasePhotoStorageRepository
import com.example.data.repository.MedicineRepository
import com.example.notifications.DailyLifeAlarmScheduler
import com.example.notifications.DailyLifeScheduleCalculator
import com.example.utils.ValidationUtils
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DailyLifeUiState(
    val activePatientUid: String = "",
    val activePatientName: String = "",
    val isPatientOwner: Boolean = true,
    val diaryEntries: List<DiaryEntry> = emptyList(),
    val routines: List<DailyRoutine> = emptyList(),
    val routineLogs: List<RoutineLog> = emptyList(),
    val moodRecords: List<MoodRecord> = emptyList(),
    val events: List<CalendarEvent> = emptyList(),
    val isLoading: Boolean = false,
    val isSubmitting: Boolean = false,
    val uploadProgress: Float? = null,
    val isOfflineCached: Boolean = false,
    val hasPendingWrites: Boolean = false,
    val errorMessage: String? = null,
    val statusMessage: String? = null
)

/**
 * Coordinates Stage 5 real-time Firestore streams (Personal Diary, Daily Routines,
 * Routine Completion Logs, Mood Tracker, and Calendar Events), enforces privacy queries
 * for caregivers, uploads diary photos, sends event update notifications, and keeps
 * Android AlarmManager routine & event reminders synchronized on Patient devices.
 */
class DailyLifeViewModel(application: Application) : AndroidViewModel(application) {
    private val repo = DailyLifeRepository(application)
    private val photoStorage = FirebasePhotoStorageRepository(application)
    private val medicineRepo = MedicineRepository(application)
    private val alarmScheduler = DailyLifeAlarmScheduler(application)

    private val _uiState = MutableStateFlow(DailyLifeUiState())
    val uiState: StateFlow<DailyLifeUiState> = _uiState.asStateFlow()

    private var boundKey: String = ""
    private var observerJobs: MutableList<Job> = mutableListOf()

    fun bindPatientScope(
        patientUid: String,
        patientName: String,
        isPatientOwner: Boolean
    ) {
        val nextKey = "$patientUid|$isPatientOwner"
        if (nextKey == boundKey && observerJobs.isNotEmpty()) {
            _uiState.update { it.copy(activePatientName = patientName) }
            return
        }
        boundKey = nextKey
        clearObservers()

        if (patientUid.isBlank()) {
            _uiState.value = DailyLifeUiState()
            return
        }

        _uiState.update {
            it.copy(
                activePatientUid = patientUid,
                activePatientName = patientName,
                isPatientOwner = isPatientOwner,
                isLoading = true,
                errorMessage = null
            )
        }

        observerJobs += viewModelScope.launch {
            repo.observeDiaryEntries(patientUid, isPatientOwner)
                .catch { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = err.localizedMessage ?: "Unable to load diary entries."
                        )
                    }
                }
                .collect { snap ->
                    _uiState.update {
                        it.copy(
                            diaryEntries = snap.items,
                            isLoading = false,
                            isOfflineCached = snap.isFromCache,
                            hasPendingWrites = snap.hasPendingWrites
                        )
                    }
                }
        }

        observerJobs += viewModelScope.launch {
            repo.observeRoutines(patientUid)
                .catch { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = err.localizedMessage ?: "Unable to load daily routines."
                        )
                    }
                }
                .collect { snap ->
                    _uiState.update {
                        it.copy(
                            routines = snap.items,
                            isLoading = false
                        )
                    }
                    if (isPatientOwner) {
                        alarmScheduler.syncRoutines(patientUid, snap.items)
                    }
                }
        }

        observerJobs += viewModelScope.launch {
            repo.observeRoutineLogs(patientUid)
                .catch { err ->
                    _uiState.update {
                        it.copy(
                            errorMessage = err.localizedMessage ?: "Unable to load routine history."
                        )
                    }
                }
                .collect { snap ->
                    _uiState.update { it.copy(routineLogs = snap.items) }
                }
        }

        observerJobs += viewModelScope.launch {
            repo.observeMoodRecords(patientUid, isPatientOwner)
                .catch { err ->
                    _uiState.update {
                        it.copy(
                            errorMessage = err.localizedMessage ?: "Unable to load mood history."
                        )
                    }
                }
                .collect { snap ->
                    _uiState.update { it.copy(moodRecords = snap.items) }
                }
        }

        observerJobs += viewModelScope.launch {
            repo.observeEvents(patientUid)
                .catch { err ->
                    _uiState.update {
                        it.copy(
                            errorMessage = err.localizedMessage ?: "Unable to load calendar events."
                        )
                    }
                }
                .collect { snap ->
                    _uiState.update { it.copy(events = snap.items) }
                    if (isPatientOwner) {
                        alarmScheduler.syncEvents(patientUid, snap.items)
                    }
                }
        }
    }

    // =========================================================================
    // 1. Personal Diary Actions (Patient-Only)
    // =========================================================================

    fun saveDiaryEntry(
        existing: DiaryEntry?,
        title: String,
        content: String,
        entryDateMillis: Long,
        privacy: EntryPrivacy,
        keptPhotoUrls: List<String>,
        keptStoragePaths: List<String>,
        removedStoragePaths: List<String>,
        newPhotoUris: List<Uri>,
        onSuccess: (String) -> Unit
    ) {
        val state = _uiState.value
        val patientUid = state.activePatientUid
        if (patientUid.isBlank() || !state.isPatientOwner) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(isSubmitting = true, errorMessage = null, statusMessage = null, uploadProgress = null)
            }
            val entryId = existing?.resolvedId?.ifBlank { repo.newDiaryEntryId() } ?: repo.newDiaryEntryId()
            val finalUrls = keptPhotoUrls.toMutableList()
            val finalPaths = keptStoragePaths.toMutableList()
            val uploadedPaths = mutableListOf<String>()

            if (newPhotoUris.isNotEmpty()) {
                val total = newPhotoUris.size
                for ((index, uri) in newPhotoUris.withIndex()) {
                    val uploadResult = photoStorage.uploadDiaryPhoto(
                        patientUid = patientUid,
                        entryId = entryId,
                        uri = uri
                    ) { pct ->
                        val overall = (index + pct) / total.toFloat()
                        _uiState.update { it.copy(uploadProgress = overall.coerceIn(0f, 1f)) }
                    }
                    if (uploadResult.isFailure) {
                        photoStorage.deleteStoragePaths(uploadedPaths)
                        _uiState.update {
                            it.copy(
                                isSubmitting = false,
                                uploadProgress = null,
                                errorMessage = uploadResult.exceptionOrNull()?.message
                                    ?: "Unable to upload diary photograph."
                            )
                        }
                        return@launch
                    }
                    val uploaded = uploadResult.getOrThrow()
                    finalUrls.add(uploaded.downloadUrl)
                    finalPaths.add(uploaded.storagePath)
                    uploadedPaths.add(uploaded.storagePath)
                }
            }

            val writeResult = if (existing == null) {
                repo.createDiaryEntry(
                    entryId = entryId,
                    patientUid = patientUid,
                    title = title,
                    content = content,
                    imageUrls = finalUrls,
                    storagePaths = finalPaths,
                    entryDateMillis = entryDateMillis,
                    privacy = privacy
                )
            } else {
                repo.updateDiaryEntry(
                    entryId = entryId,
                    title = title,
                    content = content,
                    imageUrls = finalUrls,
                    storagePaths = finalPaths,
                    entryDateMillis = entryDateMillis,
                    privacy = privacy
                )
            }

            if (writeResult.isSuccess) {
                if (removedStoragePaths.isNotEmpty()) {
                    photoStorage.deleteStoragePaths(removedStoragePaths)
                }
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        uploadProgress = null,
                        statusMessage = if (existing == null) {
                            "Diary entry saved."
                        } else {
                            "Diary entry updated."
                        }
                    )
                }
                onSuccess(entryId)
            } else {
                photoStorage.deleteStoragePaths(uploadedPaths)
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        uploadProgress = null,
                        errorMessage = writeResult.exceptionOrNull()?.message ?: "Could not save diary entry."
                    )
                }
            }
        }
    }

    fun updateDiaryPrivacy(entry: DiaryEntry, privacy: EntryPrivacy) {
        if (!_uiState.value.isPatientOwner) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, statusMessage = null) }
            val result = repo.updateDiaryPrivacy(entry.resolvedId, privacy)
            _uiState.update {
                if (result.isSuccess) {
                    it.copy(
                        isSubmitting = false,
                        statusMessage = if (privacy == EntryPrivacy.SHARED_WITH_CAREGIVER) {
                            "Entry shared with your connected caregivers."
                        } else {
                            "Sharing revoked. This entry is now strictly private."
                        }
                    )
                } else {
                    it.copy(
                        isSubmitting = false,
                        errorMessage = result.exceptionOrNull()?.message ?: "Could not update privacy setting."
                    )
                }
            }
        }
    }

    fun deleteDiaryEntry(entry: DiaryEntry, onSuccess: () -> Unit) {
        if (!_uiState.value.isPatientOwner) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, statusMessage = null) }
            val result = repo.deleteDiaryEntry(entry.resolvedId)
            if (result.isSuccess) {
                if (entry.storagePaths.isNotEmpty()) {
                    photoStorage.deleteStoragePaths(entry.storagePaths)
                }
                _uiState.update {
                    it.copy(isSubmitting = false, statusMessage = "Diary entry deleted.")
                }
                onSuccess()
            } else {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        errorMessage = result.exceptionOrNull()?.message ?: "Could not delete diary entry."
                    )
                }
            }
        }
    }

    // =========================================================================
    // 2. Daily Routines & Completion Logging (Patient CRUD; Caregiver Read-Only)
    // =========================================================================

    fun saveRoutine(
        existing: DailyRoutine?,
        title: String,
        description: String,
        iconKey: String,
        scheduledTime: String,
        recurringDays: List<Int>,
        isActive: Boolean,
        onSuccess: () -> Unit
    ) {
        val state = _uiState.value
        val patientUid = state.activePatientUid
        if (patientUid.isBlank() || !state.isPatientOwner) return

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, statusMessage = null) }
            val routineId = existing?.resolvedId?.ifBlank { repo.newRoutineId() } ?: repo.newRoutineId()
            val result = if (existing == null) {
                repo.createRoutine(
                    routineId = routineId,
                    patientUid = patientUid,
                    title = title,
                    description = description,
                    iconKey = iconKey,
                    scheduledTime = scheduledTime,
                    recurringDays = recurringDays,
                    isActive = isActive
                )
            } else {
                repo.updateRoutine(
                    routineId = routineId,
                    title = title,
                    description = description,
                    iconKey = iconKey,
                    scheduledTime = scheduledTime,
                    recurringDays = recurringDays,
                    isActive = isActive
                )
            }

            if (result.isSuccess) {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        statusMessage = if (existing == null) {
                            "Daily activity added and reminder scheduled."
                        } else {
                            "Daily activity updated."
                        }
                    )
                }
                onSuccess()
            } else {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        errorMessage = result.exceptionOrNull()?.message ?: "Could not save activity."
                    )
                }
            }
        }
    }

    fun deleteRoutine(routine: DailyRoutine, onSuccess: () -> Unit) {
        if (!_uiState.value.isPatientOwner) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, statusMessage = null) }
            val result = repo.deleteRoutine(routine.resolvedId)
            if (result.isSuccess) {
                _uiState.update {
                    it.copy(isSubmitting = false, statusMessage = "${routine.title} removed from routines.")
                }
                onSuccess()
            } else {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        errorMessage = result.exceptionOrNull()?.message ?: "Could not delete routine."
                    )
                }
            }
        }
    }

    fun markRoutineStatus(
        routine: DailyRoutine,
        scheduledMillis: Long,
        status: RoutineLogStatus
    ) {
        val state = _uiState.value
        val patientUid = state.activePatientUid
        if (patientUid.isBlank() || !state.isPatientOwner) return

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, statusMessage = null) }
            if (status == RoutineLogStatus.SNOOZED) {
                alarmScheduler.scheduleRoutineSnooze(
                    routineId = routine.resolvedId,
                    patientUid = patientUid,
                    title = routine.title,
                    description = routine.description,
                    timeToken = routine.scheduledTime,
                    originalScheduledMillis = scheduledMillis,
                    snoozeMinutes = 10
                )
            } else if (status == RoutineLogStatus.COMPLETED) {
                alarmScheduler.cancelRoutineSnooze(routine.resolvedId, scheduledMillis)
            }

            val result = repo.logRoutineStatus(
                routineId = routine.resolvedId,
                routineTitle = routine.title,
                patientUid = patientUid,
                scheduledMillis = scheduledMillis,
                status = status
            )
            _uiState.update {
                if (result.isSuccess) {
                    it.copy(
                        isSubmitting = false,
                        statusMessage = when (status) {
                            RoutineLogStatus.COMPLETED -> "Marked ${routine.title} as completed."
                            RoutineLogStatus.SNOOZED -> "We will remind you again in 10 minutes."
                            RoutineLogStatus.SKIPPED -> "Marked ${routine.title} as skipped."
                        }
                    )
                } else {
                    it.copy(
                        isSubmitting = false,
                        errorMessage = result.exceptionOrNull()?.message ?: "Could not record routine progress."
                    )
                }
            }
        }
    }

    // =========================================================================
    // 3. Mood Tracker Actions (Patient-Only)
    // =========================================================================

    fun saveMoodRecord(
        mood: MoodLevel,
        note: String,
        privacy: EntryPrivacy,
        onSuccess: () -> Unit
    ) {
        val state = _uiState.value
        val patientUid = state.activePatientUid
        if (patientUid.isBlank() || !state.isPatientOwner) return

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, statusMessage = null) }
            val moodId = repo.newMoodRecordId()
            val result = repo.logMoodRecord(
                moodId = moodId,
                patientUid = patientUid,
                mood = mood,
                note = note,
                moodDateMillis = System.currentTimeMillis(),
                privacy = privacy
            )
            if (result.isSuccess) {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        statusMessage = "Mood check-in saved (${mood.displayLabel})."
                    )
                }
                onSuccess()
            } else {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        errorMessage = result.exceptionOrNull()?.message ?: "Could not save mood check-in."
                    )
                }
            }
        }
    }

    fun updateMoodPrivacy(record: MoodRecord, privacy: EntryPrivacy) {
        if (!_uiState.value.isPatientOwner) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, statusMessage = null) }
            val result = repo.updateMoodPrivacy(record.resolvedId, privacy)
            _uiState.update {
                if (result.isSuccess) {
                    it.copy(
                        isSubmitting = false,
                        statusMessage = if (privacy == EntryPrivacy.SHARED_WITH_CAREGIVER) {
                            "Mood record shared with your caregivers."
                        } else {
                            "Mood record set back to Private."
                        }
                    )
                } else {
                    it.copy(
                        isSubmitting = false,
                        errorMessage = result.exceptionOrNull()?.message ?: "Could not update mood privacy."
                    )
                }
            }
        }
    }

    fun deleteMoodRecord(record: MoodRecord) {
        if (!_uiState.value.isPatientOwner) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, statusMessage = null) }
            val result = repo.deleteMoodRecord(record.resolvedId)
            _uiState.update {
                if (result.isSuccess) {
                    it.copy(isSubmitting = false, statusMessage = "Mood check-in deleted.")
                } else {
                    it.copy(
                        isSubmitting = false,
                        errorMessage = result.exceptionOrNull()?.message ?: "Could not delete mood check-in."
                    )
                }
            }
        }
    }

    // =========================================================================
    // 4. Calendar & Events (Patient + Consented Caregiver)
    // =========================================================================

    fun saveEvent(
        existing: CalendarEvent?,
        title: String,
        description: String,
        category: EventCategory,
        eventDateMillis: Long,
        startTime: String,
        endTime: String,
        location: String,
        reminderMinutesBefore: Int,
        actorUid: String,
        actorName: String,
        consentedCaregiverUids: List<String>,
        onSuccess: (String) -> Unit
    ) {
        val state = _uiState.value
        val patientUid = state.activePatientUid
        if (patientUid.isBlank() || actorUid.isBlank()) return

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, statusMessage = null) }
            val eventId = existing?.resolvedId?.ifBlank { repo.newEventId() } ?: repo.newEventId()
            val reminderMillis = DailyLifeScheduleCalculator.computeEventReminderMillis(
                eventDateMillis = eventDateMillis,
                startTimeToken = startTime,
                reminderMinutesBefore = reminderMinutesBefore
            )

            val result = if (existing == null) {
                repo.createEvent(
                    eventId = eventId,
                    patientUid = patientUid,
                    title = title,
                    description = description,
                    category = category,
                    eventDateMillis = eventDateMillis,
                    startTime = startTime,
                    endTime = endTime,
                    location = location,
                    reminderMillis = reminderMillis,
                    reminderMinutesBefore = reminderMinutesBefore,
                    createdByUid = actorUid,
                    createdByName = actorName
                )
            } else {
                repo.updateEvent(
                    eventId = eventId,
                    title = title,
                    description = description,
                    category = category,
                    eventDateMillis = eventDateMillis,
                    startTime = startTime,
                    endTime = endTime,
                    location = location,
                    reminderMillis = reminderMillis,
                    reminderMinutesBefore = reminderMinutesBefore
                )
            }

            if (result.isSuccess) {
                val nowMillis = System.currentTimeMillis()
                val formattedDate = ValidationUtils.formatDateMillis(eventDateMillis)
                val formattedTime = ValidationUtils.formatTime12Hour(startTime)
                val verb = if (existing == null) "added" else "updated"

                // Notify authorized caregivers (if Patient saved) or Patient (if Caregiver saved)
                if (state.isPatientOwner) {
                    consentedCaregiverUids.forEach { caregiverUid ->
                        medicineRepo.createCareNotificationIfAbsent(
                            targetUserUid = caregiverUid,
                            patientUid = patientUid,
                            type = CareNotificationType.EVENT_UPDATE,
                            title = if (existing == null) "New Calendar Event" else "Calendar Event Updated",
                            message = "${actorName.ifBlank { "Patient" }} $verb \"${title.trim()}\" on $formattedDate at $formattedTime.",
                            relatedMedicineId = eventId,
                            dedupKeyMillis = nowMillis
                        )
                    }
                } else {
                    medicineRepo.createCareNotificationIfAbsent(
                        targetUserUid = patientUid,
                        patientUid = patientUid,
                        type = CareNotificationType.EVENT_UPDATE,
                        title = if (existing == null) "Caregiver Added Event" else "Caregiver Updated Event",
                        message = "${actorName.ifBlank { "Your caregiver" }} $verb \"${title.trim()}\" on $formattedDate at $formattedTime.",
                        relatedMedicineId = eventId,
                        dedupKeyMillis = nowMillis
                    )
                }

                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        statusMessage = if (existing == null) {
                            "Event saved to calendar."
                        } else {
                            "Event updated."
                        }
                    )
                }
                onSuccess(eventId)
            } else {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        errorMessage = result.exceptionOrNull()?.message ?: "Could not save event."
                    )
                }
            }
        }
    }

    fun deleteEvent(event: CalendarEvent, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, statusMessage = null) }
            val result = repo.deleteEvent(event.resolvedId)
            if (result.isSuccess) {
                _uiState.update {
                    it.copy(isSubmitting = false, statusMessage = "Event deleted from calendar.")
                }
                onSuccess()
            } else {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        errorMessage = result.exceptionOrNull()?.message ?: "Could not delete event."
                    )
                }
            }
        }
    }

    fun cancelAllLocalAlarms() {
        alarmScheduler.cancelAllScheduledAlarms()
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, statusMessage = null) }
    }

    private fun clearObservers() {
        observerJobs.forEach { it.cancel() }
        observerJobs.clear()
    }

    override fun onCleared() {
        clearObservers()
        super.onCleared()
    }
}
