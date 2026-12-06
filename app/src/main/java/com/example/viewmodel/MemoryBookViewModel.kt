package com.example.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.model.FamilyMember
import com.example.data.model.MemoryCategory
import com.example.data.model.MemoryItem
import com.example.data.model.RelationshipCategory
import com.example.data.model.UploadedPhoto
import com.example.data.repository.FirebasePhotoStorageRepository
import com.example.data.repository.MemoryBookRepository
import com.example.firebase.unwrapFirestoreError
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface CollectionLoadState<out T> {
    data object Loading : CollectionLoadState<Nothing>
    data class Success<T>(
        val items: List<T>,
        val isFromCache: Boolean = false,
        val hasPendingWrites: Boolean = false
    ) : CollectionLoadState<T>

    data class Error(val message: String) : CollectionLoadState<Nothing>
}

data class MemoryBookUiState(
    val memoriesState: CollectionLoadState<MemoryItem> = CollectionLoadState.Loading,
    val familyMembersState: CollectionLoadState<FamilyMember> = CollectionLoadState.Loading,
    val isSaving: Boolean = false,
    val uploadProgress: Float? = null,
    val statusMessage: String? = null
)

class MemoryBookViewModel(
    private val memoryRepository: MemoryBookRepository,
    private val photoStorageRepository: FirebasePhotoStorageRepository,
    private val patientUid: String
) : ViewModel() {

    private val _uiState = MutableStateFlow(MemoryBookUiState())
    val uiState: StateFlow<MemoryBookUiState> = _uiState.asStateFlow()

    init {
        if (patientUid.isBlank()) {
            _uiState.update {
                it.copy(
                    memoriesState = CollectionLoadState.Success(emptyList()),
                    familyMembersState = CollectionLoadState.Success(emptyList())
                )
            }
        } else {
            observeRealTimeStreams()
        }
    }

    private fun observeRealTimeStreams() {
        viewModelScope.launch {
            memoryRepository.observeMemories(patientUid)
                .catch { error ->
                    _uiState.update {
                        it.copy(memoriesState = CollectionLoadState.Error(mapError(error)))
                    }
                }
                .collect { snapshot ->
                    _uiState.update {
                        it.copy(
                            memoriesState = CollectionLoadState.Success(
                                items = snapshot.items,
                                isFromCache = snapshot.isFromCache,
                                hasPendingWrites = snapshot.hasPendingWrites
                            )
                        )
                    }
                }
        }

        viewModelScope.launch {
            memoryRepository.observeFamilyMembers(patientUid)
                .catch { error ->
                    _uiState.update {
                        it.copy(familyMembersState = CollectionLoadState.Error(mapError(error)))
                    }
                }
                .collect { snapshot ->
                    _uiState.update {
                        it.copy(
                            familyMembersState = CollectionLoadState.Success(
                                items = snapshot.items,
                                isFromCache = snapshot.isFromCache,
                                hasPendingWrites = snapshot.hasPendingWrites
                            )
                        )
                    }
                }
        }
    }

    fun retry() {
        if (patientUid.isBlank()) return
        _uiState.update {
            it.copy(
                memoriesState = CollectionLoadState.Loading,
                familyMembersState = CollectionLoadState.Loading
            )
        }
        observeRealTimeStreams()
    }

    fun saveMemory(
        existingMemory: MemoryItem?,
        actorUid: String,
        actorName: String,
        title: String,
        description: String,
        memoryDateMillis: Long,
        location: String,
        category: MemoryCategory,
        keptRemotePhotos: List<UploadedPhoto>,
        newLocalPhotoUris: List<Uri>,
        onSuccess: () -> Unit
    ) {
        if (_uiState.value.isSaving || patientUid.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, uploadProgress = if (newLocalPhotoUris.isNotEmpty()) 0f else null) }

            val targetMemoryId = existingMemory?.resolvedId?.ifBlank { null } ?: memoryRepository.newMemoryId()
            val newlyUploaded = mutableListOf<UploadedPhoto>()
            var photoUploadSkipped = false

            // Photos are optional: keep saving the memory even when Firebase Storage
            // is unavailable. Existing saved photos remain attached to the memory.
            val totalUploads = newLocalPhotoUris.size
            for ((index, uri) in newLocalPhotoUris.withIndex()) {
                val uploadResult = photoStorageRepository.uploadMemoryPhoto(
                    patientUid = patientUid,
                    memoryId = targetMemoryId,
                    uri = uri,
                    onProgress = { fileFraction ->
                        val overall = (index + fileFraction) / totalUploads.coerceAtLeast(1)
                        _uiState.update { it.copy(uploadProgress = overall.coerceIn(0f, 1f)) }
                    }
                )
                if (uploadResult.isFailure) {
                    // Treat the new photo attachments as optional. Roll back any partial
                    // uploads from this attempt, then continue saving the text memory.
                    if (newlyUploaded.isNotEmpty()) {
                        photoStorageRepository.deleteStoragePaths(newlyUploaded.map { it.storagePath })
                        newlyUploaded.clear()
                    }
                    photoUploadSkipped = true
                    break
                }
                newlyUploaded += uploadResult.getOrThrow()
            }

            val finalPhotos = (keptRemotePhotos + newlyUploaded).take(5)
            val finalUrls = finalPhotos.map { it.downloadUrl }
            val finalPaths = finalPhotos.map { it.storagePath }

            val writeResult = if (existingMemory == null) {
                memoryRepository.createMemory(
                    memoryId = targetMemoryId,
                    patientUid = patientUid,
                    actorUid = actorUid,
                    actorName = actorName,
                    title = title,
                    description = description,
                    imageUrls = finalUrls,
                    storagePaths = finalPaths,
                    memoryDateMillis = memoryDateMillis,
                    location = location,
                    category = category
                )
            } else {
                memoryRepository.updateMemory(
                    memoryId = targetMemoryId,
                    actorUid = actorUid,
                    actorName = actorName,
                    title = title,
                    description = description,
                    imageUrls = finalUrls,
                    storagePaths = finalPaths,
                    memoryDateMillis = memoryDateMillis,
                    location = location,
                    category = category
                )
            }

            if (writeResult.isSuccess) {
                // Clean up any removed photos from Firebase Storage after edit succeeds
                if (existingMemory != null) {
                    val keptPathSet = keptRemotePhotos.map { it.storagePath }.toSet()
                    val removedPaths = existingMemory.storagePaths.filter { it.isNotBlank() && it !in keptPathSet }
                    if (removedPaths.isNotEmpty()) {
                        photoStorageRepository.deleteStoragePaths(removedPaths)
                    }
                }
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        uploadProgress = null,
                        statusMessage = when {
                            photoUploadSkipped -> "Memory saved without the selected photos. You can add photos later when photo storage is available."
                            existingMemory == null -> "Memory saved to Memory Book."
                            else -> "Memory updated."
                        }
                    )
                }
                onSuccess()
            } else {
                if (newlyUploaded.isNotEmpty()) {
                    photoStorageRepository.deleteStoragePaths(newlyUploaded.map { it.storagePath })
                }
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        uploadProgress = null,
                        statusMessage = mapError(writeResult.exceptionOrNull()!!)
                    )
                }
            }
        }
    }

    fun deleteMemory(memory: MemoryItem, onDeleted: () -> Unit) {
        if (_uiState.value.isSaving) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            val result = memoryRepository.deleteMemory(memory.resolvedId)
            if (result.isSuccess) {
                photoStorageRepository.deleteStoragePaths(memory.storagePaths)
                _uiState.update {
                    it.copy(isSaving = false, statusMessage = "Memory deleted permanently.")
                }
                onDeleted()
            } else {
                _uiState.update {
                    it.copy(isSaving = false, statusMessage = mapError(result.exceptionOrNull()!!))
                }
            }
        }
    }

    fun saveFamilyMember(
        existingPerson: FamilyMember?,
        name: String,
        relationship: RelationshipCategory,
        phoneNumber: String,
        description: String,
        notes: String,
        keepExistingPhoto: Boolean,
        newPhotoUri: Uri?,
        onSuccess: () -> Unit
    ) {
        if (_uiState.value.isSaving || patientUid.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, uploadProgress = if (newPhotoUri != null) 0f else null) }

            val targetPersonId = existingPerson?.resolvedId?.ifBlank { null } ?: memoryRepository.newPersonId()
            var uploadedPhoto: UploadedPhoto? = null

            if (newPhotoUri != null) {
                val uploadResult = photoStorageRepository.uploadFamilyMemberPhoto(
                    patientUid = patientUid,
                    personId = targetPersonId,
                    uri = newPhotoUri,
                    onProgress = { progress ->
                        _uiState.update { it.copy(uploadProgress = progress) }
                    }
                )
                if (uploadResult.isFailure) {
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            uploadProgress = null,
                            statusMessage = mapError(uploadResult.exceptionOrNull()!!)
                        )
                    }
                    return@launch
                }
                uploadedPhoto = uploadResult.getOrThrow()
            }

            val finalImageUrl = when {
                uploadedPhoto != null -> uploadedPhoto.downloadUrl
                keepExistingPhoto && existingPerson != null -> existingPerson.profileImageUrl
                else -> ""
            }
            val finalStoragePath = when {
                uploadedPhoto != null -> uploadedPhoto.storagePath
                keepExistingPhoto && existingPerson != null -> existingPerson.storagePath
                else -> ""
            }

            val writeResult = if (existingPerson == null) {
                memoryRepository.createFamilyMember(
                    personId = targetPersonId,
                    patientUid = patientUid,
                    name = name,
                    relationship = relationship,
                    profileImageUrl = finalImageUrl,
                    storagePath = finalStoragePath,
                    phoneNumber = phoneNumber,
                    description = description,
                    notes = notes
                )
            } else {
                memoryRepository.updateFamilyMember(
                    personId = targetPersonId,
                    name = name,
                    relationship = relationship,
                    profileImageUrl = finalImageUrl,
                    storagePath = finalStoragePath,
                    phoneNumber = phoneNumber,
                    description = description,
                    notes = notes
                )
            }

            if (writeResult.isSuccess) {
                val oldPath = existingPerson?.storagePath.orEmpty()
                if (oldPath.isNotBlank() && oldPath != finalStoragePath) {
                    photoStorageRepository.deleteStoragePaths(listOf(oldPath))
                }
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        uploadProgress = null,
                        statusMessage = if (existingPerson == null) "Added $name to Important People." else "Updated $name's profile."
                    )
                }
                onSuccess()
            } else {
                if (uploadedPhoto != null) {
                    photoStorageRepository.deleteStoragePaths(listOf(uploadedPhoto.storagePath))
                }
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        uploadProgress = null,
                        statusMessage = mapError(writeResult.exceptionOrNull()!!)
                    )
                }
            }
        }
    }

    fun deleteFamilyMember(person: FamilyMember, onDeleted: () -> Unit) {
        if (_uiState.value.isSaving) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            val result = memoryRepository.deleteFamilyMember(person.resolvedId)
            if (result.isSuccess) {
                if (person.storagePath.isNotBlank()) {
                    photoStorageRepository.deleteStoragePaths(listOf(person.storagePath))
                }
                _uiState.update {
                    it.copy(isSaving = false, statusMessage = "Removed ${person.name} from Important People.")
                }
                onDeleted()
            } else {
                _uiState.update {
                    it.copy(isSaving = false, statusMessage = mapError(result.exceptionOrNull()!!))
                }
            }
        }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    private fun mapError(error: Throwable): String {
        val firestoreError = unwrapFirestoreError(error)
        return when (firestoreError?.code) {
            FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                "Action denied by security rules. Verify patient consent or edit permissions."
            FirebaseFirestoreException.Code.UNAVAILABLE ->
                "Offline or unable to reach Cloud Firestore. Changes will sync when back online."
            else -> error.localizedMessage ?: "Something went wrong. Please try again."
        }
    }

    companion object {
        fun factory(context: Context, patientUid: String): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                MemoryBookViewModel(
                    memoryRepository = MemoryBookRepository(context.applicationContext),
                    photoStorageRepository = FirebasePhotoStorageRepository(context.applicationContext),
                    patientUid = patientUid
                )
            }
        }
    }
}
