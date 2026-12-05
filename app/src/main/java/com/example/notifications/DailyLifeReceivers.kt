package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.model.RoutineLogStatus
import com.example.data.repository.DailyLifeRepository
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Fires when a scheduled Daily Routine alarm or snooze triggers.
 * Posts the accessible routine notification and chains the next recurring occurrence.
 */
class RoutineReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != DailyLifeNotificationConstants.ACTION_ROUTINE_REMINDER) return

        val routineId = intent.getStringExtra(DailyLifeNotificationConstants.EXTRA_ROUTINE_ID).orEmpty()
        val patientUid = intent.getStringExtra(DailyLifeNotificationConstants.EXTRA_PATIENT_UID).orEmpty()
        val title = intent.getStringExtra(DailyLifeNotificationConstants.EXTRA_ROUTINE_TITLE).orEmpty()
        val description = intent.getStringExtra(DailyLifeNotificationConstants.EXTRA_ROUTINE_DESC).orEmpty()
        val timeToken = intent.getStringExtra(DailyLifeNotificationConstants.EXTRA_TIME_TOKEN).orEmpty()
        val scheduledMillis = intent.getLongExtra(
            DailyLifeNotificationConstants.EXTRA_SCHEDULED_MILLIS,
            System.currentTimeMillis()
        )
        val isSnooze = intent.getBooleanExtra(DailyLifeNotificationConstants.EXTRA_IS_SNOOZE, false)

        if (routineId.isBlank() || title.isBlank()) return

        DailyLifeNotificationHelper.showRoutineReminderNotification(
            context = context,
            routineId = routineId,
            patientUid = patientUid,
            title = title,
            description = description,
            timeToken = timeToken,
            scheduledMillis = scheduledMillis,
            isSnooze = isSnooze
        )

        if (!isSnooze) {
            val store = DailyLifeAlarmStore(context)
            val routine = store.loadActiveRoutines().firstOrNull { it.resolvedId == routineId }
            if (routine != null) {
                DailyLifeAlarmScheduler(context).scheduleSingleNextRoutine(
                    routine = routine,
                    afterMillis = System.currentTimeMillis() + 1_000L
                )
            }
        }
    }
}

/**
 * Handles routine notification action taps ("Mark Completed" and "Snooze 10 min").
 */
class RoutineActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val routineId = intent.getStringExtra(DailyLifeNotificationConstants.EXTRA_ROUTINE_ID).orEmpty()
        val patientUid = intent.getStringExtra(DailyLifeNotificationConstants.EXTRA_PATIENT_UID).orEmpty()
        val title = intent.getStringExtra(DailyLifeNotificationConstants.EXTRA_ROUTINE_TITLE).orEmpty()
        val description = intent.getStringExtra(DailyLifeNotificationConstants.EXTRA_ROUTINE_DESC).orEmpty()
        val timeToken = intent.getStringExtra(DailyLifeNotificationConstants.EXTRA_TIME_TOKEN).orEmpty()
        val scheduledMillis = intent.getLongExtra(
            DailyLifeNotificationConstants.EXTRA_SCHEDULED_MILLIS,
            System.currentTimeMillis()
        )
        val notifId = intent.getIntExtra(
            DailyLifeNotificationConstants.EXTRA_NOTIFICATION_ID,
            DailyLifeNotificationHelper.notificationIdForRoutine(routineId, scheduledMillis)
        )

        if (routineId.isBlank() || patientUid.isBlank()) return

        val scheduler = DailyLifeAlarmScheduler(context)

        when (action) {
            DailyLifeNotificationConstants.ACTION_ROUTINE_COMPLETE -> {
                DailyLifeNotificationHelper.cancelNotification(context, notifId)
                scheduler.cancelRoutineSnooze(routineId, scheduledMillis)
                runAsyncRoutineLog(context) { repo ->
                    repo.logRoutineStatus(
                        routineId = routineId,
                        routineTitle = title.ifBlank { "Daily Routine" },
                        patientUid = patientUid,
                        scheduledMillis = scheduledMillis,
                        status = RoutineLogStatus.COMPLETED
                    )
                }
            }

            DailyLifeNotificationConstants.ACTION_ROUTINE_SNOOZE -> {
                DailyLifeNotificationHelper.cancelNotification(context, notifId)
                scheduler.scheduleRoutineSnooze(
                    routineId = routineId,
                    patientUid = patientUid,
                    title = title,
                    description = description,
                    timeToken = timeToken,
                    originalScheduledMillis = scheduledMillis,
                    snoozeMinutes = 10
                )
                runAsyncRoutineLog(context) { repo ->
                    repo.logRoutineStatus(
                        routineId = routineId,
                        routineTitle = title.ifBlank { "Daily Routine" },
                        patientUid = patientUid,
                        scheduledMillis = scheduledMillis,
                        status = RoutineLogStatus.SNOOZED
                    )
                }
            }
        }
    }

    private fun runAsyncRoutineLog(
        context: Context,
        block: suspend (DailyLifeRepository) -> Unit
    ) {
        val currentUser = runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull() ?: return
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                if (currentUser.uid.isNotBlank()) {
                    block(DailyLifeRepository(appContext))
                }
            } catch (_: Exception) {
                // Avoid crashing background receiver
            } finally {
                pendingResult.finish()
            }
        }
    }
}

/**
 * Fires when a scheduled Calendar Event reminder alarm triggers.
 */
class EventReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != DailyLifeNotificationConstants.ACTION_EVENT_REMINDER) return
        val eventId = intent.getStringExtra(DailyLifeNotificationConstants.EXTRA_EVENT_ID).orEmpty()
        val title = intent.getStringExtra(DailyLifeNotificationConstants.EXTRA_EVENT_TITLE).orEmpty()
        val category = intent.getStringExtra(DailyLifeNotificationConstants.EXTRA_EVENT_CATEGORY).orEmpty()
            .ifBlank { "Upcoming Event" }
        val startTime = intent.getStringExtra(DailyLifeNotificationConstants.EXTRA_EVENT_START_TIME).orEmpty()
        val location = intent.getStringExtra(DailyLifeNotificationConstants.EXTRA_EVENT_LOCATION).orEmpty()

        if (eventId.isBlank() || title.isBlank()) return

        DailyLifeNotificationHelper.showEventReminderNotification(
            context = context,
            eventId = eventId,
            title = title,
            categoryLabel = category,
            startTimeToken = startTime,
            location = location
        )
    }
}
