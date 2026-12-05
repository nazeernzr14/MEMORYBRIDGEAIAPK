package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.model.CareNotificationType
import com.example.data.model.MedicineLogStatus
import com.example.data.repository.MedicineRepository
import com.example.utils.ValidationUtils
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Fires when a scheduled medicine reminder or snooze alarm triggers.
 * Displays the reminder notification, schedules a missed-dose grace check (never auto-marks Taken),
 * and chains the next recurring occurrence for non-snooze alarms.
 */
class MedicineReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != MedicineNotificationConstants.ACTION_MEDICINE_REMINDER) return

        val medicineId = intent.getStringExtra(MedicineNotificationConstants.EXTRA_MEDICINE_ID).orEmpty()
        val patientUid = intent.getStringExtra(MedicineNotificationConstants.EXTRA_PATIENT_UID).orEmpty()
        val medicineName = intent.getStringExtra(MedicineNotificationConstants.EXTRA_MEDICINE_NAME).orEmpty()
        val dosage = intent.getStringExtra(MedicineNotificationConstants.EXTRA_DOSAGE).orEmpty()
        val instructions = intent.getStringExtra(MedicineNotificationConstants.EXTRA_INSTRUCTIONS).orEmpty()
        val timeToken = intent.getStringExtra(MedicineNotificationConstants.EXTRA_TIME_TOKEN).orEmpty()
        val scheduledMillis = intent.getLongExtra(
            MedicineNotificationConstants.EXTRA_SCHEDULED_MILLIS,
            System.currentTimeMillis()
        )
        val isSnooze = intent.getBooleanExtra(MedicineNotificationConstants.EXTRA_IS_SNOOZE, false)

        if (medicineId.isBlank() || medicineName.isBlank()) return

        MedicineNotificationHelper.showMedicineReminderNotification(
            context = context,
            medicineId = medicineId,
            patientUid = patientUid,
            medicineName = medicineName,
            dosage = dosage,
            instructions = instructions,
            timeToken = timeToken,
            scheduledMillis = scheduledMillis,
            isSnooze = isSnooze
        )

        val store = MedicineAlarmStore(context)
        val scheduler = MedicineAlarmScheduler(context)
        val localCtx = store.loadPatientContext()

        // Schedule a missed-dose check after the configured grace window
        scheduler.scheduleMissedCheckAlarm(
            medicineId = medicineId,
            patientUid = patientUid,
            medicineName = medicineName,
            dosage = dosage,
            timeToken = timeToken,
            originalScheduledMillis = scheduledMillis,
            graceMinutes = localCtx.settings.missedGraceMinutes
        )

        // Immediately schedule the next recurring trigger for this medicine + timeToken
        if (!isSnooze && timeToken.isNotBlank()) {
            val activeMed = store.loadActiveMedicines().firstOrNull { it.resolvedId == medicineId }
            if (activeMed != null) {
                scheduler.scheduleSingleNextOccurrence(
                    medicine = activeMed,
                    timeToken = timeToken,
                    afterMillis = System.currentTimeMillis() + 1_000L
                )
            }
        }
    }
}

/**
 * Handles notification action taps (Taken, Remind Me Later, Not Taken) and the Missed-dose
 * grace-period check. Never marks any medicine as Taken automatically.
 */
class MedicineActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val medicineId = intent.getStringExtra(MedicineNotificationConstants.EXTRA_MEDICINE_ID).orEmpty()
        val patientUid = intent.getStringExtra(MedicineNotificationConstants.EXTRA_PATIENT_UID).orEmpty()
        val medicineName = intent.getStringExtra(MedicineNotificationConstants.EXTRA_MEDICINE_NAME).orEmpty()
        val dosage = intent.getStringExtra(MedicineNotificationConstants.EXTRA_DOSAGE).orEmpty()
        val instructions = intent.getStringExtra(MedicineNotificationConstants.EXTRA_INSTRUCTIONS).orEmpty()
        val timeToken = intent.getStringExtra(MedicineNotificationConstants.EXTRA_TIME_TOKEN).orEmpty()
        val scheduledMillis = intent.getLongExtra(
            MedicineNotificationConstants.EXTRA_SCHEDULED_MILLIS,
            System.currentTimeMillis()
        )
        val notifId = intent.getIntExtra(
            MedicineNotificationConstants.EXTRA_NOTIFICATION_ID,
            MedicineNotificationHelper.notificationIdForDose(medicineId, scheduledMillis)
        )

        if (medicineId.isBlank() || patientUid.isBlank()) return

        val scheduler = MedicineAlarmScheduler(context)
        val store = MedicineAlarmStore(context)
        val localCtx = store.loadPatientContext()

        when (action) {
            MedicineNotificationConstants.ACTION_MARK_TAKEN -> {
                MedicineNotificationHelper.cancelNotification(context, notifId)
                scheduler.cancelMissedAndSnoozeAlarms(medicineId, scheduledMillis)
                runAsyncLog(context) { repo ->
                    repo.logMedicineResponse(
                        medicineId = medicineId,
                        medicineName = medicineName,
                        dosage = dosage,
                        patientUid = patientUid,
                        scheduledMillis = scheduledMillis,
                        status = MedicineLogStatus.TAKEN,
                        notes = "Confirmed from notification"
                    )
                }
            }

            MedicineNotificationConstants.ACTION_SNOOZE -> {
                MedicineNotificationHelper.cancelNotification(context, notifId)
                val snoozeMins = localCtx.settings.snoozeMinutes
                scheduler.scheduleSnoozeAlarm(
                    medicineId = medicineId,
                    patientUid = patientUid,
                    medicineName = medicineName,
                    dosage = dosage,
                    instructions = instructions,
                    timeToken = timeToken,
                    originalScheduledMillis = scheduledMillis,
                    snoozeMinutes = snoozeMins
                )
                // Extend missed-dose grace window beyond snooze time
                scheduler.scheduleMissedCheckAlarm(
                    medicineId = medicineId,
                    patientUid = patientUid,
                    medicineName = medicineName,
                    dosage = dosage,
                    timeToken = timeToken,
                    originalScheduledMillis = scheduledMillis,
                    graceMinutes = snoozeMins + localCtx.settings.missedGraceMinutes
                )
                runAsyncLog(context) { repo ->
                    repo.logMedicineResponse(
                        medicineId = medicineId,
                        medicineName = medicineName,
                        dosage = dosage,
                        patientUid = patientUid,
                        scheduledMillis = scheduledMillis,
                        status = MedicineLogStatus.SNOOZED,
                        notes = "Snoozed for $snoozeMins minutes from notification"
                    )
                }
            }

            MedicineNotificationConstants.ACTION_MARK_NOT_TAKEN -> {
                MedicineNotificationHelper.cancelNotification(context, notifId)
                scheduler.cancelMissedAndSnoozeAlarms(medicineId, scheduledMillis)
                runAsyncLog(context) { repo ->
                    repo.logMedicineResponse(
                        medicineId = medicineId,
                        medicineName = medicineName,
                        dosage = dosage,
                        patientUid = patientUid,
                        scheduledMillis = scheduledMillis,
                        status = MedicineLogStatus.NOT_TAKEN,
                        notes = "Marked Not Taken from notification"
                    )
                    if (localCtx.settings.notifyCaregiverOnNotTaken) {
                        val timeLabel = ValidationUtils.formatTime12Hour(timeToken)
                        val who = localCtx.patientName.ifBlank { "Your patient" }
                        localCtx.consentedCaregiverUids.forEach { caregiverUid ->
                            repo.createCareNotificationIfAbsent(
                                targetUserUid = caregiverUid,
                                patientUid = patientUid,
                                type = CareNotificationType.NOT_TAKEN_MEDICINE,
                                title = "Medicine Marked Not Taken",
                                message = "$who marked $medicineName ($dosage) scheduled for $timeLabel as Not Taken.",
                                relatedMedicineId = medicineId,
                                dedupKeyMillis = scheduledMillis
                            )
                        }
                    }
                }
            }

            MedicineNotificationConstants.ACTION_CHECK_MISSED -> {
                runAsyncLog(context) { repo ->
                    val written = repo.logMedicineResponse(
                        medicineId = medicineId,
                        medicineName = medicineName,
                        dosage = dosage,
                        patientUid = patientUid,
                        scheduledMillis = scheduledMillis,
                        status = MedicineLogStatus.MISSED,
                        notes = "No response received within ${localCtx.settings.missedGraceMinutes} minutes",
                        skipIfFinalized = true
                    ).getOrDefault(false)

                    if (written && localCtx.settings.notifyCaregiverOnMissed) {
                        val timeLabel = ValidationUtils.formatTime12Hour(timeToken)
                        val who = localCtx.patientName.ifBlank { "Your patient" }
                        localCtx.consentedCaregiverUids.forEach { caregiverUid ->
                            repo.createCareNotificationIfAbsent(
                                targetUserUid = caregiverUid,
                                patientUid = patientUid,
                                type = CareNotificationType.MISSED_MEDICINE,
                                title = "Missed Medicine Reminder",
                                message = "$who missed $medicineName ($dosage) scheduled for $timeLabel.",
                                relatedMedicineId = medicineId,
                                dedupKeyMillis = scheduledMillis
                            )
                        }
                    }
                }
            }
        }
    }

    private fun runAsyncLog(
        context: Context,
        block: suspend (MedicineRepository) -> Unit
    ) {
        val currentUser = runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull() ?: return
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                if (currentUser.uid.isNotBlank()) {
                    val repo = MedicineRepository(appContext)
                    block(repo)
                }
            } catch (_: Exception) {
                // Avoid crashing background receiver; Firestore offline persistence queues writes when possible
            } finally {
                pendingResult.finish()
            }
        }
    }
}

/**
 * Reschedules active medicine reminder alarms automatically after device reboot,
 * system time/timezone changes, or app updates.
 */
class MedicineBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_TIME_CHANGED ||
            action == Intent.ACTION_TIMEZONE_CHANGED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            NotificationChannels.ensureChannels(context)
            MedicineAlarmScheduler(context).rescheduleFromStore()
            DailyLifeAlarmScheduler(context).rescheduleFromStore()
        }
    }
}
