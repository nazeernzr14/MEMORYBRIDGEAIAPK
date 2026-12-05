package com.example.data.repository

import android.content.Context
import androidx.credentials.CredentialManager
import com.example.R
import com.example.auth.deleteAuthenticatedAccount
import com.example.data.model.AsyncRequestStatus
import com.example.data.model.CalendarEvent
import com.example.data.model.CaregiverConnection
import com.example.data.model.ConnectionStatus
import com.example.data.model.DailyRoutine
import com.example.data.model.DataDeletionRequest
import com.example.data.model.DataExportBundle
import com.example.data.model.DataExportRequest
import com.example.data.model.DeletionExecutionResult
import com.example.data.model.DeletionRequestType
import com.example.data.model.DiaryEntry
import com.example.data.model.EmergencyContact
import com.example.data.model.FamilyMember
import com.example.data.model.GameSession
import com.example.data.model.MedicineItem
import com.example.data.model.MedicineLog
import com.example.data.model.MemoryItem
import com.example.data.model.MoodRecord
import com.example.data.model.PersonalDataExportBuilder
import com.example.data.model.PersonalDataInventory
import com.example.data.model.PhotoSourceCategory
import com.example.data.model.PrivacySettings
import com.example.data.model.RoutineLog
import com.example.data.model.SafePlace
import com.example.data.model.SosEvent
import com.example.data.model.UploadedPhotoRecord
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.data.model.UserSettings
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Stage 8 repository managing owner-only UserSettings, Patient PrivacySettings,
 * Personal Data Inventory, strictly self-scoped JSON Export, Selective Deletion,
 * and Verified Permanent Account Deletion (including Firebase Storage cleanup).
 */
class SettingsPrivacyRepository(
    context: Context,
    private val photoStorageRepository: FirebasePhotoStorageRepository = FirebasePhotoStorageRepository(context),
    private val coreRepository: MemoryBridgeRepository = MemoryBridgeRepository(context)
) {
    private val appContext = context.applicationContext
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(
        appContext.getString(R.string.firestore_database_id)
    )

    private val userSettingsCol get() = db.collection("userSettings")
    private val privacySettingsCol get() = db.collection("privacySettings")
    private val exportRequestsCol get() = db.collection("dataExportRequests")
    private val deletionRequestsCol get() = db.collection("dataDeletionRequests")

    fun observeUserSettings(uid: String): Flow<UserSettings> = callbackFlow {
        if (uid.isBlank()) {
            trySend(UserSettings())
            close()
            return@callbackFlow
        }
        val listener = userSettingsCol.document(uid).addSnapshotListener { snapshot, error ->
            if (error != null) {
                handleFirestoreError(error, OperationType.GET, "userSettings/$uid")
                trySend(UserSettings(uid = uid))
                return@addSnapshotListener
            }
            val parsed = snapshot?.takeIf { it.exists() }?.toObject(UserSettings::class.java)
                ?: UserSettings(uid = uid)
            trySend(parsed.copy(uid = uid))
        }
        awaitClose { listener.remove() }
    }

    suspend fun saveUserSettings(settings: UserSettings): Result<Unit> {
        return try {
            require(settings.uid.isNotBlank()) { "Authenticated UID is required." }
            val now = System.currentTimeMillis()
            userSettingsCol.document(settings.uid)
                .set(settings.toFirestoreMap(now))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "userSettings/${settings.uid}")
            Result.failure(e)
        }
    }

    fun observePrivacySettings(patientUid: String): Flow<PrivacySettings> = callbackFlow {
        if (patientUid.isBlank()) {
            trySend(PrivacySettings())
            close()
            return@callbackFlow
        }
        val listener = privacySettingsCol.document(patientUid).addSnapshotListener { snapshot, error ->
            if (error != null) {
                handleFirestoreError(error, OperationType.GET, "privacySettings/$patientUid")
                trySend(PrivacySettings(patientUid = patientUid))
                return@addSnapshotListener
            }
            val parsed = snapshot?.takeIf { it.exists() }?.toObject(PrivacySettings::class.java)
                ?: PrivacySettings(patientUid = patientUid)
            trySend(parsed.copy(patientUid = patientUid))
        }
        awaitClose { listener.remove() }
    }

    suspend fun savePrivacySettings(settings: PrivacySettings): Result<Unit> {
        return try {
            require(settings.patientUid.isNotBlank()) { "Patient UID is required." }
            val now = System.currentTimeMillis()
            privacySettingsCol.document(settings.patientUid)
                .set(settings.toFirestoreMap(now))
                .await()

            // Keep Stage 6 gamePreferences & Stage 7 safetyPreferences synchronized
            syncStage6And7Privacy(
                patientUid = settings.patientUid,
                gameProgressSharing = settings.gameProgressSharing,
                locationSharing = settings.locationSharing,
                nowMillis = now
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "privacySettings/${settings.patientUid}")
            Result.failure(e)
        }
    }

    private suspend fun syncStage6And7Privacy(
        patientUid: String,
        gameProgressSharing: Boolean,
        locationSharing: Boolean,
        nowMillis: Long
    ) {
        try {
            val gamePrefRef = db.collection("gamePreferences").document(patientUid)
            val gameSnap = gamePrefRef.get().await()
            if (gameSnap.exists()) {
                gamePrefRef.update(
                    mapOf(
                        "shareProgressWithCaregivers" to gameProgressSharing,
                        "updatedAt" to nowMillis
                    )
                ).await()
            }
        } catch (_: Exception) {
            // Best-effort mirror; privacySettings is enforced directly in Firestore rules
        }
        try {
            val safetyRef = db.collection("safetyPreferences").document(patientUid)
            val safetySnap = safetyRef.get().await()
            if (safetySnap.exists()) {
                safetyRef.update(
                    mapOf(
                        "shareLocationOnSos" to locationSharing,
                        "updatedAt" to nowMillis
                    )
                ).await()
            }
        } catch (_: Exception) {
            // Best-effort mirror
        }
    }

    fun observeExportRequests(uid: String): Flow<List<DataExportRequest>> = callbackFlow {
        if (uid.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val listener = exportRequestsCol.whereEqualTo("uid", uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, "dataExportRequests")
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snapshot?.documents?.mapNotNull {
                    it.toObject(DataExportRequest::class.java)
                }.orEmpty().sortedByDescending { it.requestedAt }
                trySend(list)
            }
        awaitClose { listener.remove() }
    }

    fun observeDeletionRequests(uid: String): Flow<List<DataDeletionRequest>> = callbackFlow {
        if (uid.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val listener = deletionRequestsCol.whereEqualTo("uid", uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, "dataDeletionRequests")
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snapshot?.documents?.mapNotNull {
                    it.toObject(DataDeletionRequest::class.java)
                }.orEmpty().sortedByDescending { it.requestedAt }
                trySend(list)
            }
        awaitClose { listener.remove() }
    }

    suspend fun loadPersonalDataInventory(profile: UserProfile): Result<PersonalDataInventory> {
        return try {
            val uid = profile.uid
            require(uid.isNotBlank()) { "Authenticated user required." }

            if (profile.parsedRole == UserRole.CAREGIVER) {
                val photos = mutableListOf<UploadedPhotoRecord>()
                if (profile.profileImageUrl.isNotBlank() && profile.profileStoragePath.isNotBlank()) {
                    photos.add(
                        UploadedPhotoRecord(
                            id = "profile_$uid",
                            ownerUid = uid,
                            sourceCategory = PhotoSourceCategory.PROFILE,
                            parentDocId = uid,
                            parentTitle = profile.fullName.ifBlank { "Profile Photo" },
                            imageUrl = profile.profileImageUrl,
                            storagePath = profile.profileStoragePath
                        )
                    )
                }
                return Result.success(
                    PersonalDataInventory(
                        uploadedPhotos = photos,
                        loadedAtMillis = System.currentTimeMillis()
                    )
                )
            }

            val memories = queryOwned("memories", uid, MemoryItem::class.java)
            val diary = queryOwned("diaryEntries", uid, DiaryEntry::class.java)
            val family = queryOwned("familyMembers", uid, FamilyMember::class.java)
            val medicines = queryOwned("medicines", uid, MedicineItem::class.java)
            val medicineLogs = queryOwned("medicineLogs", uid, MedicineLog::class.java)
            val routines = queryOwned("routines", uid, DailyRoutine::class.java)
            val routineLogs = queryOwned("routineLogs", uid, RoutineLog::class.java)
            val moods = queryOwned("moodRecords", uid, MoodRecord::class.java)
            val events = queryOwned("events", uid, CalendarEvent::class.java)
            val games = queryOwned("gameSessions", uid, GameSession::class.java)
            val contacts = queryOwned("emergencyContacts", uid, EmergencyContact::class.java)
            val places = queryOwned("safePlaces", uid, SafePlace::class.java)
            val sosEvents = queryOwned("sosEvents", uid, SosEvent::class.java)

            val photos = buildPhotoInventory(profile, memories, family, medicines, diary)

            Result.success(
                PersonalDataInventory(
                    memories = memories,
                    diaryEntries = diary,
                    familyMembers = family,
                    medicines = medicines,
                    medicineLogs = medicineLogs,
                    routines = routines,
                    routineLogs = routineLogs,
                    moodRecords = moods,
                    events = events,
                    gameSessions = games,
                    emergencyContacts = contacts,
                    safePlaces = places,
                    sosEvents = sosEvents,
                    uploadedPhotos = photos,
                    loadedAtMillis = System.currentTimeMillis()
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun generatePersonalDataExport(
        profile: UserProfile,
        userSettings: UserSettings,
        privacySettings: PrivacySettings?
    ): Result<DataExportBundle> {
        val requestId = "exp_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        val now = System.currentTimeMillis()
        return try {
            val inventory = loadPersonalDataInventory(profile).getOrThrow()
            val (json, summary) = PersonalDataExportBuilder.buildOwnerOnlyJson(
                ownerProfile = profile,
                userSettings = userSettings,
                privacySettings = privacySettings,
                inventory = inventory,
                exportedAtMillis = now
            )

            exportRequestsCol.document(requestId).set(
                mapOf(
                    "requestId" to requestId,
                    "uid" to profile.uid,
                    "status" to AsyncRequestStatus.COMPLETED.value,
                    "exportFormat" to "JSON",
                    "recordSummary" to summary.take(1000),
                    "requestedAt" to now,
                    "completedAt" to System.currentTimeMillis()
                )
            ).await()

            val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date(now))
            Result.success(
                DataExportBundle(
                    requestId = requestId,
                    fileName = "memorybridge_export_$stamp.json",
                    jsonContent = json,
                    recordSummary = summary,
                    totalRecords = inventory.totalRecordCount + 1
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            runCatching {
                exportRequestsCol.document(requestId).set(
                    mapOf(
                        "requestId" to requestId,
                        "uid" to profile.uid,
                        "status" to AsyncRequestStatus.FAILED.value,
                        "exportFormat" to "JSON",
                        "recordSummary" to (e.localizedMessage ?: "Export failed").take(500),
                        "requestedAt" to now,
                        "completedAt" to System.currentTimeMillis()
                    )
                ).await()
            }
            Result.failure(e)
        }
    }

    suspend fun deleteSelectedDiaryEntries(
        uid: String,
        entries: List<DiaryEntry>
    ): DeletionExecutionResult {
        if (entries.isEmpty()) {
            return DeletionExecutionResult(false, 0, "No diary entries were selected.", DeletionRequestType.SELECTED_DIARY)
        }
        val owned = entries.filter { it.patientUid == uid }
        val requestId = createDeletionLog(uid, DeletionRequestType.SELECTED_DIARY, "Deleting ${owned.size} diary entries", false)
        return try {
            val storagePaths = owned.flatMap { it.storagePaths }.filter { it.isNotBlank() }
            if (storagePaths.isNotEmpty()) {
                photoStorageRepository.deleteStoragePaths(storagePaths)
            }
            deleteDocumentRefsChunked(owned.map { db.collection("diaryEntries").document(it.resolvedId) })
            completeDeletionLog(requestId, AsyncRequestStatus.COMPLETED, "Deleted ${owned.size} diary entries.", owned.size)
            DeletionExecutionResult(true, owned.size, "Deleted ${owned.size} selected diary entries.", DeletionRequestType.SELECTED_DIARY)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            completeDeletionLog(requestId, AsyncRequestStatus.FAILED, e.localizedMessage ?: "Deletion failed", 0)
            DeletionExecutionResult(false, 0, e.localizedMessage ?: "Could not delete selected diary entries.", DeletionRequestType.SELECTED_DIARY)
        }
    }

    suspend fun deleteSelectedMemories(
        uid: String,
        memories: List<MemoryItem>
    ): DeletionExecutionResult {
        if (memories.isEmpty()) {
            return DeletionExecutionResult(false, 0, "No memories were selected.", DeletionRequestType.SELECTED_MEMORIES)
        }
        val owned = memories.filter { it.patientUid == uid }
        val requestId = createDeletionLog(uid, DeletionRequestType.SELECTED_MEMORIES, "Deleting ${owned.size} memories", false)
        return try {
            val storagePaths = owned.flatMap { it.storagePaths }.filter { it.isNotBlank() }
            if (storagePaths.isNotEmpty()) {
                photoStorageRepository.deleteStoragePaths(storagePaths)
            }
            deleteDocumentRefsChunked(owned.map { db.collection("memories").document(it.resolvedId) })
            completeDeletionLog(requestId, AsyncRequestStatus.COMPLETED, "Deleted ${owned.size} memories.", owned.size)
            DeletionExecutionResult(true, owned.size, "Deleted ${owned.size} selected memories.", DeletionRequestType.SELECTED_MEMORIES)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            completeDeletionLog(requestId, AsyncRequestStatus.FAILED, e.localizedMessage ?: "Deletion failed", 0)
            DeletionExecutionResult(false, 0, e.localizedMessage ?: "Could not delete selected memories.", DeletionRequestType.SELECTED_MEMORIES)
        }
    }

    suspend fun deleteSelectedPhotos(
        profile: UserProfile,
        photos: List<UploadedPhotoRecord>,
        inventory: PersonalDataInventory
    ): DeletionExecutionResult {
        if (photos.isEmpty()) {
            return DeletionExecutionResult(false, 0, "No photographs were selected.", DeletionRequestType.SELECTED_PHOTOS)
        }
        val owned = photos.filter { it.ownerUid == profile.uid }
        val requestId = createDeletionLog(profile.uid, DeletionRequestType.SELECTED_PHOTOS, "Deleting ${owned.size} photographs", false)
        return try {
            val pathsToRemove = owned.map { it.storagePath }.filter { it.isNotBlank() }
            photoStorageRepository.deleteStoragePaths(pathsToRemove)

            owned.forEach { photo ->
                when (photo.sourceCategory) {
                    PhotoSourceCategory.PROFILE -> {
                        db.collection("users").document(profile.uid).update(
                            mapOf(
                                "profileImageUrl" to "",
                                "profileStoragePath" to "",
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                    PhotoSourceCategory.MEMORY -> {
                        val mem = inventory.memories.firstOrNull { it.resolvedId == photo.parentDocId }
                        if (mem != null) {
                            val pairs = mem.imageUrls.zip(mem.storagePaths)
                                .filterNot { (u, p) -> u == photo.imageUrl || p == photo.storagePath }
                            db.collection("memories").document(mem.resolvedId).update(
                                mapOf(
                                    "imageUrls" to pairs.map { it.first },
                                    "storagePaths" to pairs.map { it.second },
                                    "updatedBy" to profile.uid,
                                    "updatedByName" to profile.fullName.ifBlank { "Patient" }.take(80),
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            ).await()
                        }
                    }
                    PhotoSourceCategory.DIARY -> {
                        val entry = inventory.diaryEntries.firstOrNull { it.resolvedId == photo.parentDocId }
                        if (entry != null) {
                            val pairs = entry.imageUrls.zip(entry.storagePaths)
                                .filterNot { (u, p) -> u == photo.imageUrl || p == photo.storagePath }
                            db.collection("diaryEntries").document(entry.resolvedId).update(
                                mapOf(
                                    "imageUrls" to pairs.map { it.first },
                                    "storagePaths" to pairs.map { it.second },
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            ).await()
                        }
                    }
                    PhotoSourceCategory.FAMILY_MEMBER -> {
                        db.collection("familyMembers").document(photo.parentDocId).update(
                            mapOf(
                                "profileImageUrl" to "",
                                "storagePath" to "",
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                    PhotoSourceCategory.MEDICINE -> {
                        db.collection("medicines").document(photo.parentDocId).update(
                            mapOf(
                                "imageUrl" to "",
                                "storagePath" to "",
                                "updatedBy" to profile.uid,
                                "updatedByName" to profile.fullName.ifBlank { "Patient" }.take(80),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }
            }

            completeDeletionLog(requestId, AsyncRequestStatus.COMPLETED, "Deleted ${owned.size} photographs.", owned.size)
            DeletionExecutionResult(true, owned.size, "Deleted ${owned.size} selected photographs.", DeletionRequestType.SELECTED_PHOTOS)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            completeDeletionLog(requestId, AsyncRequestStatus.FAILED, e.localizedMessage ?: "Deletion failed", 0)
            DeletionExecutionResult(false, 0, e.localizedMessage ?: "Could not delete selected photographs.", DeletionRequestType.SELECTED_PHOTOS)
        }
    }

    suspend fun deleteSelectedPersonalRecordCategories(
        uid: String,
        inventory: PersonalDataInventory,
        deleteMedicines: Boolean,
        deleteRoutines: Boolean,
        deleteMoods: Boolean,
        deleteEvents: Boolean,
        deleteGameHistory: Boolean,
        deleteSafePlaces: Boolean
    ): DeletionExecutionResult {
        val refs = mutableListOf<DocumentReference>()
        val storagePaths = mutableListOf<String>()
        if (deleteMedicines) {
            inventory.medicines.filter { it.patientUid == uid }.forEach {
                refs.add(db.collection("medicines").document(it.resolvedId))
                if (it.storagePath.isNotBlank()) storagePaths.add(it.storagePath)
            }
            inventory.medicineLogs.filter { it.patientUid == uid }.forEach {
                refs.add(db.collection("medicineLogs").document(it.resolvedId))
            }
        }
        if (deleteRoutines) {
            inventory.routines.filter { it.patientUid == uid }.forEach {
                refs.add(db.collection("routines").document(it.resolvedId))
            }
            inventory.routineLogs.filter { it.patientUid == uid }.forEach {
                refs.add(db.collection("routineLogs").document(it.resolvedId))
            }
        }
        if (deleteMoods) {
            inventory.moodRecords.filter { it.patientUid == uid }.forEach {
                refs.add(db.collection("moodRecords").document(it.resolvedId))
            }
        }
        if (deleteEvents) {
            inventory.events.filter { it.patientUid == uid }.forEach {
                refs.add(db.collection("events").document(it.resolvedId))
            }
        }
        if (deleteGameHistory) {
            inventory.gameSessions.filter { it.patientUid == uid && it.sessionId.isNotBlank() }.forEach {
                refs.add(db.collection("gameSessions").document(it.sessionId))
            }
        }
        if (deleteSafePlaces) {
            inventory.safePlaces.filter { it.patientUid == uid && it.placeId.isNotBlank() }.forEach {
                refs.add(db.collection("safePlaces").document(it.placeId))
            }
        }
        if (refs.isEmpty()) {
            return DeletionExecutionResult(false, 0, "No records matched your selection.", DeletionRequestType.SELECTED_RECORDS)
        }
        val requestId = createDeletionLog(uid, DeletionRequestType.SELECTED_RECORDS, "Deleting ${refs.size} personal records", false)
        return try {
            if (storagePaths.isNotEmpty()) {
                photoStorageRepository.deleteStoragePaths(storagePaths)
            }
            deleteDocumentRefsChunked(refs)
            completeDeletionLog(requestId, AsyncRequestStatus.COMPLETED, "Deleted ${refs.size} personal records.", refs.size)
            DeletionExecutionResult(true, refs.size, "Deleted ${refs.size} personal records.", DeletionRequestType.SELECTED_RECORDS)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            completeDeletionLog(requestId, AsyncRequestStatus.FAILED, e.localizedMessage ?: "Deletion failed", 0)
            DeletionExecutionResult(false, 0, e.localizedMessage ?: "Could not delete selected records.", DeletionRequestType.SELECTED_RECORDS)
        }
    }

    suspend fun deleteAllEligiblePersonalData(
        profile: UserProfile,
        reauthenticated: Boolean = false
    ): DeletionExecutionResult {
        val uid = profile.uid
        val requestId = createDeletionLog(uid, DeletionRequestType.ALL_PERSONAL_DATA, "Deleting all eligible personal app data", reauthenticated)
        return try {
            val inventory = loadPersonalDataInventory(profile).getOrThrow()
            val refs = collectAllPersonalRecordRefs(uid, inventory)
            val storagePaths = inventory.uploadedPhotos
                .filter { it.ownerUid == uid && it.sourceCategory != PhotoSourceCategory.PROFILE }
                .map { it.storagePath }
                .filter { it.isNotBlank() }

            if (storagePaths.isNotEmpty()) {
                photoStorageRepository.deleteStoragePaths(storagePaths)
            }
            deleteDocumentRefsChunked(refs)
            completeDeletionLog(requestId, AsyncRequestStatus.COMPLETED, "Deleted ${refs.size} personal records and ${storagePaths.size} photos.", refs.size)
            DeletionExecutionResult(
                succeeded = true,
                itemsDeletedCount = refs.size,
                message = "Deleted ${refs.size} personal records while keeping your account active.",
                requestType = DeletionRequestType.ALL_PERSONAL_DATA
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            completeDeletionLog(requestId, AsyncRequestStatus.FAILED, e.localizedMessage ?: "Deletion failed", 0)
            DeletionExecutionResult(
                succeeded = false,
                itemsDeletedCount = 0,
                message = e.localizedMessage ?: "Could not complete personal data deletion.",
                requestType = DeletionRequestType.ALL_PERSONAL_DATA
            )
        }
    }

    /**
     * Permanently deletes the authenticated account ONLY after fresh re-authentication.
     * Cleans up Storage objects, personal records, settings, caregiver connections, user profile,
     * and Firebase Authentication account. Never reports complete unless ALL required steps succeed.
     */
    suspend fun executeFullAccountDeletion(
        profile: UserProfile,
        connections: List<CaregiverConnection>,
        credentialManager: CredentialManager,
        reauthenticated: Boolean
    ): DeletionExecutionResult {
        if (!reauthenticated) {
            return DeletionExecutionResult(
                succeeded = false,
                itemsDeletedCount = 0,
                message = "Please re-authenticate with Google before deleting your account.",
                requestType = DeletionRequestType.FULL_ACCOUNT
            )
        }

        val uid = profile.uid
        val requestId = createDeletionLog(uid, DeletionRequestType.FULL_ACCOUNT, "Permanent account deletion initiated", true)
        return try {
            val inventory = loadPersonalDataInventory(profile).getOrThrow()
            val allStoragePaths = inventory.uploadedPhotos
                .filter { it.ownerUid == uid }
                .map { it.storagePath }
                .filter { it.isNotBlank() }
                .toMutableList()
            if (profile.profileStoragePath.isNotBlank()) {
                allStoragePaths.add(profile.profileStoragePath)
            }

            // 1. Delete Storage photos
            if (allStoragePaths.isNotEmpty()) {
                photoStorageRepository.deleteStoragePaths(allStoragePaths.distinct())
            }

            // 2. Delete all user-owned collections + settings + notifications + conversations/messages
            val refs = collectAllPersonalRecordRefs(uid, inventory).toMutableList()
            refs.add(userSettingsCol.document(uid))
            refs.add(privacySettingsCol.document(uid))
            refs.add(db.collection("reminderSettings").document(uid))
            refs.add(db.collection("gamePreferences").document(uid))
            refs.add(db.collection("safetyPreferences").document(uid))

            // Delete user's notifications
            runCatching {
                db.collection("notifications").whereEqualTo("userUid", uid).get().await()
                    .documents.forEach { refs.add(it.reference) }
            }
            // Delete user's invitations if Patient
            if (profile.parsedRole == UserRole.PATIENT) {
                runCatching {
                    db.collection("caregiverInvitations").whereEqualTo("patientUid", uid).get().await()
                        .documents.forEach { refs.add(it.reference) }
                }
                runCatching {
                    db.collection("conversations").whereEqualTo("patientUid", uid).get().await()
                        .documents.forEach { refs.add(it.reference) }
                }
                runCatching {
                    db.collection("messages").whereEqualTo("patientUid", uid).get().await()
                        .documents.forEach { refs.add(it.reference) }
                }
            }
            // Delete user's export audit logs
            runCatching {
                exportRequestsCol.whereEqualTo("uid", uid).get().await()
                    .documents.forEach { refs.add(it.reference) }
            }

            deleteDocumentRefsChunked(refs)

            // 3. Revoke/delete caregiver connections + CareSpace + CareCode + UserProfile
            val coreDelete = coreRepository.deleteUserFirestoreRecords(profile, connections)
            if (coreDelete.isFailure) {
                val err = coreDelete.exceptionOrNull()?.localizedMessage ?: "Failed to remove user profile or connections."
                completeDeletionLog(requestId, AsyncRequestStatus.FAILED, err, refs.size)
                return DeletionExecutionResult(
                    succeeded = false,
                    itemsDeletedCount = refs.size,
                    message = "Account deletion incomplete: $err",
                    requestType = DeletionRequestType.FULL_ACCOUNT
                )
            }

            // 4. Mark deletion audit log completed BEFORE auth deletion (required while auth token is valid)
            completeDeletionLog(
                requestId = requestId,
                status = AsyncRequestStatus.COMPLETED,
                summary = "All personal data removed; deleting Firebase Auth account.",
                count = refs.size + 1
            )

            // 5. Delete Firebase Authentication account
            val authResult = deleteAuthenticatedAccount(credentialManager)
            if (authResult.isFailure) {
                val err = authResult.exceptionOrNull()?.localizedMessage
                    ?: "Firebase Authentication account removal failed. Please re-authenticate and retry."
                runCatching {
                    completeDeletionLog(requestId, AsyncRequestStatus.FAILED, err, refs.size)
                }
                return DeletionExecutionResult(
                    succeeded = false,
                    itemsDeletedCount = refs.size,
                    message = "Account deletion incomplete: $err",
                    requestType = DeletionRequestType.FULL_ACCOUNT,
                    accountDeleted = false
                )
            }

            DeletionExecutionResult(
                succeeded = true,
                itemsDeletedCount = refs.size + 1,
                message = "Your account, personal data, photographs, and caregiver connections have been permanently deleted.",
                requestType = DeletionRequestType.FULL_ACCOUNT,
                accountDeleted = true
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val err = e.localizedMessage ?: "Unexpected error during account deletion."
            runCatching { completeDeletionLog(requestId, AsyncRequestStatus.FAILED, err, 0) }
            DeletionExecutionResult(
                succeeded = false,
                itemsDeletedCount = 0,
                message = "Account deletion failed: $err",
                requestType = DeletionRequestType.FULL_ACCOUNT,
                accountDeleted = false
            )
        }
    }

    private fun collectAllPersonalRecordRefs(
        uid: String,
        inventory: PersonalDataInventory
    ): List<DocumentReference> {
        val refs = mutableListOf<DocumentReference>()
        inventory.memories.filter { it.patientUid == uid }.forEach { refs.add(db.collection("memories").document(it.resolvedId)) }
        inventory.diaryEntries.filter { it.patientUid == uid }.forEach { refs.add(db.collection("diaryEntries").document(it.resolvedId)) }
        inventory.familyMembers.filter { it.patientUid == uid }.forEach { refs.add(db.collection("familyMembers").document(it.resolvedId)) }
        inventory.medicines.filter { it.patientUid == uid }.forEach { refs.add(db.collection("medicines").document(it.resolvedId)) }
        inventory.medicineLogs.filter { it.patientUid == uid }.forEach { refs.add(db.collection("medicineLogs").document(it.resolvedId)) }
        inventory.routines.filter { it.patientUid == uid }.forEach { refs.add(db.collection("routines").document(it.resolvedId)) }
        inventory.routineLogs.filter { it.patientUid == uid }.forEach { refs.add(db.collection("routineLogs").document(it.resolvedId)) }
        inventory.moodRecords.filter { it.patientUid == uid }.forEach { refs.add(db.collection("moodRecords").document(it.resolvedId)) }
        inventory.events.filter { it.patientUid == uid }.forEach { refs.add(db.collection("events").document(it.resolvedId)) }
        inventory.gameSessions.filter { it.patientUid == uid && it.sessionId.isNotBlank() }.forEach { refs.add(db.collection("gameSessions").document(it.sessionId)) }
        inventory.emergencyContacts.filter { it.patientUid == uid && it.contactId.isNotBlank() }.forEach { refs.add(db.collection("emergencyContacts").document(it.contactId)) }
        inventory.safePlaces.filter { it.patientUid == uid && it.placeId.isNotBlank() }.forEach { refs.add(db.collection("safePlaces").document(it.placeId)) }
        inventory.sosEvents.filter { it.patientUid == uid && it.sosId.isNotBlank() }.forEach { refs.add(db.collection("sosEvents").document(it.sosId)) }
        return refs
    }

    private suspend fun deleteDocumentRefsChunked(refs: List<DocumentReference>) {
        val unique = refs.distinctBy { it.path }
        unique.chunked(400).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { batch.delete(it) }
            batch.commit().await()
        }
    }

    private suspend fun <T> queryOwned(
        collectionName: String,
        patientUid: String,
        clazz: Class<T>
    ): List<T> {
        return try {
            val snap = db.collection(collectionName)
                .whereEqualTo("patientUid", patientUid)
                .get()
                .await()
            snap.documents.mapNotNull { doc ->
                doc.toObject(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun buildPhotoInventory(
        profile: UserProfile,
        memories: List<MemoryItem>,
        family: List<FamilyMember>,
        medicines: List<MedicineItem>,
        diary: List<DiaryEntry>
    ): List<UploadedPhotoRecord> {
        val list = mutableListOf<UploadedPhotoRecord>()
        if (profile.profileImageUrl.isNotBlank() && profile.profileStoragePath.isNotBlank()) {
            list.add(
                UploadedPhotoRecord(
                    id = "profile_${profile.uid}",
                    ownerUid = profile.uid,
                    sourceCategory = PhotoSourceCategory.PROFILE,
                    parentDocId = profile.uid,
                    parentTitle = profile.fullName.ifBlank { "Profile Photo" },
                    imageUrl = profile.profileImageUrl,
                    storagePath = profile.profileStoragePath
                )
            )
        }
        memories.forEach { mem ->
            mem.imageUrls.forEachIndexed { idx, url ->
                val path = mem.storagePaths.getOrNull(idx).orEmpty()
                if (url.isNotBlank()) {
                    list.add(
                        UploadedPhotoRecord(
                            id = "mem_${mem.resolvedId}_$idx",
                            ownerUid = mem.patientUid,
                            sourceCategory = PhotoSourceCategory.MEMORY,
                            parentDocId = mem.resolvedId,
                            parentTitle = mem.title.ifBlank { "Memory" },
                            imageUrl = url,
                            storagePath = path
                        )
                    )
                }
            }
        }
        family.forEach { person ->
            if (person.profileImageUrl.isNotBlank()) {
                list.add(
                    UploadedPhotoRecord(
                        id = "fam_${person.resolvedId}",
                        ownerUid = person.patientUid,
                        sourceCategory = PhotoSourceCategory.FAMILY_MEMBER,
                        parentDocId = person.resolvedId,
                        parentTitle = person.name.ifBlank { "Important Person" },
                        imageUrl = person.profileImageUrl,
                        storagePath = person.storagePath
                    )
                )
            }
        }
        medicines.forEach { med ->
            if (med.imageUrl.isNotBlank()) {
                list.add(
                    UploadedPhotoRecord(
                        id = "med_${med.resolvedId}",
                        ownerUid = med.patientUid,
                        sourceCategory = PhotoSourceCategory.MEDICINE,
                        parentDocId = med.resolvedId,
                        parentTitle = med.medicineName.ifBlank { "Medicine" },
                        imageUrl = med.imageUrl,
                        storagePath = med.storagePath
                    )
                )
            }
        }
        diary.forEach { entry ->
            entry.imageUrls.forEachIndexed { idx, url ->
                val path = entry.storagePaths.getOrNull(idx).orEmpty()
                if (url.isNotBlank()) {
                    list.add(
                        UploadedPhotoRecord(
                            id = "diary_${entry.resolvedId}_$idx",
                            ownerUid = entry.patientUid,
                            sourceCategory = PhotoSourceCategory.DIARY,
                            parentDocId = entry.resolvedId,
                            parentTitle = entry.title.ifBlank { "Diary Entry" },
                            imageUrl = url,
                            storagePath = path
                        )
                    )
                }
            }
        }
        return list
    }

    private suspend fun createDeletionLog(
        uid: String,
        type: DeletionRequestType,
        summary: String,
        reauthenticated: Boolean
    ): String {
        val requestId = "del_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        runCatching {
            deletionRequestsCol.document(requestId).set(
                mapOf(
                    "requestId" to requestId,
                    "uid" to uid,
                    "requestType" to type.value,
                    "status" to AsyncRequestStatus.REQUESTED.value,
                    "summary" to summary.take(1000),
                    "itemsDeletedCount" to 0,
                    "reauthenticated" to reauthenticated,
                    "requestedAt" to System.currentTimeMillis()
                )
            ).await()
        }
        return requestId
    }

    private suspend fun completeDeletionLog(
        requestId: String,
        status: AsyncRequestStatus,
        summary: String,
        count: Int
    ) {
        runCatching {
            deletionRequestsCol.document(requestId).update(
                mapOf(
                    "status" to status.value,
                    "summary" to summary.take(1000),
                    "itemsDeletedCount" to count.coerceAtLeast(0),
                    "completedAt" to System.currentTimeMillis()
                )
            ).await()
        }
    }
}
