package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.ChatMessage
import com.example.data.model.Conversation
import com.example.data.model.SafetyValidation
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.UUID

class MessagingRepository(appContext: Context) {
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(
        appContext.getString(R.string.firestore_database_id)
    )

    private val conversationsCollection get() = firestore.collection("conversations")
    private val messagesCollection get() = firestore.collection("messages")
    private val notificationsCollection get() = firestore.collection("notifications")

    fun observeConversationsForPatient(patientUid: String): Flow<Result<List<Conversation>>> = callbackFlow {
        if (patientUid.isBlank()) {
            trySend(Result.success(emptyList()))
            close()
            return@callbackFlow
        }
        val listener = conversationsCollection
            .whereEqualTo("patientUid", patientUid)
            .limit(50)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(Result.failure(error))
                    return@addSnapshotListener
                }
                val list = snapshot?.documents.orEmpty()
                    .mapNotNull { it.toConversation() }
                    .sortedByDescending { it.updatedAt }
                trySend(Result.success(list))
            }
        awaitClose { listener.remove() }
    }

    fun observeConversationsForCaregiver(caregiverUid: String): Flow<Result<List<Conversation>>> = callbackFlow {
        if (caregiverUid.isBlank()) {
            trySend(Result.success(emptyList()))
            close()
            return@callbackFlow
        }
        val listener = conversationsCollection
            .whereEqualTo("caregiverUid", caregiverUid)
            .limit(50)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(Result.failure(error))
                    return@addSnapshotListener
                }
                val list = snapshot?.documents.orEmpty()
                    .mapNotNull { it.toConversation() }
                    .sortedByDescending { it.updatedAt }
                trySend(Result.success(list))
            }
        awaitClose { listener.remove() }
    }

    fun observeMessages(
        patientUid: String,
        caregiverUid: String
    ): Flow<Result<List<ChatMessage>>> = callbackFlow {
        if (patientUid.isBlank() || caregiverUid.isBlank()) {
            trySend(Result.success(emptyList()))
            close()
            return@callbackFlow
        }
        val conversationId = SafetyValidation.conversationIdFor(patientUid, caregiverUid)
        val listener = messagesCollection
            .whereEqualTo("conversationId", conversationId)
            .whereEqualTo("patientUid", patientUid)
            .whereEqualTo("caregiverUid", caregiverUid)
            .limit(250)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(Result.failure(error))
                    return@addSnapshotListener
                }
                val list = snapshot?.documents.orEmpty()
                    .mapNotNull { it.toChatMessage() }
                    .sortedBy { it.sentAt }
                trySend(Result.success(list))
            }
        awaitClose { listener.remove() }
    }

    suspend fun sendMessage(
        patientUid: String,
        caregiverUid: String,
        patientName: String,
        caregiverName: String,
        senderUid: String,
        senderName: String,
        receiverUid: String,
        messageText: String
    ): Result<ChatMessage> = runCatching {
        val cleanText = messageText.trim()
        require(cleanText.isNotEmpty()) { "Message cannot be empty." }
        val boundedText = cleanText.take(2000)
        val preview = cleanText.take(200)
        val now = System.currentTimeMillis()
        val conversationId = SafetyValidation.conversationIdFor(patientUid, caregiverUid)
        val messageId = "msg_${UUID.randomUUID().toString().replace("-", "").take(16)}"

        val safePatientName = patientName.trim().ifBlank { "Patient" }.take(100)
        val safeCaregiverName = caregiverName.trim().ifBlank { "Caregiver" }.take(100)
        val safeSenderName = senderName.trim().ifBlank { "Care Partner" }.take(80)

        val convoRef = conversationsCollection.document(conversationId)
        val existingConvo = runCatching { convoRef.get().await() }.getOrNull()
        if (existingConvo != null && existingConvo.exists()) {
            convoRef.update(
                mapOf(
                    "patientName" to safePatientName,
                    "caregiverName" to safeCaregiverName,
                    "lastMessagePreview" to preview,
                    "lastSenderUid" to senderUid,
                    "updatedAt" to now
                )
            ).await()
        } else {
            convoRef.set(
                mapOf(
                    "conversationId" to conversationId,
                    "patientUid" to patientUid,
                    "caregiverUid" to caregiverUid,
                    "patientName" to safePatientName,
                    "caregiverName" to safeCaregiverName,
                    "lastMessagePreview" to preview,
                    "lastSenderUid" to senderUid,
                    "createdAt" to now,
                    "updatedAt" to now
                )
            ).await()
        }

        val chatMessage = ChatMessage(
            messageId = messageId,
            conversationId = conversationId,
            patientUid = patientUid,
            caregiverUid = caregiverUid,
            senderUid = senderUid,
            receiverUid = receiverUid,
            messageText = boundedText,
            sentAt = now,
            readAt = null
        )

        messagesCollection.document(messageId).set(
            mapOf(
                "messageId" to chatMessage.messageId,
                "conversationId" to chatMessage.conversationId,
                "patientUid" to chatMessage.patientUid,
                "caregiverUid" to chatMessage.caregiverUid,
                "senderUid" to chatMessage.senderUid,
                "receiverUid" to chatMessage.receiverUid,
                "messageText" to chatMessage.messageText,
                "sentAt" to chatMessage.sentAt,
                "readAt" to null
            )
        ).await()

        // Privacy-safe notification record (no message content in notification body)
        runCatching {
            val notifId = "chat_${messageId}"
            notificationsCollection.document(notifId).set(
                mapOf(
                    "notificationId" to notifId,
                    "userUid" to receiverUid,
                    "patientUid" to patientUid,
                    "type" to "NEW_MESSAGE",
                    "title" to "New Care Message",
                    "message" to "You have a new message from $safeSenderName.".take(500),
                    "relatedMedicineId" to conversationId,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "isRead" to false
                )
            ).await()
        }

        chatMessage
    }

    suspend fun markMessagesAsRead(
        messages: List<ChatMessage>,
        currentUid: String
    ): Result<Unit> = runCatching {
        val unreadIncoming = messages.filter { it.receiverUid == currentUid && !it.isRead }
        if (unreadIncoming.isEmpty()) return@runCatching
        val now = System.currentTimeMillis()
        val batch = firestore.batch()
        unreadIncoming.take(50).forEach { msg ->
            batch.update(
                messagesCollection.document(msg.messageId),
                mapOf("readAt" to now)
            )
        }
        batch.commit().await()
    }

    private fun DocumentSnapshot.toConversation(): Conversation? {
        val id = getString("conversationId") ?: id
        val pUid = getString("patientUid") ?: return null
        val cUid = getString("caregiverUid") ?: return null
        return Conversation(
            conversationId = id,
            patientUid = pUid,
            caregiverUid = cUid,
            patientName = getString("patientName").orEmpty(),
            caregiverName = getString("caregiverName").orEmpty(),
            lastMessagePreview = getString("lastMessagePreview").orEmpty(),
            lastSenderUid = getString("lastSenderUid").orEmpty(),
            createdAt = readEpochMillis("createdAt"),
            updatedAt = readEpochMillis("updatedAt")
        )
    }

    private fun DocumentSnapshot.toChatMessage(): ChatMessage? {
        val id = getString("messageId") ?: id
        val convoId = getString("conversationId") ?: return null
        val pUid = getString("patientUid") ?: return null
        val cUid = getString("caregiverUid") ?: return null
        return ChatMessage(
            messageId = id,
            conversationId = convoId,
            patientUid = pUid,
            caregiverUid = cUid,
            senderUid = getString("senderUid").orEmpty(),
            receiverUid = getString("receiverUid").orEmpty(),
            messageText = getString("messageText").orEmpty(),
            sentAt = readEpochMillis("sentAt"),
            readAt = readOptionalEpochMillis("readAt")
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
