package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.FamilyMember
import com.example.data.model.MemoryCategory
import com.example.data.model.MemoryItem
import com.example.data.model.RelationshipCategory
import com.example.data.model.SyncSnapshot
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.example.utils.ValidationResult
import com.example.utils.ValidationUtils
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.Date

class MemoryBookRepository(context: Context) {
    private val appContext = context.applicationContext
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(
        appContext.getString(R.string.firestore_database_id)
    )

    private val memoriesCol get() = db.collection("memories")
    private val familyMembersCol get() = db.collection("familyMembers")

    fun newMemoryId(): String = memoriesCol.document().id

    fun newPersonId(): String = familyMembersCol.document().id

    fun observeMemories(patientUid: String): Flow<SyncSnapshot<MemoryItem>> = callbackFlow {
        if (patientUid.isBlank()) {
            trySend(SyncSnapshot())
            close()
            return@callbackFlow
        }
        val query = memoriesCol
            .whereEqualTo("patientUid", patientUid)
            .limit(200)
        val listener = query.addSnapshotListener { snapshot, error ->
            if (error != null) {
                handleFirestoreError(error, OperationType.LIST, "memories")
                close(error)
                return@addSnapshotListener
            }
            val items = snapshot?.documents?.mapNotNull { doc ->
                doc.toObject(
                    MemoryItem::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }.orEmpty().sortedByDescending { it.memoryDate?.seconds ?: it.createdAt?.seconds ?: 0L }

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

    fun observeFamilyMembers(patientUid: String): Flow<SyncSnapshot<FamilyMember>> = callbackFlow {
        if (patientUid.isBlank()) {
            trySend(SyncSnapshot())
            close()
            return@callbackFlow
        }
        val query = familyMembersCol
            .whereEqualTo("patientUid", patientUid)
            .limit(100)
        val listener = query.addSnapshotListener { snapshot, error ->
            if (error != null) {
                handleFirestoreError(error, OperationType.LIST, "familyMembers")
                close(error)
                return@addSnapshotListener
            }
            val items = snapshot?.documents?.mapNotNull { doc ->
                doc.toObject(
                    FamilyMember::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }.orEmpty().sortedBy { it.name.lowercase() }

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

    suspend fun createMemory(
        memoryId: String,
        patientUid: String,
        actorUid: String,
        actorName: String,
        title: String,
        description: String,
        imageUrls: List<String>,
        storagePaths: List<String>,
        memoryDateMillis: Long,
        location: String,
        category: MemoryCategory
    ): Result<Unit> {
        return try {
            validateMemoryFields(title, description, location, imageUrls, storagePaths)?.let {
                return Result.failure(IllegalArgumentException(it))
            }
            require(patientUid.isNotBlank() && actorUid.isNotBlank()) { "Authentication required." }

            val cleanActorName = actorName.trim().ifBlank { "Family Member" }.take(80)
            val data = mapOf(
                "memoryId" to memoryId,
                "patientUid" to patientUid,
                "title" to title.trim().take(120),
                "description" to description.trim().take(3000),
                "imageUrls" to imageUrls.take(5),
                "storagePaths" to storagePaths.take(5),
                "memoryDate" to Timestamp(Date(memoryDateMillis)),
                "location" to location.trim().take(160),
                "category" to category.value,
                "createdBy" to actorUid,
                "createdByName" to cleanActorName,
                "updatedBy" to actorUid,
                "updatedByName" to cleanActorName,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            memoriesCol.document(memoryId).set(data).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "memories/$memoryId")
            Result.failure(e)
        }
    }

    suspend fun updateMemory(
        memoryId: String,
        actorUid: String,
        actorName: String,
        title: String,
        description: String,
        imageUrls: List<String>,
        storagePaths: List<String>,
        memoryDateMillis: Long,
        location: String,
        category: MemoryCategory
    ): Result<Unit> {
        return try {
            validateMemoryFields(title, description, location, imageUrls, storagePaths)?.let {
                return Result.failure(IllegalArgumentException(it))
            }
            require(memoryId.isNotBlank() && actorUid.isNotBlank()) { "Authentication required." }

            val cleanActorName = actorName.trim().ifBlank { "Family Member" }.take(80)
            val updates = mapOf(
                "title" to title.trim().take(120),
                "description" to description.trim().take(3000),
                "imageUrls" to imageUrls.take(5),
                "storagePaths" to storagePaths.take(5),
                "memoryDate" to Timestamp(Date(memoryDateMillis)),
                "location" to location.trim().take(160),
                "category" to category.value,
                "updatedBy" to actorUid,
                "updatedByName" to cleanActorName,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            memoriesCol.document(memoryId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "memories/$memoryId")
            Result.failure(e)
        }
    }

    suspend fun deleteMemory(memoryId: String): Result<Unit> {
        return try {
            require(memoryId.isNotBlank()) { "Memory ID is required." }
            memoriesCol.document(memoryId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "memories/$memoryId")
            Result.failure(e)
        }
    }

    suspend fun createFamilyMember(
        personId: String,
        patientUid: String,
        name: String,
        relationship: RelationshipCategory,
        profileImageUrl: String,
        storagePath: String,
        phoneNumber: String,
        description: String,
        notes: String
    ): Result<Unit> {
        return try {
            validatePersonFields(name, profileImageUrl, phoneNumber, description, notes)?.let {
                return Result.failure(IllegalArgumentException(it))
            }
            require(patientUid.isNotBlank()) { "Patient authentication required." }

            val data = mapOf(
                "personId" to personId,
                "patientUid" to patientUid,
                "name" to name.trim().take(100),
                "relationship" to relationship.value,
                "profileImageUrl" to profileImageUrl.trim().take(1000),
                "storagePath" to storagePath.trim().take(300),
                "phoneNumber" to phoneNumber.trim().take(32),
                "description" to description.trim().take(500),
                "notes" to notes.trim().take(1000),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            familyMembersCol.document(personId).set(data).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "familyMembers/$personId")
            Result.failure(e)
        }
    }

    suspend fun updateFamilyMember(
        personId: String,
        name: String,
        relationship: RelationshipCategory,
        profileImageUrl: String,
        storagePath: String,
        phoneNumber: String,
        description: String,
        notes: String
    ): Result<Unit> {
        return try {
            validatePersonFields(name, profileImageUrl, phoneNumber, description, notes)?.let {
                return Result.failure(IllegalArgumentException(it))
            }
            require(personId.isNotBlank()) { "Person ID is required." }

            val updates = mapOf(
                "name" to name.trim().take(100),
                "relationship" to relationship.value,
                "profileImageUrl" to profileImageUrl.trim().take(1000),
                "storagePath" to storagePath.trim().take(300),
                "phoneNumber" to phoneNumber.trim().take(32),
                "description" to description.trim().take(500),
                "notes" to notes.trim().take(1000),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            familyMembersCol.document(personId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "familyMembers/$personId")
            Result.failure(e)
        }
    }

    suspend fun deleteFamilyMember(personId: String): Result<Unit> {
        return try {
            require(personId.isNotBlank()) { "Person ID is required." }
            familyMembersCol.document(personId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "familyMembers/$personId")
            Result.failure(e)
        }
    }

    private fun validateMemoryFields(
        title: String,
        description: String,
        location: String,
        imageUrls: List<String>,
        storagePaths: List<String>
    ): String? {
        (ValidationUtils.validateMemoryTitle(title) as? ValidationResult.Invalid)?.let { return it.message }
        (ValidationUtils.validateMemoryDescription(description) as? ValidationResult.Invalid)?.let { return it.message }
        (ValidationUtils.validateLocation(location) as? ValidationResult.Invalid)?.let { return it.message }
        if (imageUrls.size > 5) return "You can attach up to 5 photographs per memory."
        if (imageUrls.size != storagePaths.size) return "Photo upload metadata is out of sync."
        imageUrls.forEach { url ->
            if (!url.startsWith("https://")) return "Memory image URL must be a valid HTTPS URL."
        }
        return null
    }

    private fun validatePersonFields(
        name: String,
        profileImageUrl: String,
        phoneNumber: String,
        description: String,
        notes: String
    ): String? {
        (ValidationUtils.validatePersonName(name) as? ValidationResult.Invalid)?.let { return it.message }
        (ValidationUtils.validateProfileImageUrl(profileImageUrl) as? ValidationResult.Invalid)?.let { return it.message }
        (ValidationUtils.validatePhoneNumber(phoneNumber) as? ValidationResult.Invalid)?.let { return it.message }
        (ValidationUtils.validatePersonDescription(description) as? ValidationResult.Invalid)?.let { return it.message }
        (ValidationUtils.validatePersonNotes(notes) as? ValidationResult.Invalid)?.let { return it.message }
        return null
    }
}
