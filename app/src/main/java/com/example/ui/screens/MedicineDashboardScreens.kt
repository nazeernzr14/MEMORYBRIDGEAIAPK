package com.example.ui.screens

import android.Manifest
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.DayPeriod
import com.example.data.model.MedicineFrequency
import com.example.data.model.MedicineItem
import com.example.data.model.MedicineLog
import com.example.data.model.MedicineLogStatus
import com.example.data.model.ReminderSettings
import com.example.data.model.ScheduledDoseItem
import com.example.data.model.UserProfile
import com.example.notifications.MedicineScheduleCalculator
import com.example.notifications.NotificationChannels
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.HealthcareCard
import com.example.ui.components.PrimaryActionButton
import com.example.ui.components.SecondaryOutlinedButton
import com.example.ui.components.StatusPill
import com.example.utils.ValidationUtils
import com.example.viewmodel.MedicineUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class PatientMedicineSubView {
    HUB,
    ADD,
    EDIT,
    DETAIL
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PatientMedicinesHubScreen(
    patientProfile: UserProfile,
    uiState: MedicineUiState,
    canScheduleExactAlarms: Boolean,
    onOpenExactAlarmSettings: () -> Unit,
    onResyncAlarms: () -> Unit,
    onSaveMedicine: (
        existing: MedicineItem?,
        medicineName: String,
        dosage: String,
        instructions: String,
        frequency: MedicineFrequency,
        reminderTimes: List<String>,
        selectedDays: List<Int>,
        startDateMillis: Long,
        endDateMillis: Long?,
        notes: String,
        isActive: Boolean,
        newPhotoUri: Uri?,
        removeExistingPhoto: Boolean,
        onComplete: () -> Unit
    ) -> Unit,
    onDeleteMedicine: (MedicineItem, () -> Unit) -> Unit,
    onRecordDoseAction: (ScheduledDoseItem, MedicineLogStatus) -> Unit,
    onSaveReminderSettings: (ReminderSettings) -> Unit,
    onShowMessage: (String) -> Unit
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var subView by rememberSaveable { mutableStateOf(PatientMedicineSubView.HUB) }
    var activeMedicineId by rememberSaveable { mutableStateOf<String?>(null) }

    val activeMedicine = remember(uiState.medicines, activeMedicineId) {
        uiState.medicines.firstOrNull { it.resolvedId == activeMedicineId }
    }

    when (subView) {
        PatientMedicineSubView.ADD -> {
            MedicineEditorScreen(
                existing = null,
                isSubmitting = uiState.isSubmitting,
                uploadProgress = uiState.uploadProgress,
                onBack = { subView = PatientMedicineSubView.HUB },
                onSave = { name, dosage, instr, freq, times, days, start, end, notes, active, uri, remove ->
                    onSaveMedicine(
                        null, name, dosage, instr, freq, times, days, start, end, notes, active, uri, remove
                    ) { subView = PatientMedicineSubView.HUB }
                }
            )
            return
        }

        PatientMedicineSubView.EDIT -> {
            if (activeMedicine == null) {
                subView = PatientMedicineSubView.HUB
            } else {
                MedicineEditorScreen(
                    existing = activeMedicine,
                    isSubmitting = uiState.isSubmitting,
                    uploadProgress = uiState.uploadProgress,
                    onBack = { subView = PatientMedicineSubView.DETAIL },
                    onSave = { name, dosage, instr, freq, times, days, start, end, notes, active, uri, remove ->
                        onSaveMedicine(
                            activeMedicine, name, dosage, instr, freq, times, days, start, end, notes, active, uri, remove
                        ) { subView = PatientMedicineSubView.DETAIL }
                    }
                )
                return
            }
        }

        PatientMedicineSubView.DETAIL -> {
            if (activeMedicine == null) {
                subView = PatientMedicineSubView.HUB
            } else {
                MedicineDetailScreen(
                    medicine = activeMedicine,
                    isPatientOwner = true,
                    canCaregiverAdjustSchedule = false,
                    isSubmitting = uiState.isSubmitting,
                    onBack = { subView = PatientMedicineSubView.HUB },
                    onEditFull = { subView = PatientMedicineSubView.EDIT },
                    onOpenCaregiverScheduleEdit = {},
                    onDelete = {
                        onDeleteMedicine(activeMedicine) {
                            activeMedicineId = null
                            subView = PatientMedicineSubView.HUB
                        }
                    }
                )
                return
            }
        }

        PatientMedicineSubView.HUB -> Unit
    }

    Column(modifier = Modifier.fillMaxSize()) {
        PrimaryTabRow(
            selectedTabIndex = selectedTab,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Schedule") },
                modifier = Modifier.testTag("patient_med_tab_schedule")
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Medicines") },
                modifier = Modifier.testTag("patient_med_tab_list")
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                text = { Text("History") },
                modifier = Modifier.testTag("patient_med_tab_history")
            )
            Tab(
                selected = selectedTab == 3,
                onClick = { selectedTab = 3 },
                text = { Text("Settings") },
                modifier = Modifier.testTag("patient_med_tab_settings")
            )
        }

        when (selectedTab) {
            0 -> MedicineScheduleListView(
                medicines = uiState.medicines,
                logs = uiState.logs,
                isSubmitting = uiState.isSubmitting,
                allowActions = true,
                onAddMedicine = { subView = PatientMedicineSubView.ADD },
                onSelectMedicine = { med ->
                    activeMedicineId = med.resolvedId
                    subView = PatientMedicineSubView.DETAIL
                },
                onRecordDoseAction = onRecordDoseAction
            )

            1 -> PrescribedMedicinesListView(
                medicines = uiState.medicines,
                isPatientOwner = true,
                onAddMedicine = { subView = PatientMedicineSubView.ADD },
                onSelectMedicine = { med ->
                    activeMedicineId = med.resolvedId
                    subView = PatientMedicineSubView.DETAIL
                }
            )

            2 -> MedicineHistoryListView(
                logs = uiState.logs,
                headerSubtitle = "Every Taken, Remind Me Later, Not Taken, and Missed medicine record is saved for you and your approved caregivers."
            )

            3 -> PatientReminderSettingsView(
                settings = uiState.reminderSettings,
                scheduledAlarmCount = uiState.scheduledAlarmCount,
                canScheduleExactAlarms = canScheduleExactAlarms,
                isSubmitting = uiState.isSubmitting,
                onOpenExactAlarmSettings = onOpenExactAlarmSettings,
                onResyncAlarms = onResyncAlarms,
                onSaveSettings = onSaveReminderSettings,
                onShowMessage = onShowMessage
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MedicineScheduleListView(
    medicines: List<MedicineItem>,
    logs: List<MedicineLog>,
    isSubmitting: Boolean,
    allowActions: Boolean,
    onAddMedicine: (() -> Unit)?,
    onSelectMedicine: (MedicineItem) -> Unit,
    onRecordDoseAction: (ScheduledDoseItem, MedicineLogStatus) -> Unit
) {
    var dayOffset by rememberSaveable { mutableIntStateOf(0) }
    val todayMillis = remember { System.currentTimeMillis() }
    val selectedDayMillis = remember(todayMillis, dayOffset) {
        MedicineScheduleCalculator.addDays(todayMillis, dayOffset)
    }
    val doses = remember(medicines, logs, selectedDayMillis) {
        MedicineScheduleCalculator.buildScheduleForDate(
            medicines = medicines,
            logs = logs,
            dayReferenceMillis = selectedDayMillis
        )
    }
    val grouped = remember(doses) {
        MedicineScheduleCalculator.groupByDayPeriod(doses)
    }
    val selectedDateLabel = remember(selectedDayMillis) {
        SimpleDateFormat("EEEE, MMMM d", Locale.getDefault()).format(Date(selectedDayMillis))
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (dayOffset == 0) "Today's Medicine Schedule" else "Upcoming Medicine Schedule",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = selectedDateLabel,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val dayChoices = listOf(0 to "Today", 1 to "Tomorrow", 2 to "+2 Days", 3 to "+3 Days")
                        dayChoices.forEach { (offset, label) ->
                            FilterChip(
                                selected = dayOffset == offset,
                                onClick = { dayOffset = offset },
                                label = { Text(label) },
                                modifier = Modifier.testTag("schedule_day_chip_$offset")
                            )
                        }
                    }
                    if (onAddMedicine != null) {
                        PrimaryActionButton(
                            text = "Add New Medicine",
                            leadingIcon = Icons.Rounded.Add,
                            onClick = onAddMedicine,
                            modifier = Modifier.testTag("schedule_add_medicine_button")
                        )
                    }
                }
            }

            if (doses.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.Medication,
                        title = if (medicines.isEmpty()) "No Medicines Added Yet" else "No Medicines Scheduled for This Day",
                        message = if (medicines.isEmpty()) {
                            "Add your prescribed medicines with their dosage and reminder times to begin receiving daily reminders."
                        } else {
                            "No active medicines are scheduled for $selectedDateLabel."
                        }
                    )
                }
            } else {
                DayPeriod.entries.forEach { period ->
                    val periodDoses = grouped[period].orEmpty()
                    if (periodDoses.isNotEmpty()) {
                        item(key = "header_${period.name}") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = period.displayLabel,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Text(
                                    text = period.rangeDescription,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        items(periodDoses, key = { it.deterministicLogId }) { dose ->
                            ScheduledDoseCard(
                                dose = dose,
                                showActionButtons = allowActions && dayOffset == 0,
                                isSubmitting = isSubmitting,
                                onOpenMedicine = { onSelectMedicine(dose.medicine) },
                                onTaken = { onRecordDoseAction(dose, MedicineLogStatus.TAKEN) },
                                onSnooze = { onRecordDoseAction(dose, MedicineLogStatus.SNOOZED) },
                                onNotTaken = { onRecordDoseAction(dose, MedicineLogStatus.NOT_TAKEN) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScheduledDoseCard(
    dose: ScheduledDoseItem,
    showActionButtons: Boolean,
    isSubmitting: Boolean,
    onOpenMedicine: () -> Unit,
    onTaken: () -> Unit,
    onSnooze: () -> Unit,
    onNotTaken: () -> Unit
) {
    val status = dose.matchingLog?.parsedStatus
    HealthcareCard(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onOpenMedicine)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (dose.medicine.imageUrl.isNotBlank()) {
                AsyncImage(
                    model = dose.medicine.imageUrl,
                    contentDescription = "${dose.medicine.medicineName} photo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(14.dp))
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Medication,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = ValidationUtils.formatTime12Hour(dose.timeToken),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    MedicineStatusBadge(status = status)
                }
                Text(
                    text = dose.medicine.medicineName,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = dose.medicine.dosage,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (dose.medicine.instructions.isNotBlank()) {
                    Text(
                        text = dose.medicine.instructions,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (showActionButtons) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PrimaryActionButton(
                    text = if (status == MedicineLogStatus.TAKEN) "Confirmed Taken" else "Taken",
                    leadingIcon = Icons.Rounded.CheckCircle,
                    enabled = !isSubmitting && status != MedicineLogStatus.TAKEN,
                    onClick = onTaken,
                    modifier = Modifier.testTag("dose_taken_${dose.deterministicLogId}")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SecondaryOutlinedButton(
                        text = "Remind Later",
                        leadingIcon = Icons.Rounded.Snooze,
                        enabled = !isSubmitting,
                        onClick = onSnooze,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("dose_snooze_${dose.deterministicLogId}")
                    )
                    SecondaryOutlinedButton(
                        text = "Not Taken",
                        leadingIcon = Icons.Rounded.Close,
                        contentColor = MaterialTheme.colorScheme.error,
                        enabled = !isSubmitting && status != MedicineLogStatus.NOT_TAKEN,
                        onClick = onNotTaken,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("dose_not_taken_${dose.deterministicLogId}")
                    )
                }
            }
        }
    }
}

@Composable
fun PrescribedMedicinesListView(
    medicines: List<MedicineItem>,
    isPatientOwner: Boolean,
    onAddMedicine: (() -> Unit)?,
    onSelectMedicine: (MedicineItem) -> Unit
) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Prescribed Medicines (${medicines.size})",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (onAddMedicine != null && isPatientOwner) {
                        PrimaryActionButton(
                            text = "Add Medicine",
                            leadingIcon = Icons.Rounded.Add,
                            onClick = onAddMedicine,
                            modifier = Modifier.testTag("list_add_medicine_button")
                        )
                    }
                }
            }

            if (medicines.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.Medication,
                        title = "No Prescribed Medicines Recorded",
                        message = if (isPatientOwner) {
                            "Tap Add Medicine above to enter a prescribed medicine, dosage, instructions, and reminder times."
                        } else {
                            "The patient has not recorded any prescribed medicines yet."
                        }
                    )
                }
            } else {
                items(medicines, key = { it.resolvedId }) { med ->
                    HealthcareCard(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .clickable { onSelectMedicine(med) }
                            .testTag("medicine_card_${med.resolvedId}")
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (med.imageUrl.isNotBlank()) {
                                AsyncImage(
                                    model = med.imageUrl,
                                    contentDescription = "${med.medicineName} photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(60.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(60.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Medication,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = med.medicineName,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${med.dosage} • ${med.parsedFrequency.displayLabel}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = med.reminderTimes.joinToString(", ") {
                                        ValidationUtils.formatTime12Hour(it)
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusPill(
                                label = if (med.isActive) "Active" else "Paused",
                                containerColor = if (med.isActive) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                contentColor = if (med.isActive) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MedicineHistoryListView(
    logs: List<MedicineLog>,
    headerSubtitle: String
) {
    var rangeFilter by rememberSaveable { mutableIntStateOf(1) } // 0 = Today, 1 = Last 7 Days, 2 = All
    val nowMillis = remember { System.currentTimeMillis() }
    val filteredLogs = remember(logs, rangeFilter, nowMillis) {
        val startCutoff = when (rangeFilter) {
            0 -> MedicineScheduleCalculator.startOfDayMillis(nowMillis)
            1 -> MedicineScheduleCalculator.startOfDayMillis(
                MedicineScheduleCalculator.addDays(nowMillis, -6)
            )
            else -> 0L
        }
        logs.filter { log ->
            val time = log.scheduledTime?.toDate()?.time ?: log.createdAt?.toDate()?.time ?: 0L
            time >= startCutoff
        }
    }

    val takenCount = filteredLogs.count { it.parsedStatus == MedicineLogStatus.TAKEN }
    val missedCount = filteredLogs.count { it.parsedStatus == MedicineLogStatus.MISSED }
    val notTakenCount = filteredLogs.count { it.parsedStatus == MedicineLogStatus.NOT_TAKEN }
    val snoozedCount = filteredLogs.count { it.parsedStatus == MedicineLogStatus.SNOOZED }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Medicine History",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = headerSubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = rangeFilter == 0,
                            onClick = { rangeFilter = 0 },
                            label = { Text("Today") },
                            modifier = Modifier.testTag("history_filter_today")
                        )
                        FilterChip(
                            selected = rangeFilter == 1,
                            onClick = { rangeFilter = 1 },
                            label = { Text("Last 7 Days") },
                            modifier = Modifier.testTag("history_filter_week")
                        )
                        FilterChip(
                            selected = rangeFilter == 2,
                            onClick = { rangeFilter = 2 },
                            label = { Text("All History") },
                            modifier = Modifier.testTag("history_filter_all")
                        )
                    }
                }
            }

            item {
                HealthcareCard {
                    Text(
                        text = "Summary",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        HistoryStatCell("Taken", takenCount, MaterialTheme.colorScheme.primary)
                        HistoryStatCell("Snoozed", snoozedCount, MaterialTheme.colorScheme.secondary)
                        HistoryStatCell("Not Taken", notTakenCount, MaterialTheme.colorScheme.error)
                        HistoryStatCell("Missed", missedCount, MaterialTheme.colorScheme.error)
                    }
                }
            }

            if (filteredLogs.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.History,
                        title = "No History Entries Yet",
                        message = "Responses to medicine reminders (Taken, Remind Me Later, Not Taken, or Missed) will appear here in real time."
                    )
                }
            } else {
                items(filteredLogs, key = { it.resolvedId }) { log ->
                    val isAlert = log.parsedStatus == MedicineLogStatus.MISSED ||
                        log.parsedStatus == MedicineLogStatus.NOT_TAKEN
                    HealthcareCard(
                        containerColor = if (isAlert) {
                            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        borderColor = if (isAlert) {
                            MaterialTheme.colorScheme.error.copy(alpha = 0.35f)
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = log.medicineName,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            MedicineStatusBadge(status = log.parsedStatus)
                        }
                        Text(
                            text = "${log.dosage} • Scheduled: ${ValidationUtils.formatDateTimeShort(log.scheduledTime)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Recorded: ${ValidationUtils.formatDateTimeShort(log.responseTime)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (log.notes.isNotBlank()) {
                            Text(
                                text = log.notes,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PatientReminderSettingsView(
    settings: ReminderSettings,
    scheduledAlarmCount: Int,
    canScheduleExactAlarms: Boolean,
    isSubmitting: Boolean,
    onOpenExactAlarmSettings: () -> Unit,
    onResyncAlarms: () -> Unit,
    onSaveSettings: (ReminderSettings) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var notificationsGranted by remember {
        mutableStateOf(NotificationChannels.isNotificationPermissionGranted(context))
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        notificationsGranted = granted && NotificationChannels.isNotificationPermissionGranted(context)
        onShowMessage(
            if (notificationsGranted) "Notification permission granted."
            else "Notifications are disabled. Enable them in Android Settings to hear medicine reminders."
        )
    }

    var snoozeMinutes by remember(settings) { mutableIntStateOf(settings.snoozeMinutes) }
    var graceMinutes by remember(settings) { mutableIntStateOf(settings.missedGraceMinutes) }
    var notifyMissed by remember(settings) { mutableStateOf(settings.notifyCaregiverOnMissed) }
    var notifyNotTaken by remember(settings) { mutableStateOf(settings.notifyCaregiverOnNotTaken) }
    var notifySchedule by remember(settings) { mutableStateOf(settings.notifyCaregiverOnScheduleChange) }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Text(
                    text = "Reminder & Alert Settings",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            // Android Permissions & Alarm Engine Status
            item {
                HealthcareCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Alarm,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Android Alarm & Notification Status",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    StatusPill(
                        label = if (notificationsGranted) "Notifications Enabled" else "Notifications Permission Needed",
                        containerColor = if (notificationsGranted) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.errorContainer
                        },
                        contentColor = if (notificationsGranted) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onErrorContainer
                        },
                        icon = Icons.Rounded.NotificationsActive
                    )
                    if (!notificationsGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        PrimaryActionButton(
                            text = "Allow Medicine Notifications",
                            leadingIcon = Icons.Rounded.NotificationsActive,
                            onClick = { permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                            modifier = Modifier.testTag("settings_request_notif_permission")
                        )
                    }

                    StatusPill(
                        label = if (canScheduleExactAlarms) {
                            "Exact Alarms Permitted ($scheduledAlarmCount active)"
                        } else {
                            "Using Inexact Fallback Alarms ($scheduledAlarmCount active)"
                        },
                        containerColor = if (canScheduleExactAlarms) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.errorContainer
                        },
                        contentColor = if (canScheduleExactAlarms) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onErrorContainer
                        },
                        icon = Icons.Rounded.AccessTime
                    )
                    if (!canScheduleExactAlarms && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        SecondaryOutlinedButton(
                            text = "Enable Exact Alarms in Android Settings",
                            leadingIcon = Icons.Rounded.Settings,
                            onClick = onOpenExactAlarmSettings,
                            modifier = Modifier.testTag("settings_open_exact_alarm")
                        )
                    }
                    SecondaryOutlinedButton(
                        text = "Refresh Scheduled Reminders",
                        leadingIcon = Icons.Rounded.Refresh,
                        onClick = onResyncAlarms,
                        modifier = Modifier.testTag("settings_resync_alarms_button")
                    )
                }
            }

            // Snooze & Missed Grace Window
            item {
                HealthcareCard {
                    Text(
                        text = "Snooze & Missed Reminder Timing",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Remind Me Later Interval",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(5, 10, 15, 30).forEach { mins ->
                            FilterChip(
                                selected = snoozeMinutes == mins,
                                onClick = { snoozeMinutes = mins },
                                label = { Text("$mins min") }
                            )
                        }
                    }
                    Text(
                        text = "Mark Missed After No Response",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(15, 30, 60).forEach { mins ->
                            FilterChip(
                                selected = graceMinutes == mins,
                                onClick = { graceMinutes = mins },
                                label = { Text("$mins min") }
                            )
                        }
                    }
                }
            }

            // Caregiver Notification Preferences
            item {
                HealthcareCard {
                    Text(
                        text = "Caregiver Notifications",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Choose which medicine alerts are shared with your approved caregivers.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    SettingToggleRow(
                        title = "Notify on Missed Medicine",
                        subtitle = "Alert caregivers if no response is recorded after $graceMinutes minutes.",
                        checked = notifyMissed,
                        onCheckedChange = { notifyMissed = it }
                    )
                    SettingToggleRow(
                        title = "Notify on Not Taken",
                        subtitle = "Alert caregivers when you tap Not Taken on a reminder.",
                        checked = notifyNotTaken,
                        onCheckedChange = { notifyNotTaken = it }
                    )
                    SettingToggleRow(
                        title = "Notify on Schedule Changes",
                        subtitle = "Inform caregivers when reminder times or active status change.",
                        checked = notifySchedule,
                        onCheckedChange = { notifySchedule = it }
                    )
                    PrimaryActionButton(
                        text = "Save Reminder Preferences",
                        isLoading = isSubmitting,
                        onClick = {
                            onSaveSettings(
                                settings.copy(
                                    snoozeMinutes = snoozeMinutes,
                                    missedGraceMinutes = graceMinutes,
                                    notifyCaregiverOnMissed = notifyMissed,
                                    notifyCaregiverOnNotTaken = notifyNotTaken,
                                    notifyCaregiverOnScheduleChange = notifySchedule
                                )
                            )
                        },
                        modifier = Modifier.testTag("save_reminder_settings_button")
                    )
                }
            }

            // Transparent Android Background Restriction Disclosure
            item {
                HealthcareCard(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f),
                    borderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.3f)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Important Android Reminder Notice",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "• Reminders automatically reschedule after device restarts, timezone changes, and app updates.\n" +
                                    "• Android cannot deliver reminders while the phone is powered off or if the app is manually Force Stopped in Android Settings.\n" +
                                    "• Aggressive manufacturer battery savers may delay inexact reminders unless Exact Alarms are enabled.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MedicineStatusBadge(status: MedicineLogStatus?) {
    val (label, container, content) = when (status) {
        MedicineLogStatus.TAKEN -> Triple(
            "Taken",
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer
        )
        MedicineLogStatus.SNOOZED -> Triple(
            "Snoozed",
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer
        )
        MedicineLogStatus.NOT_TAKEN -> Triple(
            "Not Taken",
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer
        )
        MedicineLogStatus.MISSED -> Triple(
            "Missed",
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer
        )
        null -> Triple(
            "Scheduled",
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    StatusPill(label = label, containerColor = container, contentColor = content)
}

@Composable
private fun HistoryStatCell(
    label: String,
    count: Int,
    accent: androidx.compose.ui.graphics.Color
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = accent
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
