package com.example.notifications

import com.example.data.model.DayPeriod
import com.example.data.model.MedicineFrequency
import com.example.data.model.MedicineItem
import com.example.data.model.MedicineLog
import com.example.data.model.ScheduledDoseItem
import java.util.Calendar
import java.util.TimeZone

/**
 * Pure, deterministic schedule calculator for daily, weekly, and custom medicine schedules.
 * All date and time computations respect the device's active local TimeZone so timezone changes
 * and daylight saving transitions remain accurate.
 */
object MedicineScheduleCalculator {

    fun parseTimeToken(timeToken: String): Pair<Int, Int>? {
        val parts = timeToken.trim().split(":")
        if (parts.size != 2) return null
        val hour = parts[0].toIntOrNull() ?: return null
        val minute = parts[1].toIntOrNull() ?: return null
        if (hour !in 0..23 || minute !in 0..59) return null
        return hour to minute
    }

    fun periodForTimeToken(timeToken: String): DayPeriod {
        val hour = parseTimeToken(timeToken)?.first ?: 8
        return DayPeriod.fromHour24(hour)
    }

    /**
     * Converts Calendar.DAY_OF_WEEK (Sunday=1..Saturday=7) to ISO weekday (Monday=1..Sunday=7).
     */
    fun toIsoWeekday(calendarDayOfWeek: Int): Int = when (calendarDayOfWeek) {
        Calendar.MONDAY -> 1
        Calendar.TUESDAY -> 2
        Calendar.WEDNESDAY -> 3
        Calendar.THURSDAY -> 4
        Calendar.FRIDAY -> 5
        Calendar.SATURDAY -> 6
        Calendar.SUNDAY -> 7
        else -> 1
    }

    fun startOfDayMillis(referenceMillis: Long, timeZone: TimeZone = TimeZone.getDefault()): Long {
        val cal = Calendar.getInstance(timeZone).apply {
            timeInMillis = referenceMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun endOfDayMillis(referenceMillis: Long, timeZone: TimeZone = TimeZone.getDefault()): Long {
        val cal = Calendar.getInstance(timeZone).apply {
            timeInMillis = referenceMillis
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }
        return cal.timeInMillis
    }

    fun addDays(referenceMillis: Long, days: Int, timeZone: TimeZone = TimeZone.getDefault()): Long {
        val cal = Calendar.getInstance(timeZone).apply {
            timeInMillis = referenceMillis
            add(Calendar.DAY_OF_YEAR, days)
        }
        return cal.timeInMillis
    }

    fun appliesOnDate(
        medicine: MedicineItem,
        dayReferenceMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Boolean {
        if (!medicine.isActive) return false
        val dayStart = startOfDayMillis(dayReferenceMillis, timeZone)
        val dayEnd = endOfDayMillis(dayReferenceMillis, timeZone)

        val medStart = medicine.startDate?.toDate()?.time?.let { startOfDayMillis(it, timeZone) }
        if (medStart != null && dayEnd < medStart) return false

        val medEnd = medicine.endDate?.toDate()?.time?.let { endOfDayMillis(it, timeZone) }
        if (medEnd != null && dayStart > medEnd) return false

        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = dayStart }
        val isoDay = toIsoWeekday(cal.get(Calendar.DAY_OF_WEEK))
        val effectiveDays = when (medicine.parsedFrequency) {
            MedicineFrequency.SPECIFIC_DAYS, MedicineFrequency.CUSTOM ->
                medicine.selectedDays.ifEmpty { listOf(1, 2, 3, 4, 5, 6, 7) }
            else -> listOf(1, 2, 3, 4, 5, 6, 7)
        }
        return isoDay in effectiveDays
    }

    /**
     * Computes the next future trigger timestamp (strictly after `nowMillis`) for a specific
     * medicine reminder time token (`HH:mm`), respecting startDate, optional endDate, and weekdays.
     * Returns null if the medicine is inactive or past its endDate.
     */
    fun computeNextTriggerMillis(
        medicine: MedicineItem,
        timeToken: String,
        nowMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long? {
        if (!medicine.isActive) return null
        val (hour, minute) = parseTimeToken(timeToken) ?: return null

        val cal = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMillis
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        val medStartMillis = medicine.startDate?.toDate()?.time?.let { startOfDayMillis(it, timeZone) }
        val medEndMillis = medicine.endDate?.toDate()?.time?.let { endOfDayMillis(it, timeZone) }
        if (medEndMillis != null && nowMillis > medEndMillis) return null

        // Jump forward to startDate if the medicine starts in the future
        if (medStartMillis != null && startOfDayMillis(cal.timeInMillis, timeZone) < medStartMillis) {
            cal.timeInMillis = medStartMillis
        }

        // Search up to 14 days ahead to find the next valid weekday & time slot
        for (offset in 0..14) {
            val candidate = Calendar.getInstance(timeZone).apply {
                timeInMillis = cal.timeInMillis
                add(Calendar.DAY_OF_YEAR, offset)
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val candidateMillis = candidate.timeInMillis
            if (medEndMillis != null && candidateMillis > medEndMillis) return null
            if (candidateMillis <= nowMillis) continue
            if (appliesOnDate(medicine, candidateMillis, timeZone)) {
                return candidateMillis
            }
        }
        return null
    }

    /**
     * Builds the list of scheduled doses for a given local calendar day, matched against
     * existing Firestore medicineLogs via deterministic `{medicineId}_{epochMinute}` IDs.
     */
    fun buildScheduleForDate(
        medicines: List<MedicineItem>,
        logs: List<MedicineLog>,
        dayReferenceMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): List<ScheduledDoseItem> {
        val logById = logs.associateBy { it.resolvedId }
        val dayStart = startOfDayMillis(dayReferenceMillis, timeZone)
        val result = mutableListOf<ScheduledDoseItem>()

        medicines.filter { appliesOnDate(it, dayStart, timeZone) }.forEach { med ->
            med.reminderTimes.distinct().forEach { token ->
                val (hour, minute) = parseTimeToken(token) ?: return@forEach
                val doseCal = Calendar.getInstance(timeZone).apply {
                    timeInMillis = dayStart
                    set(Calendar.HOUR_OF_DAY, hour)
                    set(Calendar.MINUTE, minute)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                val scheduledMillis = doseCal.timeInMillis
                val logId = deterministicLogId(med.resolvedId, scheduledMillis)
                result += ScheduledDoseItem(
                    medicine = med,
                    timeToken = token,
                    scheduledMillis = scheduledMillis,
                    period = DayPeriod.fromHour24(hour),
                    matchingLog = logById[logId]
                )
            }
        }

        return result.sortedWith(
            compareBy<ScheduledDoseItem> { it.scheduledMillis }
                .thenBy { it.medicine.medicineName.lowercase() }
        )
    }

    fun groupByDayPeriod(doses: List<ScheduledDoseItem>): Map<DayPeriod, List<ScheduledDoseItem>> {
        return DayPeriod.entries.associateWith { period ->
            doses.filter { it.period == period }
        }
    }

    fun deterministicLogId(medicineId: String, scheduledMillis: Long): String {
        val epochMinute = scheduledMillis / 60_000L
        return "${medicineId}_$epochMinute"
    }

    /**
     * Generates a stable, non-negative PendingIntent requestCode so rescheduling updates
     * or cancels the exact same alarm slot and never creates duplicate alarms.
     */
    fun deterministicRequestCode(kind: String, medicineId: String, discriminator: String): Int {
        val raw = "$kind|$medicineId|$discriminator".hashCode()
        return raw and 0x7FFFFFFF
    }
}
