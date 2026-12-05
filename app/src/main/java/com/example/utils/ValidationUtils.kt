package com.example.utils

import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed interface ValidationResult {
    data object Valid : ValidationResult
    data class Invalid(val message: String) : ValidationResult
}

object ValidationUtils {
    private val EMAIL_REGEX = Regex(
        "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$"
    )
    private val CARE_CODE_REGEX = Regex("^[A-Z0-9]{6,12}$")

    fun normalizeCareCode(raw: String): String =
        raw.trim().replace(" ", "").replace("-", "").uppercase(Locale.US)

    fun normalizeEmail(raw: String): String =
        raw.trim().lowercase(Locale.US)

    fun validateFullName(name: String): ValidationResult {
        val trimmed = name.trim()
        return when {
            trimmed.isEmpty() -> ValidationResult.Invalid("Please enter your full name.")
            trimmed.length < 2 -> ValidationResult.Invalid("Full name must be at least 2 characters.")
            trimmed.length > 80 -> ValidationResult.Invalid("Full name cannot exceed 80 characters.")
            else -> ValidationResult.Valid
        }
    }

    fun validateEmail(email: String): ValidationResult {
        val trimmed = email.trim()
        return when {
            trimmed.isEmpty() -> ValidationResult.Invalid("Please enter an email address.")
            trimmed.length > 160 || !EMAIL_REGEX.matches(trimmed) ->
                ValidationResult.Invalid("Please enter a valid email address.")
            else -> ValidationResult.Valid
        }
    }

    fun validatePassword(password: String): ValidationResult {
        return when {
            password.length < 8 ->
                ValidationResult.Invalid("Password must be at least 8 characters long.")
            !password.any { it.isLetter() } || !password.any { it.isDigit() } ->
                ValidationResult.Invalid("Password must include at least one letter and one number.")
            else -> ValidationResult.Valid
        }
    }

    fun validatePasswordConfirmation(password: String, confirmPassword: String): ValidationResult {
        return if (password != confirmPassword) {
            ValidationResult.Invalid("Passwords do not match.")
        } else {
            ValidationResult.Valid
        }
    }

    fun validateCareCode(rawCode: String): ValidationResult {
        val normalized = normalizeCareCode(rawCode)
        return if (CARE_CODE_REGEX.matches(normalized)) {
            ValidationResult.Valid
        } else {
            ValidationResult.Invalid("Care Code must be 6 letters and numbers.")
        }
    }

    fun validateProfileImageUrl(rawUrl: String): ValidationResult {
        val trimmed = rawUrl.trim()
        return when {
            trimmed.isEmpty() -> ValidationResult.Valid
            trimmed.length > 1000 ->
                ValidationResult.Invalid("Image URL is too long.")
            !trimmed.startsWith("https://") ->
                ValidationResult.Invalid("Image URL must start with https://")
            else -> ValidationResult.Valid
        }
    }

    fun validateRequestMessage(rawMessage: String): ValidationResult {
        return if (rawMessage.trim().length > 200) {
            ValidationResult.Invalid("Message must be 200 characters or fewer.")
        } else {
            ValidationResult.Valid
        }
    }

    fun validateMemoryTitle(title: String): ValidationResult {
        val trimmed = title.trim()
        return when {
            trimmed.isEmpty() -> ValidationResult.Invalid("Please enter a title for this memory.")
            trimmed.length > 120 -> ValidationResult.Invalid("Memory title must be 120 characters or fewer.")
            else -> ValidationResult.Valid
        }
    }

    fun validateMemoryDescription(description: String): ValidationResult {
        val trimmed = description.trim()
        return when {
            trimmed.isEmpty() -> ValidationResult.Invalid("Please write a description for this memory.")
            trimmed.length > 3000 -> ValidationResult.Invalid("Description must be 3,000 characters or fewer.")
            else -> ValidationResult.Valid
        }
    }

    fun validateLocation(location: String): ValidationResult {
        return if (location.trim().length > 160) {
            ValidationResult.Invalid("Location must be 160 characters or fewer.")
        } else {
            ValidationResult.Valid
        }
    }

    fun validatePersonName(name: String): ValidationResult {
        val trimmed = name.trim()
        return when {
            trimmed.isEmpty() -> ValidationResult.Invalid("Please enter the person's name.")
            trimmed.length > 100 -> ValidationResult.Invalid("Name must be 100 characters or fewer.")
            else -> ValidationResult.Valid
        }
    }

    fun validatePhoneNumber(phone: String): ValidationResult {
        return if (phone.trim().length > 32) {
            ValidationResult.Invalid("Phone number must be 32 characters or fewer.")
        } else {
            ValidationResult.Valid
        }
    }

    fun validatePersonDescription(description: String): ValidationResult {
        return if (description.trim().length > 500) {
            ValidationResult.Invalid("Short description must be 500 characters or fewer.")
        } else {
            ValidationResult.Valid
        }
    }

    fun validatePersonNotes(notes: String): ValidationResult {
        return if (notes.trim().length > 1000) {
            ValidationResult.Invalid("Important notes must be 1,000 characters or fewer.")
        } else {
            ValidationResult.Valid
        }
    }

    private val TIME_TOKEN_REGEX = Regex("^([01][0-9]|2[0-3]):[0-5][0-9]$")

    fun isValidTimeToken(raw: String): Boolean = TIME_TOKEN_REGEX.matches(raw.trim())

    fun validateMedicineName(name: String): ValidationResult {
        val trimmed = name.trim()
        return when {
            trimmed.isEmpty() -> ValidationResult.Invalid("Please enter the medicine name.")
            trimmed.length > 120 -> ValidationResult.Invalid("Medicine name must be 120 characters or fewer.")
            else -> ValidationResult.Valid
        }
    }

    fun validateDosage(dosage: String): ValidationResult {
        val trimmed = dosage.trim()
        return when {
            trimmed.isEmpty() -> ValidationResult.Invalid("Please enter the prescribed dosage (for example, 5 mg or 1 tablet).")
            trimmed.length > 80 -> ValidationResult.Invalid("Dosage must be 80 characters or fewer.")
            else -> ValidationResult.Valid
        }
    }

    fun validateMedicineInstructions(instructions: String): ValidationResult {
        return if (instructions.trim().length > 500) {
            ValidationResult.Invalid("Instructions must be 500 characters or fewer.")
        } else {
            ValidationResult.Valid
        }
    }

    fun validateReminderTimes(times: List<String>): ValidationResult {
        val cleaned = times.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        return when {
            cleaned.isEmpty() -> ValidationResult.Invalid("Please add at least one reminder time.")
            cleaned.size > 8 -> ValidationResult.Invalid("You can schedule up to 8 reminder times per medicine.")
            cleaned.any { !isValidTimeToken(it) } ->
                ValidationResult.Invalid("Reminder times must use valid HH:mm format.")
            else -> ValidationResult.Valid
        }
    }

    fun validateMedicineNotes(notes: String): ValidationResult {
        return if (notes.trim().length > 1000) {
            ValidationResult.Invalid("Additional notes must be 1,000 characters or fewer.")
        } else {
            ValidationResult.Valid
        }
    }

    fun formatTime12Hour(timeToken: String): String {
        val parts = timeToken.trim().split(":")
        if (parts.size != 2) return timeToken
        val hour24 = parts[0].toIntOrNull() ?: return timeToken
        val minute = parts[1].toIntOrNull() ?: return timeToken
        if (hour24 !in 0..23 || minute !in 0..59) return timeToken
        val suffix = if (hour24 < 12) "AM" else "PM"
        val hour12 = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
        return String.format(Locale.US, "%d:%02d %s", hour12, minute, suffix)
    }

    fun formatTimeMillis(millis: Long): String {
        return SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(millis))
    }

    fun formatDateTimeShort(timestamp: Timestamp?): String {
        if (timestamp == null) return "Time not recorded"
        return SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(timestamp.toDate())
    }

    fun formatWeekdayShort(dayCode: Int): String = when (dayCode) {
        1 -> "Mon"
        2 -> "Tue"
        3 -> "Wed"
        4 -> "Thu"
        5 -> "Fri"
        6 -> "Sat"
        7 -> "Sun"
        else -> ""
    }

    fun formatDateLong(timestamp: Timestamp?): String {
        if (timestamp == null) return "Date not set"
        return SimpleDateFormat("MMMM d, yyyy", Locale.getDefault()).format(timestamp.toDate())
    }

    fun formatDateMillis(millis: Long): String {
        return SimpleDateFormat("MMMM d, yyyy", Locale.getDefault()).format(Date(millis))
    }

    fun formatMonthYear(year: Int, monthZeroBased: Int): String {
        val cal = java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.YEAR, year)
            set(java.util.Calendar.MONTH, monthZeroBased)
            set(java.util.Calendar.DAY_OF_MONTH, 1)
        }
        return SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(cal.time)
    }

    fun validateDiaryTitle(title: String): ValidationResult {
        val trimmed = title.trim()
        return when {
            trimmed.isEmpty() -> ValidationResult.Invalid("Please enter a title for your diary entry.")
            trimmed.length > 120 -> ValidationResult.Invalid("Diary title must be 120 characters or fewer.")
            else -> ValidationResult.Valid
        }
    }

    fun validateDiaryContent(content: String): ValidationResult {
        val trimmed = content.trim()
        return when {
            trimmed.isEmpty() -> ValidationResult.Invalid("Please write your thoughts before saving.")
            trimmed.length > 5000 -> ValidationResult.Invalid("Diary entry must be 5,000 characters or fewer.")
            else -> ValidationResult.Valid
        }
    }

    fun validateRoutineTitle(title: String): ValidationResult {
        val trimmed = title.trim()
        return when {
            trimmed.isEmpty() -> ValidationResult.Invalid("Please enter an activity name.")
            trimmed.length > 100 -> ValidationResult.Invalid("Activity name must be 100 characters or fewer.")
            else -> ValidationResult.Valid
        }
    }

    fun validateRoutineDescription(description: String): ValidationResult {
        return if (description.trim().length > 500) {
            ValidationResult.Invalid("Description must be 500 characters or fewer.")
        } else {
            ValidationResult.Valid
        }
    }

    fun validateMoodNote(note: String): ValidationResult {
        return if (note.trim().length > 500) {
            ValidationResult.Invalid("Mood note must be 500 characters or fewer.")
        } else {
            ValidationResult.Valid
        }
    }

    fun validateEventTitle(title: String): ValidationResult {
        val trimmed = title.trim()
        return when {
            trimmed.isEmpty() -> ValidationResult.Invalid("Please enter an event title.")
            trimmed.length > 120 -> ValidationResult.Invalid("Event title must be 120 characters or fewer.")
            else -> ValidationResult.Valid
        }
    }

    fun validateEventDescription(description: String): ValidationResult {
        return if (description.trim().length > 1000) {
            ValidationResult.Invalid("Event description must be 1,000 characters or fewer.")
        } else {
            ValidationResult.Valid
        }
    }

    fun validateEventTimes(startTime: String, endTime: String): ValidationResult {
        if (!isValidTimeToken(startTime)) {
            return ValidationResult.Invalid("Please choose a valid start time.")
        }
        val cleanEnd = endTime.trim()
        if (cleanEnd.isNotEmpty() && !isValidTimeToken(cleanEnd)) {
            return ValidationResult.Invalid("Please choose a valid end time.")
        }
        return ValidationResult.Valid
    }
}

