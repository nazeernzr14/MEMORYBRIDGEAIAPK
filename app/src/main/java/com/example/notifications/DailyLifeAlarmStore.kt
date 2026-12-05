package com.example.notifications

import android.content.Context
import com.example.data.model.CalendarEvent
import com.example.data.model.DailyRoutine
import com.example.data.model.EventCategory
import com.google.firebase.Timestamp
import org.json.JSONArray
import org.json.JSONObject
import java.util.Date

/**
 * Lightweight local SharedPreferences mirror of active Daily Routines and upcoming Calendar Events
 * so [MedicineBootReceiver] and [RoutineReminderReceiver] can reschedule alarms cleanly after
 * device reboots, timezone changes, or app updates without creating duplicate alarms.
 */
class DailyLifeAlarmStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun savePatientUid(patientUid: String) {
        prefs.edit().putString(KEY_PATIENT_UID, patientUid).apply()
    }

    fun loadPatientUid(): String = prefs.getString(KEY_PATIENT_UID, "").orEmpty()

    fun saveActiveRoutines(routines: List<DailyRoutine>) {
        val arr = JSONArray()
        routines.filter { it.isActive }.forEach { r ->
            val obj = JSONObject()
            obj.put("routineId", r.resolvedId)
            obj.put("patientUid", r.patientUid)
            obj.put("title", r.title)
            obj.put("description", r.description)
            obj.put("iconKey", r.iconKey)
            obj.put("scheduledTime", r.scheduledTime)
            obj.put("isActive", r.isActive)
            val daysArr = JSONArray()
            r.recurringDays.forEach { daysArr.put(it) }
            obj.put("recurringDays", daysArr)
            arr.put(obj)
        }
        prefs.edit().putString(KEY_ROUTINES_JSON, arr.toString()).apply()
    }

    fun loadActiveRoutines(): List<DailyRoutine> {
        val raw = prefs.getString(KEY_ROUTINES_JSON, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val daysJson = obj.optJSONArray("recurringDays") ?: JSONArray()
                    val days = buildList {
                        for (j in 0 until daysJson.length()) {
                            add(daysJson.optInt(j, 1))
                        }
                    }.ifEmpty { listOf(1, 2, 3, 4, 5, 6, 7) }
                    add(
                        DailyRoutine(
                            id = obj.optString("routineId"),
                            routineId = obj.optString("routineId"),
                            patientUid = obj.optString("patientUid"),
                            title = obj.optString("title"),
                            description = obj.optString("description"),
                            iconKey = obj.optString("iconKey", "CUSTOM"),
                            scheduledTime = obj.optString("scheduledTime", "08:00"),
                            recurringDays = days,
                            isActive = obj.optBoolean("isActive", true)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveUpcomingEvents(events: List<CalendarEvent>) {
        val arr = JSONArray()
        events.forEach { e ->
            val obj = JSONObject()
            obj.put("eventId", e.resolvedId)
            obj.put("patientUid", e.patientUid)
            obj.put("title", e.title)
            obj.put("category", e.category)
            obj.put("eventDateMillis", e.eventDate?.toDate()?.time ?: 0L)
            obj.put("startTime", e.startTime)
            obj.put("location", e.location)
            obj.put("reminderTimeMillis", e.reminderTime?.toDate()?.time ?: -1L)
            obj.put("reminderMinutesBefore", e.reminderMinutesBefore)
            arr.put(obj)
        }
        prefs.edit().putString(KEY_EVENTS_JSON, arr.toString()).apply()
    }

    fun loadUpcomingEvents(): List<CalendarEvent> {
        val raw = prefs.getString(KEY_EVENTS_JSON, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val eventDateMillis = obj.optLong("eventDateMillis", 0L)
                    val reminderMillis = obj.optLong("reminderTimeMillis", -1L)
                    add(
                        CalendarEvent(
                            id = obj.optString("eventId"),
                            eventId = obj.optString("eventId"),
                            patientUid = obj.optString("patientUid"),
                            title = obj.optString("title"),
                            category = obj.optString("category", EventCategory.PERSONAL_ACTIVITY.value),
                            eventDate = if (eventDateMillis > 0L) Timestamp(Date(eventDateMillis)) else null,
                            startTime = obj.optString("startTime", "10:00"),
                            location = obj.optString("location"),
                            reminderTime = if (reminderMillis > 0L) Timestamp(Date(reminderMillis)) else null,
                            reminderMinutesBefore = obj.optInt("reminderMinutesBefore", 30)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveScheduledRoutineIds(ids: Set<String>) {
        prefs.edit().putStringSet(KEY_SCHEDULED_ROUTINE_IDS, ids).apply()
    }

    fun loadScheduledRoutineIds(): Set<String> =
        prefs.getStringSet(KEY_SCHEDULED_ROUTINE_IDS, emptySet()).orEmpty().toSet()

    fun saveScheduledEventIds(ids: Set<String>) {
        prefs.edit().putStringSet(KEY_SCHEDULED_EVENT_IDS, ids).apply()
    }

    fun loadScheduledEventIds(): Set<String> =
        prefs.getStringSet(KEY_SCHEDULED_EVENT_IDS, emptySet()).orEmpty().toSet()

    fun clearAll() {
        prefs.edit().clear().apply()
    }

    companion object {
        private const val PREFS_NAME = "memorybridge_daily_life_alarms"
        private const val KEY_PATIENT_UID = "patient_uid"
        private const val KEY_ROUTINES_JSON = "active_routines_json"
        private const val KEY_EVENTS_JSON = "upcoming_events_json"
        private const val KEY_SCHEDULED_ROUTINE_IDS = "scheduled_routine_ids"
        private const val KEY_SCHEDULED_EVENT_IDS = "scheduled_event_ids"
    }
}
