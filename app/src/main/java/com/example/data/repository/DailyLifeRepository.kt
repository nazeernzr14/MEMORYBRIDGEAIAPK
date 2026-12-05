package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.CalendarEvent
import com.example.data.model.DailyRoutine
import com.example.data.model.DiaryEntry
import com.example.data.model.EntryPrivacy
import com.example.data.model.EventCategory
import com.example.data.model.MoodLevel
import com.example.data.model.MoodRecord
import com.example.data.model.RoutineLog
import com.example.data.model.RoutineLogStatus
import com.example.data.model.SyncSnapshot
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.example.utils.ValidationResult
import com.example.utils.ValidationUtils
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.Date

/**
 * Firestore data layer for Stage 5: Private Personal Diary, Daily Routines,
 * Routine Completion Logs, Mood Tracker, and Calendar Events.
 *
 * Enforces patient privacy at the query layer as well as in firestore.rules:
 * Caregivers ONLY query SHARED_WITH_CAREGIVER diary entries and mood records.
 */
class DailyLifeRepository(context: Context) {
    private val appContext = context.applicationContext
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(
        appContext.getString(R.string.firestore_database_id)
    )

    private val diaryCol get() = db.collection("diaryEntries")
    private val routinesCol get() = db.collection("routines")
    private val routineLogsCol get() = db.collection("routineLogs")
    private val moodCol get() = db.collection("moodRecords")
    private val eventsCol get() = db.collection("events")

    fun newDiaryEntryId(): String = diaryCol.document().id
    fun newRoutineId(): String = routinesCol.document().id
    fun newMoodRecordId(): String = moodCol.document().id
    fun newEventId(): String = eventsCol.document().id

    // =========================================================================
    // 1. Personal Diary (Privacy-Enforced)
    // =========================================================================

    fun observeDiaryEntries(
        patientUid: String,
        isPatientOwner: Boolean
    ): Flow<SyncSnapshot<DiaryEntry>> = callbackFlow {
        if (patientUid.isBlank()) {
            trySend(SyncSnapshot())
            close()
            return@callbackFlow
        }
        val baseQuery = diaryCol.whereEqualTo("patientUid", patientUid)
        val query = (if (isPatientOwner) {
            baseQuery
        } else {
            // Caregivers may ONLY list entries explicitly shared by the patient
            baseQuery.whereEqualTo("privacy", EntryPrivacy.SHARED_WITH_CAREGIVER.value)
        }).limit(200)
        val listener = query.addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
            if (error != null) {
                handleFirestoreError(error, OperationType.LIST, "diaryEntries")
                close(error)
                return@addSnapshotListener
            }
            val items = snapshot?.documents?.mapNotNull { doc ->
                doc.toObject(
                    DiaryEntry::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }.orEmpty().sortedByDescending {
                it.entryDate?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L
            }
            trySend(
                SyncSnapshot(
                    items = items,
                    isFromCache = snapshot?.metadata?.isFromCache ?: false,
                    hasPendingWrites = snapshot?.metadata?.hasPendingWrites() ?: false
                )
            )
        }
        awaitClose { listener.remove() }
    }

    suspend fun createDiaryEntry(
        entryId: String,
        patientUid: String,
        title: String,
        content: String,
        imageUrls: List<String>,
        storagePaths: List<String>,
        entryDateMillis: Long,
        privacy: EntryPrivacy
    ): Result<Unit> = runCatchingMapped(OperationType.CREATE, "diaryEntries/$entryId") {
        requireValid(ValidationUtils.validateDiaryTitle(title))
        requireValid(ValidationUtils.validateDiaryContent(content))
        require(imageUrls.size == storagePaths.size && imageUrls.size <= 5) {
            "Up to 5 photographs may be attached to a diary entry."
        }
        val payload = hashMapOf<String, Any>(
            "entryId" to entryId,
            "patientUid" to patientUid,
            "title" to title.trim(),
            "content" to content.trim(),
            "imageUrls" to imageUrls,
            "storagePaths" to storagePaths,
            "entryDate" to Timestamp(Date(entryDateMillis)),
            "privacy" to privacy.value,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        diaryCol.document(entryId).set(payload).await()
    }

    suspend fun updateDiaryEntry(
        entryId: String,
        title: String,
        content: String,
        imageUrls: List<String>,
        storagePaths: List<String>,
        entryDateMillis: Long,
        privacy: EntryPrivacy
    ): Result<Unit> = runCatchingMapped(OperationType.UPDATE, "diaryEntries/$entryId") {
        requireValid(ValidationUtils.validateDiaryTitle(title))
        requireValid(ValidationUtils.validateDiaryContent(content))
        require(imageUrls.size == storagePaths.size && imageUrls.size <= 5) {
            "Up to 5 photographs may be attached to a diary entry."
        }
        val updates = hashMapOf<String, Any>(
            "title" to title.trim(),
            "content" to content.trim(),
            "imageUrls" to imageUrls,
            "storagePaths" to storagePaths,
            "entryDate" to Timestamp(Date(entryDateMillis)),
            "privacy" to privacy.value,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        diaryCol.document(entryId).update(updates).await()
    }

    suspend fun updateDiaryPrivacy(
        entryId: String,
        privacy: EntryPrivacy
    ): Result<Unit> = runCatchingMapped(OperationType.UPDATE, "diaryEntries/$entryId") {
        diaryCol.document(entryId).update(
            mapOf(
                "privacy" to privacy.value,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun deleteDiaryEntry(entryId: String): Result<Unit> =
        runCatchingMapped(OperationType.DELETE, "diaryEntries/$entryId") {
            diaryCol.document(entryId).delete().await()
        }

    // =========================================================================
    // 2. Daily Routines & Routine Logs
    // =========================================================================

    fun observeRoutines(patientUid: String): Flow<SyncSnapshot<DailyRoutine>> = callbackFlow {
        if (patientUid.isBlank()) {
            trySend(SyncSnapshot())
            close()
            return@callbackFlow
        }
        val listener = routinesCol
            .whereEqualTo("patientUid", patientUid)
            .limit(100)
            .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, "routines")
                    close(error)
                    return@addSnapshotListener
                }
                val items = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(
                        DailyRoutine::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }.orEmpty().sortedWith(
                    compareByDescending<DailyRoutine> { it.isActive }
                        .thenBy { it.scheduledTime }
                        .thenBy { it.title.lowercase() }
                )
                trySend(
                    SyncSnapshot(
                        items = items,
                        isFromCache = snapshot?.metadata?.isFromCache ?: false,
                        hasPendingWrites = snapshot?.metadata?.hasPendingWrites() ?: false
                    )
                )
            }
        awaitClose { listener.remove() }
    }

    suspend fun createRoutine(
        routineId: String,
        patientUid: String,
        title: String,
        description: String,
        iconKey: String,
        scheduledTime: String,
        recurringDays: List<Int>,
        isActive: Boolean
    ): Result<Unit> = runCatchingMapped(OperationType.CREATE, "routines/$routineId") {
        requireValid(ValidationUtils.validateRoutineTitle(title))
        requireValid(ValidationUtils.validateRoutineDescription(description))
        require(ValidationUtils.isValidTimeToken(scheduledTime)) {
            "Please select a valid activity time."
        }
        val cleanDays = recurringDays.filter { it in 1..7 }.distinct().sorted()
        require(cleanDays.isNotEmpty()) {
            "Please select at least one day of the week."
        }
        val payload = hashMapOf<String, Any>(
            "routineId" to routineId,
            "patientUid" to patientUid,
            "title" to title.trim(),
            "description" to description.trim(),
            "iconKey" to iconKey.trim().take(40).ifBlank { "CUSTOM" },
            "scheduledTime" to scheduledTime.trim(),
            "recurringDays" to cleanDays,
            "isActive" to isActive,
            "createdBy" to patientUid,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        routinesCol.document(routineId).set(payload).await()
    }

    suspend fun updateRoutine(
        routineId: String,
        title: String,
        description: String,
        iconKey: String,
        scheduledTime: String,
        recurringDays: List<Int>,
        isActive: Boolean
    ): Result<Unit> = runCatchingMapped(OperationType.UPDATE, "routines/$routineId") {
        requireValid(ValidationUtils.validateRoutineTitle(title))
        requireValid(ValidationUtils.validateRoutineDescription(description))
        require(ValidationUtils.isValidTimeToken(scheduledTime)) {
            "Please select a valid activity time."
        }
        val cleanDays = recurringDays.filter { it in 1..7 }.distinct().sorted()
        require(cleanDays.isNotEmpty()) {
            "Please select at least one day of the week."
        }
        val updates = hashMapOf<String, Any>(
            "title" to title.trim(),
            "description" to description.trim(),
            "iconKey" to iconKey.trim().take(40).ifBlank { "CUSTOM" },
            "scheduledTime" to scheduledTime.trim(),
            "recurringDays" to cleanDays,
            "isActive" to isActive,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        routinesCol.document(routineId).update(updates).await()
    }

    suspend fun deleteRoutine(routineId: String): Result<Unit> =
        runCatchingMapped(OperationType.DELETE, "routines/$routineId") {
            routinesCol.document(routineId).delete().await()
        }

    fun observeRoutineLogs(patientUid: String): Flow<SyncSnapshot<RoutineLog>> = callbackFlow {
        if (patientUid.isBlank()) {
            trySend(SyncSnapshot())
            close()
            return@callbackFlow
        }
        val listener = routineLogsCol
            .whereEqualTo("patientUid", patientUid)
            .limit(250)
            .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, "routineLogs")
                    close(error)
                    return@addSnapshotListener
                }
                val items = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(
                        RoutineLog::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }.orEmpty().sortedByDescending {
                    it.scheduledTime?.toDate()?.time ?: it.updatedAt?.toDate()?.time ?: 0L
                }
                trySend(
                    SyncSnapshot(
                        items = items,
                        isFromCache = snapshot?.metadata?.isFromCache ?: false,
                        hasPendingWrites = snapshot?.metadata?.hasPendingWrites() ?: false
                    )
                )
            }
        awaitClose { listener.remove() }
    }

    suspend fun logRoutineStatus(
        routineId: String,
        routineTitle: String,
        patientUid: String,
        scheduledMillis: Long,
        status: RoutineLogStatus
    ): Result<Unit> = runCatchingMapped(OperationType.WRITE, "routineLogs") {
        val logId = "${routineId}_${scheduledMillis / 60_000L}"
        val docRef = routineLogsCol.document(logId)
        val existing = docRef.get().await()
        val completedValue: Any? = if (status == RoutineLogStatus.COMPLETED) {
            FieldValue.serverTimestamp()
        } else {
            null
        }
        if (existing.exists()) {
            val updates = hashMapOf<String, Any?>(
                "routineTitle" to routineTitle.trim().take(100),
                "completedAt" to completedValue,
                "status" to status.value,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.update(updates).await()
        } else {
            val payload = hashMapOf<String, Any?>(
                "logId" to logId,
                "routineId" to routineId,
                "routineTitle" to routineTitle.trim().take(100),
                "patientUid" to patientUid,
                "scheduledTime" to Timestamp(Date(scheduledMillis)),
                "completedAt" to completedValue,
                "status" to status.value,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
        }
    }

    // =========================================================================
    // 3. Mood Tracker (Privacy-Enforced)
    // =========================================================================

    fun observeMoodRecords(
        patientUid: String,
        isPatientOwner: Boolean
    ): Flow<SyncSnapshot<MoodRecord>> = callbackFlow {
        if (patientUid.isBlank()) {
            trySend(SyncSnapshot())
            close()
            return@callbackFlow
        }
        val baseQuery = moodCol.whereEqualTo("patientUid", patientUid)
        val query = (if (isPatientOwner) {
            baseQuery
        } else {
            // Caregivers may ONLY list mood records explicitly shared by the patient
            baseQuery.whereEqualTo("privacy", EntryPrivacy.SHARED_WITH_CAREGIVER.value)
        }).limit(200)
        val listener = query.addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
            if (error != null) {
                handleFirestoreError(error, OperationType.LIST, "moodRecords")
                close(error)
                return@addSnapshotListener
            }
            val items = snapshot?.documents?.mapNotNull { doc ->
                doc.toObject(
                    MoodRecord::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }.orEmpty().sortedByDescending {
                it.moodDate?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L
            }
            trySend(
                SyncSnapshot(
                    items = items,
                    isFromCache = snapshot?.metadata?.isFromCache ?: false,
                    hasPendingWrites = snapshot?.metadata?.hasPendingWrites() ?: false
                )
            )
        }
        awaitClose { listener.remove() }
    }

    suspend fun logMoodRecord(
        moodId: String,
        patientUid: String,
        mood: MoodLevel,
        note: String,
        moodDateMillis: Long,
        privacy: EntryPrivacy
    ): Result<Unit> = runCatchingMapped(OperationType.CREATE, "moodRecords/$moodId") {
        requireValid(ValidationUtils.validateMoodNote(note))
        val payload = hashMapOf<String, Any>(
            "moodId" to moodId,
            "patientUid" to patientUid,
            "mood" to mood.value,
            "note" to note.trim(),
            "moodDate" to Timestamp(Date(moodDateMillis)),
            "privacy" to privacy.value,
            "createdAt" to FieldValue.serverTimestamp()
        )
        moodCol.document(moodId).set(payload).await()
    }

    suspend fun updateMoodPrivacy(
        moodId: String,
        privacy: EntryPrivacy
    ): Result<Unit> = runCatchingMapped(OperationType.UPDATE, "moodRecords/$moodId") {
        moodCol.document(moodId).update("privacy", privacy.value).await()
    }

    suspend fun deleteMoodRecord(moodId: String): Result<Unit> =
        runCatchingMapped(OperationType.DELETE, "moodRecords/$moodId") {
            moodCol.document(moodId).delete().await()
        }

    // =========================================================================
    // 4. Calendar & Events
    // =========================================================================

    fun observeEvents(patientUid: String): Flow<SyncSnapshot<CalendarEvent>> = callbackFlow {
        if (patientUid.isBlank()) {
            trySend(SyncSnapshot())
            close()
            return@callbackFlow
        }
        val listener = eventsCol
            .whereEqualTo("patientUid", patientUid)
            .limit(150)
            .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, "events")
                    close(error)
                    return@addSnapshotListener
                }
                val items = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(
                        CalendarEvent::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }.orEmpty().sortedWith(
                    compareBy<CalendarEvent> { it.eventDate?.toDate()?.time ?: Long.MAX_VALUE }
                        .thenBy { it.startTime }
                )
                trySend(
                    SyncSnapshot(
                        items = items,
                        isFromCache = snapshot?.metadata?.isFromCache ?: false,
                        hasPendingWrites = snapshot?.metadata?.hasPendingWrites() ?: false
                    )
                )
            }
        awaitClose { listener.remove() }
    }

    suspend fun createEvent(
        eventId: String,
        patientUid: String,
        title: String,
        description: String,
        category: EventCategory,
        eventDateMillis: Long,
        startTime: String,
        endTime: String,
        location: String,
        reminderMillis: Long?,
        reminderMinutesBefore: Int,
        createdByUid: String,
        createdByName: String
    ): Result<Unit> = runCatchingMapped(OperationType.CREATE, "events/$eventId") {
        requireValid(ValidationUtils.validateEventTitle(title))
        requireValid(ValidationUtils.validateEventDescription(description))
        requireValid(ValidationUtils.validateLocation(location))
        requireValid(ValidationUtils.validateEventTimes(startTime, endTime))
        val payload = hashMapOf<String, Any?>(
            "eventId" to eventId,
            "patientUid" to patientUid,
            "title" to title.trim(),
            "description" to description.trim(),
            "category" to category.value,
            "eventDate" to Timestamp(Date(eventDateMillis)),
            "startTime" to startTime.trim(),
            "endTime" to endTime.trim(),
            "location" to location.trim(),
            "reminderTime" to reminderMillis?.let { Timestamp(Date(it)) },
            "reminderMinutesBefore" to reminderMinutesBefore,
            "createdBy" to createdByUid,
            "createdByName" to createdByName.trim().take(80).ifBlank { "Family Member" },
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        eventsCol.document(eventId).set(payload).await()
    }

    suspend fun updateEvent(
        eventId: String,
        title: String,
        description: String,
        category: EventCategory,
        eventDateMillis: Long,
        startTime: String,
        endTime: String,
        location: String,
        reminderMillis: Long?,
        reminderMinutesBefore: Int
    ): Result<Unit> = runCatchingMapped(OperationType.UPDATE, "events/$eventId") {
        requireValid(ValidationUtils.validateEventTitle(title))
        requireValid(ValidationUtils.validateEventDescription(description))
        requireValid(ValidationUtils.validateLocation(location))
        requireValid(ValidationUtils.validateEventTimes(startTime, endTime))
        val updates = hashMapOf<String, Any?>(
            "title" to title.trim(),
            "description" to description.trim(),
            "category" to category.value,
            "eventDate" to Timestamp(Date(eventDateMillis)),
            "startTime" to startTime.trim(),
            "endTime" to endTime.trim(),
            "location" to location.trim(),
            "reminderTime" to reminderMillis?.let { Timestamp(Date(it)) },
            "reminderMinutesBefore" to reminderMinutesBefore,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        eventsCol.document(eventId).update(updates).await()
    }

    suspend fun deleteEvent(eventId: String): Result<Unit> =
        runCatchingMapped(OperationType.DELETE, "events/$eventId") {
            eventsCol.document(eventId).delete().await()
        }

    // =========================================================================
    // Helpers
    // =========================================================================

    private fun requireValid(result: ValidationResult) {
        if (result is ValidationResult.Invalid) {
            throw IllegalArgumentException(result.message)
        }
    }

    private suspend inline fun <T> runCatchingMapped(
        op: OperationType,
        path: String,
        block: suspend () -> T
    ): Result<T> {
        return try {
            Result.success(block())
        } catch (e: CancellationException) {
            throw e
        } catch (e: IllegalArgumentException) {
            Result.failure(e)
        } catch (e: Exception) {
            handleFirestoreError(e, op, path)
            val msg = e.localizedMessage?.takeIf { it.isNotBlank() }
                ?: "Unable to complete that action right now. Please check your connection."
            Result.failure(IllegalStateException(msg, e))
        }
    }
}
