package com.example.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.model.CareNotification
import com.example.data.model.CareNotificationType
import com.example.data.model.MedicineFrequency
import com.example.data.model.MedicineItem
import com.example.data.model.MedicineLog
import com.example.data.model.MedicineLogStatus
import com.example.data.model.ReminderSettings
import com.example.data.model.ScheduledDoseItem
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.data.repository.FirebasePhotoStorageRepository
import com.example.data.repository.MedicineRepository
import com.example.firebase.unwrapFirestoreError
import com.example.notifications.MedicineAlarmScheduler
import com.example.notifications.MedicineNotificationHelper
import com.example.notifications.MedicineScheduleCalculator
import com.example.utils.ValidationUtils
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MedicineUiState(
    val patientUid: String = "",
    val medicines: List<MedicineItem> = emptyList(),
    val logs: List<MedicineLog> = emptyList(),
    val notifications: List<CareNotification> = emptyList(),
    val reminderSettings: ReminderSettings = ReminderSettings(),
    val isLoading: Boolean = false,
    val isOfflineCache: Boolean = false,
    val hasPendingWrites: Boolean = false,
    val isSubmitting: Boolean = false,
    val uploadProgress: Float? = null,
    val scheduledAlarmCount: Int = 0,
    val snackbarMessage: String? = null
) {
    val unreadNotificationCount: Int
        get() = notifications.count { !it.isRead }
}

/**
 * Coordinates Stage 4 Medicine Management, Smart Android Reminders, Medicine History Logs,
 * and Caregiver Monitoring/Notifications.
 */
class MedicineViewModel(
    private val appContext: Context,
    private val medicineRepo: MedicineRepository,
    private val storageRepo: FirebasePhotoStorageRepository,
    private val alarmScheduler: MedicineAlarmScheduler,
    private val currentUserUid: String
) : ViewModel() {

    private val _uiState = MutableStateFlow(MedicineUiState())
    val uiState: StateFlow<MedicineUiState> = _uiState.asStateFlow()

    private var observedPatientUid: String = ""
    private var observedRole: UserRole? = null
    private var observedPatientName: String = ""
    private var observedCaregiverUids: List<String> = emptyList()

    private var medicinesJob: Job? = null
    private var logsJob: Job? = null
    private var settingsJob: Job? = null
    private var notificationsJob: Job? = null

    private val seenUnreadNotificationIds = mutableSetOf<String>()
    private var initialNotificationLoadComplete = false

    init {
        startObservingUserNotifications()
    }

    private fun startObservingUserNotifications() {
        notificationsJob?.cancel()
        if (currentUserUid.isBlank()) return
        notificationsJob = viewModelScope.launch {
            medicineRepo.observeNotificationsForUser(currentUserUid)
                .catch { error ->
                    showMessage(mapFriendlyError(error))
                }
                .collect { items ->
                    if (!initialNotificationLoadComplete) {
                        items.filter { !it.isRead }.forEach { seenUnreadNotificationIds += it.resolvedId }
                        initialNotificationLoadComplete = true
                    } else {
                        items.filter { !it.isRead && it.resolvedId !in seenUnreadNotificationIds }.forEach { fresh ->
                            seenUnreadNotificationIds += fresh.resolvedId
                            MedicineNotificationHelper.showCaregiverAlertNotification(
                                context = appContext,
                                notificationKey = fresh.resolvedId,
                                title = fresh.title,
                                message = fresh.message
                            )
                        }
                    }
                    _uiState.update { it.copy(notifications = items) }
                }
        }
    }

    /**
     * Binds real-time listeners for the active Patient (or authorized Caregiver's selected Patient)
     * and synchronizes real Android AlarmManager reminders on Patient devices.
     */
    fun bindPatientScope(
        patientUid: String,
        role: UserRole?,
        patientName: String,
        consentedCaregiverUids: List<String>
    ) {
        observedRole = role
        observedPatientName = patientName
        observedCaregiverUids = consentedCaregiverUids.distinct()

        if (patientUid.isBlank()) {
            observedPatientUid = ""
            medicinesJob?.cancel()
            logsJob?.cancel()
            settingsJob?.cancel()
            _uiState.update {
                it.copy(
                    patientUid = "",
                    medicines = emptyList(),
                    logs = emptyList(),
                    reminderSettings = ReminderSettings(),
                    isLoading = false
                )
            }
            return
        }

        if (patientUid == observedPatientUid) {
            if (role == UserRole.PATIENT) {
                syncPatientAlarmsIfApplicable()
            }
            return
        }

        observedPatientUid = patientUid
        medicinesJob?.cancel()
        logsJob?.cancel()
        settingsJob?.cancel()
        _uiState.update { it.copy(patientUid = patientUid, isLoading = true) }

        medicinesJob = viewModelScope.launch {
            medicineRepo.observeMedicines(patientUid)
                .catch { error ->
                    _uiState.update { it.copy(isLoading = false, snackbarMessage = mapFriendlyError(error)) }
                }
                .collect { snapshot ->
                    _uiState.update {
                        it.copy(
                            medicines = snapshot.items,
                            isOfflineCache = snapshot.isFromCache,
                            hasPendingWrites = snapshot.hasPendingWrites,
                            isLoading = false
                        )
                    }
                    syncPatientAlarmsIfApplicable()
                }
        }

        logsJob = viewModelScope.launch {
            medicineRepo.observeMedicineLogs(patientUid)
                .catch { error ->
                    showMessage(mapFriendlyError(error))
                }
                .collect { snapshot ->
                    _uiState.update { it.copy(logs = snapshot.items) }
                }
        }

        settingsJob = viewModelScope.launch {
            medicineRepo.observeReminderSettings(patientUid)
                .catch { /* keep default settings on transient error */ }
                .collect { settings ->
                    _uiState.update { it.copy(reminderSettings = settings) }
                    syncPatientAlarmsIfApplicable()
                }
        }
    }

    private fun syncPatientAlarmsIfApplicable() {
        if (observedRole != UserRole.PATIENT || observedPatientUid.isBlank()) return
        val state = _uiState.value
        val count = alarmScheduler.syncPatientAlarms(
            patientUid = observedPatientUid,
            patientName = observedPatientName,
            medicines = state.medicines,
            settings = state.reminderSettings,
            consentedCaregiverUids = observedCaregiverUids
        )
        _uiState.update { it.copy(scheduledAlarmCount = count) }
    }

    fun resyncAlarmsNow() {
        if (observedRole != UserRole.PATIENT || observedPatientUid.isBlank()) return
        syncPatientAlarmsIfApplicable()
        showMessage("Medicine reminders refreshed (${_uiState.value.scheduledAlarmCount} active alarms).")
    }

    fun saveMedicineByPatient(
        patientProfile: UserProfile,
        existing: MedicineItem?,
        medicineName: String,
        dosage: String,
        instructions: String,
        frequency: MedicineFrequency,
        reminderTimes: List<String>,
        selectedDays: List<Int>,
        startDateMillis: Long,
        endDateMillis: Long?,
        notes: String,
        isActive: Boolean,
        newPhotoUri: Uri?,
        removeExistingPhoto: Boolean,
        onComplete: () -> Unit
    ) {
        if (_uiState.value.isSubmitting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, uploadProgress = null) }

            val medicineId = existing?.resolvedId?.ifBlank { medicineRepo.newMedicineId() }
                ?: medicineRepo.newMedicineId()

            var finalImageUrl = if (removeExistingPhoto) "" else existing?.imageUrl.orEmpty()
            var finalStoragePath = if (removeExistingPhoto) "" else existing?.storagePath.orEmpty()
            var newlyUploadedPath = ""

            if (newPhotoUri != null) {
                val upload = storageRepo.uploadMedicinePhoto(
                    patientUid = patientProfile.uid,
                    medicineId = medicineId,
                    uri = newPhotoUri,
                    onProgress = { progress ->
                        _uiState.update { it.copy(uploadProgress = progress) }
                    }
                )
                if (upload.isFailure) {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            uploadProgress = null,
                            snackbarMessage = upload.exceptionOrNull()?.localizedMessage
                                ?: "Unable to upload medicine photo."
                        )
                    }
                    return@launch
                }
                val uploaded = upload.getOrThrow()
                finalImageUrl = uploaded.downloadUrl
                finalStoragePath = uploaded.storagePath
                newlyUploadedPath = uploaded.storagePath
            }

            val result = if (existing == null) {
                medicineRepo.createMedicine(
                    medicineId = medicineId,
                    patientUid = patientProfile.uid,
                    patientName = patientProfile.fullName,
                    medicineName = medicineName,
                    dosage = dosage,
                    instructions = instructions,
                    frequency = frequency,
                    reminderTimes = reminderTimes,
                    selectedDays = selectedDays,
                    startDateMillis = startDateMillis,
                    endDateMillis = endDateMillis,
                    notes = notes,
                    imageUrl = finalImageUrl,
                    storagePath = finalStoragePath,
                    isActive = isActive
                ).map { Unit }
            } else {
                medicineRepo.updateMedicineByPatient(
                    medicineId = medicineId,
                    patientUid = patientProfile.uid,
                    patientName = patientProfile.fullName,
                    medicineName = medicineName,
                    dosage = dosage,
                    instructions = instructions,
                    frequency = frequency,
                    reminderTimes = reminderTimes,
                    selectedDays = selectedDays,
                    startDateMillis = startDateMillis,
                    endDateMillis = endDateMillis,
                    notes = notes,
                    imageUrl = finalImageUrl,
                    storagePath = finalStoragePath,
                    isActive = isActive
                )
            }

            result.onSuccess {
                val oldPath = existing?.storagePath.orEmpty()
                if (oldPath.isNotBlank() && oldPath != finalStoragePath) {
                    storageRepo.deleteStoragePaths(listOf(oldPath))
                }
                // Notify caregivers on schedule change if patient enabled that notification
                if (existing != null && _uiState.value.reminderSettings.notifyCaregiverOnScheduleChange) {
                    val scheduleChanged = existing.reminderTimes != reminderTimes.distinct().sorted() ||
                        existing.frequency != frequency.value ||
                        existing.isActive != isActive
                    if (scheduleChanged) {
                        val timesLabel = reminderTimes.distinct().sorted()
                            .joinToString(", ") { ValidationUtils.formatTime12Hour(it) }
                        observedCaregiverUids.forEach { caregiverUid ->
                            medicineRepo.createCareNotificationIfAbsent(
                                targetUserUid = caregiverUid,
                                patientUid = patientProfile.uid,
                                type = CareNotificationType.SCHEDULE_CHANGE,
                                title = "Medicine Schedule Updated",
                                message = "${patientProfile.fullName} updated $medicineName reminder schedule ($timesLabel).",
                                relatedMedicineId = medicineId,
                                dedupKeyMillis = System.currentTimeMillis()
                            )
                        }
                    }
                }
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        uploadProgress = null,
                        snackbarMessage = if (existing == null) {
                            "$medicineName added and reminders scheduled."
                        } else {
                            "$medicineName updated and reminders refreshed."
                        }
                    )
                }
                onComplete()
            }.onFailure { error ->
                if (newlyUploadedPath.isNotBlank()) {
                    storageRepo.deleteStoragePaths(listOf(newlyUploadedPath))
                }
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        uploadProgress = null,
                        snackbarMessage = mapFriendlyError(error)
                    )
                }
            }
        }
    }

    /**
     * Authorized caregiver schedule-only update (never alters dosage, instructions, or medicineName).
     */
    fun updateMedicineScheduleByCaregiver(
        caregiverProfile: UserProfile,
        medicine: MedicineItem,
        frequency: MedicineFrequency,
        reminderTimes: List<String>,
        selectedDays: List<Int>,
        endDateMillis: Long?,
        notes: String,
        isActive: Boolean,
        onComplete: () -> Unit
    ) {
        if (_uiState.value.isSubmitting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            medicineRepo.updateMedicineScheduleByCaregiver(
                medicine = medicine,
                caregiverUid = caregiverProfile.uid,
                caregiverName = caregiverProfile.fullName,
                frequency = frequency,
                reminderTimes = reminderTimes,
                selectedDays = selectedDays,
                endDateMillis = endDateMillis,
                notes = notes,
                isActive = isActive
            ).onSuccess {
                val timesLabel = reminderTimes.distinct().sorted()
                    .joinToString(", ") { ValidationUtils.formatTime12Hour(it) }
                medicineRepo.createCareNotificationIfAbsent(
                    targetUserUid = medicine.patientUid,
                    patientUid = medicine.patientUid,
                    type = CareNotificationType.SCHEDULE_CHANGE,
                    title = "Medicine Schedule Updated",
                    message = "${caregiverProfile.fullName} updated reminder times for ${medicine.medicineName} ($timesLabel).",
                    relatedMedicineId = medicine.resolvedId,
                    dedupKeyMillis = System.currentTimeMillis()
                )
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        snackbarMessage = "Schedule updated for ${medicine.medicineName}. Patient's reminders will sync automatically."
                    )
                }
                onComplete()
            }.onFailure { error ->
                _uiState.update {
                    it.copy(isSubmitting = false, snackbarMessage = mapFriendlyError(error))
                }
            }
        }
    }

    fun deleteMedicine(medicine: MedicineItem, onComplete: () -> Unit) {
        if (_uiState.value.isSubmitting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            medicineRepo.deleteMedicine(medicine.resolvedId)
                .onSuccess {
                    if (medicine.storagePath.isNotBlank()) {
                        storageRepo.deleteStoragePaths(listOf(medicine.storagePath))
                    }
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            snackbarMessage = "${medicine.medicineName} deleted and its reminders cancelled."
                        )
                    }
                    onComplete()
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(isSubmitting = false, snackbarMessage = mapFriendlyError(error))
                    }
                }
        }
    }

    /**
     * Explicit patient response from the in-app Schedule screen (Taken, Remind Me Later, or Not Taken).
     * Never called automatically.
     */
    fun recordDoseAction(
        dose: ScheduledDoseItem,
        status: MedicineLogStatus,
        notes: String = ""
    ) {
        if (_uiState.value.isSubmitting) return
        val med = dose.medicine
        val settings = _uiState.value.reminderSettings
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }

            val notifId = MedicineNotificationHelper.notificationIdForDose(med.resolvedId, dose.scheduledMillis)
            MedicineNotificationHelper.cancelNotification(appContext, notifId)

            val noteText = when (status) {
                MedicineLogStatus.SNOOZED -> {
                    val mins = settings.snoozeMinutes
                    alarmScheduler.scheduleSnoozeAlarm(
                        medicineId = med.resolvedId,
                        patientUid = med.patientUid,
                        medicineName = med.medicineName,
                        dosage = med.dosage,
                        instructions = med.instructions,
                        timeToken = dose.timeToken,
                        originalScheduledMillis = dose.scheduledMillis,
                        snoozeMinutes = mins
                    )
                    alarmScheduler.scheduleMissedCheckAlarm(
                        medicineId = med.resolvedId,
                        patientUid = med.patientUid,
                        medicineName = med.medicineName,
                        dosage = med.dosage,
                        timeToken = dose.timeToken,
                        originalScheduledMillis = dose.scheduledMillis,
                        graceMinutes = mins + settings.missedGraceMinutes
                    )
                    notes.ifBlank { "Snoozed for $mins minutes" }
                }
                MedicineLogStatus.TAKEN, MedicineLogStatus.NOT_TAKEN -> {
                    alarmScheduler.cancelMissedAndSnoozeAlarms(med.resolvedId, dose.scheduledMillis)
                    notes.ifBlank {
                        if (status == MedicineLogStatus.TAKEN) "Marked Taken in app" else "Marked Not Taken in app"
                    }
                }
                MedicineLogStatus.MISSED -> notes
            }

            medicineRepo.logMedicineResponse(
                medicineId = med.resolvedId,
                medicineName = med.medicineName,
                dosage = med.dosage,
                patientUid = med.patientUid,
                scheduledMillis = dose.scheduledMillis,
                status = status,
                notes = noteText
            ).onSuccess {
                if (status == MedicineLogStatus.NOT_TAKEN && settings.notifyCaregiverOnNotTaken) {
                    val timeLabel = ValidationUtils.formatTime12Hour(dose.timeToken)
                    val who = observedPatientName.ifBlank { "Your patient" }
                    observedCaregiverUids.forEach { caregiverUid ->
                        medicineRepo.createCareNotificationIfAbsent(
                            targetUserUid = caregiverUid,
                            patientUid = med.patientUid,
                            type = CareNotificationType.NOT_TAKEN_MEDICINE,
                            title = "Medicine Marked Not Taken",
                            message = "$who marked ${med.medicineName} (${med.dosage}) scheduled for $timeLabel as Not Taken.",
                            relatedMedicineId = med.resolvedId,
                            dedupKeyMillis = dose.scheduledMillis
                        )
                    }
                }
                val feedback = when (status) {
                    MedicineLogStatus.TAKEN -> "${med.medicineName} logged as Taken."
                    MedicineLogStatus.SNOOZED -> "We will remind you again in ${settings.snoozeMinutes} minutes."
                    MedicineLogStatus.NOT_TAKEN -> "${med.medicineName} logged as Not Taken."
                    MedicineLogStatus.MISSED -> "${med.medicineName} logged as Missed."
                }
                _uiState.update { it.copy(isSubmitting = false, snackbarMessage = feedback) }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(isSubmitting = false, snackbarMessage = mapFriendlyError(error))
                }
            }
        }
    }

    fun saveReminderSettings(settings: ReminderSettings) {
        if (_uiState.value.isSubmitting || observedPatientUid.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            val scoped = settings.copy(patientUid = observedPatientUid)
            medicineRepo.saveReminderSettings(scoped)
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            reminderSettings = scoped,
                            snackbarMessage = "Reminder and caregiver notification preferences saved."
                        )
                    }
                    syncPatientAlarmsIfApplicable()
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(isSubmitting = false, snackbarMessage = mapFriendlyError(error))
                    }
                }
        }
    }

    fun markNotificationRead(notification: CareNotification) {
        if (notification.isRead) return
        viewModelScope.launch {
            medicineRepo.markNotificationRead(notification.resolvedId)
                .onFailure { error -> showMessage(mapFriendlyError(error)) }
        }
    }

    fun markAllNotificationsRead() {
        val unread = _uiState.value.notifications.filter { !it.isRead }
        if (unread.isEmpty()) return
        viewModelScope.launch {
            unread.forEach { medicineRepo.markNotificationRead(it.resolvedId) }
            showMessage("All notifications marked as read.")
        }
    }

    fun showMessage(message: String) {
        _uiState.update { it.copy(snackbarMessage = message) }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    fun canScheduleExactAlarms(): Boolean = alarmScheduler.canScheduleExactAlarms()

    fun exactAlarmSettingsIntent() = alarmScheduler.exactAlarmSettingsIntent()

    fun cancelLocalAlarmsOnSignOut() {
        alarmScheduler.cancelAllPatientAlarms()
    }

    private fun mapFriendlyError(error: Throwable): String {
        val firestoreError = unwrapFirestoreError(error)
        return when (firestoreError?.code) {
            FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                "Access denied by Firebase security rules. Only the patient or an explicitly authorized caregiver may perform this action."
            FirebaseFirestoreException.Code.UNAVAILABLE ->
                "Cloud Firestore is currently unreachable. Changes will sync when your connection returns."
            else -> error.localizedMessage ?: "Unable to complete medicine action. Please try again."
        }
    }

    companion object {
        fun factory(
            context: Context,
            currentUserUid: String
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = context.applicationContext
                MedicineViewModel(
                    appContext = app,
                    medicineRepo = MedicineRepository(app),
                    storageRepo = FirebasePhotoStorageRepository(app),
                    alarmScheduler = MedicineAlarmScheduler(app),
                    currentUserUid = currentUserUid
                )
            }
        }
    }
}
