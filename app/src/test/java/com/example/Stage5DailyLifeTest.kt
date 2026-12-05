package com.example

import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.CalendarEvent
import com.example.data.model.DailyRoutine
import com.example.data.model.EntryPrivacy
import com.example.data.model.EventCategory
import com.example.data.model.MoodLevel
import com.example.data.model.MoodRecord
import com.example.data.model.PresetRoutine
import com.example.data.model.RoutineLog
import com.example.data.model.RoutineLogStatus
import com.example.data.model.UserRole
import com.example.navigation.MemoryBridgeRoutes
import com.example.navigation.SessionRouteGuard
import com.example.notifications.DailyLifeAlarmScheduler
import com.example.notifications.DailyLifeAlarmStore
import com.example.notifications.DailyLifeNotificationHelper
import com.example.notifications.DailyLifeScheduleCalculator
import com.example.notifications.MedicineBootReceiver
import com.example.utils.ValidationResult
import com.example.utils.ValidationUtils
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.Calendar
import java.util.Date
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Stage5DailyLifeTest {

    @Test
    fun dailyLifeScheduleCalculator_computesRoutineTriggersTimelineAndEventReminders() {
        val utc = TimeZone.getTimeZone("UTC")
        // Monday 2026-06-01 07:00 UTC
        val mondayMorning = Calendar.getInstance(utc).apply {
            set(2026, Calendar.JUNE, 1, 7, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val wednesdayWalk = DailyRoutine(
            routineId = "r_walk",
            patientUid = "p1",
            title = "Evening walk",
            scheduledTime = "17:30",
            recurringDays = listOf(3), // Wednesday
            isActive = true
        )
        val nextTrigger = DailyLifeScheduleCalculator.nextTriggerMillisForRoutine(
            routine = wednesdayWalk,
            afterMillis = mondayMorning,
            timeZone = utc
        )
        assertNotNull(nextTrigger)
        val cal = Calendar.getInstance(utc).apply { timeInMillis = nextTrigger!! }
        assertEquals(Calendar.WEDNESDAY, cal.get(Calendar.DAY_OF_WEEK))
        assertEquals(17, cal.get(Calendar.HOUR_OF_DAY))
        assertEquals(30, cal.get(Calendar.MINUTE))

        // Inactive routine yields null
        assertNull(
            DailyLifeScheduleCalculator.nextTriggerMillisForRoutine(
                routine = wednesdayWalk.copy(isActive = false),
                afterMillis = mondayMorning,
                timeZone = utc
            )
        )

        // Daily timeline matches deterministic RoutineLog
        val dailyBreakfast = DailyRoutine(
            routineId = "r_breakfast",
            patientUid = "p1",
            title = "Breakfast",
            scheduledTime = "08:30",
            recurringDays = listOf(1, 2, 3, 4, 5, 6, 7),
            isActive = true
        )
        val breakfastMillis = Calendar.getInstance(utc).apply {
            set(2026, Calendar.JUNE, 1, 8, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val logId = "r_breakfast_${breakfastMillis / 60_000L}"
        val completedLog = RoutineLog(
            logId = logId,
            routineId = "r_breakfast",
            routineTitle = "Breakfast",
            patientUid = "p1",
            scheduledTime = Timestamp(Date(breakfastMillis)),
            status = RoutineLogStatus.COMPLETED.value
        )

        val timeline = DailyLifeScheduleCalculator.buildDailyRoutineSchedule(
            routines = listOf(dailyBreakfast, wednesdayWalk),
            logs = listOf(completedLog),
            dayEpochMillis = mondayMorning,
            timeZone = utc
        )
        assertEquals(1, timeline.size)
        assertEquals(RoutineLogStatus.COMPLETED, timeline.first().matchingLog?.parsedStatus)

        // Event reminder offset math
        val eventReminderMillis = DailyLifeScheduleCalculator.computeEventReminderMillis(
            eventDateMillis = mondayMorning,
            startTimeToken = "14:00",
            reminderMinutesBefore = 30,
            timeZone = utc
        )
        assertNotNull(eventReminderMillis)
        val remCal = Calendar.getInstance(utc).apply { timeInMillis = eventReminderMillis!! }
        assertEquals(13, remCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(30, remCal.get(Calendar.MINUTE))

        // Disabled reminder (-1) yields null
        assertNull(
            DailyLifeScheduleCalculator.computeEventReminderMillis(
                eventDateMillis = mondayMorning,
                startTimeToken = "14:00",
                reminderMinutesBefore = -1,
                timeZone = utc
            )
        )
    }

    @Test
    fun weeklyMoodSummary_aggregatesSevenDaysDescriptively() {
        val utc = TimeZone.getTimeZone("UTC")
        val refMillis = Calendar.getInstance(utc).apply {
            set(2026, Calendar.JUNE, 7, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val records = listOf(
            MoodRecord(
                moodId = "m1",
                patientUid = "p1",
                mood = MoodLevel.HAPPY.value,
                moodDate = Timestamp(Date(refMillis)),
                privacy = EntryPrivacy.SHARED_WITH_CAREGIVER.value
            ),
            MoodRecord(
                moodId = "m2",
                patientUid = "p1",
                mood = MoodLevel.HAPPY.value,
                moodDate = Timestamp(Date(refMillis - 24L * 60 * 60 * 1000L)),
                privacy = EntryPrivacy.PRIVATE.value
            ),
            MoodRecord(
                moodId = "m3",
                patientUid = "p1",
                mood = MoodLevel.TIRED.value,
                moodDate = Timestamp(Date(refMillis - 2L * 24 * 60 * 60 * 1000L)),
                privacy = EntryPrivacy.PRIVATE.value
            )
        )

        val summary = DailyLifeScheduleCalculator.buildWeeklyMoodSummary(
            records = records,
            referenceMillis = refMillis,
            timeZone = utc
        )
        assertEquals(7, summary.dailyPoints.size)
        assertEquals(3, summary.totalEntries)
        assertEquals(MoodLevel.HAPPY, summary.mostFrequentMood)
        assertEquals(2, summary.countsByMood[MoodLevel.HAPPY])
        assertEquals(1, summary.countsByMood[MoodLevel.TIRED])
    }

    @Test
    fun dailyLifeAlarmScheduler_schedulesWithoutDuplicatesCancelsStaleAndRestoresOnBoot() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val alarmManager = app.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val shadowAlarm = shadowOf(alarmManager)

        val scheduler = DailyLifeAlarmScheduler(app)
        scheduler.cancelAllScheduledAlarms()

        val now = System.currentTimeMillis()
        val futureEventMillis = now + 24L * 60 * 60 * 1000L

        val routineA = DailyRoutine(
            routineId = "r1",
            patientUid = "p1",
            title = "Wake up",
            scheduledTime = "07:00",
            recurringDays = listOf(1, 2, 3, 4, 5, 6, 7),
            isActive = true
        )
        val routineB = DailyRoutine(
            routineId = "r2",
            patientUid = "p1",
            title = "Sleep",
            scheduledTime = "21:30",
            recurringDays = listOf(1, 2, 3, 4, 5, 6, 7),
            isActive = true
        )
        val upcomingEvent = CalendarEvent(
            eventId = "evt1",
            patientUid = "p1",
            title = "Doctor Checkup",
            category = EventCategory.DOCTOR_APPOINTMENT.value,
            eventDate = Timestamp(Date(futureEventMillis)),
            startTime = "14:00",
            reminderTime = Timestamp(Date(futureEventMillis - 30 * 60_000L)),
            reminderMinutesBefore = 30
        )

        // Schedule twice -> zero duplicate alarms
        scheduler.syncRoutines("p1", listOf(routineA, routineB), now)
        scheduler.syncEvents("p1", listOf(upcomingEvent), now)
        val countAfterFirst = shadowAlarm.scheduledAlarms.size
        assertEquals(3, countAfterFirst)

        scheduler.syncRoutines("p1", listOf(routineA, routineB), now)
        scheduler.syncEvents("p1", listOf(upcomingEvent), now)
        assertEquals(3, shadowAlarm.scheduledAlarms.size)

        // Removing routineB cancels its stale alarm
        scheduler.syncRoutines("p1", listOf(routineA), now)
        assertEquals(2, shadowAlarm.scheduledAlarms.size)

        // Snooze adds 1 snooze alarm and cancelRoutineSnooze removes it
        scheduler.scheduleRoutineSnooze(
            routineId = "r1",
            patientUid = "p1",
            title = "Wake up",
            description = "",
            timeToken = "07:00",
            originalScheduledMillis = now,
            snoozeMinutes = 10,
            nowMillis = now
        )
        assertEquals(3, shadowAlarm.scheduledAlarms.size)
        scheduler.cancelRoutineSnooze("r1", now)
        assertEquals(2, shadowAlarm.scheduledAlarms.size)

        // Simulate device reboot clearing all OS alarms -> MedicineBootReceiver restores Stage 5 alarms
        shadowAlarm.scheduledAlarms.toList().forEach { it.operation?.let(alarmManager::cancel) }
        assertEquals(0, shadowAlarm.scheduledAlarms.size)

        MedicineBootReceiver().onReceive(app, Intent(Intent.ACTION_BOOT_COMPLETED))
        assertEquals(2, shadowAlarm.scheduledAlarms.size)
        assertEquals(1, DailyLifeAlarmStore(app).loadActiveRoutines().size)
        assertEquals(1, DailyLifeAlarmStore(app).loadUpcomingEvents().size)
    }

    @Test
    fun dailyLifeNotificationHelper_postsRoutineAndEventNotificationsAndRespectsPermission() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val nm = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val shadowNm = shadowOf(nm)

        // Denied permission returns false gracefully
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val deniedResult = DailyLifeNotificationHelper.showRoutineReminderNotification(
            context = app,
            routineId = "r1",
            patientUid = "p1",
            title = "Breakfast",
            description = "Drink a glass of water",
            timeToken = "08:30",
            scheduledMillis = System.currentTimeMillis(),
            isSnooze = false
        )
        assertFalse(deniedResult)

        // Granted permission posts routine notification (with Mark Completed & Snooze) and event notification
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val routinePosted = DailyLifeNotificationHelper.showRoutineReminderNotification(
            context = app,
            routineId = "r1",
            patientUid = "p1",
            title = "Breakfast",
            description = "Drink a glass of water",
            timeToken = "08:30",
            scheduledMillis = System.currentTimeMillis(),
            isSnooze = false
        )
        assertTrue(routinePosted)

        val eventPosted = DailyLifeNotificationHelper.showEventReminderNotification(
            context = app,
            eventId = "evt1",
            title = "Dr. Patel Checkup",
            categoryLabel = "Doctor appointments",
            startTimeToken = "14:00",
            location = "Mercy Health Clinic"
        )
        assertTrue(eventPosted)
        assertEquals(2, shadowNm.allNotifications.size)
    }

    @Test
    fun stage5ValidatorsPresetsAndRoutes_workCorrectly() {
        assertEquals(12, PresetRoutine.entries.size)
        assertEquals(6, MoodLevel.entries.size)
        assertEquals(6, EventCategory.entries.size)

        assertTrue(ValidationUtils.validateDiaryTitle("Sunny afternoon") is ValidationResult.Valid)
        assertTrue(ValidationUtils.validateDiaryTitle("") is ValidationResult.Invalid)
        assertTrue(ValidationUtils.validateDiaryContent("Shared tea on the porch.") is ValidationResult.Valid)
        assertTrue(ValidationUtils.validateDiaryContent("   ") is ValidationResult.Invalid)
        assertTrue(ValidationUtils.validateRoutineTitle("Evening walk") is ValidationResult.Valid)
        assertTrue(ValidationUtils.validateRoutineTitle("") is ValidationResult.Invalid)
        assertTrue(ValidationUtils.validateEventTitle("Family Birthday") is ValidationResult.Valid)
        assertTrue(ValidationUtils.validateEventTimes("09:00", "10:30") is ValidationResult.Valid)
        assertTrue(ValidationUtils.validateEventTimes("25:99", "") is ValidationResult.Invalid)

        assertTrue(SessionRouteGuard.canAccessRoute(UserRole.PATIENT, MemoryBridgeRoutes.PATIENT_DAILY_LIFE))
        assertFalse(SessionRouteGuard.canAccessRoute(UserRole.PATIENT, MemoryBridgeRoutes.CAREGIVER_DAILY_LIFE))
        assertTrue(SessionRouteGuard.canAccessRoute(UserRole.CAREGIVER, MemoryBridgeRoutes.CAREGIVER_DAILY_LIFE))
        assertFalse(SessionRouteGuard.canAccessRoute(UserRole.CAREGIVER, MemoryBridgeRoutes.PATIENT_DAILY_LIFE))
    }
}
