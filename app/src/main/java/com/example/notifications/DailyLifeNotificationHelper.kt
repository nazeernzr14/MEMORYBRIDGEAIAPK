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

object DailyLifeNotificationConstants {
    const val ACTION_ROUTINE_REMINDER = "com.memorybridge.ai.action.ROUTINE_REMINDER"
    const val ACTION_ROUTINE_COMPLETE = "com.memorybridge.ai.action.ROUTINE_COMPLETE"
    const val ACTION_ROUTINE_SNOOZE = "com.memorybridge.ai.action.ROUTINE_SNOOZE"
    const val ACTION_EVENT_REMINDER = "com.memorybridge.ai.action.EVENT_REMINDER"

    const val EXTRA_ROUTINE_ID = "extra_routine_id"
    const val EXTRA_PATIENT_UID = "extra_patient_uid"
    const val EXTRA_ROUTINE_TITLE = "extra_routine_title"
    const val EXTRA_ROUTINE_DESC = "extra_routine_desc"
    const val EXTRA_TIME_TOKEN = "extra_routine_time_token"
    const val EXTRA_SCHEDULED_MILLIS = "extra_routine_scheduled_millis"
    const val EXTRA_IS_SNOOZE = "extra_routine_is_snooze"
    const val EXTRA_NOTIFICATION_ID = "extra_daily_notification_id"

    const val EXTRA_EVENT_ID = "extra_event_id"
    const val EXTRA_EVENT_TITLE = "extra_event_title"
    const val EXTRA_EVENT_CATEGORY = "extra_event_category"
    const val EXTRA_EVENT_START_TIME = "extra_event_start_time"
    const val EXTRA_EVENT_LOCATION = "extra_event_location"
}

/**
 * Builds and dispatches accessible Android notifications for Stage 5
 * Daily Routine reminders (with Mark Completed & Snooze actions) and Calendar Event reminders.
 */
object DailyLifeNotificationHelper {

    fun notificationIdForRoutine(routineId: String, scheduledMillis: Long): Int {
        return DailyLifeScheduleCalculator.deterministicRequestCode(
            kind = "routine_notif",
            itemId = routineId,
            discriminator = (scheduledMillis / 60_000L).toString()
        )
    }

    fun notificationIdForEvent(eventId: String): Int {
        return DailyLifeScheduleCalculator.deterministicRequestCode(
            kind = "event_notif",
            itemId = eventId
        )
    }

    @SuppressLint("MissingPermission")
    fun showRoutineReminderNotification(
        context: Context,
        routineId: String,
        patientUid: String,
        title: String,
        description: String,
        timeToken: String,
        scheduledMillis: Long,
        isSnooze: Boolean
    ): Boolean {
        NotificationChannels.ensureChannels(context)
        if (!NotificationChannels.isNotificationPermissionGranted(context)) {
            return false
        }

        val notifId = notificationIdForRoutine(routineId, scheduledMillis)
        val formattedTime = ValidationUtils.formatTime12Hour(timeToken)
        val header = if (isSnooze) "Routine Reminder Again: $title" else "Daily Routine: $title"
        val body = buildString {
            append("Scheduled for $formattedTime")
            if (description.isNotBlank()) {
                append("\n$description")
            }
        }

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            notifId,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val completeIntent = buildRoutineActionIntent(
            context = context,
            action = DailyLifeNotificationConstants.ACTION_ROUTINE_COMPLETE,
            routineId = routineId,
            patientUid = patientUid,
            title = title,
            description = description,
            timeToken = timeToken,
            scheduledMillis = scheduledMillis,
            notifId = notifId,
            salt = "complete"
        )
        val snoozeIntent = buildRoutineActionIntent(
            context = context,
            action = DailyLifeNotificationConstants.ACTION_ROUTINE_SNOOZE,
            routineId = routineId,
            patientUid = patientUid,
            title = title,
            description = description,
            timeToken = timeToken,
            scheduledMillis = scheduledMillis,
            notifId = notifId,
            salt = "snooze"
        )

        val notification = NotificationCompat.Builder(context, NotificationChannels.CHANNEL_REMINDERS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(header)
            .setContentText("Scheduled for $formattedTime")
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .addAction(0, "Mark Completed", completeIntent)
            .addAction(0, "Snooze 10 min", snoozeIntent)
            .build()

        NotificationManagerCompat.from(context).notify(notifId, notification)
        return true
    }

    @SuppressLint("MissingPermission")
    fun showEventReminderNotification(
        context: Context,
        eventId: String,
        title: String,
        categoryLabel: String,
        startTimeToken: String,
        location: String
    ): Boolean {
        NotificationChannels.ensureChannels(context)
        if (!NotificationChannels.isNotificationPermissionGranted(context)) {
            return false
        }

        val notifId = notificationIdForEvent(eventId)
        val formattedTime = ValidationUtils.formatTime12Hour(startTimeToken)
        val body = buildString {
            append("$categoryLabel at $formattedTime")
            if (location.isNotBlank()) {
                append("\nLocation: $location")
            }
        }

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            notifId,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, NotificationChannels.CHANNEL_REMINDERS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Upcoming Event: $title")
            .setContentText("$categoryLabel • $formattedTime")
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_EVENT)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()

        NotificationManagerCompat.from(context).notify(notifId, notification)
        return true
    }

    fun cancelNotification(context: Context, notifId: Int) {
        NotificationManagerCompat.from(context).cancel(notifId)
    }

    private fun buildRoutineActionIntent(
        context: Context,
        action: String,
        routineId: String,
        patientUid: String,
        title: String,
        description: String,
        timeToken: String,
        scheduledMillis: Long,
        notifId: Int,
        salt: String
    ): PendingIntent {
        val requestCode = DailyLifeScheduleCalculator.deterministicRequestCode(
            kind = "routine_act_$salt",
            itemId = routineId,
            discriminator = (scheduledMillis / 60_000L).toString()
        )
        val intent = Intent(context, RoutineActionReceiver::class.java).apply {
            this.action = action
            putExtra(DailyLifeNotificationConstants.EXTRA_ROUTINE_ID, routineId)
            putExtra(DailyLifeNotificationConstants.EXTRA_PATIENT_UID, patientUid)
            putExtra(DailyLifeNotificationConstants.EXTRA_ROUTINE_TITLE, title)
            putExtra(DailyLifeNotificationConstants.EXTRA_ROUTINE_DESC, description)
            putExtra(DailyLifeNotificationConstants.EXTRA_TIME_TOKEN, timeToken)
            putExtra(DailyLifeNotificationConstants.EXTRA_SCHEDULED_MILLIS, scheduledMillis)
            putExtra(DailyLifeNotificationConstants.EXTRA_NOTIFICATION_ID, notifId)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
