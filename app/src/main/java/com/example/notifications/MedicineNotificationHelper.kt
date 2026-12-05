package com.example.notifications

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.MainActivity
import com.example.R
import com.example.utils.ValidationUtils

object MedicineNotificationConstants {
    const val ACTION_MEDICINE_REMINDER = "com.memorybridge.ai.action.MEDICINE_REMINDER"
    const val ACTION_MARK_TAKEN = "com.memorybridge.ai.action.MARK_TAKEN"
    const val ACTION_SNOOZE = "com.memorybridge.ai.action.SNOOZE"
    const val ACTION_MARK_NOT_TAKEN = "com.memorybridge.ai.action.MARK_NOT_TAKEN"
    const val ACTION_CHECK_MISSED = "com.memorybridge.ai.action.CHECK_MISSED"

    const val EXTRA_MEDICINE_ID = "extra_medicine_id"
    const val EXTRA_PATIENT_UID = "extra_patient_uid"
    const val EXTRA_MEDICINE_NAME = "extra_medicine_name"
    const val EXTRA_DOSAGE = "extra_dosage"
    const val EXTRA_INSTRUCTIONS = "extra_instructions"
    const val EXTRA_TIME_TOKEN = "extra_time_token"
    const val EXTRA_SCHEDULED_MILLIS = "extra_scheduled_millis"
    const val EXTRA_IS_SNOOZE = "extra_is_snooze"
    const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
}

/**
 * Builds and dispatches accessible Android notifications for Medicine Reminders
 * (with Taken, Remind Me Later, and Not Taken actions) and Caregiver Medicine Alerts.
 */
object MedicineNotificationHelper {

    fun notificationIdForDose(medicineId: String, scheduledMillis: Long): Int {
        val epochMinute = scheduledMillis / 60_000L
        return MedicineScheduleCalculator.deterministicRequestCode(
            kind = "notif",
            medicineId = medicineId,
            discriminator = epochMinute.toString()
        )
    }

    @SuppressLint("MissingPermission")
    fun showMedicineReminderNotification(
        context: Context,
        medicineId: String,
        patientUid: String,
        medicineName: String,
        dosage: String,
        instructions: String,
        timeToken: String,
        scheduledMillis: Long,
        isSnooze: Boolean
    ): Boolean {
        NotificationChannels.ensureChannels(context)
        if (!NotificationChannels.isNotificationPermissionGranted(context)) {
            return false
        }

        val notifId = notificationIdForDose(medicineId, scheduledMillis)
        val formattedTime = ValidationUtils.formatTime12Hour(timeToken)
        val titlePrefix = if (isSnooze) "Reminder Again: " else "Time for "
        val contentTitle = "$titlePrefix$medicineName ($dosage)"
        val bodyLines = buildString {
            append("Scheduled for $formattedTime")
            if (instructions.isNotBlank()) {
                append("\n$instructions")
            }
        }

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            notifId,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val takenIntent = buildActionPendingIntent(
            context = context,
            action = MedicineNotificationConstants.ACTION_MARK_TAKEN,
            medicineId = medicineId,
            patientUid = patientUid,
            medicineName = medicineName,
            dosage = dosage,
            instructions = instructions,
            timeToken = timeToken,
            scheduledMillis = scheduledMillis,
            notifId = notifId,
            salt = "taken"
        )
        val snoozeIntent = buildActionPendingIntent(
            context = context,
            action = MedicineNotificationConstants.ACTION_SNOOZE,
            medicineId = medicineId,
            patientUid = patientUid,
            medicineName = medicineName,
            dosage = dosage,
            instructions = instructions,
            timeToken = timeToken,
            scheduledMillis = scheduledMillis,
            notifId = notifId,
            salt = "snooze"
        )
        val notTakenIntent = buildActionPendingIntent(
            context = context,
            action = MedicineNotificationConstants.ACTION_MARK_NOT_TAKEN,
            medicineId = medicineId,
            patientUid = patientUid,
            medicineName = medicineName,
            dosage = dosage,
            instructions = instructions,
            timeToken = timeToken,
            scheduledMillis = scheduledMillis,
            notifId = notifId,
            salt = "not_taken"
        )

        val notification = NotificationCompat.Builder(context, NotificationChannels.CHANNEL_REMINDERS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(contentTitle)
            .setContentText("Scheduled for $formattedTime • $dosage")
            .setStyle(NotificationCompat.BigTextStyle().bigText(bodyLines))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(false)
            .setContentIntent(contentPendingIntent)
            .addAction(0, "Taken", takenIntent)
            .addAction(0, "Remind Me Later", snoozeIntent)
            .addAction(0, "Not Taken", notTakenIntent)
            .build()

        NotificationManagerCompat.from(context).notify(notifId, notification)
        return true
    }

    @SuppressLint("MissingPermission")
    fun showCaregiverAlertNotification(
        context: Context,
        notificationKey: String,
        title: String,
        message: String
    ): Boolean {
        NotificationChannels.ensureChannels(context)
        if (!NotificationChannels.isNotificationPermissionGranted(context)) {
            return false
        }
        val notifId = (notificationKey.hashCode() and 0x7FFFFFFF)
        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            notifId,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, NotificationChannels.CHANNEL_ALERTS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .build()

        NotificationManagerCompat.from(context).notify(notifId, notification)
        return true
    }

    fun cancelNotification(context: Context, notifId: Int) {
        NotificationManagerCompat.from(context).cancel(notifId)
    }

    private fun buildActionPendingIntent(
        context: Context,
        action: String,
        medicineId: String,
        patientUid: String,
        medicineName: String,
        dosage: String,
        instructions: String,
        timeToken: String,
        scheduledMillis: Long,
        notifId: Int,
        salt: String
    ): PendingIntent {
        val requestCode = MedicineScheduleCalculator.deterministicRequestCode(
            kind = "act_$salt",
            medicineId = medicineId,
            discriminator = (scheduledMillis / 60_000L).toString()
        )
        val intent = Intent(context, MedicineActionReceiver::class.java).apply {
            this.action = action
            putExtra(MedicineNotificationConstants.EXTRA_MEDICINE_ID, medicineId)
            putExtra(MedicineNotificationConstants.EXTRA_PATIENT_UID, patientUid)
            putExtra(MedicineNotificationConstants.EXTRA_MEDICINE_NAME, medicineName)
            putExtra(MedicineNotificationConstants.EXTRA_DOSAGE, dosage)
            putExtra(MedicineNotificationConstants.EXTRA_INSTRUCTIONS, instructions)
            putExtra(MedicineNotificationConstants.EXTRA_TIME_TOKEN, timeToken)
            putExtra(MedicineNotificationConstants.EXTRA_SCHEDULED_MILLIS, scheduledMillis)
            putExtra(MedicineNotificationConstants.EXTRA_NOTIFICATION_ID, notifId)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
