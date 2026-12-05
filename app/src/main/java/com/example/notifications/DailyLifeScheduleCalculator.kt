package com.example.notifications

import com.example.data.model.CalendarEvent
import com.example.data.model.DailyRoutine
import com.example.data.model.DayPeriod
import com.example.data.model.MoodLevel
import com.example.data.model.MoodRecord
import com.example.data.model.RoutineLog
import com.example.data.model.ScheduledRoutineItem
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class DailyMoodSummaryPoint(
    val dayStartMillis: Long,
    val dayShortLabel: String,
    val primaryMood: MoodLevel?,
    val entryCount: Int
)

data class WeeklyMoodSummary(
    val dailyPoints: List<DailyMoodSummaryPoint>,
    val countsByMood: Map<MoodLevel, Int>,
    val totalEntries: Int,
    val mostFrequentMood: MoodLevel?
)

/**
 * Pure, deterministic schedule and summary calculator for Stage 5 Daily Routines,
 * Weekly Mood Summaries (strictly descriptive, non-clinical), and Calendar Event Reminders.
 */
object DailyLifeScheduleCalculator {

    fun parseTimeToken(token: String): Pair<Int, Int>? {
        val parts = token.trim().split(":")
        if (parts.size != 2) return null
        val hour = parts[0].toIntOrNull() ?: return null
        val minute = parts[1].toIntOrNull() ?: return null
        if (hour !in 0..23 || minute !in 0..59) return null
        return hour to minute
    }

    fun calendarWeekdayToIso(calDayOfWeek: Int): Int = when (calDayOfWeek) {
        Calendar.MONDAY -> 1
        Calendar.TUESDAY -> 2
        Calendar.WEDNESDAY -> 3
        Calendar.THURSDAY -> 4
        Calendar.FRIDAY -> 5
        Calendar.SATURDAY -> 6
        Calendar.SUNDAY -> 7
        else -> 1
    }

    fun startOfDayMillis(
        epochMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long {
        val cal = Calendar.getInstance(timeZone).apply {
            timeInMillis = epochMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun isSameDay(
        millisA: Long,
        millisB: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Boolean = startOfDayMillis(millisA, timeZone) == startOfDayMillis(millisB, timeZone)

    /**
     * Computes the next future local-timezone trigger timestamp for a recurring [DailyRoutine].
     */
    fun nextTriggerMillisForRoutine(
        routine: DailyRoutine,
        afterMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long? {
        if (!routine.isActive) return null
        val (hour, minute) = parseTimeToken(routine.scheduledTime) ?: return null
        val validDays = routine.recurringDays.filter { it in 1..7 }.ifEmpty { listOf(1, 2, 3, 4, 5, 6, 7) }

        val candidate = Calendar.getInstance(timeZone).apply {
            timeInMillis = afterMillis
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
        }

        for (dayOffset in 0..8) {
            if (dayOffset > 0) {
                candidate.add(Calendar.DAY_OF_YEAR, 1)
                candidate.set(Calendar.HOUR_OF_DAY, hour)
                candidate.set(Calendar.MINUTE, minute)
                candidate.set(Calendar.SECOND, 0)
                candidate.set(Calendar.MILLISECOND, 0)
            }
            val isoDay = calendarWeekdayToIso(candidate.get(Calendar.DAY_OF_WEEK))
            if (isoDay in validDays && candidate.timeInMillis > afterMillis) {
                return candidate.timeInMillis
            }
        }
        return null
    }

    /**
     * Builds the ordered daily timeline for [dayEpochMillis], matching each scheduled routine
     * against its deterministic [RoutineLog].
     */
    fun buildDailyRoutineSchedule(
        routines: List<DailyRoutine>,
        logs: List<RoutineLog>,
        dayEpochMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): List<ScheduledRoutineItem> {
        val dayCal = Calendar.getInstance(timeZone).apply {
            timeInMillis = dayEpochMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val isoWeekday = calendarWeekdayToIso(dayCal.get(Calendar.DAY_OF_WEEK))
        val logById = logs.associateBy { it.resolvedId }

        val items = mutableListOf<ScheduledRoutineItem>()
        routines.filter { it.isActive }.forEach { routine ->
            val days = routine.recurringDays.filter { it in 1..7 }.ifEmpty { listOf(1, 2, 3, 4, 5, 6, 7) }
            if (isoWeekday !in days) return@forEach
            val (hour, minute) = parseTimeToken(routine.scheduledTime) ?: return@forEach
            val slotCal = (dayCal.clone() as Calendar).apply {
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val scheduledMillis = slotCal.timeInMillis
            val detId = "${routine.resolvedId}_${scheduledMillis / 60_000L}"
            val log = logById[detId]
            items.add(
                ScheduledRoutineItem(
                    routine = routine,
                    scheduledMillis = scheduledMillis,
                    period = DayPeriod.fromHour24(hour),
                    matchingLog = log
                )
            )
        }
        return items.sortedWith(
            compareBy<ScheduledRoutineItem> { it.scheduledMillis }
                .thenBy { it.routine.title.lowercase(Locale.getDefault()) }
        )
    }

    /**
     * Combines an event's calendar date and HH:mm start time into an epoch millisecond timestamp.
     */
    fun computeEventStartMillis(
        eventDateMillis: Long,
        startTimeToken: String,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long? {
        val (hour, minute) = parseTimeToken(startTimeToken) ?: return null
        val cal = Calendar.getInstance(timeZone).apply {
            timeInMillis = eventDateMillis
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    /**
     * Computes the exact reminder timestamp for a calendar event.
     * Returns null when reminders are disabled (`reminderMinutesBefore < 0`).
     */
    fun computeEventReminderMillis(
        eventDateMillis: Long,
        startTimeToken: String,
        reminderMinutesBefore: Int,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long? {
        if (reminderMinutesBefore < 0) return null
        val startMillis = computeEventStartMillis(eventDateMillis, startTimeToken, timeZone) ?: return null
        return startMillis - reminderMinutesBefore * 60_000L
    }

    fun nextReminderMillisForEvent(
        event: CalendarEvent,
        afterMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long? {
        if (event.reminderMinutesBefore < 0) return null
        val explicit = event.reminderTime?.toDate()?.time
        val computed = explicit ?: event.eventDate?.toDate()?.time?.let { dateMillis ->
            computeEventReminderMillis(dateMillis, event.startTime, event.reminderMinutesBefore, timeZone)
        } ?: return null
        return computed.takeIf { it > afterMillis }
    }

    /**
     * Builds a strictly descriptive 7-day summary of recorded moods (no medical or clinical claims).
     */
    fun buildWeeklyMoodSummary(
        records: List<MoodRecord>,
        referenceMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): WeeklyMoodSummary {
        val todayStart = startOfDayMillis(referenceMillis, timeZone)
        val dayFormat = SimpleDateFormat("EEE", Locale.getDefault()).apply {
            this.timeZone = timeZone
        }
        val counts = mutableMapOf<MoodLevel, Int>()
        val points = mutableListOf<DailyMoodSummaryPoint>()

        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = todayStart }
        cal.add(Calendar.DAY_OF_YEAR, -6)

        for (i in 0 until 7) {
            val dayStart = cal.timeInMillis
            val nextDayStart = (cal.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, 1)
            }.timeInMillis

            val dayRecords = records.filter { rec ->
                val t = rec.moodDate?.toDate()?.time ?: rec.createdAt?.toDate()?.time ?: -1L
                t in dayStart until nextDayStart
            }.sortedByDescending {
                it.moodDate?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L
            }

            dayRecords.forEach { rec ->
                val level = rec.parsedMood
                counts[level] = (counts[level] ?: 0) + 1
            }

            points.add(
                DailyMoodSummaryPoint(
                    dayStartMillis = dayStart,
                    dayShortLabel = dayFormat.format(Date(dayStart)),
                    primaryMood = dayRecords.firstOrNull()?.parsedMood,
                    entryCount = dayRecords.size
                )
            )
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }

        val total = counts.values.sum()
        val mostFrequent = counts.entries.maxWithOrNull(
            compareBy<Map.Entry<MoodLevel, Int>> { it.value }.thenBy { it.key.score }
        )?.key

        return WeeklyMoodSummary(
            dailyPoints = points,
            countsByMood = counts,
            totalEntries = total,
            mostFrequentMood = mostFrequent
        )
    }

    fun deterministicRequestCode(kind: String, itemId: String, discriminator: String = ""): Int {
        val raw = "dl|$kind|$itemId|$discriminator"
        var hash = 23
        for (ch in raw) {
            hash = hash * 31 + ch.code
        }
        return (hash and 0x7FFFFFFF).coerceAtLeast(10_000)
    }
}
