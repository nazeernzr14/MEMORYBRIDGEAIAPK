package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName

enum class UserRole(val value: String) {
    PATIENT("PATIENT"),
    CAREGIVER("CAREGIVER");

    companion object {
        fun fromValue(raw: String?): UserRole? = entries.firstOrNull { it.value == raw }
    }
}

enum class AccountStatus(val value: String) {
    ACTIVE("ACTIVE"),
    DEACTIVATED("DEACTIVATED");

    companion object {
        fun fromValue(raw: String?): AccountStatus =
            entries.firstOrNull { it.value == raw } ?: ACTIVE
    }
}

enum class ConnectionStatus(val value: String) {
    PENDING("PENDING"),
    ACCEPTED("ACCEPTED"),
    REJECTED("REJECTED"),
    REVOKED("REVOKED");

    companion object {
        fun fromValue(raw: String?): ConnectionStatus =
            entries.firstOrNull { it.value == raw } ?: PENDING
    }
}

enum class InvitationStatus(val value: String) {
    PENDING("PENDING"),
    ACCEPTED("ACCEPTED"),
    DECLINED("DECLINED"),
    CANCELLED("CANCELLED");

    companion object {
        fun fromValue(raw: String?): InvitationStatus =
            entries.firstOrNull { it.value == raw } ?: PENDING
    }
}

enum class MemoryCategory(val value: String, val displayLabel: String) {
    CHILDHOOD("CHILDHOOD", "Childhood"),
    FAMILY("FAMILY", "Family"),
    MARRIAGE("MARRIAGE", "Marriage"),
    FRIENDS("FRIENDS", "Friends"),
    EDUCATION("EDUCATION", "Education"),
    CAREER("CAREER", "Career"),
    TRAVEL("TRAVEL", "Travel"),
    SPECIAL_OCCASIONS("SPECIAL_OCCASIONS", "Special Occasions"),
    PERSONAL_ACHIEVEMENTS("PERSONAL_ACHIEVEMENTS", "Personal Achievements"),
    OTHER("OTHER", "Other");

    companion object {
        fun fromValue(raw: String?): MemoryCategory =
            entries.firstOrNull { it.value == raw } ?: OTHER
    }
}

enum class RelationshipCategory(val value: String, val displayLabel: String) {
    FATHER("FATHER", "Father"),
    MOTHER("MOTHER", "Mother"),
    BROTHER("BROTHER", "Brother"),
    SISTER("SISTER", "Sister"),
    SPOUSE("SPOUSE", "Spouse"),
    SON("SON", "Son"),
    DAUGHTER("DAUGHTER", "Daughter"),
    GRANDPARENT("GRANDPARENT", "Grandparent"),
    FRIEND("FRIEND", "Friend"),
    OTHER("OTHER", "Other");

    companion object {
        fun fromValue(raw: String?): RelationshipCategory =
            entries.firstOrNull { it.value == raw } ?: OTHER
    }
}

data class SyncSnapshot<T>(
    val items: List<T> = emptyList(),
    val isFromCache: Boolean = false,
    val hasPendingWrites: Boolean = false
)

data class UploadedPhoto(
    val downloadUrl: String,
    val storagePath: String
)

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val uid: String = "",
    val fullName: String = "",
    val email: String = "",
    val role: String = "",
    val profileImageUrl: String = "",
    val profileStoragePath: String = "",
    val phoneNumber: String = "",
    val preferredName: String = "",
    val dateOfBirth: String = "",
    val personalNote: String = "",
    val emailVerified: Boolean = false,
    val accountStatus: String = AccountStatus.ACTIVE.value,
    val careSpaceId: String = "",
    val careCode: String = "",
    val emergencyContactName: String = "",
    val emergencyContactPhone: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val parsedRole: UserRole?
        get() = UserRole.fromValue(role)

    val parsedAccountStatus: AccountStatus
        get() = AccountStatus.fromValue(accountStatus)
}

@Keep
@IgnoreExtraProperties
data class CareSpace(
    @DocumentId val id: String = "",
    val patientUid: String = "",
    val patientName: String = "",
    val careCode: String = "",
    val memberUids: List<String> = emptyList(),
    val emergencyContactName: String = "",
    val emergencyContactPhone: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CareCodeRecord(
    @DocumentId val id: String = "",
    val careSpaceId: String = "",
    val patientUid: String = "",
    val patientName: String = "",
    val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CaregiverConnection(
    @DocumentId val id: String = "",
    val connectionId: String = "",
    val patientUid: String = "",
    val patientName: String = "",
    val caregiverUid: String = "",
    val caregiverName: String = "",
    val caregiverEmail: String = "",
    val careSpaceId: String = "",
    val careCodeUsed: String = "",
    val status: String = ConnectionStatus.PENDING.value,
    val patientConsent: Boolean = false,
    val canEditMemories: Boolean = false,
    val canManageMedicineSchedules: Boolean = false,
    val canViewMemories: Boolean = true,
    val canAddMemories: Boolean = false,
    val canViewSharedDiary: Boolean = false,
    val canViewMedicineSchedules: Boolean = true,
    val canViewMedicineHistory: Boolean = true,
    val canViewRoutines: Boolean = true,
    val canViewMoodRecords: Boolean = false,
    val canViewGameProgress: Boolean = false,
    val canReceiveEmergencyAlerts: Boolean = true,
    val canViewSosLocation: Boolean = false,
    val invitationId: String = "",
    val requestMessage: String = "",
    val participantUids: List<String> = emptyList(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val parsedStatus: ConnectionStatus
        get() = ConnectionStatus.fromValue(status)

    val resolvedId: String
        get() = id.ifBlank { connectionId }

    fun toPermissionSet(): CaregiverPermissionSet = CaregiverPermissionSet(
        canViewMemories = canViewMemories,
        canAddMemories = canAddMemories,
        canEditMemories = canEditMemories,
        canViewSharedDiary = canViewSharedDiary,
        canViewMedicineSchedules = canViewMedicineSchedules,
        canManageMedicineSchedules = canManageMedicineSchedules,
        canViewMedicineHistory = canViewMedicineHistory,
        canViewRoutines = canViewRoutines,
        canViewMoodRecords = canViewMoodRecords,
        canViewGameProgress = canViewGameProgress,
        canReceiveEmergencyAlerts = canReceiveEmergencyAlerts,
        canViewSosLocation = canViewSosLocation
    )
}

@Keep
@IgnoreExtraProperties
data class CaregiverInvitation(
    @DocumentId val id: String = "",
    val invitationId: String = "",
    val patientUid: String = "",
    val patientName: String = "",
    val careSpaceId: String = "",
    val careCode: String = "",
    val invitedCaregiverEmail: String = "",
    val inviteMessage: String = "",
    val canEditMemories: Boolean = false,
    val status: String = InvitationStatus.PENDING.value,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val parsedStatus: InvitationStatus
        get() = InvitationStatus.fromValue(status)

    val resolvedId: String
        get() = id.ifBlank { invitationId }
}

@Keep
@IgnoreExtraProperties
data class MemoryItem(
    @DocumentId val id: String = "",
    val memoryId: String = "",
    val patientUid: String = "",
    val title: String = "",
    val description: String = "",
    val imageUrls: List<String> = emptyList(),
    val storagePaths: List<String> = emptyList(),
    val memoryDate: Timestamp? = null,
    val location: String = "",
    val category: String = MemoryCategory.OTHER.value,
    val createdBy: String = "",
    val createdByName: String = "",
    val updatedBy: String = "",
    val updatedByName: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val parsedCategory: MemoryCategory
        get() = MemoryCategory.fromValue(category)

    val resolvedId: String
        get() = id.ifBlank { memoryId }
}

@Keep
@IgnoreExtraProperties
data class FamilyMember(
    @DocumentId val id: String = "",
    val personId: String = "",
    val patientUid: String = "",
    val name: String = "",
    val relationship: String = RelationshipCategory.OTHER.value,
    val profileImageUrl: String = "",
    val storagePath: String = "",
    val phoneNumber: String = "",
    val description: String = "",
    val notes: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val parsedRelationship: RelationshipCategory
        get() = RelationshipCategory.fromValue(relationship)

    val resolvedId: String
        get() = id.ifBlank { personId }
}

enum class MedicineFrequency(
    val value: String,
    val displayLabel: String,
    val defaultTimes: List<String>
) {
    ONCE_DAILY("ONCE_DAILY", "Once daily", listOf("08:00")),
    TWICE_DAILY("TWICE_DAILY", "Twice daily", listOf("08:00", "20:00")),
    THREE_TIMES_DAILY("THREE_TIMES_DAILY", "Three times daily", listOf("08:00", "13:00", "20:00")),
    FOUR_TIMES_DAILY("FOUR_TIMES_DAILY", "Four times daily", listOf("08:00", "12:00", "17:00", "21:00")),
    SPECIFIC_DAYS("SPECIFIC_DAYS", "Specific days of the week", listOf("09:00")),
    CUSTOM("CUSTOM", "Custom schedule", listOf("08:00"));

    companion object {
        fun fromValue(raw: String?): MedicineFrequency =
            entries.firstOrNull { it.value == raw } ?: ONCE_DAILY
    }
}

enum class DayPeriod(val displayLabel: String, val rangeDescription: String) {
    MORNING("Morning", "5:00 AM – 11:59 AM"),
    AFTERNOON("Afternoon", "12:00 PM – 4:59 PM"),
    EVENING("Evening", "5:00 PM – 8:59 PM"),
    NIGHT("Night", "9:00 PM – 4:59 AM");

    companion object {
        fun fromHour24(hour24: Int): DayPeriod = when (hour24) {
            in 5..11 -> MORNING
            in 12..16 -> AFTERNOON
            in 17..20 -> EVENING
            else -> NIGHT
        }
    }
}

enum class MedicineLogStatus(val value: String, val displayLabel: String) {
    TAKEN("TAKEN", "Taken"),
    NOT_TAKEN("NOT_TAKEN", "Not Taken"),
    SNOOZED("SNOOZED", "Remind Me Later"),
    MISSED("MISSED", "Missed");

    companion object {
        fun fromValue(raw: String?): MedicineLogStatus =
            entries.firstOrNull { it.value == raw } ?: MISSED
    }
}

enum class CareNotificationType(val value: String, val displayLabel: String) {
    MISSED_MEDICINE("MISSED_MEDICINE", "Missed Medicine"),
    NOT_TAKEN_MEDICINE("NOT_TAKEN_MEDICINE", "Not Taken"),
    SCHEDULE_CHANGE("SCHEDULE_CHANGE", "Schedule Updated"),
    EVENT_UPDATE("EVENT_UPDATE", "Event Updated");

    companion object {
        fun fromValue(raw: String?): CareNotificationType =
            entries.firstOrNull { it.value == raw } ?: MISSED_MEDICINE
    }
}

@Keep
@IgnoreExtraProperties
data class MedicineItem(
    @DocumentId val id: String = "",
    val medicineId: String = "",
    val patientUid: String = "",
    val medicineName: String = "",
    val imageUrl: String = "",
    val storagePath: String = "",
    val dosage: String = "",
    val instructions: String = "",
    val frequency: String = MedicineFrequency.ONCE_DAILY.value,
    val reminderTimes: List<String> = listOf("08:00"),
    val selectedDays: List<Int> = listOf(1, 2, 3, 4, 5, 6, 7),
    val startDate: Timestamp? = null,
    val endDate: Timestamp? = null,
    val notes: String = "",
    val createdBy: String = "",
    val createdByName: String = "",
    val updatedBy: String = "",
    val updatedByName: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
    @get:PropertyName("isActive")
    @PropertyName("isActive")
    val isActive: Boolean = true
) {
    val parsedFrequency: MedicineFrequency
        get() = MedicineFrequency.fromValue(frequency)

    val resolvedId: String
        get() = id.ifBlank { medicineId }
}

@Keep
@IgnoreExtraProperties
data class MedicineLog(
    @DocumentId val id: String = "",
    val logId: String = "",
    val medicineId: String = "",
    val medicineName: String = "",
    val dosage: String = "",
    val patientUid: String = "",
    val scheduledTime: Timestamp? = null,
    val responseTime: Timestamp? = null,
    val status: String = MedicineLogStatus.MISSED.value,
    val notes: String = "",
    val createdAt: Timestamp? = null
) {
    val parsedStatus: MedicineLogStatus
        get() = MedicineLogStatus.fromValue(status)

    val resolvedId: String
        get() = id.ifBlank { logId }
}

@Keep
@IgnoreExtraProperties
data class CareNotification(
    @DocumentId val id: String = "",
    val notificationId: String = "",
    val userUid: String = "",
    val patientUid: String = "",
    val type: String = CareNotificationType.MISSED_MEDICINE.value,
    val title: String = "",
    val message: String = "",
    val relatedMedicineId: String = "",
    val createdAt: Timestamp? = null,
    @get:PropertyName("isRead")
    @PropertyName("isRead")
    val isRead: Boolean = false
) {
    val parsedType: CareNotificationType
        get() = CareNotificationType.fromValue(type)

    val resolvedId: String
        get() = id.ifBlank { notificationId }
}

@Keep
@IgnoreExtraProperties
data class ReminderSettings(
    @DocumentId val id: String = "",
    val patientUid: String = "",
    val snoozeMinutes: Int = 10,
    val missedGraceMinutes: Int = 30,
    val notifyCaregiverOnMissed: Boolean = true,
    val notifyCaregiverOnNotTaken: Boolean = true,
    val notifyCaregiverOnScheduleChange: Boolean = true,
    val updatedAt: Timestamp? = null
)

data class ScheduledDoseItem(
    val medicine: MedicineItem,
    val timeToken: String,
    val scheduledMillis: Long,
    val period: DayPeriod,
    val matchingLog: MedicineLog?
) {
    val deterministicLogId: String
        get() = "${medicine.resolvedId}_${scheduledMillis / 60_000L}"
}

// ============================================================================
// Stage 5: Private Personal Diary, Daily Routines, Mood Tracker & Calendar Events
// ============================================================================

enum class EntryPrivacy(val value: String, val displayLabel: String) {
    PRIVATE("PRIVATE", "Private (Only Me)"),
    SHARED_WITH_CAREGIVER("SHARED_WITH_CAREGIVER", "Shared with Caregiver");

    companion object {
        fun fromValue(raw: String?): EntryPrivacy =
            entries.firstOrNull { it.value == raw } ?: PRIVATE
    }
}

enum class RoutineLogStatus(val value: String, val displayLabel: String) {
    COMPLETED("COMPLETED", "Completed"),
    SNOOZED("SNOOZED", "Snoozed"),
    SKIPPED("SKIPPED", "Skipped");

    companion object {
        fun fromValue(raw: String?): RoutineLogStatus =
            entries.firstOrNull { it.value == raw } ?: COMPLETED
    }
}

enum class MoodLevel(val value: String, val displayLabel: String, val score: Int) {
    VERY_HAPPY("VERY_HAPPY", "Very Happy", 6),
    HAPPY("HAPPY", "Happy", 5),
    NEUTRAL("NEUTRAL", "Neutral", 4),
    TIRED("TIRED", "Tired", 3),
    SAD("SAD", "Sad", 2),
    ANXIOUS("ANXIOUS", "Anxious", 1);

    companion object {
        fun fromValue(raw: String?): MoodLevel =
            entries.firstOrNull { it.value == raw } ?: NEUTRAL
    }
}

enum class EventCategory(val value: String, val displayLabel: String) {
    DOCTOR_APPOINTMENT("DOCTOR_APPOINTMENT", "Doctor appointments"),
    FAMILY_BIRTHDAY("FAMILY_BIRTHDAY", "Family birthdays"),
    FAMILY_GATHERING("FAMILY_GATHERING", "Family gatherings"),
    IMPORTANT_MEETING("IMPORTANT_MEETING", "Important meetings"),
    PERSONAL_ACTIVITY("PERSONAL_ACTIVITY", "Personal activities"),
    SPECIAL_OCCASION("SPECIAL_OCCASION", "Special occasions");

    companion object {
        fun fromValue(raw: String?): EventCategory =
            entries.firstOrNull { it.value == raw } ?: PERSONAL_ACTIVITY
    }
}

enum class PresetRoutine(
    val title: String,
    val defaultTime: String,
    val iconKey: String,
    val defaultDescription: String
) {
    WAKE_UP("Wake up", "07:00", "WAKE_UP", "Start the morning gently and stretch."),
    BRUSH_TEETH("Brush teeth", "07:15", "BRUSH_TEETH", "Fresh morning oral care."),
    TAKE_A_BATH("Take a bath", "07:45", "BATH", "Warm bath or shower to feel refreshed."),
    BREAKFAST("Breakfast", "08:30", "MEAL", "Enjoy a nourishing breakfast and water."),
    EXERCISE("Exercise", "09:30", "EXERCISE", "Light stretching or guided movement."),
    TAKE_MEDICINES("Take medicines", "09:00", "MEDICINE", "Check daily medicine schedule."),
    READ_A_BOOK("Read a book", "11:00", "BOOK", "Quiet reading time."),
    LUNCH("Lunch", "12:30", "MEAL", "Midday meal and hydration."),
    REST("Rest", "14:00", "REST", "Afternoon rest or short nap."),
    EVENING_WALK("Evening walk", "17:30", "WALK", "Fresh air and a relaxed walk."),
    DINNER("Dinner", "19:00", "MEAL", "Evening dinner with calm company."),
    SLEEP("Sleep", "21:30", "SLEEP", "Wind down for a restful night's sleep.")
}

@Keep
@IgnoreExtraProperties
data class DiaryEntry(
    @DocumentId val id: String = "",
    val entryId: String = "",
    val patientUid: String = "",
    val title: String = "",
    val content: String = "",
    val imageUrls: List<String> = emptyList(),
    val storagePaths: List<String> = emptyList(),
    val entryDate: Timestamp? = null,
    val privacy: String = EntryPrivacy.PRIVATE.value,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val parsedPrivacy: EntryPrivacy
        get() = EntryPrivacy.fromValue(privacy)

    val resolvedId: String
        get() = id.ifBlank { entryId }
}

@Keep
@IgnoreExtraProperties
data class DailyRoutine(
    @DocumentId val id: String = "",
    val routineId: String = "",
    val patientUid: String = "",
    val title: String = "",
    val description: String = "",
    val iconKey: String = "CUSTOM",
    val scheduledTime: String = "08:00",
    val recurringDays: List<Int> = listOf(1, 2, 3, 4, 5, 6, 7),
    @get:PropertyName("isActive")
    @PropertyName("isActive")
    val isActive: Boolean = true,
    val createdBy: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val resolvedId: String
        get() = id.ifBlank { routineId }
}

@Keep
@IgnoreExtraProperties
data class RoutineLog(
    @DocumentId val id: String = "",
    val logId: String = "",
    val routineId: String = "",
    val routineTitle: String = "",
    val patientUid: String = "",
    val scheduledTime: Timestamp? = null,
    val completedAt: Timestamp? = null,
    val status: String = RoutineLogStatus.COMPLETED.value,
    val updatedAt: Timestamp? = null
) {
    val parsedStatus: RoutineLogStatus
        get() = RoutineLogStatus.fromValue(status)

    val resolvedId: String
        get() = id.ifBlank { logId }
}

@Keep
@IgnoreExtraProperties
data class MoodRecord(
    @DocumentId val id: String = "",
    val moodId: String = "",
    val patientUid: String = "",
    val mood: String = MoodLevel.NEUTRAL.value,
    val note: String = "",
    val moodDate: Timestamp? = null,
    val privacy: String = EntryPrivacy.PRIVATE.value,
    val createdAt: Timestamp? = null
) {
    val parsedMood: MoodLevel
        get() = MoodLevel.fromValue(mood)

    val parsedPrivacy: EntryPrivacy
        get() = EntryPrivacy.fromValue(privacy)

    val resolvedId: String
        get() = id.ifBlank { moodId }
}

@Keep
@IgnoreExtraProperties
data class CalendarEvent(
    @DocumentId val id: String = "",
    val eventId: String = "",
    val patientUid: String = "",
    val title: String = "",
    val description: String = "",
    val category: String = EventCategory.PERSONAL_ACTIVITY.value,
    val eventDate: Timestamp? = null,
    val startTime: String = "10:00",
    val endTime: String = "",
    val location: String = "",
    val reminderTime: Timestamp? = null,
    val reminderMinutesBefore: Int = 30,
    val createdBy: String = "",
    val createdByName: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val parsedCategory: EventCategory
        get() = EventCategory.fromValue(category)

    val resolvedId: String
        get() = id.ifBlank { eventId }
}

data class ScheduledRoutineItem(
    val routine: DailyRoutine,
    val scheduledMillis: Long,
    val period: DayPeriod,
    val matchingLog: RoutineLog?
) {
    val deterministicLogId: String
        get() = "${routine.resolvedId}_${scheduledMillis / 60_000L}"
}


