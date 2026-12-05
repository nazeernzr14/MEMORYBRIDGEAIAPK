package com.example.notifications

import android.content.Context
import com.example.data.model.MedicineFrequency
import com.example.data.model.MedicineItem
import com.example.data.model.ReminderSettings
import com.google.firebase.Timestamp
import org.json.JSONArray
import org.json.JSONObject
import java.util.Date

/**
 * Lightweight local alarm cache stored in SharedPreferences so BroadcastReceivers can
 * reschedule medicine alarms cleanly after device restart (BOOT_COMPLETED), timezone changes,
 * or app updates, and so notification action buttons know the patient's snooze/grace settings
 * and consented caregiver UIDs even when the app process starts in the background.
 */
class MedicineAlarmStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    data class LocalPatientAlarmContext(
        val patientUid: String = "",
        val patientName: String = "",
        val consentedCaregiverUids: List<String> = emptyList(),
        val settings: ReminderSettings = ReminderSettings()
    )

    fun saveSyncSnapshot(
        patientUid: String,
        patientName: String,
        medicines: List<MedicineItem>,
        settings: ReminderSettings,
        consentedCaregiverUids: List<String>
    ) {
        val medsArray = JSONArray()
        medicines.filter { it.isActive }.forEach { med ->
            val obj = JSONObject().apply {
                put("medicineId", med.resolvedId)
                put("patientUid", med.patientUid)
                put("medicineName", med.medicineName)
                put("dosage", med.dosage)
                put("instructions", med.instructions)
                put("frequency", med.frequency)
                put("reminderTimes", JSONArray(med.reminderTimes))
                put("selectedDays", JSONArray(med.selectedDays))
                put("startDateMillis", med.startDate?.toDate()?.time ?: 0L)
                put("endDateMillis", med.endDate?.toDate()?.time ?: -1L)
                put("isActive", med.isActive)
            }
            medsArray.put(obj)
        }

        val caregiversArray = JSONArray(consentedCaregiverUids.distinct())
        prefs.edit()
            .putString(KEY_PATIENT_UID, patientUid)
            .putString(KEY_PATIENT_NAME, patientName)
            .putString(KEY_MEDICINES_JSON, medsArray.toString())
            .putString(KEY_CAREGIVER_UIDS_JSON, caregiversArray.toString())
            .putInt(KEY_SNOOZE_MINUTES, settings.snoozeMinutes)
            .putInt(KEY_MISSED_GRACE_MINUTES, settings.missedGraceMinutes)
            .putBoolean(KEY_NOTIFY_MISSED, settings.notifyCaregiverOnMissed)
            .putBoolean(KEY_NOTIFY_NOT_TAKEN, settings.notifyCaregiverOnNotTaken)
            .putBoolean(KEY_NOTIFY_SCHEDULE_CHANGE, settings.notifyCaregiverOnScheduleChange)
            .apply()
    }

    fun loadPatientContext(): LocalPatientAlarmContext {
        val patientUid = prefs.getString(KEY_PATIENT_UID, "").orEmpty()
        val patientName = prefs.getString(KEY_PATIENT_NAME, "").orEmpty()
        val caregivers = mutableListOf<String>()
        val rawCaregivers = prefs.getString(KEY_CAREGIVER_UIDS_JSON, "[]").orEmpty()
        runCatching {
            val arr = JSONArray(rawCaregivers)
            for (i in 0 until arr.length()) {
                val uid = arr.optString(i)
                if (uid.isNotBlank()) caregivers += uid
            }
        }
        val settings = ReminderSettings(
            patientUid = patientUid,
            snoozeMinutes = prefs.getInt(KEY_SNOOZE_MINUTES, 10),
            missedGraceMinutes = prefs.getInt(KEY_MISSED_GRACE_MINUTES, 30),
            notifyCaregiverOnMissed = prefs.getBoolean(KEY_NOTIFY_MISSED, true),
            notifyCaregiverOnNotTaken = prefs.getBoolean(KEY_NOTIFY_NOT_TAKEN, true),
            notifyCaregiverOnScheduleChange = prefs.getBoolean(KEY_NOTIFY_SCHEDULE_CHANGE, true)
        )
        return LocalPatientAlarmContext(
            patientUid = patientUid,
            patientName = patientName,
            consentedCaregiverUids = caregivers,
            settings = settings
        )
    }

    fun loadActiveMedicines(): List<MedicineItem> {
        val raw = prefs.getString(KEY_MEDICINES_JSON, "[]").orEmpty()
        val result = mutableListOf<MedicineItem>()
        runCatching {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val times = mutableListOf<String>()
                val timesArr = obj.optJSONArray("reminderTimes") ?: JSONArray()
                for (t in 0 until timesArr.length()) {
                    val token = timesArr.optString(t)
                    if (token.isNotBlank()) times += token
                }
                val days = mutableListOf<Int>()
                val daysArr = obj.optJSONArray("selectedDays") ?: JSONArray()
                for (d in 0 until daysArr.length()) {
                    val day = daysArr.optInt(d, -1)
                    if (day in 1..7) days += day
                }
                val startMillis = obj.optLong("startDateMillis", 0L)
                val endMillis = obj.optLong("endDateMillis", -1L)
                result += MedicineItem(
                    id = obj.optString("medicineId"),
                    medicineId = obj.optString("medicineId"),
                    patientUid = obj.optString("patientUid"),
                    medicineName = obj.optString("medicineName"),
                    dosage = obj.optString("dosage"),
                    instructions = obj.optString("instructions"),
                    frequency = obj.optString("frequency", MedicineFrequency.ONCE_DAILY.value),
                    reminderTimes = times,
                    selectedDays = days.ifEmpty { listOf(1, 2, 3, 4, 5, 6, 7) },
                    startDate = if (startMillis > 0L) Timestamp(Date(startMillis)) else null,
                    endDate = if (endMillis > 0L) Timestamp(Date(endMillis)) else null,
                    isActive = obj.optBoolean("isActive", true)
                )
            }
        }
        return result
    }

    fun loadScheduledRequestCodes(): Set<Int> {
        val raw = prefs.getStringSet(KEY_SCHEDULED_REQUEST_CODES, emptySet()).orEmpty()
        return raw.mapNotNull { it.toIntOrNull() }.toSet()
    }

    fun saveScheduledRequestCodes(codes: Set<Int>) {
        prefs.edit()
            .putStringSet(KEY_SCHEDULED_REQUEST_CODES, codes.map { it.toString() }.toSet())
            .apply()
    }

    fun clearAll() {
        prefs.edit().clear().apply()
    }

    companion object {
        private const val PREFS_NAME = "memorybridge_medicine_alarms"
        private const val KEY_PATIENT_UID = "patient_uid"
        private const val KEY_PATIENT_NAME = "patient_name"
        private const val KEY_MEDICINES_JSON = "medicines_json"
        private const val KEY_CAREGIVER_UIDS_JSON = "caregiver_uids_json"
        private const val KEY_SNOOZE_MINUTES = "snooze_minutes"
        private const val KEY_MISSED_GRACE_MINUTES = "missed_grace_minutes"
        private const val KEY_NOTIFY_MISSED = "notify_missed"
        private const val KEY_NOTIFY_NOT_TAKEN = "notify_not_taken"
        private const val KEY_NOTIFY_SCHEDULE_CHANGE = "notify_schedule_change"
        private const val KEY_SCHEDULED_REQUEST_CODES = "scheduled_request_codes"
    }
}
