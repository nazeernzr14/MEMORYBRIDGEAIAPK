package com.example.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.data.model.CalendarEvent
import com.example.data.model.DailyRoutine

/**
 * Schedules, updates, cancels, and restores Stage 5 Android AlarmManager notifications
 * for Daily Routines (recurring + snooze) and upcoming Calendar Events.
 *
 * Prevents duplicate alarms using deterministic PendingIntent request codes and
 * automatically cancels alarms when routines/events are edited, disabled, or deleted.
 */
class DailyLifeAlarmScheduler(context: Context) {
    private val appContext = context.applicationContext
    private val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    private val store = DailyLifeAlarmStore(appContext)

    fun syncRoutines(
        patientUid: String,
        routines: List<DailyRoutine>,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        NotificationChannels.ensureChannels(appContext)
        store.savePatientUid(patientUid)
        val activeRoutines = routines.filter { it.isActive && it.resolvedId.isNotBlank() }
        store.saveActiveRoutines(activeRoutines)

        val previousIds = store.loadScheduledRoutineIds()
        val nextIds = mutableSetOf<String>()

        activeRoutines.forEach { routine ->
            val routineId = routine.resolvedId
            val triggerMillis = DailyLifeScheduleCalculator.nextTriggerMillisForRoutine(
                routine = routine,
                afterMillis = nowMillis
            )
            if (triggerMillis != null) {
                scheduleRoutineAlarm(
                    routine = routine,
                    triggerMillis = triggerMillis,
                    isSnooze = false
                )
                nextIds.add(routineId)
            }
        }

        (previousIds - nextIds).forEach { staleId ->
            cancelRoutineAlarm(staleId)
        }
        store.saveScheduledRoutineIds(nextIds)
    }

    fun syncEvents(
        patientUid: String,
        events: List<CalendarEvent>,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        NotificationChannels.ensureChannels(appContext)
        store.savePatientUid(patientUid)
        val upcomingWithReminders = events.filter { event ->
            event.resolvedId.isNotBlank() &&
                DailyLifeScheduleCalculator.nextReminderMillisForEvent(event, nowMillis) != null
        }
        store.saveUpcomingEvents(upcomingWithReminders)

        val previousIds = store.loadScheduledEventIds()
        val nextIds = mutableSetOf<String>()

        upcomingWithReminders.forEach { event ->
            val triggerMillis = DailyLifeScheduleCalculator.nextReminderMillisForEvent(event, nowMillis)
            if (triggerMillis != null) {
                scheduleEventAlarm(event, triggerMillis)
                nextIds.add(event.resolvedId)
            }
        }

        (previousIds - nextIds).forEach { staleId ->
            cancelEventAlarm(staleId)
        }
        store.saveScheduledEventIds(nextIds)
    }

    fun scheduleSingleNextRoutine(
        routine: DailyRoutine,
        afterMillis: Long = System.currentTimeMillis()
    ) {
        val triggerMillis = DailyLifeScheduleCalculator.nextTriggerMillisForRoutine(
            routine = routine,
            afterMillis = afterMillis
        ) ?: return
        scheduleRoutineAlarm(routine = routine, triggerMillis = triggerMillis, isSnooze = false)
    }

    fun scheduleRoutineSnooze(
        routineId: String,
        patientUid: String,
        title: String,
        description: String,
        timeToken: String,
        originalScheduledMillis: Long,
        snoozeMinutes: Int = 10,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        val triggerMillis = nowMillis + snoozeMinutes.coerceIn(5, 30) * 60_000L
        val requestCode = DailyLifeScheduleCalculator.deterministicRequestCode(
            kind = "routine_snooze",
            itemId = routineId,
            discriminator = (originalScheduledMillis / 60_000L).toString()
        )
        val intent = Intent(appContext, RoutineReminderReceiver::class.java).apply {
            action = DailyLifeNotificationConstants.ACTION_ROUTINE_REMINDER
            putExtra(DailyLifeNotificationConstants.EXTRA_ROUTINE_ID, routineId)
            putExtra(DailyLifeNotificationConstants.EXTRA_PATIENT_UID, patientUid)
            putExtra(DailyLifeNotificationConstants.EXTRA_ROUTINE_TITLE, title)
            putExtra(DailyLifeNotificationConstants.EXTRA_ROUTINE_DESC, description)
            putExtra(DailyLifeNotificationConstants.EXTRA_TIME_TOKEN, timeToken)
            putExtra(DailyLifeNotificationConstants.EXTRA_SCHEDULED_MILLIS, originalScheduledMillis)
            putExtra(DailyLifeNotificationConstants.EXTRA_IS_SNOOZE, true)
        }
        val pi = PendingIntent.getBroadcast(
            appContext,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        setAlarmCompat(triggerMillis, pi)
    }

    fun cancelRoutineSnooze(routineId: String, originalScheduledMillis: Long) {
        val requestCode = DailyLifeScheduleCalculator.deterministicRequestCode(
            kind = "routine_snooze",
            itemId = routineId,
            discriminator = (originalScheduledMillis / 60_000L).toString()
        )
        val intent = Intent(appContext, RoutineReminderReceiver::class.java).apply {
            action = DailyLifeNotificationConstants.ACTION_ROUTINE_REMINDER
        }
        val pi = PendingIntent.getBroadcast(
            appContext,
            requestCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) {
            alarmManager.cancel(pi)
            pi.cancel()
        }
    }

    fun rescheduleFromStore(nowMillis: Long = System.currentTimeMillis()) {
        val patientUid = store.loadPatientUid()
        if (patientUid.isBlank()) return
        val routines = store.loadActiveRoutines()
        if (routines.isNotEmpty()) {
            syncRoutines(patientUid = patientUid, routines = routines, nowMillis = nowMillis)
        }
        val events = store.loadUpcomingEvents()
        if (events.isNotEmpty()) {
            syncEvents(patientUid = patientUid, events = events, nowMillis = nowMillis)
        }
    }

    fun cancelAllScheduledAlarms() {
        store.loadScheduledRoutineIds().forEach { cancelRoutineAlarm(it) }
        store.loadScheduledEventIds().forEach { cancelEventAlarm(it) }
        store.clearAll()
    }

    private fun scheduleRoutineAlarm(
        routine: DailyRoutine,
        triggerMillis: Long,
        isSnooze: Boolean
    ) {
        val requestCode = DailyLifeScheduleCalculator.deterministicRequestCode(
            kind = "routine_alarm",
            itemId = routine.resolvedId
        )
        val intent = Intent(appContext, RoutineReminderReceiver::class.java).apply {
            action = DailyLifeNotificationConstants.ACTION_ROUTINE_REMINDER
            putExtra(DailyLifeNotificationConstants.EXTRA_ROUTINE_ID, routine.resolvedId)
            putExtra(DailyLifeNotificationConstants.EXTRA_PATIENT_UID, routine.patientUid)
            putExtra(DailyLifeNotificationConstants.EXTRA_ROUTINE_TITLE, routine.title)
            putExtra(DailyLifeNotificationConstants.EXTRA_ROUTINE_DESC, routine.description)
            putExtra(DailyLifeNotificationConstants.EXTRA_TIME_TOKEN, routine.scheduledTime)
            putExtra(DailyLifeNotificationConstants.EXTRA_SCHEDULED_MILLIS, triggerMillis)
            putExtra(DailyLifeNotificationConstants.EXTRA_IS_SNOOZE, isSnooze)
        }
        val pi = PendingIntent.getBroadcast(
            appContext,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        setAlarmCompat(triggerMillis, pi)
    }

    private fun cancelRoutineAlarm(routineId: String) {
        val requestCode = DailyLifeScheduleCalculator.deterministicRequestCode(
            kind = "routine_alarm",
            itemId = routineId
        )
        val intent = Intent(appContext, RoutineReminderReceiver::class.java).apply {
            action = DailyLifeNotificationConstants.ACTION_ROUTINE_REMINDER
        }
        val pi = PendingIntent.getBroadcast(
            appContext,
            requestCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) {
            alarmManager.cancel(pi)
            pi.cancel()
        }
    }

    private fun scheduleEventAlarm(
        event: CalendarEvent,
        triggerMillis: Long
    ) {
        val requestCode = DailyLifeScheduleCalculator.deterministicRequestCode(
            kind = "event_alarm",
            itemId = event.resolvedId
        )
        val intent = Intent(appContext, EventReminderReceiver::class.java).apply {
            action = DailyLifeNotificationConstants.ACTION_EVENT_REMINDER
            putExtra(DailyLifeNotificationConstants.EXTRA_EVENT_ID, event.resolvedId)
            putExtra(DailyLifeNotificationConstants.EXTRA_EVENT_TITLE, event.title)
            putExtra(DailyLifeNotificationConstants.EXTRA_EVENT_CATEGORY, event.parsedCategory.displayLabel)
            putExtra(DailyLifeNotificationConstants.EXTRA_EVENT_START_TIME, event.startTime)
            putExtra(DailyLifeNotificationConstants.EXTRA_EVENT_LOCATION, event.location)
        }
        val pi = PendingIntent.getBroadcast(
            appContext,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        setAlarmCompat(triggerMillis, pi)
    }

    private fun cancelEventAlarm(eventId: String) {
        val requestCode = DailyLifeScheduleCalculator.deterministicRequestCode(
            kind = "event_alarm",
            itemId = eventId
        )
        val intent = Intent(appContext, EventReminderReceiver::class.java).apply {
            action = DailyLifeNotificationConstants.ACTION_EVENT_REMINDER
        }
        val pi = PendingIntent.getBroadcast(
            appContext,
            requestCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) {
            alarmManager.cancel(pi)
            pi.cancel()
        }
    }

    private fun setAlarmCompat(triggerMillis: Long, pendingIntent: PendingIntent) {
        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
        try {
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pendingIntent)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pendingIntent)
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pendingIntent)
        }
    }
}
