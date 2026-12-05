package com.example.data.model

import android.content.Intent
import android.net.Uri
import androidx.annotation.Keep
import com.google.firebase.firestore.IgnoreExtraProperties
import java.util.UUID

enum class SosStatus(val label: String) {
    ACTIVE("Active Alert"),
    ACKNOWLEDGED("Acknowledged"),
    RESOLVED("Resolved"),
    CANCELLED("Cancelled");

    companion object {
        fun fromWire(value: String?): SosStatus {
            return entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: ACTIVE
        }
    }
}

enum class SafePlaceType(val label: String) {
    HOME("Home"),
    HOSPITAL("Hospital / Clinic"),
    FAMILY_HOME("Family Home"),
    FRIEND_HOME("Friend's Home"),
    OTHER("Other Safe Place");

    companion object {
        fun fromWire(value: String?): SafePlaceType {
            return entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: OTHER
        }
    }
}

@Keep
@IgnoreExtraProperties
data class EmergencyContact(
    val contactId: String = "",
    val patientUid: String = "",
    val name: String = "",
    val relationship: String = "",
    val phoneNumber: String = "",
    val email: String = "",
    val priority: Int = 1,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
) {
    val isPrimary: Boolean
        get() = priority == 1
}

@Keep
@IgnoreExtraProperties
data class SafetyPreferences(
    val patientUid: String = "",
    val sosNotifyCaregiverUids: List<String> = emptyList(),
    val shareLocationOnSos: Boolean = false,
    val saveVoiceHistory: Boolean = false,
    val allowAiAssistant: Boolean = false,
    val updatedAt: Long = 0L
)

@Keep
@IgnoreExtraProperties
data class SosEvent(
    val sosId: String = "",
    val patientUid: String = "",
    val patientName: String = "",
    val status: String = SosStatus.ACTIVE.name,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val locationAddress: String = "",
    val activatedAt: Long = 0L,
    val acknowledgedBy: String = "",
    val acknowledgedByName: String = "",
    val acknowledgedAt: Long? = null,
    val resolvedBy: String = "",
    val resolvedAt: Long? = null,
    val notifiedCaregiverUids: List<String> = emptyList(),
    val notes: String = "",
    val updatedAt: Long = 0L
) {
    val parsedStatus: SosStatus
        get() = SosStatus.fromWire(status)

    val hasCoordinates: Boolean
        get() = latitude != null && longitude != null

    val isOpen: Boolean
        get() = parsedStatus == SosStatus.ACTIVE || parsedStatus == SosStatus.ACKNOWLEDGED
}

@Keep
@IgnoreExtraProperties
data class SafePlace(
    val placeId: String = "",
    val patientUid: String = "",
    val placeName: String = "",
    val placeType: String = SafePlaceType.HOME.name,
    val address: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val notes: String = "",
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
) {
    val parsedType: SafePlaceType
        get() = SafePlaceType.fromWire(placeType)

    val hasCoordinates: Boolean
        get() = latitude != null && longitude != null
}

@Keep
@IgnoreExtraProperties
data class Conversation(
    val conversationId: String = "",
    val patientUid: String = "",
    val caregiverUid: String = "",
    val patientName: String = "",
    val caregiverName: String = "",
    val lastMessagePreview: String = "",
    val lastSenderUid: String = "",
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    val messageId: String = "",
    val conversationId: String = "",
    val patientUid: String = "",
    val caregiverUid: String = "",
    val senderUid: String = "",
    val receiverUid: String = "",
    val messageText: String = "",
    val sentAt: Long = 0L,
    val readAt: Long? = null
) {
    val isRead: Boolean
        get() = readAt != null && readAt > 0L
}

data class VoiceHistoryEntry(
    val id: String = UUID.randomUUID().toString(),
    val spokenQuery: String,
    val assistantResponse: String,
    val wasAiGenerated: Boolean,
    val timestampMillis: Long = System.currentTimeMillis()
)

data class AssistantTurn(
    val id: String = UUID.randomUUID().toString(),
    val userText: String,
    val assistantText: String,
    val isAiGenerated: Boolean = false,
    val isError: Boolean = false,
    val timestampMillis: Long = System.currentTimeMillis()
)

data class CapturedLocation(
    val latitude: Double,
    val longitude: Double,
    val address: String
)

object SafetyValidation {
    const val SOS_DUPLICATE_COOLDOWN_MS = 60_000L

    fun sanitizePhoneNumber(raw: String): String {
        val trimmed = raw.trim()
        val builder = StringBuilder()
        trimmed.forEachIndexed { index, c ->
            if (c.isDigit() || (c == '+' && index == 0)) {
                builder.append(c)
            }
        }
        return builder.toString()
    }

    fun isValidPhoneNumber(raw: String): Boolean {
        val sanitized = sanitizePhoneNumber(raw)
        val digitCount = sanitized.count { it.isDigit() }
        return digitCount in 3..20
    }

    fun buildDialUri(rawPhone: String): Uri? {
        val sanitized = sanitizePhoneNumber(rawPhone)
        if (!isValidPhoneNumber(sanitized)) return null
        return Uri.parse("tel:$sanitized")
    }

    fun buildDialIntent(rawPhone: String): Intent? {
        val uri = buildDialUri(rawPhone) ?: return null
        return Intent(Intent.ACTION_DIAL, uri)
    }

    fun validateEmergencyContact(
        name: String,
        relationship: String,
        phoneNumber: String,
        email: String
    ): String? {
        if (name.trim().isEmpty()) return "Please enter the contact's name."
        if (name.trim().length > 100) return "Contact name must be 100 characters or fewer."
        if (relationship.trim().isEmpty()) return "Please enter the relationship."
        if (relationship.trim().length > 60) return "Relationship must be 60 characters or fewer."
        if (!isValidPhoneNumber(phoneNumber)) return "Please enter a valid phone number."
        val cleanEmail = email.trim()
        if (cleanEmail.isNotEmpty() && (!cleanEmail.contains("@") || cleanEmail.length > 120)) {
            return "Please enter a valid email address or leave it blank."
        }
        return null
    }

    fun validateSafePlace(
        placeName: String,
        address: String,
        latitude: Double?,
        longitude: Double?
    ): String? {
        if (placeName.trim().isEmpty()) return "Please enter a place name."
        if (placeName.trim().length > 100) return "Place name must be 100 characters or fewer."
        if (address.trim().isEmpty()) return "Please enter the street address or description."
        if (address.trim().length > 240) return "Address must be 240 characters or fewer."
        if ((latitude == null) != (longitude == null)) {
            return "Both latitude and longitude must be provided together."
        }
        if (latitude != null && (latitude < -90.0 || latitude > 90.0)) {
            return "Latitude must be between -90 and 90."
        }
        if (longitude != null && (longitude < -180.0 || longitude > 180.0)) {
            return "Longitude must be between -180 and 180."
        }
        return null
    }

    fun conversationIdFor(patientUid: String, caregiverUid: String): String {
        return "${patientUid}_${caregiverUid}"
    }

    fun canActivateNewSos(existingEvents: List<SosEvent>, nowMillis: Long): Boolean {
        val activeExists = existingEvents.any { it.parsedStatus == SosStatus.ACTIVE }
        if (activeExists) return false
        val recentEvent = existingEvents.maxByOrNull { it.activatedAt }
        if (recentEvent != null && recentEvent.parsedStatus == SosStatus.ACTIVE) return false
        if (recentEvent != null &&
            recentEvent.parsedStatus == SosStatus.ACKNOWLEDGED &&
            (nowMillis - recentEvent.activatedAt) < SOS_DUPLICATE_COOLDOWN_MS
        ) {
            return false
        }
        return true
    }

    fun formatCoordinates(latitude: Double?, longitude: Double?): String {
        if (latitude == null || longitude == null) return ""
        return "%.5f, %.5f".format(latitude, longitude)
    }
}
