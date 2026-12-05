package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import org.json.JSONArray
import org.json.JSONObject

enum class AppLanguage(
    val code: String,
    val nativeLabel: String,
    val englishLabel: String
) {
    ENGLISH("en", "English", "English"),
    KANNADA("kn", "ಕನ್ನಡ", "Kannada"),
    HINDI("hi", "हिन्दी", "Hindi");

    companion object {
        fun fromCode(raw: String?): AppLanguage =
            entries.firstOrNull { it.code.equals(raw?.trim(), ignoreCase = true) } ?: ENGLISH
    }
}

enum class AppThemeMode(val value: String, val displayLabel: String) {
    SYSTEM("SYSTEM", "System Default"),
    LIGHT("LIGHT", "Light"),
    DARK("DARK", "Dark");

    companion object {
        fun fromValue(raw: String?): AppThemeMode =
            entries.firstOrNull { it.value == raw } ?: SYSTEM
    }
}

enum class AppTextSize(
    val value: String,
    val displayLabel: String,
    val scaleFactor: Float
) {
    SMALL("SMALL", "Small", 0.90f),
    NORMAL("NORMAL", "Normal", 1.00f),
    LARGE("LARGE", "Large", 1.18f),
    EXTRA_LARGE("EXTRA_LARGE", "Extra Large", 1.35f);

    companion object {
        fun fromValue(raw: String?): AppTextSize =
            entries.firstOrNull { it.value == raw } ?: NORMAL
    }
}

enum class DeletionRequestType(val value: String, val displayLabel: String) {
    SELECTED_DIARY("SELECTED_DIARY", "Selected Diary Entries"),
    SELECTED_MEMORIES("SELECTED_MEMORIES", "Selected Memories"),
    SELECTED_PHOTOS("SELECTED_PHOTOS", "Selected Photographs"),
    SELECTED_RECORDS("SELECTED_RECORDS", "Selected Personal Records"),
    ALL_PERSONAL_DATA("ALL_PERSONAL_DATA", "All Eligible Personal Data"),
    FULL_ACCOUNT("FULL_ACCOUNT", "Permanent Account Deletion");

    companion object {
        fun fromValue(raw: String?): DeletionRequestType =
            entries.firstOrNull { it.value == raw } ?: SELECTED_RECORDS
    }
}

enum class AsyncRequestStatus(val value: String) {
    REQUESTED("REQUESTED"),
    COMPLETED("COMPLETED"),
    FAILED("FAILED");

    companion object {
        fun fromValue(raw: String?): AsyncRequestStatus =
            entries.firstOrNull { it.value == raw } ?: REQUESTED
    }
}

data class CaregiverPermissionSet(
    val canViewMemories: Boolean = true,
    val canAddMemories: Boolean = false,
    val canEditMemories: Boolean = false,
    val canViewSharedDiary: Boolean = false,
    val canViewMedicineSchedules: Boolean = true,
    val canManageMedicineSchedules: Boolean = false,
    val canViewMedicineHistory: Boolean = true,
    val canViewRoutines: Boolean = true,
    val canViewMoodRecords: Boolean = false,
    val canViewGameProgress: Boolean = false,
    val canReceiveEmergencyAlerts: Boolean = true,
    val canViewSosLocation: Boolean = false
) {
    fun toFirestoreMap(): Map<String, Any> = mapOf(
        "canViewMemories" to canViewMemories,
        "canAddMemories" to canAddMemories,
        "canEditMemories" to canEditMemories,
        "canViewSharedDiary" to canViewSharedDiary,
        "canViewMedicineSchedules" to canViewMedicineSchedules,
        "canManageMedicineSchedules" to canManageMedicineSchedules,
        "canViewMedicineHistory" to canViewMedicineHistory,
        "canViewRoutines" to canViewRoutines,
        "canViewMoodRecords" to canViewMoodRecords,
        "canViewGameProgress" to canViewGameProgress,
        "canReceiveEmergencyAlerts" to canReceiveEmergencyAlerts,
        "canViewSosLocation" to canViewSosLocation
    )

    companion object {
        val LEAST_PRIVILEGE_DEFAULT = CaregiverPermissionSet(
            canViewMemories = true,
            canAddMemories = false,
            canEditMemories = false,
            canViewSharedDiary = false,
            canViewMedicineSchedules = true,
            canManageMedicineSchedules = false,
            canViewMedicineHistory = true,
            canViewRoutines = true,
            canViewMoodRecords = false,
            canViewGameProgress = false,
            canReceiveEmergencyAlerts = true,
            canViewSosLocation = false
        )

        val REVOKED_ALL_FALSE = CaregiverPermissionSet(
            canViewMemories = false,
            canAddMemories = false,
            canEditMemories = false,
            canViewSharedDiary = false,
            canViewMedicineSchedules = false,
            canManageMedicineSchedules = false,
            canViewMedicineHistory = false,
            canViewRoutines = false,
            canViewMoodRecords = false,
            canViewGameProgress = false,
            canReceiveEmergencyAlerts = false,
            canViewSosLocation = false
        )
    }
}

@Keep
@IgnoreExtraProperties
data class UserSettings(
    @DocumentId val id: String = "",
    val uid: String = "",
    val preferredLanguage: String = AppLanguage.ENGLISH.code,
    val theme: String = AppThemeMode.SYSTEM.value,
    val textSize: String = AppTextSize.NORMAL.value,
    val highContrast: Boolean = false,
    val reducedMotion: Boolean = false,
    val simplifiedInterface: Boolean = false,
    val voiceAssistantEnabled: Boolean = true,
    val spokenNotificationsEnabled: Boolean = false,
    val soundEnabled: Boolean = true,
    val use24HourTime: Boolean = false,
    val dateFormatPattern: String = "dd MMM yyyy",
    val snoozeDurationMinutes: Int = 10,
    val medicineRemindersEnabled: Boolean = true,
    val routineRemindersEnabled: Boolean = true,
    val eventRemindersEnabled: Boolean = true,
    val caregiverMessagesEnabled: Boolean = true,
    val emergencyAlertsEnabled: Boolean = true,
    val memoryUpdatesEnabled: Boolean = true,
    val generalAnnouncementsEnabled: Boolean = true,
    val updatedAt: Long = 0L
) {
    val parsedLanguage: AppLanguage get() = AppLanguage.fromCode(preferredLanguage)
    val parsedTheme: AppThemeMode get() = AppThemeMode.fromValue(theme)
    val parsedTextSize: AppTextSize get() = AppTextSize.fromValue(textSize)

    fun toFirestoreMap(nowMillis: Long): Map<String, Any> = mapOf(
        "uid" to uid,
        "preferredLanguage" to AppLanguage.fromCode(preferredLanguage).code,
        "theme" to AppThemeMode.fromValue(theme).value,
        "textSize" to AppTextSize.fromValue(textSize).value,
        "highContrast" to highContrast,
        "reducedMotion" to reducedMotion,
        "simplifiedInterface" to simplifiedInterface,
        "voiceAssistantEnabled" to voiceAssistantEnabled,
        "spokenNotificationsEnabled" to spokenNotificationsEnabled,
        "soundEnabled" to soundEnabled,
        "use24HourTime" to use24HourTime,
        "dateFormatPattern" to dateFormatPattern.ifBlank { "dd MMM yyyy" }.take(24),
        "snoozeDurationMinutes" to if (snoozeDurationMinutes in listOf(5, 10, 15, 30)) snoozeDurationMinutes else 10,
        "medicineRemindersEnabled" to medicineRemindersEnabled,
        "routineRemindersEnabled" to routineRemindersEnabled,
        "eventRemindersEnabled" to eventRemindersEnabled,
        "caregiverMessagesEnabled" to caregiverMessagesEnabled,
        "emergencyAlertsEnabled" to emergencyAlertsEnabled,
        "memoryUpdatesEnabled" to memoryUpdatesEnabled,
        "generalAnnouncementsEnabled" to generalAnnouncementsEnabled,
        "updatedAt" to nowMillis
    )
}

@Keep
@IgnoreExtraProperties
data class PrivacySettings(
    @DocumentId val id: String = "",
    val patientUid: String = "",
    val diarySharing: Boolean = true,
    val moodSharing: Boolean = true,
    val gameProgressSharing: Boolean = true,
    val locationSharing: Boolean = false,
    val defaultDiaryPrivacy: String = EntryPrivacy.PRIVATE.value,
    val updatedAt: Long = 0L
) {
    val parsedDefaultDiaryPrivacy: EntryPrivacy
        get() = EntryPrivacy.fromValue(defaultDiaryPrivacy)

    fun toFirestoreMap(nowMillis: Long): Map<String, Any> = mapOf(
        "patientUid" to patientUid,
        "diarySharing" to diarySharing,
        "moodSharing" to moodSharing,
        "gameProgressSharing" to gameProgressSharing,
        "locationSharing" to locationSharing,
        "defaultDiaryPrivacy" to EntryPrivacy.fromValue(defaultDiaryPrivacy).value,
        "updatedAt" to nowMillis
    )
}

@Keep
@IgnoreExtraProperties
data class DataExportRequest(
    @DocumentId val id: String = "",
    val requestId: String = "",
    val uid: String = "",
    val status: String = AsyncRequestStatus.REQUESTED.value,
    val exportFormat: String = "JSON",
    val recordSummary: String = "",
    val requestedAt: Long = 0L,
    val completedAt: Long? = null
)

@Keep
@IgnoreExtraProperties
data class DataDeletionRequest(
    @DocumentId val id: String = "",
    val requestId: String = "",
    val uid: String = "",
    val requestType: String = DeletionRequestType.SELECTED_RECORDS.value,
    val status: String = AsyncRequestStatus.REQUESTED.value,
    val summary: String = "",
    val itemsDeletedCount: Int = 0,
    val reauthenticated: Boolean = false,
    val requestedAt: Long = 0L,
    val completedAt: Long? = null
)

enum class PhotoSourceCategory(val displayLabel: String) {
    PROFILE("Profile Photo"),
    MEMORY("Memory Book"),
    FAMILY_MEMBER("Important Person"),
    MEDICINE("Medicine"),
    DIARY("Personal Diary")
}

data class UploadedPhotoRecord(
    val id: String,
    val ownerUid: String,
    val sourceCategory: PhotoSourceCategory,
    val parentDocId: String,
    val parentTitle: String,
    val imageUrl: String,
    val storagePath: String
)

data class PersonalDataInventory(
    val memories: List<MemoryItem> = emptyList(),
    val diaryEntries: List<DiaryEntry> = emptyList(),
    val familyMembers: List<FamilyMember> = emptyList(),
    val medicines: List<MedicineItem> = emptyList(),
    val medicineLogs: List<MedicineLog> = emptyList(),
    val routines: List<DailyRoutine> = emptyList(),
    val routineLogs: List<RoutineLog> = emptyList(),
    val moodRecords: List<MoodRecord> = emptyList(),
    val events: List<CalendarEvent> = emptyList(),
    val gameSessions: List<GameSession> = emptyList(),
    val emergencyContacts: List<EmergencyContact> = emptyList(),
    val safePlaces: List<SafePlace> = emptyList(),
    val sosEvents: List<SosEvent> = emptyList(),
    val uploadedPhotos: List<UploadedPhotoRecord> = emptyList(),
    val loadedAtMillis: Long = 0L
) {
    val totalRecordCount: Int
        get() = memories.size + diaryEntries.size + familyMembers.size + medicines.size +
            medicineLogs.size + routines.size + routineLogs.size + moodRecords.size +
            events.size + gameSessions.size + emergencyContacts.size + safePlaces.size + sosEvents.size
}

data class DataExportBundle(
    val requestId: String,
    val fileName: String,
    val jsonContent: String,
    val recordSummary: String,
    val totalRecords: Int
)

data class DeletionExecutionResult(
    val succeeded: Boolean,
    val itemsDeletedCount: Int,
    val message: String,
    val requestType: DeletionRequestType,
    val accountDeleted: Boolean = false
)

object Stage8Validation {
    fun validateProfileEdit(
        fullName: String,
        phoneNumber: String,
        dateOfBirth: String,
        personalNote: String
    ): String? {
        val trimmedName = fullName.trim()
        if (trimmedName.length < 2) return "Full name must be at least 2 characters."
        if (trimmedName.length > 80) return "Full name must be 80 characters or fewer."
        if (phoneNumber.trim().length > 32) return "Phone number is too long."
        if (dateOfBirth.trim().length > 32) return "Date of birth must be 32 characters or fewer."
        if (personalNote.trim().length > 400) return "Personal note must be 400 characters or fewer."
        return null
    }

    fun canAttemptRoleChange(): Boolean = false

    fun requiresSafetyConfirmationToDisable(settingKey: String): Boolean =
        settingKey == "emergencyAlertsEnabled"

    fun isAccountDeletionConfirmed(
        reauthenticated: Boolean,
        typedConfirmation: String
    ): Boolean = reauthenticated && typedConfirmation.trim().equals("DELETE", ignoreCase = false)
}

/**
 * Builds strictly self-scoped JSON exports containing ONLY the authenticated owner's records.
 * Any record whose owner/patient UID does not match [ownerProfile.uid] is strictly excluded.
 */
object PersonalDataExportBuilder {
    fun buildOwnerOnlyJson(
        ownerProfile: UserProfile,
        userSettings: UserSettings,
        privacySettings: PrivacySettings?,
        inventory: PersonalDataInventory,
        exportedAtMillis: Long
    ): Pair<String, String> {
        val ownerUid = ownerProfile.uid
        val root = JSONObject()
        root.put("schemaVersion", "memorybridge-export-v1")
        root.put("exportedAtEpochMs", exportedAtMillis)
        root.put("ownerUid", ownerUid)
        root.put("scopeNotice", "Contains strictly records owned by the authenticated account.")

        root.put("profile", JSONObject().apply {
            put("uid", ownerProfile.uid)
            put("fullName", ownerProfile.fullName)
            put("preferredName", ownerProfile.preferredName)
            put("email", ownerProfile.email)
            put("role", ownerProfile.role)
            put("phoneNumber", ownerProfile.phoneNumber)
            put("dateOfBirth", ownerProfile.dateOfBirth)
            put("personalNote", ownerProfile.personalNote)
            put("emergencyContactName", ownerProfile.emergencyContactName)
            put("emergencyContactPhone", ownerProfile.emergencyContactPhone)
            put("accountStatus", ownerProfile.accountStatus)
        })

        root.put("userSettings", JSONObject().apply {
            put("preferredLanguage", userSettings.preferredLanguage)
            put("theme", userSettings.theme)
            put("textSize", userSettings.textSize)
            put("highContrast", userSettings.highContrast)
            put("reducedMotion", userSettings.reducedMotion)
            put("simplifiedInterface", userSettings.simplifiedInterface)
            put("voiceAssistantEnabled", userSettings.voiceAssistantEnabled)
            put("spokenNotificationsEnabled", userSettings.spokenNotificationsEnabled)
            put("soundEnabled", userSettings.soundEnabled)
            put("use24HourTime", userSettings.use24HourTime)
            put("dateFormatPattern", userSettings.dateFormatPattern)
            put("snoozeDurationMinutes", userSettings.snoozeDurationMinutes)
            put("medicineRemindersEnabled", userSettings.medicineRemindersEnabled)
            put("routineRemindersEnabled", userSettings.routineRemindersEnabled)
            put("eventRemindersEnabled", userSettings.eventRemindersEnabled)
            put("caregiverMessagesEnabled", userSettings.caregiverMessagesEnabled)
            put("emergencyAlertsEnabled", userSettings.emergencyAlertsEnabled)
            put("memoryUpdatesEnabled", userSettings.memoryUpdatesEnabled)
            put("generalAnnouncementsEnabled", userSettings.generalAnnouncementsEnabled)
        })

        if (privacySettings != null && (privacySettings.patientUid == ownerUid || privacySettings.patientUid.isBlank())) {
            root.put("privacySettings", JSONObject().apply {
                put("diarySharing", privacySettings.diarySharing)
                put("moodSharing", privacySettings.moodSharing)
                put("gameProgressSharing", privacySettings.gameProgressSharing)
                put("locationSharing", privacySettings.locationSharing)
                put("defaultDiaryPrivacy", privacySettings.defaultDiaryPrivacy)
            })
        }

        val ownMemories = inventory.memories.filter { it.patientUid == ownerUid }
        root.put("memories", JSONArray().apply {
            ownMemories.forEach { m ->
                put(JSONObject().apply {
                    put("memoryId", m.resolvedId)
                    put("title", m.title)
                    put("description", m.description)
                    put("category", m.category)
                    put("location", m.location)
                    put("imageCount", m.imageUrls.size)
                })
            }
        })

        val ownDiary = inventory.diaryEntries.filter { it.patientUid == ownerUid }
        root.put("diaryEntries", JSONArray().apply {
            ownDiary.forEach { d ->
                put(JSONObject().apply {
                    put("entryId", d.resolvedId)
                    put("title", d.title)
                    put("content", d.content)
                    put("privacy", d.privacy)
                    put("imageCount", d.imageUrls.size)
                })
            }
        })

        val ownFamily = inventory.familyMembers.filter { it.patientUid == ownerUid }
        root.put("familyMembers", JSONArray().apply {
            ownFamily.forEach { f ->
                put(JSONObject().apply {
                    put("personId", f.resolvedId)
                    put("name", f.name)
                    put("relationship", f.relationship)
                    put("phoneNumber", f.phoneNumber)
                    put("description", f.description)
                })
            }
        })

        val ownMedicines = inventory.medicines.filter { it.patientUid == ownerUid }
        root.put("medicines", JSONArray().apply {
            ownMedicines.forEach { med ->
                put(JSONObject().apply {
                    put("medicineId", med.resolvedId)
                    put("medicineName", med.medicineName)
                    put("dosage", med.dosage)
                    put("instructions", med.instructions)
                    put("frequency", med.frequency)
                    put("reminderTimes", JSONArray(med.reminderTimes))
                    put("isActive", med.isActive)
                })
            }
        })

        val ownMedLogs = inventory.medicineLogs.filter { it.patientUid == ownerUid }
        root.put("medicineLogs", JSONArray().apply {
            ownMedLogs.forEach { l ->
                put(JSONObject().apply {
                    put("logId", l.resolvedId)
                    put("medicineName", l.medicineName)
                    put("status", l.status)
                    put("notes", l.notes)
                })
            }
        })

        val ownRoutines = inventory.routines.filter { it.patientUid == ownerUid }
        root.put("routines", JSONArray().apply {
            ownRoutines.forEach { r ->
                put(JSONObject().apply {
                    put("routineId", r.resolvedId)
                    put("title", r.title)
                    put("scheduledTime", r.scheduledTime)
                    put("isActive", r.isActive)
                })
            }
        })

        val ownMoods = inventory.moodRecords.filter { it.patientUid == ownerUid }
        root.put("moodRecords", JSONArray().apply {
            ownMoods.forEach { m ->
                put(JSONObject().apply {
                    put("moodId", m.resolvedId)
                    put("mood", m.mood)
                    put("note", m.note)
                    put("privacy", m.privacy)
                })
            }
        })

        val ownEvents = inventory.events.filter { it.patientUid == ownerUid }
        root.put("events", JSONArray().apply {
            ownEvents.forEach { e ->
                put(JSONObject().apply {
                    put("eventId", e.resolvedId)
                    put("title", e.title)
                    put("category", e.category)
                    put("startTime", e.startTime)
                    put("location", e.location)
                })
            }
        })

        val ownGames = inventory.gameSessions.filter { it.patientUid == ownerUid }
        root.put("gameSessions", JSONArray().apply {
            ownGames.forEach { g ->
                put(JSONObject().apply {
                    put("sessionId", g.sessionId)
                    put("gameName", g.gameName)
                    put("difficulty", g.difficulty)
                    put("score", g.score)
                    put("completionStatus", g.completionStatus)
                })
            }
        })

        val ownContacts = inventory.emergencyContacts.filter { it.patientUid == ownerUid }
        root.put("emergencyContacts", JSONArray().apply {
            ownContacts.forEach { c ->
                put(JSONObject().apply {
                    put("contactId", c.contactId)
                    put("name", c.name)
                    put("relationship", c.relationship)
                    put("phoneNumber", c.phoneNumber)
                    put("priority", c.priority)
                })
            }
        })

        val ownPlaces = inventory.safePlaces.filter { it.patientUid == ownerUid }
        root.put("safePlaces", JSONArray().apply {
            ownPlaces.forEach { p ->
                put(JSONObject().apply {
                    put("placeId", p.placeId)
                    put("placeName", p.placeName)
                    put("placeType", p.placeType)
                    put("address", p.address)
                })
            }
        })

        val ownSos = inventory.sosEvents.filter { it.patientUid == ownerUid }
        root.put("sosEvents", JSONArray().apply {
            ownSos.forEach { s ->
                put(JSONObject().apply {
                    put("sosId", s.sosId)
                    put("status", s.status)
                    put("locationAddress", s.locationAddress)
                    put("activatedAt", s.activatedAt)
                })
            }
        })

        val summary = buildString {
            append("${ownMemories.size} memories, ${ownDiary.size} diary, ${ownMedicines.size} medicines, ")
            append("${ownRoutines.size} routines, ${ownMoods.size} moods, ${ownEvents.size} events, ")
            append("${ownGames.size} games, ${ownContacts.size} contacts, ${ownPlaces.size} safe places")
        }

        return root.toString(2) to summary
    }
}
