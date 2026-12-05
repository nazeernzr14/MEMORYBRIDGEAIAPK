package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bathtub
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CleanHands
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Hotel
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.DailyRoutine
import com.example.data.model.PresetRoutine
import com.example.data.model.RoutineLog
import com.example.data.model.RoutineLogStatus
import com.example.data.model.ScheduledRoutineItem
import com.example.notifications.DailyLifeScheduleCalculator
import com.example.ui.components.HealthcareCard
import com.example.ui.components.NotificationReadinessCard
import com.example.ui.components.PrimaryActionButton
import com.example.ui.components.SecondaryOutlinedButton
import com.example.ui.components.StatusPill
import com.example.utils.ValidationResult
import com.example.utils.ValidationUtils
import java.util.Locale

internal fun iconForRoutineKey(iconKey: String): ImageVector = when (iconKey.uppercase(Locale.US)) {
    "WAKE_UP" -> Icons.Rounded.WbSunny
    "BRUSH_TEETH" -> Icons.Rounded.CleanHands
    "BATH" -> Icons.Rounded.Bathtub
    "MEAL" -> Icons.Rounded.Restaurant
    "EXERCISE" -> Icons.Rounded.FitnessCenter
    "MEDICINE" -> Icons.Rounded.Medication
    "BOOK" -> Icons.Rounded.Book
    "REST" -> Icons.Rounded.Hotel
    "WALK" -> Icons.AutoMirrored.Rounded.DirectionsWalk
    "SLEEP" -> Icons.Rounded.Bedtime
    else -> Icons.Rounded.TaskAlt
}

// =============================================================================
// Screen 4: Daily Routine Overview & Management
// =============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DailyRoutineListScreen(
    routines: List<DailyRoutine>,
    routineLogs: List<RoutineLog>,
    isPatientOwner: Boolean,
    isSubmitting: Boolean,
    onAddRoutine: (PresetRoutine?) -> Unit,
    onEditRoutine: (DailyRoutine) -> Unit,
    onDeleteRoutine: (DailyRoutine) -> Unit,
    onMarkStatus: (DailyRoutine, Long, RoutineLogStatus) -> Unit,
    onOpenTimeline: () -> Unit,
    onOpenHistory: () -> Unit
) {
    val todayMillis = remember { System.currentTimeMillis() }
    val todaySchedule = remember(routines, routineLogs, todayMillis) {
        DailyLifeScheduleCalculator.buildDailyRoutineSchedule(routines, routineLogs, todayMillis)
    }
    val completedCount = todaySchedule.count { it.matchingLog?.parsedStatus == RoutineLogStatus.COMPLETED }
    val totalCount = todaySchedule.size
    val progressFraction = if (totalCount == 0) 0f else completedCount.toFloat() / totalCount.toFloat()

    var routineToDelete by remember { mutableStateOf<DailyRoutine?>(null) }

    if (routineToDelete != null) {
        val target = routineToDelete!!
        AlertDialog(
            onDismissRequest = { routineToDelete = null },
            title = { Text("Remove Daily Activity?") },
            text = { Text("Remove \"${target.title}\" from your daily routine schedule and cancel its reminders?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        routineToDelete = null
                        onDeleteRoutine(target)
                    }
                ) { Text("Remove", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { routineToDelete = null }) { Text("Cancel") }
            }
        )
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Daily Progress Summary Card
        HealthcareCard(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Today's Daily Progress",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (totalCount == 0) {
                            "Add gentle daily activities to build a calm routine."
                        } else {
                            "$completedCount of $totalCount activities completed today"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StatusPill(
                    label = "${(progressFraction * 100).toInt()}%",
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            }
            LinearProgressIndicator(
                progress = { progressFraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(8.dp))
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SecondaryOutlinedButton(
                    text = "Timeline",
                    onClick = onOpenTimeline,
                    leadingIcon = Icons.Rounded.Timeline,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("open_routine_timeline_button")
                )
                SecondaryOutlinedButton(
                    text = "History",
                    onClick = onOpenHistory,
                    leadingIcon = Icons.Rounded.History,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("open_routine_history_button")
                )
            }
            if (isPatientOwner) {
                PrimaryActionButton(
                    text = "Add Daily Activity",
                    onClick = { onAddRoutine(null) },
                    leadingIcon = Icons.Rounded.Add,
                    modifier = Modifier.testTag("add_routine_button")
                )
            }
        }

        if (isPatientOwner) {
            NotificationReadinessCard(onStatusFeedback = {})
        }

        // Quick-add preset suggestions for patients
        if (isPatientOwner) {
            HealthcareCard {
                Text(
                    text = "Quick-Add Helpful Daily Activities",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "Tap any activity to pre-fill your routine form with a suggested time.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PresetRoutine.entries.forEach { preset ->
                        SuggestionChip(
                            onClick = { onAddRoutine(preset) },
                            icon = {
                                Icon(
                                    imageVector = iconForRoutineKey(preset.iconKey),
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            label = { Text(preset.title) }
                        )
                    }
                }
            }
        }

        // Today's Quick Check-Off Items
        if (todaySchedule.isNotEmpty()) {
            Text(
                text = "Today's Activities",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            todaySchedule.forEach { item ->
                RoutineTimelineRowCard(
                    item = item,
                    isPatientOwner = isPatientOwner,
                    isSubmitting = isSubmitting,
                    onMarkStatus = { status ->
                        onMarkStatus(item.routine, item.scheduledMillis, status)
                    }
                )
            }
        }

        // All Saved Routines Management List
        Text(
            text = "All Saved Routines (${routines.size})",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        if (routines.isEmpty()) {
            HealthcareCard {
                Text(
                    text = "No daily routines set up yet",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = if (isPatientOwner) {
                        "Use the quick-add suggestions above or tap Add Daily Activity to create a schedule with helpful reminders."
                    } else {
                        "Routines created by the patient will appear here so you can follow their daily progress."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            routines.forEach { routine ->
                HealthcareCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.secondaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = iconForRoutineKey(routine.iconKey),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = routine.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${ValidationUtils.formatTime12Hour(routine.scheduledTime)} • ${formatDaysSummary(routine.recurringDays)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            if (routine.description.isNotBlank()) {
                                Text(
                                    text = routine.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (isPatientOwner) {
                            IconButton(
                                onClick = { onEditRoutine(routine) },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Edit ${routine.title}")
                            }
                            IconButton(
                                onClick = { routineToDelete = routine },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Delete,
                                    contentDescription = "Delete ${routine.title}",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// =============================================================================
// Screen 5: Add / Edit Daily Routine
// =============================================================================

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddEditRoutineScreen(
    existing: DailyRoutine?,
    preset: PresetRoutine?,
    isSubmitting: Boolean,
    onBack: () -> Unit,
    onSave: (
        title: String,
        description: String,
        iconKey: String,
        scheduledTime: String,
        recurringDays: List<Int>,
        isActive: Boolean
    ) -> Unit
) {
    BackHandler(onBack = onBack)

    var title by remember(existing?.resolvedId, preset) {
        mutableStateOf(existing?.title ?: preset?.title.orEmpty())
    }
    var description by remember(existing?.resolvedId, preset) {
        mutableStateOf(existing?.description ?: preset?.defaultDescription.orEmpty())
    }
    var iconKey by remember(existing?.resolvedId, preset) {
        mutableStateOf(existing?.iconKey ?: preset?.iconKey ?: "CUSTOM")
    }
    var scheduledTime by remember(existing?.resolvedId, preset) {
        mutableStateOf(existing?.scheduledTime ?: preset?.defaultTime ?: "08:00")
    }
    var selectedDays by remember(existing?.resolvedId) {
        mutableStateOf(existing?.recurringDays?.toSet() ?: setOf(1, 2, 3, 4, 5, 6, 7))
    }
    var isActive by remember(existing?.resolvedId) {
        mutableStateOf(existing?.isActive ?: true)
    }
    var showTimePicker by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    if (showTimePicker) {
        val (initHour, initMin) = DailyLifeScheduleCalculator.parseTimeToken(scheduledTime) ?: (8 to 0)
        val timeState = rememberTimePickerState(initialHour = initHour, initialMinute = initMin, is24Hour = false)
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Choose Activity Time") },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                TextButton(
                    onClick = {
                        scheduledTime = String.format(Locale.US, "%02d:%02d", timeState.hour, timeState.minute)
                        showTimePicker = false
                    }
                ) { Text("Set Time") }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text("Cancel") }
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
                    .testTag("routine_form_back_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to routines")
            }
            Text(
                text = if (existing == null) "Add Daily Routine" else "Edit Daily Routine",
                style = MaterialTheme.typography.headlineSmall
            )
        }

        if (existing == null) {
            HealthcareCard {
                Text(text = "Choose a Common Activity", style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PresetRoutine.entries.forEach { item ->
                        FilterChip(
                            selected = title.equals(item.title, ignoreCase = true),
                            onClick = {
                                title = item.title
                                description = item.defaultDescription
                                iconKey = item.iconKey
                                scheduledTime = item.defaultTime
                                validationError = null
                            },
                            label = { Text(item.title) }
                        )
                    }
                }
            }
        }

        HealthcareCard {
            OutlinedTextField(
                value = title,
                onValueChange = {
                    title = it
                    validationError = null
                },
                label = { Text("Activity Name") },
                placeholder = { Text("e.g., Evening walk or Read a book") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("routine_title_input")
            )

            OutlinedTextField(
                value = description,
                onValueChange = {
                    description = it
                    validationError = null
                },
                label = { Text("Helpful Note (Optional)") },
                placeholder = { Text("Short reminder details for this activity") },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("routine_description_input")
            )

            SecondaryOutlinedButton(
                text = "Scheduled Time: ${ValidationUtils.formatTime12Hour(scheduledTime)}",
                onClick = { showTimePicker = true },
                leadingIcon = Icons.Rounded.AccessTime,
                modifier = Modifier.testTag("routine_time_picker_button")
            )

            Text(text = "Repeat on Days", style = MaterialTheme.typography.titleSmall)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                (1..7).forEach { dayCode ->
                    val chosen = dayCode in selectedDays
                    FilterChip(
                        selected = chosen,
                        onClick = {
                            selectedDays = if (chosen) selectedDays - dayCode else selectedDays + dayCode
                            validationError = null
                        },
                        label = { Text(ValidationUtils.formatWeekdayShort(dayCode)) }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "Reminder Active", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "Send an Android notification at the scheduled time.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = isActive, onCheckedChange = { isActive = it })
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
            text = if (existing == null) "Save Daily Routine" else "Update Routine",
            isLoading = isSubmitting,
            onClick = {
                val tRes = ValidationUtils.validateRoutineTitle(title)
                val dRes = ValidationUtils.validateRoutineDescription(description)
                when {
                    tRes is ValidationResult.Invalid -> validationError = tRes.message
                    dRes is ValidationResult.Invalid -> validationError = dRes.message
                    selectedDays.isEmpty() -> validationError = "Please select at least one day of the week."
                    else -> {
                        validationError = null
                        onSave(
                            title,
                            description,
                            iconKey,
                            scheduledTime,
                            selectedDays.sorted(),
                            isActive
                        )
                    }
                }
            },
            modifier = Modifier.testTag("save_routine_button")
        )
    }
}

// =============================================================================
// Screen 6: Visual Daily Routine Timeline
// =============================================================================

@Composable
fun RoutineTimelineScreen(
    routines: List<DailyRoutine>,
    routineLogs: List<RoutineLog>,
    isPatientOwner: Boolean,
    isSubmitting: Boolean,
    onBack: () -> Unit,
    onMarkStatus: (DailyRoutine, Long, RoutineLogStatus) -> Unit
) {
    BackHandler(onBack = onBack)

    var showTomorrow by remember { mutableStateOf(false) }
    val targetDayMillis = remember(showTomorrow) {
        val now = System.currentTimeMillis()
        if (showTomorrow) now + 24L * 60 * 60 * 1000L else now
    }
    val items = remember(routines, routineLogs, targetDayMillis) {
        DailyLifeScheduleCalculator.buildDailyRoutineSchedule(routines, routineLogs, targetDayMillis)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("routine_timeline_back_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to routines")
            }
            Column {
                Text(text = "Daily Routine Timeline", style = MaterialTheme.typography.headlineSmall)
                Text(
                    text = ValidationUtils.formatDateMillis(targetDayMillis),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FilterChip(
                selected = !showTomorrow,
                onClick = { showTomorrow = false },
                label = { Text("Today") }
            )
            FilterChip(
                selected = showTomorrow,
                onClick = { showTomorrow = true },
                label = { Text("Tomorrow") }
            )
        }

        if (items.isEmpty()) {
            HealthcareCard {
                Text(
                    text = "No activities scheduled for this day",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "Add daily activities to see them laid out in a clear morning-to-night timeline.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items.forEachIndexed { index, item ->
                val isCompleted = item.matchingLog?.parsedStatus == RoutineLogStatus.COMPLETED
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Left visual timeline indicator
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.width(68.dp)
                    ) {
                        Text(
                            text = ValidationUtils.formatTime12Hour(item.routine.scheduledTime),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isCompleted) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant
                                )
                        )
                        if (index < items.lastIndex) {
                            Box(
                                modifier = Modifier
                                    .width(2.dp)
                                    .height(72.dp)
                                    .background(MaterialTheme.colorScheme.outlineVariant)
                            )
                        }
                    }

                    Box(modifier = Modifier.weight(1f)) {
                        RoutineTimelineRowCard(
                            item = item,
                            isPatientOwner = isPatientOwner && !showTomorrow,
                            isSubmitting = isSubmitting,
                            onMarkStatus = { status ->
                                onMarkStatus(item.routine, item.scheduledMillis, status)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RoutineTimelineRowCard(
    item: ScheduledRoutineItem,
    isPatientOwner: Boolean,
    isSubmitting: Boolean,
    onMarkStatus: (RoutineLogStatus) -> Unit
) {
    val status = item.matchingLog?.parsedStatus
    val isCompleted = status == RoutineLogStatus.COMPLETED
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isCompleted) {
                MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            }
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = iconForRoutineKey(item.routine.iconKey),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.routine.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "${ValidationUtils.formatTime12Hour(item.routine.scheduledTime)} • ${item.period.displayLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (status != null) {
                    StatusPill(
                        label = status.displayLabel,
                        containerColor = if (isCompleted) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer
                        },
                        contentColor = if (isCompleted) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        },
                        icon = if (isCompleted) Icons.Rounded.CheckCircle else Icons.Rounded.Schedule
                    )
                }
            }

            if (item.routine.description.isNotBlank()) {
                Text(
                    text = item.routine.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (isPatientOwner && !isCompleted) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { onMarkStatus(RoutineLogStatus.COMPLETED) },
                        enabled = !isSubmitting,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("routine_complete_btn_${item.routine.resolvedId}")
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Completed")
                    }
                    OutlinedButton(
                        onClick = { onMarkStatus(RoutineLogStatus.SNOOZED) },
                        enabled = !isSubmitting,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("routine_snooze_btn_${item.routine.resolvedId}")
                    ) {
                        Icon(Icons.Rounded.Snooze, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Snooze")
                    }
                }
            }
        }
    }
}

// =============================================================================
// Screen 7: Routine Completion History
// =============================================================================

@Composable
fun RoutineHistoryScreen(
    routineLogs: List<RoutineLog>,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val nowMillis = remember { System.currentTimeMillis() }
    val sevenDaysAgo = nowMillis - 7L * 24 * 60 * 60 * 1000L
    val completedToday = routineLogs.count { log ->
        val t = log.scheduledTime?.toDate()?.time ?: 0L
        log.parsedStatus == RoutineLogStatus.COMPLETED && DailyLifeScheduleCalculator.isSameDay(t, nowMillis)
    }
    val completedLast7 = routineLogs.count { log ->
        val t = log.scheduledTime?.toDate()?.time ?: 0L
        log.parsedStatus == RoutineLogStatus.COMPLETED && t >= sevenDaysAgo
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("routine_history_back_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to routines")
            }
            Text(text = "Routine History", style = MaterialTheme.typography.headlineSmall)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            HealthcareCard(modifier = Modifier.weight(1f)) {
                Text(text = "Completed Today", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(text = "$completedToday", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
            }
            HealthcareCard(modifier = Modifier.weight(1f)) {
                Text(text = "Last 7 Days", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(text = "$completedLast7", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
            }
        }

        if (routineLogs.isEmpty()) {
            HealthcareCard {
                Text(text = "No routine history recorded yet", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "As daily activities are marked completed or snoozed, the history will appear here.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            routineLogs.forEach { log ->
                val isCompleted = log.parsedStatus == RoutineLogStatus.COMPLETED
                HealthcareCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = log.routineTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Scheduled: ${ValidationUtils.formatDateTimeShort(log.scheduledTime)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (log.completedAt != null) {
                                Text(
                                    text = "Completed: ${ValidationUtils.formatDateTimeShort(log.completedAt)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        StatusPill(
                            label = log.parsedStatus.displayLabel,
                            containerColor = if (isCompleted) {
                                MaterialTheme.colorScheme.tertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.secondaryContainer
                            },
                            contentColor = if (isCompleted) {
                                MaterialTheme.colorScheme.onTertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            }
                        )
                    }
                }
            }
        }
    }
}

private fun formatDaysSummary(days: List<Int>): String {
    val sorted = days.distinct().sorted()
    return when {
        sorted.size == 7 -> "Every day"
        sorted == listOf(1, 2, 3, 4, 5) -> "Weekdays"
        sorted == listOf(6, 7) -> "Weekends"
        else -> sorted.joinToString(", ") { ValidationUtils.formatWeekdayShort(it) }
    }
}
