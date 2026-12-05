package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Cake
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.WorkOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.CalendarEvent
import com.example.data.model.EventCategory
import com.example.notifications.DailyLifeScheduleCalculator
import com.example.ui.components.HealthcareCard
import com.example.ui.components.PrimaryActionButton
import com.example.ui.components.SecondaryOutlinedButton
import com.example.ui.components.StatusPill
import com.example.utils.ValidationResult
import com.example.utils.ValidationUtils
import java.util.Calendar
import java.util.Locale

internal fun iconForEventCategory(category: EventCategory): ImageVector = when (category) {
    EventCategory.DOCTOR_APPOINTMENT -> Icons.Rounded.LocalHospital
    EventCategory.FAMILY_BIRTHDAY -> Icons.Rounded.Cake
    EventCategory.FAMILY_GATHERING -> Icons.Rounded.Groups
    EventCategory.IMPORTANT_MEETING -> Icons.Rounded.WorkOutline
    EventCategory.PERSONAL_ACTIVITY -> Icons.Rounded.Event
    EventCategory.SPECIAL_OCCASION -> Icons.Rounded.Celebration
}

private val REMINDER_LEAD_OPTIONS = listOf(
    -1 to "No reminder",
    0 to "At start time",
    15 to "15 min before",
    30 to "30 min before",
    60 to "1 hour before",
    1440 to "1 day before"
)

private fun reminderOptionLabel(minutesBefore: Int): String =
    REMINDER_LEAD_OPTIONS.firstOrNull { it.first == minutesBefore }?.second ?: "$minutesBefore min before"

// =============================================================================
// Screen 10: Interactive Monthly Calendar & Upcoming Events
// =============================================================================

@Composable
fun CalendarOverviewScreen(
    events: List<CalendarEvent>,
    onAddEvent: (Long) -> Unit,
    onSelectEvent: (CalendarEvent) -> Unit
) {
    val todayStart = remember { DailyLifeScheduleCalculator.startOfDayMillis(System.currentTimeMillis()) }
    val initCal = remember { Calendar.getInstance() }
    var displayedYear by remember { mutableIntStateOf(initCal.get(Calendar.YEAR)) }
    var displayedMonth by remember { mutableIntStateOf(initCal.get(Calendar.MONTH)) }
    var selectedDateMillis by remember { mutableLongStateOf(todayStart) }

    val eventDaysInMonth = remember(events, displayedYear, displayedMonth) {
        events.mapNotNull { evt ->
            val millis = evt.eventDate?.toDate()?.time ?: return@mapNotNull null
            val c = Calendar.getInstance().apply { timeInMillis = millis }
            if (c.get(Calendar.YEAR) == displayedYear && c.get(Calendar.MONTH) == displayedMonth) {
                c.get(Calendar.DAY_OF_MONTH)
            } else {
                null
            }
        }.toSet()
    }

    val selectedDayEvents = remember(events, selectedDateMillis) {
        events.filter { evt ->
            val millis = evt.eventDate?.toDate()?.time ?: return@filter false
            DailyLifeScheduleCalculator.isSameDay(millis, selectedDateMillis)
        }.sortedBy { it.startTime }
    }

    val upcomingEvents = remember(events, todayStart) {
        events.filter { evt ->
            val millis = evt.eventDate?.toDate()?.time ?: return@filter false
            DailyLifeScheduleCalculator.startOfDayMillis(millis) >= todayStart
        }.sortedWith(
            compareBy<CalendarEvent> { it.eventDate?.toDate()?.time ?: Long.MAX_VALUE }
                .thenBy { it.startTime }
        ).take(10)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        PrimaryActionButton(
            text = "Add Calendar Event",
            onClick = { onAddEvent(selectedDateMillis) },
            leadingIcon = Icons.Rounded.Add,
            modifier = Modifier.testTag("add_event_button")
        )

        // Monthly Calendar Grid Card
        HealthcareCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        if (displayedMonth == 0) {
                            displayedMonth = 11
                            displayedYear -= 1
                        } else {
                            displayedMonth -= 1
                        }
                    },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous month")
                }
                Text(
                    text = ValidationUtils.formatMonthYear(displayedYear, displayedMonth),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                IconButton(
                    onClick = {
                        if (displayedMonth == 11) {
                            displayedMonth = 0
                            displayedYear += 1
                        } else {
                            displayedMonth += 1
                        }
                    },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next month")
                }
            }

            // Weekday header (Sun..Sat)
            Row(modifier = Modifier.fillMaxWidth()) {
                listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat").forEach { dayLabel ->
                    Text(
                        text = dayLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Build month cells
            val firstOfMonth = remember(displayedYear, displayedMonth) {
                Calendar.getInstance().apply {
                    set(Calendar.YEAR, displayedYear)
                    set(Calendar.MONTH, displayedMonth)
                    set(Calendar.DAY_OF_MONTH, 1)
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
            }
            val startOffset = firstOfMonth.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY
            val daysInMonth = firstOfMonth.getActualMaximum(Calendar.DAY_OF_MONTH)
            val totalCells = ((startOffset + daysInMonth + 6) / 7) * 7
            val rows = totalCells / 7

            for (row in 0 until rows) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    for (col in 0 until 7) {
                        val cellIndex = row * 7 + col
                        val dayNum = cellIndex - startOffset + 1
                        if (dayNum in 1..daysInMonth) {
                            val cellMillis = (firstOfMonth.clone() as Calendar).apply {
                                set(Calendar.DAY_OF_MONTH, dayNum)
                            }.timeInMillis
                            val isSelected = DailyLifeScheduleCalculator.isSameDay(cellMillis, selectedDateMillis)
                            val isToday = DailyLifeScheduleCalculator.isSameDay(cellMillis, todayStart)
                            val hasEvent = dayNum in eventDaysInMonth

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        when {
                                            isSelected -> MaterialTheme.colorScheme.primary
                                            isToday -> MaterialTheme.colorScheme.primaryContainer
                                            else -> MaterialTheme.colorScheme.surface
                                        }
                                    )
                                    .clickable { selectedDateMillis = cellMillis },
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "$dayNum",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Normal,
                                        color = when {
                                            isSelected -> MaterialTheme.colorScheme.onPrimary
                                            isToday -> MaterialTheme.colorScheme.onPrimaryContainer
                                            else -> MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                    if (hasEvent) {
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (isSelected) MaterialTheme.colorScheme.onPrimary
                                                    else MaterialTheme.colorScheme.primary
                                                )
                                        )
                                    }
                                }
                            }
                        } else {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // Daily Schedule for Selected Date
        Text(
            text = "Schedule for ${ValidationUtils.formatDateMillis(selectedDateMillis)}",
            style = MaterialTheme.typography.titleMedium
        )
        if (selectedDayEvents.isEmpty()) {
            HealthcareCard {
                Text(
                    text = "No events scheduled for this day",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            selectedDayEvents.forEach { evt ->
                CalendarEventCard(event = evt, onClick = { onSelectEvent(evt) })
            }
        }

        // Upcoming Events List
        Text(
            text = "Upcoming Events (${upcomingEvents.size})",
            style = MaterialTheme.typography.titleMedium
        )
        if (upcomingEvents.isEmpty()) {
            HealthcareCard {
                Text(
                    text = "No upcoming events yet",
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = "Add doctor appointments, family birthdays, or special occasions with timely reminders.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            upcomingEvents.forEach { evt ->
                CalendarEventCard(event = evt, onClick = { onSelectEvent(evt) })
            }
        }
    }
}

@Composable
private fun CalendarEventCard(
    event: CalendarEvent,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("event_card_${event.resolvedId}"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = iconForEventCategory(event.parsedCategory),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(24.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = event.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                val timeRange = buildString {
                    append(ValidationUtils.formatTime12Hour(event.startTime))
                    if (event.endTime.isNotBlank()) {
                        append(" – ")
                        append(ValidationUtils.formatTime12Hour(event.endTime))
                    }
                }
                Text(
                    text = "${ValidationUtils.formatDateLong(event.eventDate)} • $timeRange",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = buildString {
                        append(event.parsedCategory.displayLabel)
                        if (event.location.isNotBlank()) {
                            append(" • ")
                            append(event.location)
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

// =============================================================================
// Screen 11: Add / Edit Calendar Event
// =============================================================================

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddEditEventScreen(
    existing: CalendarEvent?,
    initialDateMillis: Long,
    isSubmitting: Boolean,
    onBack: () -> Unit,
    onSave: (
        title: String,
        description: String,
        category: EventCategory,
        eventDateMillis: Long,
        startTime: String,
        endTime: String,
        location: String,
        reminderMinutesBefore: Int
    ) -> Unit
) {
    BackHandler(onBack = onBack)

    var title by remember(existing?.resolvedId) { mutableStateOf(existing?.title.orEmpty()) }
    var description by remember(existing?.resolvedId) { mutableStateOf(existing?.description.orEmpty()) }
    var category by remember(existing?.resolvedId) {
        mutableStateOf(existing?.parsedCategory ?: EventCategory.DOCTOR_APPOINTMENT)
    }
    var eventDateMillis by remember(existing?.resolvedId, initialDateMillis) {
        mutableLongStateOf(existing?.eventDate?.toDate()?.time ?: initialDateMillis)
    }
    var startTime by remember(existing?.resolvedId) { mutableStateOf(existing?.startTime ?: "10:00") }
    var endTime by remember(existing?.resolvedId) { mutableStateOf(existing?.endTime.orEmpty()) }
    var location by remember(existing?.resolvedId) { mutableStateOf(existing?.location.orEmpty()) }
    var reminderMinutesBefore by remember(existing?.resolvedId) {
        mutableIntStateOf(existing?.reminderMinutesBefore ?: 30)
    }
    var showDatePicker by remember { mutableStateOf(false) }
    var showStartTimePicker by remember { mutableStateOf(false) }
    var showEndTimePicker by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    if (showDatePicker) {
        val dateState = rememberDatePickerState(initialSelectedDateMillis = eventDateMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        dateState.selectedDateMillis?.let { eventDateMillis = it }
                        showDatePicker = false
                    }
                ) { Text("Select") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = dateState)
        }
    }

    if (showStartTimePicker) {
        val (h, m) = DailyLifeScheduleCalculator.parseTimeToken(startTime) ?: (10 to 0)
        val timeState = rememberTimePickerState(initialHour = h, initialMinute = m, is24Hour = false)
        AlertDialog(
            onDismissRequest = { showStartTimePicker = false },
            title = { Text("Select Start Time") },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                TextButton(
                    onClick = {
                        startTime = String.format(Locale.US, "%02d:%02d", timeState.hour, timeState.minute)
                        showStartTimePicker = false
                    }
                ) { Text("Set Time") }
            },
            dismissButton = {
                TextButton(onClick = { showStartTimePicker = false }) { Text("Cancel") }
            }
        )
    }

    if (showEndTimePicker) {
        val (h, m) = DailyLifeScheduleCalculator.parseTimeToken(endTime.ifBlank { startTime }) ?: (11 to 0)
        val timeState = rememberTimePickerState(initialHour = h, initialMinute = m, is24Hour = false)
        AlertDialog(
            onDismissRequest = { showEndTimePicker = false },
            title = { Text("Select End Time (Optional)") },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                TextButton(
                    onClick = {
                        endTime = String.format(Locale.US, "%02d:%02d", timeState.hour, timeState.minute)
                        showEndTimePicker = false
                    }
                ) { Text("Set Time") }
            },
            dismissButton = {
                TextButton(onClick = {
                    endTime = ""
                    showEndTimePicker = false
                }) { Text("Clear End Time") }
            }
        )
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("event_form_back_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to calendar")
            }
            Text(
                text = if (existing == null) "Add Event" else "Edit Event",
                style = MaterialTheme.typography.headlineSmall
            )
        }

        HealthcareCard {
            OutlinedTextField(
                value = title,
                onValueChange = {
                    title = it
                    validationError = null
                },
                label = { Text("Event Title") },
                placeholder = { Text("e.g., Dr. Patel Checkup or Maya's Birthday") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("event_title_input")
            )

            Text(text = "Category", style = MaterialTheme.typography.titleSmall)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                EventCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        leadingIcon = {
                            Icon(iconForEventCategory(cat), contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = { Text(cat.displayLabel) }
                    )
                }
            }

            SecondaryOutlinedButton(
                text = "Date: ${ValidationUtils.formatDateMillis(eventDateMillis)}",
                onClick = { showDatePicker = true },
                leadingIcon = Icons.Rounded.CalendarMonth,
                modifier = Modifier.testTag("event_date_picker_button")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SecondaryOutlinedButton(
                    text = "Start: ${ValidationUtils.formatTime12Hour(startTime)}",
                    onClick = { showStartTimePicker = true },
                    leadingIcon = Icons.Rounded.AccessTime,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("event_start_time_button")
                )
                SecondaryOutlinedButton(
                    text = if (endTime.isBlank()) "End (Opt.)" else "End: ${ValidationUtils.formatTime12Hour(endTime)}",
                    onClick = { showEndTimePicker = true },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("event_end_time_button")
                )
            }

            OutlinedTextField(
                value = location,
                onValueChange = {
                    location = it
                    validationError = null
                },
                label = { Text("Location (Optional)") },
                placeholder = { Text("e.g., Mercy Health Clinic or Family Dining Room") },
                leadingIcon = { Icon(Icons.Rounded.LocationOn, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("event_location_input")
            )

            OutlinedTextField(
                value = description,
                onValueChange = {
                    description = it
                    validationError = null
                },
                label = { Text("Description & Notes (Optional)") },
                placeholder = { Text("Helpful details, who is joining, or what to bring...") },
                minLines = 3,
                maxLines = 6,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("event_description_input")
            )
        }

        HealthcareCard {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(text = "Event Reminder", style = MaterialTheme.typography.titleMedium)
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                REMINDER_LEAD_OPTIONS.forEach { (mins, label) ->
                    FilterChip(
                        selected = reminderMinutesBefore == mins,
                        onClick = { reminderMinutesBefore = mins },
                        label = { Text(label) }
                    )
                }
            }
        }

        if (validationError != null) {
            Text(
                text = validationError.orEmpty(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error
            )
        }

        PrimaryActionButton(
            text = if (existing == null) "Save Event" else "Update Event",
            isLoading = isSubmitting,
            onClick = {
                val tRes = ValidationUtils.validateEventTitle(title)
                val dRes = ValidationUtils.validateEventDescription(description)
                val lRes = ValidationUtils.validateLocation(location)
                val timeRes = ValidationUtils.validateEventTimes(startTime, endTime)
                when {
                    tRes is ValidationResult.Invalid -> validationError = tRes.message
                    dRes is ValidationResult.Invalid -> validationError = dRes.message
                    lRes is ValidationResult.Invalid -> validationError = lRes.message
                    timeRes is ValidationResult.Invalid -> validationError = timeRes.message
                    else -> {
                        validationError = null
                        onSave(
                            title,
                            description,
                            category,
                            eventDateMillis,
                            startTime,
                            endTime,
                            location,
                            reminderMinutesBefore
                        )
                    }
                }
            },
            modifier = Modifier.testTag("save_event_button")
        )
    }
}

// =============================================================================
// Screen 12: Calendar Event Details
// =============================================================================

@Composable
fun EventDetailsScreen(
    event: CalendarEvent,
    canEditOrDelete: Boolean,
    isSubmitting: Boolean,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    BackHandler(onBack = onBack)

    var showDeleteConfirm by remember { mutableStateOf(false) }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Event?") },
            text = { Text("Remove \"${event.title}\" from the calendar and cancel its reminder?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete()
                    }
                ) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("event_details_back_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to calendar")
            }
            Text(text = "Event Details", style = MaterialTheme.typography.headlineSmall)
        }

        HealthcareCard {
            StatusPill(
                label = event.parsedCategory.displayLabel,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                icon = iconForEventCategory(event.parsedCategory)
            )

            Text(
                text = event.title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            val timeText = buildString {
                append(ValidationUtils.formatTime12Hour(event.startTime))
                if (event.endTime.isNotBlank()) {
                    append(" – ")
                    append(ValidationUtils.formatTime12Hour(event.endTime))
                }
            }

            EventDetailLine(
                icon = Icons.Rounded.CalendarMonth,
                label = "Date & Time",
                value = "${ValidationUtils.formatDateLong(event.eventDate)} • $timeText"
            )

            if (event.location.isNotBlank()) {
                EventDetailLine(
                    icon = Icons.Rounded.LocationOn,
                    label = "Location",
                    value = event.location
                )
            }

            EventDetailLine(
                icon = Icons.Rounded.NotificationsActive,
                label = "Reminder",
                value = reminderOptionLabel(event.reminderMinutesBefore)
            )

            if (event.createdByName.isNotBlank()) {
                EventDetailLine(
                    icon = Icons.Rounded.Person,
                    label = "Added By",
                    value = event.createdByName
                )
            }

            if (event.description.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Notes",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = event.description,
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                }
            }
        }

        if (canEditOrDelete) {
            PrimaryActionButton(
                text = "Edit Event",
                onClick = onEdit,
                enabled = !isSubmitting,
                leadingIcon = Icons.Rounded.Edit,
                modifier = Modifier.testTag("edit_event_button")
            )
            SecondaryOutlinedButton(
                text = "Delete Event",
                onClick = { showDeleteConfirm = true },
                enabled = !isSubmitting,
                leadingIcon = Icons.Rounded.Delete,
                contentColor = MaterialTheme.colorScheme.error,
                modifier = Modifier.testTag("delete_event_button")
            )
        }
    }
}

@Composable
private fun EventDetailLine(
    icon: ImageVector,
    label: String,
    value: String
) {
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp)
        )
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
