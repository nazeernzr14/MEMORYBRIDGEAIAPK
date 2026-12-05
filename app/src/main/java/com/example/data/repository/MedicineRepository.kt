package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.CareNotification
import com.example.data.model.CareNotificationType
import com.example.data.model.MedicineFrequency
import com.example.data.model.MedicineItem
import com.example.data.model.MedicineLog
import com.example.data.model.MedicineLogStatus
import com.example.data.model.ReminderSettings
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
 * Firestore data layer for Stage 4 Medicine Management, Medicine History Logs,
 * Caregiver Notifications, and Patient Reminder Settings.
 */
class MedicineRepository(context: Context) {
    private val appContext = context.applicationContext
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(
        appContext.getString(R.string.firestore_database_id)
    )

    private val medicinesCol get() = db.collection("medicines")
    private val logsCol get() = db.collection("medicineLogs")
    private val notificationsCol get() = db.collection("notifications")
    private val settingsCol get() = db.collection("reminderSettings")

    fun newMedicineId(): String = medicinesCol.document().id

    fun observeMedicines(patientUid: String): Flow<SyncSnapshot<MedicineItem>> = callbackFlow {
        if (patientUid.isBlank()) {
            trySend(SyncSnapshot())
            close()
            return@callbackFlow
        }
        val listener = medicinesCol
            .whereEqualTo("patientUid", patientUid)
            .limit(100)
            .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, "medicines")
                    close(error)
                    return@addSnapshotListener
                }
                val items = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(
                        MedicineItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }.orEmpty().sortedWith(
                    compareByDescending<MedicineItem> { it.isActive }
                        .thenBy { it.reminderTimes.minOrNull().orEmpty() }
                        .thenBy { it.medicineName.lowercase() }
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

    fun observeMedicineLogs(patientUid: String): Flow<SyncSnapshot<MedicineLog>> = callbackFlow {
        if (patientUid.isBlank()) {
            trySend(SyncSnapshot())
            close()
            return@callbackFlow
        }
        val listener = logsCol
            .whereEqualTo("patientUid", patientUid)
            .limit(250)
            .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, "medicineLogs")
                    close(error)
                    return@addSnapshotListener
                }
                val items = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(
                        MedicineLog::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }.orEmpty().sortedByDescending {
                    it.scheduledTime?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L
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

    fun observeNotificationsForUser(userUid: String): Flow<List<CareNotification>> = callbackFlow {
        if (userUid.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val listener = notificationsCol
            .whereEqualTo("userUid", userUid)
            .limit(100)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, "notifications")
                    close(error)
                    return@addSnapshotListener
                }
                val items = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(
                        CareNotification::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }.orEmpty().sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                trySend(items)
            }
        awaitClose { listener.remove() }
    }

    fun observeReminderSettings(patientUid: String): Flow<ReminderSettings> = callbackFlow {
        if (patientUid.isBlank()) {
            trySend(ReminderSettings())
            close()
            return@callbackFlow
        }
        val listener = settingsCol.document(patientUid).addSnapshotListener { snapshot, error ->
            if (error != null) {
                handleFirestoreError(error, OperationType.GET, "reminderSettings/$patientUid")
                close(error)
                return@addSnapshotListener
            }
            val parsed = if (snapshot != null && snapshot.exists()) {
                snapshot.toObject(
                    ReminderSettings::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: ReminderSettings(patientUid = patientUid)
            } else {
                ReminderSettings(patientUid = patientUid)
            }
            trySend(parsed)
        }
        awaitClose { listener.remove() }
    }

    suspend fun createMedicine(
        medicineId: String,
        patientUid: String,
        patientName: String,
        medicineName: String,
        dosage: String,
        instructions: String,
        frequency: MedicineFrequency,
        reminderTimes: List<String>,
        selectedDays: List<Int>,
        startDateMillis: Long,
        endDateMillis: Long?,
        notes: String,
        imageUrl: String,
        storagePath: String,
        isActive: Boolean
    ): Result<String> {
        return try {
            validateMedicineFields(
                medicineName = medicineName,
                dosage = dosage,
                instructions = instructions,
                reminderTimes = reminderTimes,
                notes = notes,
                startDateMillis = startDateMillis,
                endDateMillis = endDateMillis
            )?.let { return Result.failure(IllegalArgumentException(it)) }

            val cleanTimes = reminderTimes.map { it.trim() }.filter { it.isNotEmpty() }.distinct().sorted()
            val cleanDays = normalizeSelectedDays(frequency, selectedDays)
            val data = hashMapOf<String, Any?>(
                "medicineId" to medicineId,
                "patientUid" to patientUid,
                "medicineName" to medicineName.trim().take(120),
                "imageUrl" to imageUrl.trim().take(1000),
                "storagePath" to storagePath.trim().take(300),
                "dosage" to dosage.trim().take(80),
                "instructions" to instructions.trim().take(500),
                "frequency" to frequency.value,
                "reminderTimes" to cleanTimes,
                "selectedDays" to cleanDays,
                "startDate" to Timestamp(Date(startDateMillis)),
                "endDate" to endDateMillis?.let { Timestamp(Date(it)) },
                "notes" to notes.trim().take(1000),
                "createdBy" to patientUid,
                "createdByName" to patientName.trim().ifBlank { "Patient" }.take(80),
                "updatedBy" to patientUid,
                "updatedByName" to patientName.trim().ifBlank { "Patient" }.take(80),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
                "isActive" to isActive
            )
            medicinesCol.document(medicineId).set(data).await()
            Result.success(medicineId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "medicines/$medicineId")
            Result.failure(e)
        }
    }

    suspend fun updateMedicineByPatient(
        medicineId: String,
        patientUid: String,
        patientName: String,
        medicineName: String,
        dosage: String,
        instructions: String,
        frequency: MedicineFrequency,
        reminderTimes: List<String>,
        selectedDays: List<Int>,
        startDateMillis: Long,
        endDateMillis: Long?,
        notes: String,
        imageUrl: String,
        storagePath: String,
        isActive: Boolean
    ): Result<Unit> {
        return try {
            validateMedicineFields(
                medicineName = medicineName,
                dosage = dosage,
                instructions = instructions,
                reminderTimes = reminderTimes,
                notes = notes,
                startDateMillis = startDateMillis,
                endDateMillis = endDateMillis
            )?.let { return Result.failure(IllegalArgumentException(it)) }

            val cleanTimes = reminderTimes.map { it.trim() }.filter { it.isNotEmpty() }.distinct().sorted()
            val cleanDays = normalizeSelectedDays(frequency, selectedDays)
            val updates = hashMapOf<String, Any?>(
                "medicineName" to medicineName.trim().take(120),
                "imageUrl" to imageUrl.trim().take(1000),
                "storagePath" to storagePath.trim().take(300),
                "dosage" to dosage.trim().take(80),
                "instructions" to instructions.trim().take(500),
                "frequency" to frequency.value,
                "reminderTimes" to cleanTimes,
                "selectedDays" to cleanDays,
                "startDate" to Timestamp(Date(startDateMillis)),
                "endDate" to endDateMillis?.let { Timestamp(Date(it)) },
                "notes" to notes.trim().take(1000),
                "isActive" to isActive,
                "updatedBy" to patientUid,
                "updatedByName" to patientName.trim().ifBlank { "Patient" }.take(80),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            medicinesCol.document(medicineId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "medicines/$medicineId")
            Result.failure(e)
        }
    }

    /**
     * Authorized caregiver schedule-only update. Enforced by Firestore security rules:
     * dosage, instructions, medicineName, and startDate are NEVER modified here.
     */
    suspend fun updateMedicineScheduleByCaregiver(
        medicine: MedicineItem,
        caregiverUid: String,
        caregiverName: String,
        frequency: MedicineFrequency,
        reminderTimes: List<String>,
        selectedDays: List<Int>,
        endDateMillis: Long?,
        notes: String,
        isActive: Boolean
    ): Result<Unit> {
        return try {
            (ValidationUtils.validateReminderTimes(reminderTimes) as? ValidationResult.Invalid)?.let {
                return Result.failure(IllegalArgumentException(it.message))
            }
            (ValidationUtils.validateMedicineNotes(notes) as? ValidationResult.Invalid)?.let {
                return Result.failure(IllegalArgumentException(it.message))
            }
            val startMillis = medicine.startDate?.toDate()?.time ?: 0L
            if (endDateMillis != null && startMillis > 0L && endDateMillis < startMillis) {
                return Result.failure(IllegalArgumentException("End date cannot be earlier than the start date."))
            }

            val cleanTimes = reminderTimes.map { it.trim() }.filter { it.isNotEmpty() }.distinct().sorted()
            val cleanDays = normalizeSelectedDays(frequency, selectedDays)
            val updates = hashMapOf<String, Any?>(
                "frequency" to frequency.value,
                "reminderTimes" to cleanTimes,
                "selectedDays" to cleanDays,
                "endDate" to endDateMillis?.let { Timestamp(Date(it)) },
                "notes" to notes.trim().take(1000),
                "isActive" to isActive,
                "updatedBy" to caregiverUid,
                "updatedByName" to caregiverName.trim().ifBlank { "Caregiver" }.take(80),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            medicinesCol.document(medicine.resolvedId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "medicines/${medicine.resolvedId}")
            Result.failure(e)
        }
    }

    suspend fun deleteMedicine(medicineId: String): Result<Unit> {
        return try {
            medicinesCol.document(medicineId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "medicines/$medicineId")
            Result.failure(e)
        }
    }

    /**
     * Records or updates a medicine reminder response using a deterministic logId
     * (`{medicineId}_{scheduledEpochMinute}`) to avoid duplicate logs for the same scheduled dose.
     * If `skipIfFinalized == true`, will never overwrite an existing TAKEN or NOT_TAKEN record
     * (used by the Missed-dose grace check).
     */
    suspend fun logMedicineResponse(
        medicineId: String,
        medicineName: String,
        dosage: String,
        patientUid: String,
        scheduledMillis: Long,
        status: MedicineLogStatus,
        notes: String = "",
        skipIfFinalized: Boolean = false
    ): Result<Boolean> {
        return try {
            val epochMinute = scheduledMillis / 60_000L
            val logId = "${medicineId}_$epochMinute"
            val docRef = logsCol.document(logId)
            val existing = docRef.get().await()

            if (existing.exists()) {
                val existingStatus = MedicineLogStatus.fromValue(existing.getString("status"))
                if (skipIfFinalized && (existingStatus == MedicineLogStatus.TAKEN || existingStatus == MedicineLogStatus.NOT_TAKEN)) {
                    return Result.success(false)
                }
                docRef.update(
                    mapOf(
                        "medicineName" to medicineName.trim().take(120),
                        "dosage" to dosage.trim().take(80),
                        "status" to status.value,
                        "responseTime" to FieldValue.serverTimestamp(),
                        "notes" to notes.trim().take(500)
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "logId" to logId,
                        "medicineId" to medicineId,
                        "medicineName" to medicineName.trim().take(120),
                        "dosage" to dosage.trim().take(80),
                        "patientUid" to patientUid,
                        "scheduledTime" to Timestamp(Date(scheduledMillis)),
                        "responseTime" to FieldValue.serverTimestamp(),
                        "status" to status.value,
                        "notes" to notes.trim().take(500),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "medicineLogs/$medicineId")
            Result.failure(e)
        }
    }

    /**
     * Creates a deduplicated caregiver or patient notification using a deterministic document ID.
     * If the notification already exists, no duplicate is created.
     */
    suspend fun createCareNotificationIfAbsent(
        targetUserUid: String,
        patientUid: String,
        type: CareNotificationType,
        title: String,
        message: String,
        relatedMedicineId: String,
        dedupKeyMillis: Long
    ): Result<Unit> {
        return try {
            val epochMinute = dedupKeyMillis / 60_000L
            val notificationId = "${type.value.lowercase()}_${relatedMedicineId}_${epochMinute}_$targetUserUid"
                .take(120)
                .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
            val docRef = notificationsCol.document(notificationId)
            val existing = docRef.get().await()
            if (existing.exists()) {
                return Result.success(Unit)
            }
            docRef.set(
                mapOf(
                    "notificationId" to notificationId,
                    "userUid" to targetUserUid,
                    "patientUid" to patientUid,
                    "type" to type.value,
                    "title" to title.trim().take(120),
                    "message" to message.trim().take(500),
                    "relatedMedicineId" to relatedMedicineId.take(128),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "isRead" to false
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "notifications/$targetUserUid")
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(notificationId: String): Result<Unit> {
        return try {
            notificationsCol.document(notificationId).update("isRead", true).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "notifications/$notificationId")
            Result.failure(e)
        }
    }

    suspend fun saveReminderSettings(settings: ReminderSettings): Result<Unit> {
        return try {
            require(settings.patientUid.isNotBlank()) { "Patient UID is required." }
            val snooze = if (settings.snoozeMinutes in listOf(5, 10, 15, 30)) settings.snoozeMinutes else 10
            val grace = if (settings.missedGraceMinutes in listOf(15, 30, 60)) settings.missedGraceMinutes else 30
            settingsCol.document(settings.patientUid).set(
                mapOf(
                    "patientUid" to settings.patientUid,
                    "snoozeMinutes" to snooze,
                    "missedGraceMinutes" to grace,
                    "notifyCaregiverOnMissed" to settings.notifyCaregiverOnMissed,
                    "notifyCaregiverOnNotTaken" to settings.notifyCaregiverOnNotTaken,
                    "notifyCaregiverOnScheduleChange" to settings.notifyCaregiverOnScheduleChange,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "reminderSettings/${settings.patientUid}")
            Result.failure(e)
        }
    }

    private fun validateMedicineFields(
        medicineName: String,
        dosage: String,
        instructions: String,
        reminderTimes: List<String>,
        notes: String,
        startDateMillis: Long,
        endDateMillis: Long?
    ): String? {
        (ValidationUtils.validateMedicineName(medicineName) as? ValidationResult.Invalid)?.let { return it.message }
        (ValidationUtils.validateDosage(dosage) as? ValidationResult.Invalid)?.let { return it.message }
        (ValidationUtils.validateMedicineInstructions(instructions) as? ValidationResult.Invalid)?.let { return it.message }
        (ValidationUtils.validateReminderTimes(reminderTimes) as? ValidationResult.Invalid)?.let { return it.message }
        (ValidationUtils.validateMedicineNotes(notes) as? ValidationResult.Invalid)?.let { return it.message }
        if (endDateMillis != null && endDateMillis < startDateMillis) {
            return "End date cannot be earlier than the start date."
        }
        return null
    }

    private fun normalizeSelectedDays(
        frequency: MedicineFrequency,
        selectedDays: List<Int>
    ): List<Int> {
        val valid = selectedDays.filter { it in 1..7 }.distinct().sorted()
        return when (frequency) {
            MedicineFrequency.SPECIFIC_DAYS, MedicineFrequency.CUSTOM ->
                if (valid.isEmpty()) listOf(1, 2, 3, 4, 5, 6, 7) else valid
            else -> listOf(1, 2, 3, 4, 5, 6, 7)
        }
    }
}
