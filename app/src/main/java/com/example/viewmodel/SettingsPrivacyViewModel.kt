package com.example.viewmodel

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.credentials.CredentialManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.auth.reauthenticateWithGoogle
import com.example.data.model.AppLanguage
import com.example.data.model.AppTextSize
import com.example.data.model.AppThemeMode
import com.example.data.model.CaregiverConnection
import com.example.data.model.CaregiverPermissionSet
import com.example.data.model.DataDeletionRequest
import com.example.data.model.DataExportBundle
import com.example.data.model.DataExportRequest
import com.example.data.model.DeletionExecutionResult
import com.example.data.model.DiaryEntry
import com.example.data.model.EntryPrivacy
import com.example.data.model.MemoryItem
import com.example.data.model.PersonalDataInventory
import com.example.data.model.PrivacySettings
import com.example.data.model.Stage8Validation
import com.example.data.model.UploadedPhotoRecord
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.data.model.UserSettings
import com.example.data.repository.FirebasePhotoStorageRepository
import com.example.data.repository.MemoryBridgeRepository
import com.example.data.repository.SettingsPrivacyRepository
import com.example.utils.LocaleHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SettingsPrivacyUiState(
    val userSettings: UserSettings = UserSettings(),
    val privacySettings: PrivacySettings = PrivacySettings(),
    val inventory: PersonalDataInventory = PersonalDataInventory(),
    val exportRequests: List<DataExportRequest> = emptyList(),
    val deletionRequests: List<DataDeletionRequest> = emptyList(),
    val latestExportBundle: DataExportBundle? = null,
    val lastDeletionResult: DeletionExecutionResult? = null,
    val isLoadingInventory: Boolean = false,
    val isBusy: Boolean = false,
    val photoUploadProgress: Float? = null,
    val reauthenticatedForDeletion: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

class SettingsPrivacyViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    private val photoStorage = FirebasePhotoStorageRepository(appContext)
    private val coreRepo = MemoryBridgeRepository(appContext)
    private val repo = SettingsPrivacyRepository(appContext, photoStorage, coreRepo)

    private val _uiState = MutableStateFlow(
        SettingsPrivacyUiState(
            userSettings = UserSettings(
                preferredLanguage = LocaleHelper.loadPersistedLanguage(appContext)
            )
        )
    )
    val uiState: StateFlow<SettingsPrivacyUiState> = _uiState.asStateFlow()

    private var boundUid: String? = null
    private var settingsJob: Job? = null
    private var privacyJob: Job? = null
    private var exportJob: Job? = null
    private var deletionJob: Job? = null

    fun bindUser(profile: UserProfile?) {
        val uid = profile?.uid.orEmpty()
        if (uid.isBlank()) {
            boundUid = null
            cancelListeners()
            _uiState.update {
                SettingsPrivacyUiState(
                    userSettings = UserSettings(
                        preferredLanguage = LocaleHelper.loadPersistedLanguage(appContext)
                    )
                )
            }
            return
        }
        if (boundUid == uid) return
        boundUid = uid
        cancelListeners()

        settingsJob = viewModelScope.launch {
            repo.observeUserSettings(uid)
                .catch { /* keep local fallback */ }
                .collect { settings ->
                    LocaleHelper.persistLanguage(appContext, settings.preferredLanguage)
                    _uiState.update { it.copy(userSettings = settings.copy(uid = uid)) }
                }
        }

        if (profile?.parsedRole == UserRole.PATIENT) {
            privacyJob = viewModelScope.launch {
                repo.observePrivacySettings(uid)
                    .catch { /* keep default */ }
                    .collect { priv ->
                        _uiState.update { it.copy(privacySettings = priv.copy(patientUid = uid)) }
                    }
            }
        }

        exportJob = viewModelScope.launch {
            repo.observeExportRequests(uid)
                .catch { /* ignore */ }
                .collect { list ->
                    _uiState.update { it.copy(exportRequests = list) }
                }
        }

        deletionJob = viewModelScope.launch {
            repo.observeDeletionRequests(uid)
                .catch { /* ignore */ }
                .collect { list ->
                    _uiState.update { it.copy(deletionRequests = list) }
                }
        }
    }

    private fun cancelListeners() {
        settingsJob?.cancel()
        privacyJob?.cancel()
        exportJob?.cancel()
        deletionJob?.cancel()
    }

    fun clearMessages() {
        _uiState.update { it.copy(statusMessage = null, errorMessage = null) }
    }

    fun resetReauthenticationState() {
        _uiState.update { it.copy(reauthenticatedForDeletion = false, lastDeletionResult = null) }
    }

    fun updateUserSettings(transform: (UserSettings) -> UserSettings) {
        val uid = boundUid
        val updated = transform(_uiState.value.userSettings).let {
            if (!uid.isNullOrBlank()) it.copy(uid = uid) else it
        }
        LocaleHelper.persistLanguage(appContext, updated.preferredLanguage)
        _uiState.update { it.copy(userSettings = updated, errorMessage = null) }

        if (!uid.isNullOrBlank()) {
            viewModelScope.launch {
                val res = repo.saveUserSettings(updated)
                if (res.isFailure) {
                    _uiState.update {
                        it.copy(errorMessage = res.exceptionOrNull()?.localizedMessage ?: "Failed to sync settings.")
                    }
                }
            }
        }
    }

    fun setLanguage(language: AppLanguage) {
        LocaleHelper.persistLanguage(appContext, language.code)
        updateUserSettings { it.copy(preferredLanguage = language.code) }
        _uiState.update { it.copy(statusMessage = "Language set to ${language.nativeLabel}.") }
    }

    fun setTheme(theme: AppThemeMode) {
        updateUserSettings { it.copy(theme = theme.value) }
    }

    fun setTextSize(size: AppTextSize) {
        updateUserSettings { it.copy(textSize = size.value) }
    }

    fun updatePrivacySettings(patientUid: String, transform: (PrivacySettings) -> PrivacySettings) {
        if (patientUid.isBlank()) return
        val updated = transform(_uiState.value.privacySettings).copy(patientUid = patientUid)
        _uiState.update { it.copy(privacySettings = updated, errorMessage = null) }
        viewModelScope.launch {
            val res = repo.savePrivacySettings(updated)
            if (res.isFailure) {
                _uiState.update {
                    it.copy(errorMessage = res.exceptionOrNull()?.localizedMessage ?: "Could not save privacy settings.")
                }
            } else {
                _uiState.update { it.copy(statusMessage = "Privacy preferences updated and enforced.") }
            }
        }
    }

    fun saveExtendedProfile(
        profile: UserProfile,
        fullName: String,
        preferredName: String,
        phoneNumber: String,
        dateOfBirth: String,
        personalNote: String,
        emergencyContactName: String,
        emergencyContactPhone: String,
        pendingPhotoUri: Uri?,
        emailVerified: Boolean,
        onSaved: () -> Unit = {}
    ) {
        val validationError = Stage8Validation.validateProfileEdit(
            fullName = fullName,
            phoneNumber = phoneNumber,
            dateOfBirth = dateOfBirth,
            personalNote = personalNote
        )
        if (validationError != null) {
            _uiState.update { it.copy(errorMessage = validationError) }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, statusMessage = null) }
            var finalUrl = profile.profileImageUrl
            var finalStoragePath = profile.profileStoragePath

            if (pendingPhotoUri != null) {
                _uiState.update { it.copy(photoUploadProgress = 0.05f) }
                val upload = photoStorage.uploadProfilePhoto(
                    userId = profile.uid,
                    uri = pendingPhotoUri,
                    onProgress = { p -> _uiState.update { it.copy(photoUploadProgress = p) } }
                )
                _uiState.update { it.copy(photoUploadProgress = null) }
                if (upload.isFailure) {
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            errorMessage = upload.exceptionOrNull()?.localizedMessage ?: "Profile photo upload failed."
                        )
                    }
                    return@launch
                }
                val uploaded = upload.getOrThrow()
                if (profile.profileStoragePath.isNotBlank() && profile.profileStoragePath != uploaded.storagePath) {
                    photoStorage.deleteStoragePaths(listOf(profile.profileStoragePath))
                }
                finalUrl = uploaded.downloadUrl
                finalStoragePath = uploaded.storagePath
            }

            val res = coreRepo.updateAccountProfile(
                profile = profile,
                fullName = fullName,
                profileImageUrl = finalUrl,
                emailVerified = emailVerified,
                emergencyContactName = emergencyContactName,
                emergencyContactPhone = emergencyContactPhone,
                profileStoragePath = finalStoragePath,
                phoneNumber = phoneNumber,
                preferredName = preferredName,
                dateOfBirth = dateOfBirth,
                personalNote = personalNote
            )
            if (res.isSuccess) {
                _uiState.update { it.copy(isBusy = false, statusMessage = "Profile updated successfully.") }
                onSaved()
            } else {
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        errorMessage = res.exceptionOrNull()?.localizedMessage ?: "Failed to update profile."
                    )
                }
            }
        }
    }

    fun updateCaregiverPermissions(
        patientUid: String,
        connection: CaregiverConnection,
        permissions: CaregiverPermissionSet
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            val res = coreRepo.updateCaregiverGranularPermissions(patientUid, connection, permissions)
            _uiState.update {
                if (res.isSuccess) {
                    it.copy(isBusy = false, statusMessage = "Permissions updated for ${connection.caregiverName}.")
                } else {
                    it.copy(
                        isBusy = false,
                        errorMessage = res.exceptionOrNull()?.localizedMessage ?: "Failed to update permissions."
                    )
                }
            }
        }
    }

    fun revokeCaregiverAccess(actorUid: String, connection: CaregiverConnection) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            val res = coreRepo.revokeCaregiverConnection(actorUid, connection)
            _uiState.update {
                if (res.isSuccess) {
                    it.copy(isBusy = false, statusMessage = "Access revoked for ${connection.caregiverName}.")
                } else {
                    it.copy(
                        isBusy = false,
                        errorMessage = res.exceptionOrNull()?.localizedMessage ?: "Failed to revoke access."
                    )
                }
            }
        }
    }

    fun refreshPersonalDataInventory(profile: UserProfile) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingInventory = true, errorMessage = null) }
            val res = repo.loadPersonalDataInventory(profile)
            _uiState.update {
                if (res.isSuccess) {
                    it.copy(isLoadingInventory = false, inventory = res.getOrThrow())
                } else {
                    it.copy(
                        isLoadingInventory = false,
                        errorMessage = res.exceptionOrNull()?.localizedMessage ?: "Could not load your stored records."
                    )
                }
            }
        }
    }

    fun generateJsonExport(profile: UserProfile) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, statusMessage = null) }
            val priv = if (profile.parsedRole == UserRole.PATIENT) _uiState.value.privacySettings else null
            val res = repo.generatePersonalDataExport(
                profile = profile,
                userSettings = _uiState.value.userSettings.copy(uid = profile.uid),
                privacySettings = priv
            )
            _uiState.update {
                if (res.isSuccess) {
                    val bundle = res.getOrThrow()
                    it.copy(
                        isBusy = false,
                        latestExportBundle = bundle,
                        statusMessage = "JSON export ready (${bundle.totalRecords} records)."
                    )
                } else {
                    it.copy(
                        isBusy = false,
                        errorMessage = res.exceptionOrNull()?.localizedMessage ?: "Could not generate JSON export."
                    )
                }
            }
        }
    }

    fun writeExportJsonToUri(uri: Uri) {
        val json = _uiState.value.latestExportBundle?.jsonContent ?: return
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    appContext.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(json.toByteArray(Charsets.UTF_8))
                        stream.flush()
                    } ?: error("Unable to open destination file.")
                }
            }
            _uiState.update {
                if (result.isSuccess) {
                    it.copy(statusMessage = "Personal data JSON saved successfully to your chosen location.")
                } else {
                    it.copy(errorMessage = result.exceptionOrNull()?.localizedMessage ?: "Failed to save JSON file.")
                }
            }
        }
    }

    fun deleteSelectedDiaryEntries(profile: UserProfile, entries: List<DiaryEntry>) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, statusMessage = null) }
            val result = repo.deleteSelectedDiaryEntries(profile.uid, entries)
            _uiState.update {
                it.copy(
                    isBusy = false,
                    lastDeletionResult = result,
                    statusMessage = if (result.succeeded) result.message else null,
                    errorMessage = if (!result.succeeded) result.message else null
                )
            }
            if (result.succeeded) refreshPersonalDataInventory(profile)
        }
    }

    fun deleteSelectedMemories(profile: UserProfile, memories: List<MemoryItem>) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, statusMessage = null) }
            val result = repo.deleteSelectedMemories(profile.uid, memories)
            _uiState.update {
                it.copy(
                    isBusy = false,
                    lastDeletionResult = result,
                    statusMessage = if (result.succeeded) result.message else null,
                    errorMessage = if (!result.succeeded) result.message else null
                )
            }
            if (result.succeeded) refreshPersonalDataInventory(profile)
        }
    }

    fun deleteSelectedPhotos(profile: UserProfile, photos: List<UploadedPhotoRecord>) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, statusMessage = null) }
            val result = repo.deleteSelectedPhotos(profile, photos, _uiState.value.inventory)
            _uiState.update {
                it.copy(
                    isBusy = false,
                    lastDeletionResult = result,
                    statusMessage = if (result.succeeded) result.message else null,
                    errorMessage = if (!result.succeeded) result.message else null
                )
            }
            if (result.succeeded) refreshPersonalDataInventory(profile)
        }
    }

    fun deleteSelectedRecordCategories(
        profile: UserProfile,
        deleteMedicines: Boolean,
        deleteRoutines: Boolean,
        deleteMoods: Boolean,
        deleteEvents: Boolean,
        deleteGameHistory: Boolean,
        deleteSafePlaces: Boolean
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, statusMessage = null) }
            val result = repo.deleteSelectedPersonalRecordCategories(
                uid = profile.uid,
                inventory = _uiState.value.inventory,
                deleteMedicines = deleteMedicines,
                deleteRoutines = deleteRoutines,
                deleteMoods = deleteMoods,
                deleteEvents = deleteEvents,
                deleteGameHistory = deleteGameHistory,
                deleteSafePlaces = deleteSafePlaces
            )
            _uiState.update {
                it.copy(
                    isBusy = false,
                    lastDeletionResult = result,
                    statusMessage = if (result.succeeded) result.message else null,
                    errorMessage = if (!result.succeeded) result.message else null
                )
            }
            if (result.succeeded) refreshPersonalDataInventory(profile)
        }
    }

    fun deleteAllEligiblePersonalData(profile: UserProfile) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, statusMessage = null) }
            val result = repo.deleteAllEligiblePersonalData(profile, _uiState.value.reauthenticatedForDeletion)
            _uiState.update {
                it.copy(
                    isBusy = false,
                    lastDeletionResult = result,
                    statusMessage = if (result.succeeded) result.message else null,
                    errorMessage = if (!result.succeeded) result.message else null
                )
            }
            if (result.succeeded) refreshPersonalDataInventory(profile)
        }
    }

    fun reauthenticateForAccountDeletion(activityContext: Context, credentialManager: CredentialManager) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, statusMessage = null) }
            val res = reauthenticateWithGoogle(activityContext, credentialManager)
            _uiState.update {
                if (res.isSuccess) {
                    it.copy(
                        isBusy = false,
                        reauthenticatedForDeletion = true,
                        statusMessage = "Identity verified with Google. You may now confirm deletion."
                    )
                } else {
                    it.copy(
                        isBusy = false,
                        reauthenticatedForDeletion = false,
                        errorMessage = res.exceptionOrNull()?.localizedMessage ?: "Re-authentication failed."
                    )
                }
            }
        }
    }

    fun executePermanentAccountDeletion(
        profile: UserProfile,
        connections: List<CaregiverConnection>,
        credentialManager: CredentialManager,
        typedConfirmation: String,
        onBeforeDelete: () -> Unit = {},
        onAccountDeleted: () -> Unit = {}
    ) {
        if (!Stage8Validation.isAccountDeletionConfirmed(_uiState.value.reauthenticatedForDeletion, typedConfirmation)) {
            _uiState.update {
                it.copy(errorMessage = "Please re-authenticate with Google and type DELETE in all caps to confirm.")
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, statusMessage = null) }
            onBeforeDelete()
            val result = repo.executeFullAccountDeletion(
                profile = profile,
                connections = connections,
                credentialManager = credentialManager,
                reauthenticated = _uiState.value.reauthenticatedForDeletion
            )
            _uiState.update {
                it.copy(
                    isBusy = false,
                    lastDeletionResult = result,
                    reauthenticatedForDeletion = if (result.accountDeleted) false else it.reauthenticatedForDeletion,
                    statusMessage = if (result.accountDeleted) result.message else null,
                    errorMessage = if (!result.accountDeleted) result.message else null
                )
            }
            if (result.accountDeleted) {
                onAccountDeleted()
            }
        }
    }

    override fun onCleared() {
        cancelListeners()
        super.onCleared()
    }
}
