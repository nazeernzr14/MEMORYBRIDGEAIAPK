package com.example

import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.DayPeriod
import com.example.data.model.MedicineFrequency
import com.example.data.model.MedicineItem
import com.example.data.model.MedicineLog
import com.example.data.model.MedicineLogStatus
import com.example.data.model.ReminderSettings
import com.example.data.model.UserRole
import com.example.navigation.MemoryBridgeRoutes
import com.example.navigation.SessionRouteGuard
import com.example.notifications.MedicineAlarmScheduler
import com.example.notifications.MedicineAlarmStore
import com.example.notifications.MedicineBootReceiver
import com.example.notifications.MedicineNotificationHelper
import com.example.notifications.MedicineScheduleCalculator
import com.example.notifications.NotificationChannels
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
class Stage4MedicineTest {

    @Test
    fun medicineScheduleCalculator_groupsPeriodsAndRespectsWeekdaysAndEndDate() {
        assertEquals(DayPeriod.MORNING, MedicineScheduleCalculator.periodForTimeToken("08:00"))
        assertEquals(DayPeriod.AFTERNOON, MedicineScheduleCalculator.periodForTimeToken("13:30"))
        assertEquals(DayPeriod.EVENING, MedicineScheduleCalculator.periodForTimeToken("19:45"))
        assertEquals(DayPeriod.NIGHT, MedicineScheduleCalculator.periodForTimeToken("22:15"))
        assertEquals(DayPeriod.NIGHT, MedicineScheduleCalculator.periodForTimeToken("03:00"))

        val utc = TimeZone.getTimeZone("UTC")
        // Monday 2026-06-01 07:00 UTC
        val mondayMorning = Calendar.getInstance(utc).apply {
            set(2026, Calendar.JUNE, 1, 7, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val wednesdayOnlyMed = MedicineItem(
            medicineId = "med_wed",
            patientUid = "p1",
            medicineName = "Vitamin D",
            dosage = "1000 IU",
            frequency = MedicineFrequency.SPECIFIC_DAYS.value,
            reminderTimes = listOf("09:00"),
            selectedDays = listOf(3), // Wednesday
            startDate = Timestamp(Date(mondayMorning)),
            isActive = true
        )

        val nextTrigger = MedicineScheduleCalculator.computeNextTriggerMillis(
            medicine = wednesdayOnlyMed,
            timeToken = "09:00",
            nowMillis = mondayMorning,
            timeZone = utc
        )
        assertNotNull(nextTrigger)
        val triggerCal = Calendar.getInstance(utc).apply { timeInMillis = nextTrigger!! }
        assertEquals(Calendar.WEDNESDAY, triggerCal.get(Calendar.DAY_OF_WEEK))
        assertEquals(9, triggerCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(0, triggerCal.get(Calendar.MINUTE))

        // Expired medicine returns null trigger
        val expiredMed = wednesdayOnlyMed.copy(
            endDate = Timestamp(Date(mondayMorning - 86_400_000L))
        )
        assertNull(
            MedicineScheduleCalculator.computeNextTriggerMillis(
                medicine = expiredMed,
                timeToken = "09:00",
                nowMillis = mondayMorning,
                timeZone = utc
            )
        )

        // Schedule builder matches deterministic logId
        val dailyMed = MedicineItem(
            medicineId = "med_daily",
            patientUid = "p1",
            medicineName = "Donepezil",
            dosage = "5 mg",
            frequency = MedicineFrequency.TWICE_DAILY.value,
            reminderTimes = listOf("08:00", "20:00"),
            startDate = Timestamp(Date(mondayMorning - 86_400_000L)),
            isActive = true
        )
        val eightAmMillis = Calendar.getInstance(utc).apply {
            set(2026, Calendar.JUNE, 1, 8, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val logId = MedicineScheduleCalculator.deterministicLogId("med_daily", eightAmMillis)
        val takenLog = MedicineLog(
            id = logId,
            logId = logId,
            medicineId = "med_daily",
            patientUid = "p1",
            status = MedicineLogStatus.TAKEN.value
        )
        val doses = MedicineScheduleCalculator.buildScheduleForDate(
            medicines = listOf(dailyMed),
            logs = listOf(takenLog),
            dayReferenceMillis = mondayMorning,
            timeZone = utc
        )
        assertEquals(2, doses.size)
        assertEquals(MedicineLogStatus.TAKEN, doses[0].matchingLog?.parsedStatus)
        assertNull(doses[1].matchingLog)
    }

    @Test
    fun medicineAlarmScheduler_schedulesWithoutDuplicatesCancelsStaleAndReschedulesOnBoot() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val shadowAlarm = shadowOf(alarmManager)

        val scheduler = MedicineAlarmScheduler(context)
        val store = MedicineAlarmStore(context)
        store.clearAll()

        val now = System.currentTimeMillis()
        val med1 = MedicineItem(
            medicineId = "med_1",
            patientUid = "patient_1",
            medicineName = "Donepezil",
            dosage = "5 mg",
            instructions = "After dinner",
            frequency = MedicineFrequency.TWICE_DAILY.value,
            reminderTimes = listOf("08:00", "20:00"),
            startDate = Timestamp(Date(now - 86_400_000L)),
            isActive = true
        )

        // First sync schedules 2 alarms
        val count1 = scheduler.syncPatientAlarms(
            patientUid = "patient_1",
            patientName = "Elena",
            medicines = listOf(med1),
            settings = ReminderSettings(patientUid = "patient_1", snoozeMinutes = 10, missedGraceMinutes = 30),
            consentedCaregiverUids = listOf("caregiver_1"),
            nowMillis = now
        )
        assertEquals(2, count1)
        assertEquals(2, shadowAlarm.scheduledAlarms.size)

        // Second sync with identical schedule must NOT duplicate alarms
        val count2 = scheduler.syncPatientAlarms(
            patientUid = "patient_1",
            patientName = "Elena",
            medicines = listOf(med1),
            settings = ReminderSettings(patientUid = "patient_1", snoozeMinutes = 10, missedGraceMinutes = 30),
            consentedCaregiverUids = listOf("caregiver_1"),
            nowMillis = now
        )
        assertEquals(2, count2)
        assertEquals(2, shadowAlarm.scheduledAlarms.size)

        // Editing medicine to 1 time cancels the removed alarm slot
        val med1Edited = med1.copy(reminderTimes = listOf("20:00"))
        val count3 = scheduler.syncPatientAlarms(
            patientUid = "patient_1",
            patientName = "Elena",
            medicines = listOf(med1Edited),
            settings = ReminderSettings(patientUid = "patient_1"),
            consentedCaregiverUids = listOf("caregiver_1"),
            nowMillis = now
        )
        assertEquals(1, count3)
        assertEquals(1, shadowAlarm.scheduledAlarms.size)

        // Simulate device reboot (clears system alarms) -> BootReceiver restores alarm from store
        shadowAlarm.scheduledAlarms.toList().forEach { it.operation?.let(alarmManager::cancel) }
        assertEquals(0, shadowAlarm.scheduledAlarms.size)
        MedicineBootReceiver().onReceive(context, Intent(Intent.ACTION_BOOT_COMPLETED))
        assertEquals(1, shadowAlarm.scheduledAlarms.size)

        // Snooze alarm schedules an additional one-shot alarm
        scheduler.scheduleSnoozeAlarm(
            medicineId = "med_1",
            patientUid = "patient_1",
            medicineName = "Donepezil",
            dosage = "5 mg",
            instructions = "After dinner",
            timeToken = "20:00",
            originalScheduledMillis = now,
            snoozeMinutes = 10,
            nowMillis = now
        )
        assertEquals(2, shadowAlarm.scheduledAlarms.size)
    }

    @Test
    fun medicineNotificationHelper_postsThreeActionsWhenPermittedAndHandlesDeniedGracefully() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val notifManager = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val shadowNotif = shadowOf(notifManager)

        // Without POST_NOTIFICATIONS granted on API 33+, helper returns false without crashing
        val deniedResult = MedicineNotificationHelper.showMedicineReminderNotification(
            context = app,
            medicineId = "med_1",
            patientUid = "patient_1",
            medicineName = "Donepezil",
            dosage = "5 mg",
            instructions = "After dinner",
            timeToken = "20:00",
            scheduledMillis = 1_750_000_000_000L,
            isSnooze = false
        )
        assertFalse(deniedResult)

        // Grant POST_NOTIFICATIONS -> posts notification with Taken, Remind Me Later, Not Taken actions
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val grantedResult = MedicineNotificationHelper.showMedicineReminderNotification(
            context = app,
            medicineId = "med_1",
            patientUid = "patient_1",
            medicineName = "Donepezil",
            dosage = "5 mg",
            instructions = "After dinner",
            timeToken = "20:00",
            scheduledMillis = 1_750_000_000_000L,
            isSnooze = false
        )
        assertTrue(grantedResult)
        assertNotNull(notifManager.getNotificationChannel(NotificationChannels.CHANNEL_REMINDERS))
        assertNotNull(notifManager.getNotificationChannel(NotificationChannels.CHANNEL_ALERTS))
        assertEquals(1, shadowNotif.allNotifications.size)

        val actionTitles = shadowNotif.allNotifications[0].actions.map { it.title.toString() }
        assertEquals(listOf("Taken", "Remind Me Later", "Not Taken"), actionTitles)
    }

    @Test
    fun stage4ValidationAndRouteGuard_enforcesMedicineInputsAndRoleIsolation() {
        assertEquals(ValidationResult.Valid, ValidationUtils.validateMedicineName("Donepezil"))
        assertTrue(ValidationUtils.validateMedicineName(" ") is ValidationResult.Invalid)
        assertEquals(ValidationResult.Valid, ValidationUtils.validateDosage("5 mg"))
        assertTrue(ValidationUtils.validateDosage("") is ValidationResult.Invalid)
        assertEquals(ValidationResult.Valid, ValidationUtils.validateReminderTimes(listOf("08:00", "20:30")))
        assertTrue(ValidationUtils.validateReminderTimes(emptyList()) is ValidationResult.Invalid)
        assertTrue(ValidationUtils.validateReminderTimes(listOf("25:99")) is ValidationResult.Invalid)
        assertEquals("8:00 AM", ValidationUtils.formatTime12Hour("08:00"))
        assertEquals("8:30 PM", ValidationUtils.formatTime12Hour("20:30"))
        assertEquals("12:00 AM", ValidationUtils.formatTime12Hour("00:00"))

        assertTrue(SessionRouteGuard.canAccessRoute(UserRole.PATIENT, MemoryBridgeRoutes.PATIENT_MEDICINES))
        assertFalse(SessionRouteGuard.canAccessRoute(UserRole.PATIENT, MemoryBridgeRoutes.CAREGIVER_MEDICINES))
        assertTrue(SessionRouteGuard.canAccessRoute(UserRole.CAREGIVER, MemoryBridgeRoutes.CAREGIVER_MEDICINES))
        assertFalse(SessionRouteGuard.canAccessRoute(UserRole.CAREGIVER, MemoryBridgeRoutes.PATIENT_MEDICINES))
    }
}
