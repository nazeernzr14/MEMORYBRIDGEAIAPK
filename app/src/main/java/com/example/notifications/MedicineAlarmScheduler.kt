package com.example.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import com.example.data.model.MedicineItem
import com.example.data.model.ReminderSettings
import java.util.TimeZone

/**
 * Coordinates real Android AlarmManager scheduling for patient medicine reminders,
 * snoozes, and missed-dose grace checks. Prevents duplicate alarms by tracking
 * deterministic PendingIntent requestCodes and cancelling removed/stale alarms.
 */
class MedicineAlarmScheduler(context: Context) {
    private val appContext = context.applicationContext
    private val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    private val store = MedicineAlarmStore(appContext)

    fun canScheduleExactAlarms(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
    }

    fun exactAlarmSettingsIntent(): Intent? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            null
        }
    }

    /**
     * Synchronizes all active patient medicine alarms with AlarmManager, cancels any stale
     * alarms from deleted/edited/paused medicines, and persists the snapshot locally for
     * reboot, timezone, and app-update recovery.
     */
    fun syncPatientAlarms(
        patientUid: String,
        patientName: String,
        medicines: List<MedicineItem>,
        settings: ReminderSettings,
        consentedCaregiverUids: List<String>,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): Int {
        store.saveSyncSnapshot(
            patientUid = patientUid,
            patientName = patientName,
            medicines = medicines,
            settings = settings,
            consentedCaregiverUids = consentedCaregiverUids
        )
        return rescheduleFromStore(nowMillis = nowMillis, timeZone = timeZone)
    }

    /**
     * Rebuilds all active medicine reminder alarms from the local cache. Called during
     * syncPatientAlarms and by MedicineBootReceiver after reboot, timezone change, or app update.
     */
    fun rescheduleFromStore(
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): Int {
        val activeMedicines = store.loadActiveMedicines()
        val previousCodes = store.loadScheduledRequestCodes()
        val nextCodes = mutableSetOf<Int>()

        activeMedicines.forEach { med ->
            med.reminderTimes.distinct().forEach { timeToken ->
                val triggerMillis = MedicineScheduleCalculator.computeNextTriggerMillis(
                    medicine = med,
                    timeToken = timeToken,
                    nowMillis = nowMillis,
                    timeZone = timeZone
                ) ?: return@forEach

                val requestCode = MedicineScheduleCalculator.deterministicRequestCode(
                    kind = "reminder",
                    medicineId = med.resolvedId,
                    discriminator = timeToken
                )
                val pendingIntent = buildReminderPendingIntent(
                    requestCode = requestCode,
                    medicineId = med.resolvedId,
                    patientUid = med.patientUid,
                    medicineName = med.medicineName,
                    dosage = med.dosage,
                    instructions = med.instructions,
                    timeToken = timeToken,
                    scheduledMillis = triggerMillis,
                    isSnooze = false
                )
                scheduleAt(triggerMillis, pendingIntent)
                nextCodes += requestCode
            }
        }

        // Cancel any previously scheduled alarms that are no longer active
        (previousCodes - nextCodes).forEach { staleCode ->
            cancelReminderRequestCode(staleCode)
        }
        store.saveScheduledRequestCodes(nextCodes)
        return nextCodes.size
    }

    fun scheduleSingleNextOccurrence(
        medicine: MedicineItem,
        timeToken: String,
        afterMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long? {
        val triggerMillis = MedicineScheduleCalculator.computeNextTriggerMillis(
            medicine = medicine,
            timeToken = timeToken,
            nowMillis = afterMillis,
            timeZone = timeZone
        ) ?: return null
        val requestCode = MedicineScheduleCalculator.deterministicRequestCode(
            kind = "reminder",
            medicineId = medicine.resolvedId,
            discriminator = timeToken
        )
        val pendingIntent = buildReminderPendingIntent(
            requestCode = requestCode,
            medicineId = medicine.resolvedId,
            patientUid = medicine.patientUid,
            medicineName = medicine.medicineName,
            dosage = medicine.dosage,
            instructions = medicine.instructions,
            timeToken = timeToken,
            scheduledMillis = triggerMillis,
            isSnooze = false
        )
        scheduleAt(triggerMillis, pendingIntent)
        val codes = store.loadScheduledRequestCodes().toMutableSet()
        codes += requestCode
        store.saveScheduledRequestCodes(codes)
        return triggerMillis
    }

    fun scheduleSnoozeAlarm(
        medicineId: String,
        patientUid: String,
        medicineName: String,
        dosage: String,
        instructions: String,
        timeToken: String,
        originalScheduledMillis: Long,
        snoozeMinutes: Int,
        nowMillis: Long = System.currentTimeMillis()
    ): Long {
        val safeMinutes = snoozeMinutes.coerceIn(5, 60)
        val triggerAtMillis = nowMillis + safeMinutes * 60_000L
        val requestCode = MedicineScheduleCalculator.deterministicRequestCode(
            kind = "snooze",
            medicineId = medicineId,
            discriminator = (originalScheduledMillis / 60_000L).toString()
        )
        val pendingIntent = buildReminderPendingIntent(
            requestCode = requestCode,
            medicineId = medicineId,
            patientUid = patientUid,
            medicineName = medicineName,
            dosage = dosage,
            instructions = instructions,
            timeToken = timeToken,
            scheduledMillis = originalScheduledMillis,
            isSnooze = true
        )
        scheduleAt(triggerAtMillis, pendingIntent)
        return triggerAtMillis
    }

    fun scheduleMissedCheckAlarm(
        medicineId: String,
        patientUid: String,
        medicineName: String,
        dosage: String,
        timeToken: String,
        originalScheduledMillis: Long,
        graceMinutes: Int,
        nowMillis: Long = System.currentTimeMillis()
    ): Long {
        val safeGrace = graceMinutes.coerceIn(15, 120)
        val triggerAtMillis = nowMillis + safeGrace * 60_000L
        val requestCode = MedicineScheduleCalculator.deterministicRequestCode(
            kind = "missed",
            medicineId = medicineId,
            discriminator = (originalScheduledMillis / 60_000L).toString()
        )
        val intent = Intent(appContext, MedicineActionReceiver::class.java).apply {
            action = MedicineNotificationConstants.ACTION_CHECK_MISSED
            putExtra(MedicineNotificationConstants.EXTRA_MEDICINE_ID, medicineId)
            putExtra(MedicineNotificationConstants.EXTRA_PATIENT_UID, patientUid)
            putExtra(MedicineNotificationConstants.EXTRA_MEDICINE_NAME, medicineName)
            putExtra(MedicineNotificationConstants.EXTRA_DOSAGE, dosage)
            putExtra(MedicineNotificationConstants.EXTRA_TIME_TOKEN, timeToken)
            putExtra(MedicineNotificationConstants.EXTRA_SCHEDULED_MILLIS, originalScheduledMillis)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            appContext,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        scheduleAt(triggerAtMillis, pendingIntent)
        return triggerAtMillis
    }

    fun cancelMissedAndSnoozeAlarms(medicineId: String, scheduledMillis: Long) {
        val discriminator = (scheduledMillis / 60_000L).toString()
        val snoozeCode = MedicineScheduleCalculator.deterministicRequestCode("snooze", medicineId, discriminator)
        cancelReminderRequestCode(snoozeCode)

        val missedCode = MedicineScheduleCalculator.deterministicRequestCode("missed", medicineId, discriminator)
        val missedIntent = Intent(appContext, MedicineActionReceiver::class.java).apply {
            action = MedicineNotificationConstants.ACTION_CHECK_MISSED
        }
        val missedPi = PendingIntent.getBroadcast(
            appContext,
            missedCode,
            missedIntent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (missedPi != null) {
            alarmManager.cancel(missedPi)
            missedPi.cancel()
        }
    }

    fun cancelAllPatientAlarms() {
        store.loadScheduledRequestCodes().forEach { code ->
            cancelReminderRequestCode(code)
        }
        store.clearAll()
    }

    private fun cancelReminderRequestCode(requestCode: Int) {
        val intent = Intent(appContext, MedicineReminderReceiver::class.java).apply {
            action = MedicineNotificationConstants.ACTION_MEDICINE_REMINDER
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

    private fun buildReminderPendingIntent(
        requestCode: Int,
        medicineId: String,
        patientUid: String,
        medicineName: String,
        dosage: String,
        instructions: String,
        timeToken: String,
        scheduledMillis: Long,
        isSnooze: Boolean
    ): PendingIntent {
        val intent = Intent(appContext, MedicineReminderReceiver::class.java).apply {
            action = MedicineNotificationConstants.ACTION_MEDICINE_REMINDER
            putExtra(MedicineNotificationConstants.EXTRA_MEDICINE_ID, medicineId)
            putExtra(MedicineNotificationConstants.EXTRA_PATIENT_UID, patientUid)
            putExtra(MedicineNotificationConstants.EXTRA_MEDICINE_NAME, medicineName)
            putExtra(MedicineNotificationConstants.EXTRA_DOSAGE, dosage)
            putExtra(MedicineNotificationConstants.EXTRA_INSTRUCTIONS, instructions)
            putExtra(MedicineNotificationConstants.EXTRA_TIME_TOKEN, timeToken)
            putExtra(MedicineNotificationConstants.EXTRA_SCHEDULED_MILLIS, scheduledMillis)
            putExtra(MedicineNotificationConstants.EXTRA_IS_SNOOZE, isSnooze)
        }
        return PendingIntent.getBroadcast(
            appContext,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun scheduleAt(triggerAtMillis: Long, pendingIntent: PendingIntent) {
        try {
            if (canScheduleExactAlarms()) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            }
        } catch (_: SecurityException) {
            // Fallback gracefully if exact alarm permission was revoked at runtime
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pendingIntent
            )
        }
    }
}
