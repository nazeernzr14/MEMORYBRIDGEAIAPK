package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.AccountStatus
import com.example.data.model.CareCodeRecord
import com.example.data.model.CareSpace
import com.example.data.model.CaregiverConnection
import com.example.data.model.CaregiverInvitation
import com.example.data.model.CaregiverPermissionSet
import com.example.data.model.ConnectionStatus
import com.example.data.model.InvitationStatus
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.example.utils.ValidationResult
import com.example.utils.ValidationUtils
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.security.SecureRandom

class MemoryBridgeRepository(context: Context) {
    private val appContext = context.applicationContext
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(
        appContext.getString(R.string.firestore_database_id)
    )

    private val usersCol get() = db.collection("users")
    private val careSpacesCol get() = db.collection("careSpaces")
    private val careCodesCol get() = db.collection("careCodes")
    private val connectionsCol get() = db.collection("caregiverConnections")
    private val invitationsCol get() = db.collection("caregiverInvitations")

    fun observeUserProfile(uid: String): Flow<UserProfile?> = callbackFlow {
        require(uid.isNotBlank()) { "Authenticated user ID is required." }
        val listener = usersCol.document(uid).addSnapshotListener { snapshot, error ->
            if (error != null) {
                handleFirestoreError(error, OperationType.GET, "users/$uid")
                close(error)
                return@addSnapshotListener
            }
            val profile = if (snapshot != null && snapshot.exists()) {
                snapshot.toObject(
                    UserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            } else {
                null
            }
            trySend(profile)
        }
        awaitClose { listener.remove() }
    }

    fun observeCareSpace(careSpaceId: String): Flow<CareSpace?> = callbackFlow {
        if (careSpaceId.isBlank()) {
            trySend(null)
            close()
            return@callbackFlow
        }
        val listener = careSpacesCol.document(careSpaceId).addSnapshotListener { snapshot, error ->
            if (error != null) {
                handleFirestoreError(error, OperationType.GET, "careSpaces/$careSpaceId")
                close(error)
                return@addSnapshotListener
            }
            val careSpace = if (snapshot != null && snapshot.exists()) {
                snapshot.toObject(
                    CareSpace::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            } else {
                null
            }
            trySend(careSpace)
        }
        awaitClose { listener.remove() }
    }

    fun observeConnectionsForUser(uid: String): Flow<List<CaregiverConnection>> = callbackFlow {
        require(uid.isNotBlank()) { "Authenticated user ID is required." }
        val query = connectionsCol.whereArrayContains("participantUids", uid)
        val listener = query.addSnapshotListener { snapshot, error ->
            if (error != null) {
                handleFirestoreError(error, OperationType.LIST, "caregiverConnections")
                close(error)
                return@addSnapshotListener
            }
            val items = snapshot?.documents?.mapNotNull { doc ->
                doc.toObject(
                    CaregiverConnection::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }.orEmpty().sortedByDescending { it.updatedAt?.seconds ?: 0L }
            trySend(items)
        }
        awaitClose { listener.remove() }
    }

    fun observeSentInvitations(patientUid: String): Flow<List<CaregiverInvitation>> = callbackFlow {
        if (patientUid.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val query = invitationsCol.whereEqualTo("patientUid", patientUid)
        val listener = query.addSnapshotListener { snapshot, error ->
            if (error != null) {
                handleFirestoreError(error, OperationType.LIST, "caregiverInvitations")
                close(error)
                return@addSnapshotListener
            }
            val items = snapshot?.documents?.mapNotNull { doc ->
                doc.toObject(
                    CaregiverInvitation::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }.orEmpty().sortedByDescending { it.updatedAt?.seconds ?: 0L }
            trySend(items)
        }
        awaitClose { listener.remove() }
    }

    fun observeIncomingInvitations(caregiverEmail: String): Flow<List<CaregiverInvitation>> = callbackFlow {
        val normalized = ValidationUtils.normalizeEmail(caregiverEmail)
        if (normalized.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val query = invitationsCol.whereEqualTo("invitedCaregiverEmail", normalized)
        val listener = query.addSnapshotListener { snapshot, error ->
            if (error != null) {
                handleFirestoreError(error, OperationType.LIST, "caregiverInvitations")
                close(error)
                return@addSnapshotListener
            }
            val items = snapshot?.documents?.mapNotNull { doc ->
                doc.toObject(
                    CaregiverInvitation::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }.orEmpty().sortedByDescending { it.updatedAt?.seconds ?: 0L }
            trySend(items)
        }
        awaitClose { listener.remove() }
    }

    suspend fun registerPatientProfile(
        uid: String,
        fullName: String,
        email: String,
        profileImageUrl: String,
        emailVerified: Boolean,
        emergencyContactName: String,
        emergencyContactPhone: String
    ): Result<UserProfile> {
        return try {
            (ValidationUtils.validateFullName(fullName) as? ValidationResult.Invalid)?.let {
                return Result.failure(IllegalArgumentException(it.message))
            }
            (ValidationUtils.validateProfileImageUrl(profileImageUrl) as? ValidationResult.Invalid)?.let {
                return Result.failure(IllegalArgumentException(it.message))
            }

            val cleanName = fullName.trim().take(80)
            val cleanEmail = email.trim().take(160)
            val cleanImage = profileImageUrl.trim().take(500)
            val cleanEmergencyName = emergencyContactName.trim().take(80)
            val cleanEmergencyPhone = emergencyContactPhone.trim().take(32)

            val careSpaceRef = careSpacesCol.document()
            val careSpaceId = careSpaceRef.id
            val careCode = generateUniqueCareCode()

            val careSpaceData = mapOf(
                "patientUid" to uid,
                "patientName" to cleanName,
                "careCode" to careCode,
                "memberUids" to listOf(uid),
                "emergencyContactName" to cleanEmergencyName,
                "emergencyContactPhone" to cleanEmergencyPhone,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val careCodeData = mapOf(
                "careSpaceId" to careSpaceId,
                "patientUid" to uid,
                "patientName" to cleanName,
                "createdAt" to FieldValue.serverTimestamp()
            )

            val userProfileData = mapOf(
                "uid" to uid,
                "fullName" to cleanName,
                "email" to cleanEmail,
                "role" to UserRole.PATIENT.value,
                "profileImageUrl" to cleanImage,
                "emailVerified" to emailVerified,
                "accountStatus" to AccountStatus.ACTIVE.value,
                "careSpaceId" to careSpaceId,
                "careCode" to careCode,
                "emergencyContactName" to cleanEmergencyName,
                "emergencyContactPhone" to cleanEmergencyPhone,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val batch = db.batch()
            batch.set(careSpaceRef, careSpaceData)
            batch.set(careCodesCol.document(careCode), careCodeData)
            batch.set(usersCol.document(uid), userProfileData)
            batch.commit().await()

            Result.success(
                UserProfile(
                    id = uid,
                    uid = uid,
                    fullName = cleanName,
                    email = cleanEmail,
                    role = UserRole.PATIENT.value,
                    profileImageUrl = cleanImage,
                    emailVerified = emailVerified,
                    accountStatus = AccountStatus.ACTIVE.value,
                    careSpaceId = careSpaceId,
                    careCode = careCode,
                    emergencyContactName = cleanEmergencyName,
                    emergencyContactPhone = cleanEmergencyPhone
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "users/$uid")
            Result.failure(e)
        }
    }

    suspend fun registerCaregiverProfile(
        uid: String,
        fullName: String,
        email: String,
        profileImageUrl: String,
        emailVerified: Boolean,
        optionalCareCode: String,
        optionalRequestMessage: String = ""
    ): Result<UserProfile> {
        return try {
            (ValidationUtils.validateFullName(fullName) as? ValidationResult.Invalid)?.let {
                return Result.failure(IllegalArgumentException(it.message))
            }
            (ValidationUtils.validateProfileImageUrl(profileImageUrl) as? ValidationResult.Invalid)?.let {
                return Result.failure(IllegalArgumentException(it.message))
            }

            val cleanName = fullName.trim().take(80)
            val cleanEmail = email.trim().take(160)
            val cleanImage = profileImageUrl.trim().take(500)
            val normalizedCode = ValidationUtils.normalizeCareCode(optionalCareCode)
            val cleanMessage = optionalRequestMessage.trim().take(200)

            val userProfileData = mapOf(
                "uid" to uid,
                "fullName" to cleanName,
                "email" to cleanEmail,
                "role" to UserRole.CAREGIVER.value,
                "profileImageUrl" to cleanImage,
                "emailVerified" to emailVerified,
                "accountStatus" to AccountStatus.ACTIVE.value,
                "careSpaceId" to "",
                "careCode" to "",
                "emergencyContactName" to "",
                "emergencyContactPhone" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            if (normalizedCode.isNotEmpty()) {
                val record = lookupCareCode(normalizedCode)
                if (record.patientUid == uid) {
                    return Result.failure(IllegalArgumentException("You cannot send a caregiver request to your own Care Code."))
                }
                val connectionId = "${record.patientUid}_$uid"
                val connectionData = mapOf(
                    "connectionId" to connectionId,
                    "patientUid" to record.patientUid,
                    "patientName" to record.patientName,
                    "caregiverUid" to uid,
                    "caregiverName" to cleanName,
                    "caregiverEmail" to cleanEmail,
                    "careSpaceId" to record.careSpaceId,
                    "careCodeUsed" to normalizedCode,
                    "status" to ConnectionStatus.PENDING.value,
                    "patientConsent" to false,
                    "canEditMemories" to false,
                    "requestMessage" to cleanMessage,
                    "participantUids" to listOf(record.patientUid, uid),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                val batch = db.batch()
                batch.set(usersCol.document(uid), userProfileData)
                batch.set(connectionsCol.document(connectionId), connectionData)
                batch.commit().await()
            } else {
                usersCol.document(uid).set(userProfileData).await()
            }

            Result.success(
                UserProfile(
                    id = uid,
                    uid = uid,
                    fullName = cleanName,
                    email = cleanEmail,
                    role = UserRole.CAREGIVER.value,
                    profileImageUrl = cleanImage,
                    emailVerified = emailVerified,
                    accountStatus = AccountStatus.ACTIVE.value
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "users/$uid")
            Result.failure(e)
        }
    }

    suspend fun requestCaregiverConnection(
        caregiverProfile: UserProfile,
        rawCareCode: String,
        requestMessage: String
    ): Result<CareCodeRecord> {
        return try {
            val normalizedCode = ValidationUtils.normalizeCareCode(rawCareCode)
            (ValidationUtils.validateCareCode(normalizedCode) as? ValidationResult.Invalid)?.let {
                return Result.failure(IllegalArgumentException(it.message))
            }
            (ValidationUtils.validateRequestMessage(requestMessage) as? ValidationResult.Invalid)?.let {
                return Result.failure(IllegalArgumentException(it.message))
            }

            val record = lookupCareCode(normalizedCode)
            if (record.patientUid == caregiverProfile.uid) {
                return Result.failure(IllegalArgumentException("You cannot connect to your own account."))
            }

            val connectionId = "${record.patientUid}_${caregiverProfile.uid}"
            val docRef = connectionsCol.document(connectionId)
            val existing = docRef.get().await()
            val cleanMessage = requestMessage.trim().take(200)

            if (existing.exists()) {
                when (existing.getString("status")) {
                    ConnectionStatus.ACCEPTED.value ->
                        return Result.failure(IllegalStateException("You are already connected to ${record.patientName}."))
                    ConnectionStatus.PENDING.value ->
                        return Result.failure(IllegalStateException("A connection request to ${record.patientName} is already awaiting approval."))
                    else -> {
                        docRef.update(
                            mapOf(
                                "status" to ConnectionStatus.PENDING.value,
                                "patientConsent" to false,
                                "canEditMemories" to false,
                                "caregiverName" to caregiverProfile.fullName.take(80),
                                "caregiverEmail" to caregiverProfile.email.take(160),
                                "requestMessage" to cleanMessage,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }
            } else {
                docRef.set(
                    mapOf(
                        "connectionId" to connectionId,
                        "patientUid" to record.patientUid,
                        "patientName" to record.patientName,
                        "caregiverUid" to caregiverProfile.uid,
                        "caregiverName" to caregiverProfile.fullName.take(80),
                        "caregiverEmail" to caregiverProfile.email.take(160),
                        "careSpaceId" to record.careSpaceId,
                        "careCodeUsed" to normalizedCode,
                        "status" to ConnectionStatus.PENDING.value,
                        "patientConsent" to false,
                        "canEditMemories" to false,
                        "requestMessage" to cleanMessage,
                        "participantUids" to listOf(record.patientUid, caregiverProfile.uid),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            Result.success(record)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "caregiverConnections")
            Result.failure(e)
        }
    }

    suspend fun sendCaregiverInvitation(
        patientProfile: UserProfile,
        caregiverEmail: String,
        inviteMessage: String,
        canEditMemories: Boolean
    ): Result<Unit> {
        return try {
            (ValidationUtils.validateEmail(caregiverEmail) as? ValidationResult.Invalid)?.let {
                return Result.failure(IllegalArgumentException(it.message))
            }
            (ValidationUtils.validateRequestMessage(inviteMessage) as? ValidationResult.Invalid)?.let {
                return Result.failure(IllegalArgumentException(it.message))
            }
            val normalizedTarget = ValidationUtils.normalizeEmail(caregiverEmail)
            if (normalizedTarget == ValidationUtils.normalizeEmail(patientProfile.email)) {
                return Result.failure(IllegalArgumentException("You cannot send an invitation to your own email address."))
            }
            if (patientProfile.careSpaceId.isBlank() || patientProfile.careCode.isBlank()) {
                return Result.failure(IllegalStateException("Your Patient Care Space is not ready yet."))
            }

            val docRef = invitationsCol.document()
            val invitationData = mapOf(
                "invitationId" to docRef.id,
                "patientUid" to patientProfile.uid,
                "patientName" to patientProfile.fullName.take(80),
                "careSpaceId" to patientProfile.careSpaceId,
                "careCode" to patientProfile.careCode,
                "invitedCaregiverEmail" to normalizedTarget,
                "inviteMessage" to inviteMessage.trim().take(200),
                "canEditMemories" to canEditMemories,
                "status" to InvitationStatus.PENDING.value,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(invitationData).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "caregiverInvitations")
            Result.failure(e)
        }
    }

    suspend fun cancelCaregiverInvitation(invitation: CaregiverInvitation): Result<Unit> {
        return try {
            invitationsCol.document(invitation.resolvedId).update(
                mapOf(
                    "status" to InvitationStatus.CANCELLED.value,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "caregiverInvitations/${invitation.resolvedId}")
            Result.failure(e)
        }
    }

    /**
     * Caregiver accepts a Patient-initiated invitation addressed to their authenticated email.
     * Backend rules cryptographically verify the pending invitation document before allowing ACCEPTED.
     */
    suspend fun acceptCaregiverInvitation(
        caregiverProfile: UserProfile,
        invitation: CaregiverInvitation
    ): Result<Unit> {
        return try {
            val connectionId = "${invitation.patientUid}_${caregiverProfile.uid}"
            val connRef = connectionsCol.document(connectionId)
            val existingConn = connRef.get().await()

            val batch = db.batch()
            batch.update(
                invitationsCol.document(invitation.resolvedId),
                mapOf(
                    "status" to InvitationStatus.ACCEPTED.value,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            if (existingConn.exists()) {
                batch.update(
                    connRef,
                    mapOf(
                        "status" to ConnectionStatus.ACCEPTED.value,
                        "patientConsent" to true,
                        "canEditMemories" to invitation.canEditMemories,
                        "invitationId" to invitation.resolvedId,
                        "caregiverName" to caregiverProfile.fullName.take(80),
                        "caregiverEmail" to caregiverProfile.email.take(160),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.set(
                    connRef,
                    mapOf(
                        "connectionId" to connectionId,
                        "patientUid" to invitation.patientUid,
                        "patientName" to invitation.patientName.take(80),
                        "caregiverUid" to caregiverProfile.uid,
                        "caregiverName" to caregiverProfile.fullName.take(80),
                        "caregiverEmail" to caregiverProfile.email.take(160),
                        "careSpaceId" to invitation.careSpaceId,
                        "careCodeUsed" to invitation.careCode,
                        "status" to ConnectionStatus.ACCEPTED.value,
                        "patientConsent" to true,
                        "canEditMemories" to invitation.canEditMemories,
                        "invitationId" to invitation.resolvedId,
                        "requestMessage" to invitation.inviteMessage.take(200),
                        "participantUids" to listOf(invitation.patientUid, caregiverProfile.uid),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "caregiverInvitations/${invitation.resolvedId}")
            Result.failure(e)
        }
    }

    suspend fun declineCaregiverInvitation(invitation: CaregiverInvitation): Result<Unit> {
        return try {
            invitationsCol.document(invitation.resolvedId).update(
                mapOf(
                    "status" to InvitationStatus.DECLINED.value,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "caregiverInvitations/${invitation.resolvedId}")
            Result.failure(e)
        }
    }

    suspend fun approveCaregiverConnection(
        patientUid: String,
        patientName: String,
        connection: CaregiverConnection,
        canEditMemories: Boolean = false
    ): Result<Unit> {
        return try {
            require(patientUid == connection.patientUid) { "Only the Patient can grant consent." }
            val defaults = CaregiverPermissionSet.LEAST_PRIVILEGE_DEFAULT.copy(
                canEditMemories = canEditMemories
            )
            val updates = mutableMapOf<String, Any>(
                "status" to ConnectionStatus.ACCEPTED.value,
                "patientConsent" to true,
                "patientName" to patientName.trim().take(80),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            updates.putAll(defaults.toFirestoreMap())
            val batch = db.batch()
            batch.update(connectionsCol.document(connection.resolvedId), updates)
            batch.update(
                careSpacesCol.document(connection.careSpaceId),
                mapOf(
                    "memberUids" to FieldValue.arrayUnion(connection.caregiverUid),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "caregiverConnections/${connection.resolvedId}")
            Result.failure(e)
        }
    }

    suspend fun updateCaregiverEditPermission(
        patientUid: String,
        connection: CaregiverConnection,
        canEditMemories: Boolean
    ): Result<Unit> {
        return try {
            require(patientUid == connection.patientUid) { "Only the Patient can change edit permissions." }
            connectionsCol.document(connection.resolvedId).update(
                mapOf(
                    "canEditMemories" to canEditMemories,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "caregiverConnections/${connection.resolvedId}")
            Result.failure(e)
        }
    }

    suspend fun updateCaregiverSchedulePermission(
        patientUid: String,
        connection: CaregiverConnection,
        canManageMedicineSchedules: Boolean
    ): Result<Unit> {
        return try {
            require(patientUid == connection.patientUid) { "Only the Patient can change schedule permissions." }
            connectionsCol.document(connection.resolvedId).update(
                mapOf(
                    "canManageMedicineSchedules" to canManageMedicineSchedules,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "caregiverConnections/${connection.resolvedId}")
            Result.failure(e)
        }
    }

    suspend fun updateCaregiverGranularPermissions(
        patientUid: String,
        connection: CaregiverConnection,
        permissions: CaregiverPermissionSet
    ): Result<Unit> {
        return try {
            require(patientUid == connection.patientUid) {
                "Only the Patient can update caregiver permissions."
            }
            val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            updates.putAll(permissions.toFirestoreMap())
            connectionsCol.document(connection.resolvedId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "caregiverConnections/${connection.resolvedId}")
            Result.failure(e)
        }
    }

    suspend fun rejectCaregiverConnection(
        patientUid: String,
        connection: CaregiverConnection
    ): Result<Unit> {
        return try {
            require(patientUid == connection.patientUid) { "Only the Patient can decline requests." }
            val updates = mutableMapOf<String, Any>(
                "status" to ConnectionStatus.REJECTED.value,
                "patientConsent" to false,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            updates.putAll(CaregiverPermissionSet.REVOKED_ALL_FALSE.toFirestoreMap())
            connectionsCol.document(connection.resolvedId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "caregiverConnections/${connection.resolvedId}")
            Result.failure(e)
        }
    }

    suspend fun revokeCaregiverConnection(
        actorUid: String,
        connection: CaregiverConnection
    ): Result<Unit> {
        return try {
            require(actorUid == connection.patientUid || actorUid == connection.caregiverUid) {
                "Not authorized to revoke this connection."
            }
            val revokeUpdates = mutableMapOf<String, Any>(
                "status" to ConnectionStatus.REVOKED.value,
                "patientConsent" to false,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            revokeUpdates.putAll(CaregiverPermissionSet.REVOKED_ALL_FALSE.toFirestoreMap())
            val batch = db.batch()
            batch.update(connectionsCol.document(connection.resolvedId), revokeUpdates)
            if (actorUid == connection.patientUid && connection.careSpaceId.isNotBlank()) {
                batch.update(
                    careSpacesCol.document(connection.careSpaceId),
                    mapOf(
                        "memberUids" to FieldValue.arrayRemove(connection.caregiverUid),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            if (actorUid == connection.caregiverUid) {
                batch.update(
                    usersCol.document(actorUid),
                    mapOf(
                        "careSpaceId" to "",
                        "careCode" to "",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "caregiverConnections/${connection.resolvedId}")
            Result.failure(e)
        }
    }

    suspend fun cancelPendingConnection(
        caregiverUid: String,
        connection: CaregiverConnection
    ): Result<Unit> {
        return try {
            require(caregiverUid == connection.caregiverUid && connection.parsedStatus == ConnectionStatus.PENDING) {
                "Only pending requests can be cancelled."
            }
            connectionsCol.document(connection.resolvedId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "caregiverConnections/${connection.resolvedId}")
            Result.failure(e)
        }
    }

    suspend fun updateAccountProfile(
        profile: UserProfile,
        fullName: String,
        profileImageUrl: String,
        emailVerified: Boolean,
        emergencyContactName: String,
        emergencyContactPhone: String,
        profileStoragePath: String = profile.profileStoragePath,
        phoneNumber: String = profile.phoneNumber,
        preferredName: String = profile.preferredName,
        dateOfBirth: String = profile.dateOfBirth,
        personalNote: String = profile.personalNote
    ): Result<Unit> {
        return try {
            (ValidationUtils.validateFullName(fullName) as? ValidationResult.Invalid)?.let {
                return Result.failure(IllegalArgumentException(it.message))
            }
            (ValidationUtils.validateProfileImageUrl(profileImageUrl) as? ValidationResult.Invalid)?.let {
                return Result.failure(IllegalArgumentException(it.message))
            }

            val cleanName = fullName.trim().take(80)
            val cleanImage = profileImageUrl.trim().take(500)
            val cleanStoragePath = profileStoragePath.trim().take(300)
            val cleanPhone = phoneNumber.trim().take(32)
            val cleanPreferredName = preferredName.trim().take(80)
            val cleanDob = dateOfBirth.trim().take(32)
            val cleanNote = personalNote.trim().take(400)
            val cleanContactName = emergencyContactName.trim().take(80)
            val cleanContactPhone = emergencyContactPhone.trim().take(32)

            val batch = db.batch()
            batch.update(
                usersCol.document(profile.uid),
                mapOf(
                    "fullName" to cleanName,
                    "profileImageUrl" to cleanImage,
                    "profileStoragePath" to cleanStoragePath,
                    "phoneNumber" to cleanPhone,
                    "preferredName" to cleanPreferredName,
                    "dateOfBirth" to cleanDob,
                    "personalNote" to cleanNote,
                    "emailVerified" to emailVerified,
                    "emergencyContactName" to cleanContactName,
                    "emergencyContactPhone" to cleanContactPhone,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (profile.parsedRole == UserRole.PATIENT && profile.careSpaceId.isNotBlank()) {
                batch.update(
                    careSpacesCol.document(profile.careSpaceId),
                    mapOf(
                        "patientName" to cleanName,
                        "emergencyContactName" to cleanContactName,
                        "emergencyContactPhone" to cleanContactPhone,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/${profile.uid}")
            Result.failure(e)
        }
    }

    suspend fun syncEmailVerifiedStatus(uid: String, verified: Boolean): Result<Unit> {
        return try {
            usersCol.document(uid).update(
                mapOf(
                    "emailVerified" to verified,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
            Result.failure(e)
        }
    }

    suspend fun deleteUserFirestoreRecords(
        profile: UserProfile,
        connections: List<CaregiverConnection>
    ): Result<Unit> {
        return try {
            val batch = db.batch()
            if (profile.parsedRole == UserRole.PATIENT) {
                if (profile.careCode.isNotBlank()) {
                    batch.delete(careCodesCol.document(profile.careCode))
                }
                if (profile.careSpaceId.isNotBlank()) {
                    batch.delete(careSpacesCol.document(profile.careSpaceId))
                }
                connections.filter { it.patientUid == profile.uid }.forEach { conn ->
                    batch.delete(connectionsCol.document(conn.resolvedId))
                }
            } else if (profile.parsedRole == UserRole.CAREGIVER) {
                connections.filter { it.caregiverUid == profile.uid }.forEach { conn ->
                    when (conn.parsedStatus) {
                        ConnectionStatus.ACCEPTED -> {
                            batch.update(
                                connectionsCol.document(conn.resolvedId),
                                mapOf(
                                    "status" to ConnectionStatus.REVOKED.value,
                                    "patientConsent" to false,
                                    "canEditMemories" to false,
                                    "canManageMedicineSchedules" to false,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }
                        ConnectionStatus.PENDING -> {
                            batch.delete(connectionsCol.document(conn.resolvedId))
                        }
                        else -> Unit
                    }
                }
            }
            batch.delete(usersCol.document(profile.uid))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/${profile.uid}")
            Result.failure(e)
        }
    }

    private suspend fun lookupCareCode(normalizedCode: String): CareCodeRecord {
        val snapshot = careCodesCol.document(normalizedCode).get().await()
        if (!snapshot.exists()) {
            throw IllegalArgumentException(
                "Care Code \"$normalizedCode\" was not found. Please verify the code with the patient."
            )
        }
        return snapshot.toObject(
            CareCodeRecord::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
        ) ?: throw IllegalStateException("Care Code details could not be loaded.")
    }

    private suspend fun generateUniqueCareCode(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val random = SecureRandom()
        repeat(6) {
            val code = buildString(6) {
                repeat(6) { append(alphabet[random.nextInt(alphabet.length)]) }
            }
            val existing = careCodesCol.document(code).get().await()
            if (!existing.exists()) return code
        }
        return buildString(8) {
            repeat(8) { append(alphabet[random.nextInt(alphabet.length)]) }
        }
    }
}
