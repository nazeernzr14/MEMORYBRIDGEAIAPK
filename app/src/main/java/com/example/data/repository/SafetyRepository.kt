package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.CapturedLocation
import com.example.data.model.EmergencyContact
import com.example.data.model.SafePlace
import com.example.data.model.SafePlaceType
import com.example.data.model.SafetyPreferences
import com.example.data.model.SosEvent
import com.example.data.model.SosStatus
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.UUID

class SafetyRepository(appContext: Context) {
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(
        appContext.getString(R.string.firestore_database_id)
    )

    private val contactsCollection get() = firestore.collection("emergencyContacts")
    private val prefsCollection get() = firestore.collection("safetyPreferences")
    private val sosCollection get() = firestore.collection("sosEvents")
    private val safePlacesCollection get() = firestore.collection("safePlaces")
    private val notificationsCollection get() = firestore.collection("notifications")

    // --- Real-time Observers ---

    fun observeEmergencyContacts(patientUid: String): Flow<Result<List<EmergencyContact>>> = callbackFlow {
        if (patientUid.isBlank()) {
            trySend(Result.success(emptyList()))
            close()
            return@callbackFlow
        }
        val listener = contactsCollection
            .whereEqualTo("patientUid", patientUid)
            .limit(50)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(Result.failure(error))
                    return@addSnapshotListener
                }
                val list = snapshot?.documents.orEmpty()
                    .mapNotNull { it.toEmergencyContact() }
                    .sortedWith(compareBy<EmergencyContact> { it.priority }.thenBy { it.name.lowercase() })
                trySend(Result.success(list))
            }
        awaitClose { listener.remove() }
    }

    fun observeSafetyPreferences(patientUid: String): Flow<Result<SafetyPreferences>> = callbackFlow {
        if (patientUid.isBlank()) {
            trySend(Result.success(SafetyPreferences()))
            close()
            return@callbackFlow
        }
        val listener = prefsCollection.document(patientUid)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(Result.failure(error))
                    return@addSnapshotListener
                }
                val prefs = snapshot?.takeIf { it.exists() }?.toSafetyPreferences(patientUid)
                    ?: SafetyPreferences(patientUid = patientUid)
                trySend(Result.success(prefs))
            }
        awaitClose { listener.remove() }
    }

    fun observeSafePlaces(patientUid: String): Flow<Result<List<SafePlace>>> = callbackFlow {
        if (patientUid.isBlank()) {
            trySend(Result.success(emptyList()))
            close()
            return@callbackFlow
        }
        val listener = safePlacesCollection
            .whereEqualTo("patientUid", patientUid)
            .limit(50)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(Result.failure(error))
                    return@addSnapshotListener
                }
                val list = snapshot?.documents.orEmpty()
                    .mapNotNull { it.toSafePlace() }
                    .sortedBy { it.placeName.lowercase() }
                trySend(Result.success(list))
            }
        awaitClose { listener.remove() }
    }

    fun observeSosEvents(patientUid: String): Flow<Result<List<SosEvent>>> = callbackFlow {
        if (patientUid.isBlank()) {
            trySend(Result.success(emptyList()))
            close()
            return@callbackFlow
        }
        val listener = sosCollection
            .whereEqualTo("patientUid", patientUid)
            .limit(100)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(Result.failure(error))
                    return@addSnapshotListener
                }
                val list = snapshot?.documents.orEmpty()
                    .mapNotNull { it.toSosEvent() }
                    .sortedByDescending { it.activatedAt }
                trySend(Result.success(list))
            }
        awaitClose { listener.remove() }
    }

    // --- Emergency Contacts CRUD ---

    suspend fun saveEmergencyContact(
        patientUid: String,
        existing: EmergencyContact?,
        allContacts: List<EmergencyContact>,
        name: String,
        relationship: String,
        phoneNumber: String,
        email: String,
        setAsPrimary: Boolean
    ): Result<EmergencyContact> = runCatching {
        val now = System.currentTimeMillis()
        val contactId = existing?.contactId?.takeIf { it.isNotBlank() }
            ?: "ec_${UUID.randomUUID().toString().replace("-", "").take(16)}"

        val desiredPriority = when {
            setAsPrimary -> 1
            existing != null -> existing.priority.coerceIn(1, 50)
            allContacts.isEmpty() -> 1
            else -> ((allContacts.maxOfOrNull { it.priority } ?: 1) + 1).coerceIn(2, 50)
        }

        val batch = firestore.batch()
        if (setAsPrimary) {
            allContacts
                .filter { it.contactId != contactId && it.priority == 1 }
                .forEach { previousPrimary ->
                    val nextPriority = (previousPrimary.priority + 1).coerceAtMost(50)
                    batch.update(
                        contactsCollection.document(previousPrimary.contactId),
                        mapOf(
                            "priority" to nextPriority,
                            "updatedAt" to now
                        )
                    )
                }
        }

        val docRef = contactsCollection.document(contactId)
        val saved = EmergencyContact(
            contactId = contactId,
            patientUid = patientUid,
            name = name.trim().take(100),
            relationship = relationship.trim().take(60),
            phoneNumber = phoneNumber.trim().take(32),
            email = email.trim().take(120),
            priority = desiredPriority,
            createdAt = existing?.createdAt?.takeIf { it > 0L } ?: now,
            updatedAt = now
        )

        if (existing == null) {
            batch.set(
                docRef,
                mapOf(
                    "contactId" to saved.contactId,
                    "patientUid" to saved.patientUid,
                    "name" to saved.name,
                    "relationship" to saved.relationship,
                    "phoneNumber" to saved.phoneNumber,
                    "email" to saved.email,
                    "priority" to saved.priority,
                    "createdAt" to saved.createdAt,
                    "updatedAt" to saved.updatedAt
                )
            )
        } else {
            batch.update(
                docRef,
                mapOf(
                    "name" to saved.name,
                    "relationship" to saved.relationship,
                    "phoneNumber" to saved.phoneNumber,
                    "email" to saved.email,
                    "priority" to saved.priority,
                    "updatedAt" to saved.updatedAt
                )
            )
        }

        batch.commit().await()
        saved
    }

    suspend fun setPrimaryContact(
        contact: EmergencyContact,
        allContacts: List<EmergencyContact>
    ): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        val batch = firestore.batch()
        allContacts.forEachIndexed { idx, item ->
            val targetPriority = if (item.contactId == contact.contactId) 1 else (idx + 2).coerceAtMost(50)
            batch.update(
                contactsCollection.document(item.contactId),
                mapOf("priority" to targetPriority, "updatedAt" to now)
            )
        }
        batch.commit().await()
    }

    suspend fun deleteEmergencyContact(contactId: String): Result<Unit> = runCatching {
        contactsCollection.document(contactId).delete().await()
    }

    // --- Safety & Privacy Preferences ---

    suspend fun saveSafetyPreferences(prefs: SafetyPreferences): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        prefsCollection.document(prefs.patientUid).set(
            mapOf(
                "patientUid" to prefs.patientUid,
                "sosNotifyCaregiverUids" to prefs.sosNotifyCaregiverUids.distinct().take(10),
                "shareLocationOnSos" to prefs.shareLocationOnSos,
                "saveVoiceHistory" to prefs.saveVoiceHistory,
                "allowAiAssistant" to prefs.allowAiAssistant,
                "updatedAt" to now
            )
        ).await()
    }

    // --- Safe Places CRUD ---

    suspend fun saveSafePlace(
        patientUid: String,
        existing: SafePlace?,
        placeName: String,
        placeType: SafePlaceType,
        address: String,
        latitude: Double?,
        longitude: Double?,
        notes: String
    ): Result<SafePlace> = runCatching {
        val now = System.currentTimeMillis()
        val placeId = existing?.placeId?.takeIf { it.isNotBlank() }
            ?: "sp_${UUID.randomUUID().toString().replace("-", "").take(16)}"

        val saved = SafePlace(
            placeId = placeId,
            patientUid = patientUid,
            placeName = placeName.trim().take(100),
            placeType = placeType.name,
            address = address.trim().take(240),
            latitude = latitude,
            longitude = longitude,
            notes = notes.trim().take(500),
            createdAt = existing?.createdAt?.takeIf { it > 0L } ?: now,
            updatedAt = now
        )

        val docRef = safePlacesCollection.document(placeId)
        if (existing == null) {
            val payload = mutableMapOf<String, Any?>(
                "placeId" to saved.placeId,
                "patientUid" to saved.patientUid,
                "placeName" to saved.placeName,
                "placeType" to saved.placeType,
                "address" to saved.address,
                "latitude" to saved.latitude,
                "longitude" to saved.longitude,
                "notes" to saved.notes,
                "createdAt" to saved.createdAt,
                "updatedAt" to saved.updatedAt
            )
            docRef.set(payload).await()
        } else {
            docRef.update(
                mapOf(
                    "placeName" to saved.placeName,
                    "placeType" to saved.placeType,
                    "address" to saved.address,
                    "latitude" to saved.latitude,
                    "longitude" to saved.longitude,
                    "notes" to saved.notes,
                    "updatedAt" to saved.updatedAt
                )
            ).await()
        }
        saved
    }

    suspend fun deleteSafePlace(placeId: String): Result<Unit> = runCatching {
        safePlacesCollection.document(placeId).delete().await()
    }

    // --- Emergency SOS Lifecycle ---

    suspend fun activateSosEvent(
        patientUid: String,
        patientName: String,
        notifiedCaregiverUids: List<String>,
        capturedLocation: CapturedLocation?,
        notes: String = ""
    ): Result<SosEvent> = runCatching {
        val now = System.currentTimeMillis()
        val sosId = "sos_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val validCaregiverUids = notifiedCaregiverUids.filter { it.isNotBlank() && it != patientUid }.distinct().take(10)

        val event = SosEvent(
            sosId = sosId,
            patientUid = patientUid,
            patientName = patientName.trim().ifBlank { "Patient" }.take(100),
            status = SosStatus.ACTIVE.name,
            latitude = capturedLocation?.latitude,
            longitude = capturedLocation?.longitude,
            locationAddress = capturedLocation?.address?.take(240).orEmpty(),
            activatedAt = now,
            acknowledgedBy = "",
            acknowledgedByName = "",
            acknowledgedAt = null,
            resolvedBy = "",
            resolvedAt = null,
            notifiedCaregiverUids = validCaregiverUids,
            notes = notes.trim().take(500),
            updatedAt = now
        )

        val payload = mapOf(
            "sosId" to event.sosId,
            "patientUid" to event.patientUid,
            "patientName" to event.patientName,
            "status" to event.status,
            "latitude" to event.latitude,
            "longitude" to event.longitude,
            "locationAddress" to event.locationAddress,
            "activatedAt" to event.activatedAt,
            "acknowledgedBy" to event.acknowledgedBy,
            "acknowledgedByName" to event.acknowledgedByName,
            "acknowledgedAt" to event.acknowledgedAt,
            "resolvedBy" to event.resolvedBy,
            "resolvedAt" to event.resolvedAt,
            "notifiedCaregiverUids" to event.notifiedCaregiverUids,
            "notes" to event.notes,
            "updatedAt" to event.updatedAt
        )

        sosCollection.document(sosId).set(payload).await()

        // Notify each authorized caregiver individually (best-effort so one invalid caregiver never cancels SOS)
        validCaregiverUids.forEach { caregiverUid ->
            runCatching {
                val notifId = "sos_${sosId}_${caregiverUid.take(16)}"
                val locationNote = if (event.locationAddress.isNotBlank()) {
                    " Location shared: ${event.locationAddress.take(120)}."
                } else {
                    " Open Emergency Alerts for details."
                }
                notificationsCollection.document(notifId).set(
                    mapOf(
                        "notificationId" to notifId,
                        "userUid" to caregiverUid,
                        "patientUid" to patientUid,
                        "type" to "SOS_ALERT",
                        "title" to "Emergency SOS Alert",
                        "message" to "${event.patientName} activated Emergency SOS.$locationNote".take(500),
                        "relatedMedicineId" to sosId,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "isRead" to false
                    )
                ).await()
            }
        }

        event
    }

    suspend fun updateSosStatusByPatient(
        sosId: String,
        patientUid: String,
        newStatus: SosStatus,
        notes: String
    ): Result<Unit> = runCatching {
        require(newStatus == SosStatus.CANCELLED || newStatus == SosStatus.RESOLVED)
        val now = System.currentTimeMillis()
        sosCollection.document(sosId).update(
            mapOf(
                "status" to newStatus.name,
                "resolvedBy" to patientUid,
                "resolvedAt" to now,
                "notes" to notes.trim().take(500),
                "updatedAt" to now
            )
        ).await()
    }

    suspend fun acknowledgeSosByCaregiver(
        event: SosEvent,
        caregiverUid: String,
        caregiverName: String,
        notes: String = event.notes
    ): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        val safeName = caregiverName.trim().ifBlank { "Caregiver" }.take(100)
        sosCollection.document(event.sosId).update(
            mapOf(
                "status" to SosStatus.ACKNOWLEDGED.name,
                "acknowledgedBy" to caregiverUid,
                "acknowledgedByName" to safeName,
                "acknowledgedAt" to now,
                "notes" to notes.trim().take(500),
                "updatedAt" to now
            )
        ).await()

        runCatching {
            val notifId = "sosack_${event.sosId}_${caregiverUid.take(12)}"
            notificationsCollection.document(notifId).set(
                mapOf(
                    "notificationId" to notifId,
                    "userUid" to event.patientUid,
                    "patientUid" to event.patientUid,
                    "type" to "SOS_ACKNOWLEDGED",
                    "title" to "SOS Acknowledged",
                    "message" to "$safeName acknowledged your SOS alert and is checking in.".take(500),
                    "relatedMedicineId" to event.sosId,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "isRead" to false
                )
            ).await()
        }
    }

    suspend fun resolveSosByCaregiver(
        event: SosEvent,
        caregiverUid: String,
        caregiverName: String,
        notes: String = event.notes
    ): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        val safeName = caregiverName.trim().ifBlank { "Caregiver" }.take(100)
        val updates = mutableMapOf<String, Any?>(
            "status" to SosStatus.RESOLVED.name,
            "resolvedBy" to caregiverUid,
            "resolvedAt" to now,
            "notes" to notes.trim().take(500),
            "updatedAt" to now
        )
        if (event.acknowledgedBy.isBlank()) {
            updates["acknowledgedBy"] = caregiverUid
            updates["acknowledgedByName"] = safeName
            updates["acknowledgedAt"] = now
        }
        sosCollection.document(event.sosId).update(updates).await()
    }

    // --- Snapshot Mappers ---

    private fun DocumentSnapshot.toEmergencyContact(): EmergencyContact? {
        val id = getString("contactId") ?: id
        val pUid = getString("patientUid") ?: return null
        return EmergencyContact(
            contactId = id,
            patientUid = pUid,
            name = getString("name").orEmpty(),
            relationship = getString("relationship").orEmpty(),
            phoneNumber = getString("phoneNumber").orEmpty(),
            email = getString("email").orEmpty(),
            priority = (getLong("priority") ?: 1L).toInt(),
            createdAt = readEpochMillis("createdAt"),
            updatedAt = readEpochMillis("updatedAt")
        )
    }

    private fun DocumentSnapshot.toSafetyPreferences(patientUid: String): SafetyPreferences {
        val rawList = get("sosNotifyCaregiverUids") as? List<*>
        val uids = rawList?.mapNotNull { it as? String }.orEmpty()
        return SafetyPreferences(
            patientUid = getString("patientUid") ?: patientUid,
            sosNotifyCaregiverUids = uids,
            shareLocationOnSos = getBoolean("shareLocationOnSos") ?: false,
            saveVoiceHistory = getBoolean("saveVoiceHistory") ?: false,
            allowAiAssistant = getBoolean("allowAiAssistant") ?: false,
            updatedAt = readEpochMillis("updatedAt")
        )
    }

    private fun DocumentSnapshot.toSafePlace(): SafePlace? {
        val id = getString("placeId") ?: id
        val pUid = getString("patientUid") ?: return null
        return SafePlace(
            placeId = id,
            patientUid = pUid,
            placeName = getString("placeName").orEmpty(),
            placeType = getString("placeType") ?: SafePlaceType.OTHER.name,
            address = getString("address").orEmpty(),
            latitude = getDouble("latitude"),
            longitude = getDouble("longitude"),
            notes = getString("notes").orEmpty(),
            createdAt = readEpochMillis("createdAt"),
            updatedAt = readEpochMillis("updatedAt")
        )
    }

    private fun DocumentSnapshot.toSosEvent(): SosEvent? {
        val id = getString("sosId") ?: id
        val pUid = getString("patientUid") ?: return null
        val rawNotified = get("notifiedCaregiverUids") as? List<*>
        val notified = rawNotified?.mapNotNull { it as? String }.orEmpty()
        return SosEvent(
            sosId = id,
            patientUid = pUid,
            patientName = getString("patientName").orEmpty(),
            status = getString("status") ?: SosStatus.ACTIVE.name,
            latitude = getDouble("latitude"),
            longitude = getDouble("longitude"),
            locationAddress = getString("locationAddress").orEmpty(),
            activatedAt = readEpochMillis("activatedAt"),
            acknowledgedBy = getString("acknowledgedBy").orEmpty(),
            acknowledgedByName = getString("acknowledgedByName").orEmpty(),
            acknowledgedAt = readOptionalEpochMillis("acknowledgedAt"),
            resolvedBy = getString("resolvedBy").orEmpty(),
            resolvedAt = readOptionalEpochMillis("resolvedAt"),
            notifiedCaregiverUids = notified,
            notes = getString("notes").orEmpty(),
            updatedAt = readEpochMillis("updatedAt")
        )
    }

    private fun DocumentSnapshot.readEpochMillis(field: String): Long {
        val raw = get(field) ?: return 0L
        return when (raw) {
            is Number -> raw.toLong()
            is com.google.firebase.Timestamp -> raw.toDate().time
            else -> 0L
        }
    }

    private fun DocumentSnapshot.readOptionalEpochMillis(field: String): Long? {
        val raw = get(field) ?: return null
        return when (raw) {
            is Number -> raw.toLong()
            is com.google.firebase.Timestamp -> raw.toDate().time
            else -> null
        }
    }
}
