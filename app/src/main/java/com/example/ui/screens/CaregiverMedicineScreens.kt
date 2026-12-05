package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.CareNotification
import com.example.data.model.CareNotificationType
import com.example.data.model.CaregiverConnection
import com.example.data.model.MedicineFrequency
import com.example.data.model.MedicineItem
import com.example.data.model.UserProfile
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.HealthcareCard
import com.example.ui.components.PrimaryActionButton
import com.example.ui.components.SecondaryOutlinedButton
import com.example.ui.components.StatusPill
import com.example.utils.ValidationUtils
import com.example.viewmodel.MedicineUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CaregiverMedicinesHubScreen(
    caregiverProfile: UserProfile,
    activeConnection: CaregiverConnection?,
    uiState: MedicineUiState,
    onOpenConnections: () -> Unit,
    onUpdateScheduleByCaregiver: (
        medicine: MedicineItem,
        frequency: MedicineFrequency,
        reminderTimes: List<String>,
        selectedDays: List<Int>,
        endDateMillis: Long?,
        notes: String,
        isActive: Boolean,
        onComplete: () -> Unit
    ) -> Unit,
    onMarkNotificationRead: (CareNotification) -> Unit,
    onMarkAllRead: () -> Unit
) {
    if (activeConnection == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 540.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                EmptyStateCard(
                    icon = Icons.Rounded.Lock,
                    title = "Patient Consent Required",
                    message = "You can monitor a patient's medicine schedule, history, and missed-medicine alerts only after they approve your Family Connection."
                )
                PrimaryActionButton(
                    text = "Open Family Connections",
                    leadingIcon = Icons.Rounded.Groups,
                    onClick = onOpenConnections,
                    modifier = Modifier.testTag("caregiver_meds_goto_connections")
                )
            }
        }
        return
    }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var detailMedicineId by rememberSaveable { mutableStateOf<String?>(null) }
    var scheduleEditingMedicine by remember { mutableStateOf<MedicineItem?>(null) }

    val detailMedicine = remember(uiState.medicines, detailMedicineId) {
        uiState.medicines.firstOrNull { it.resolvedId == detailMedicineId }
    }

    if (scheduleEditingMedicine != null && activeConnection.canManageMedicineSchedules) {
        val target = scheduleEditingMedicine!!
        CaregiverScheduleEditorDialog(
            medicine = target,
            isSubmitting = uiState.isSubmitting,
            onDismiss = { scheduleEditingMedicine = null },
            onSave = { freq, times, days, endMillis, notes, active ->
                onUpdateScheduleByCaregiver(target, freq, times, days, endMillis, notes, active) {
                    scheduleEditingMedicine = null
                }
            }
        )
    }

    if (detailMedicine != null) {
        MedicineDetailScreen(
            medicine = detailMedicine,
            isPatientOwner = false,
            canCaregiverAdjustSchedule = activeConnection.canManageMedicineSchedules,
            isSubmitting = uiState.isSubmitting,
            onBack = { detailMedicineId = null },
            onEditFull = {},
            onOpenCaregiverScheduleEdit = { scheduleEditingMedicine = detailMedicine },
            onDelete = {}
        )
        return
    }

    val patientAlerts = remember(uiState.notifications, activeConnection.patientUid) {
        uiState.notifications.filter { it.patientUid == activeConnection.patientUid }
    }
    val unreadCount = patientAlerts.count { !it.isRead }

    Column(modifier = Modifier.fillMaxSize()) {
        PrimaryTabRow(
            selectedTabIndex = selectedTab,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Schedule") },
                modifier = Modifier.testTag("caregiver_med_tab_schedule")
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Medicines") },
                modifier = Modifier.testTag("caregiver_med_tab_list")
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                text = { Text("History") },
                modifier = Modifier.testTag("caregiver_med_tab_history")
            )
            Tab(
                selected = selectedTab == 3,
                onClick = { selectedTab = 3 },
                text = { Text(if (unreadCount > 0) "Alerts ($unreadCount)" else "Alerts") },
                modifier = Modifier.testTag("caregiver_med_tab_alerts")
            )
        }

        when (selectedTab) {
            0 -> MedicineScheduleListView(
                medicines = uiState.medicines,
                logs = uiState.logs,
                isSubmitting = uiState.isSubmitting,
                allowActions = false,
                onAddMedicine = null,
                onSelectMedicine = { med -> detailMedicineId = med.resolvedId },
                onRecordDoseAction = { _, _ -> }
            )

            1 -> PrescribedMedicinesListView(
                medicines = uiState.medicines,
                isPatientOwner = false,
                onAddMedicine = null,
                onSelectMedicine = { med -> detailMedicineId = med.resolvedId }
            )

            2 -> MedicineHistoryListView(
                logs = uiState.logs,
                headerSubtitle = "Real-time adherence history for ${activeConnection.patientName}. Missed and Not Taken doses are highlighted."
            )

            3 -> CaregiverNotificationsListView(
                patientName = activeConnection.patientName,
                notifications = patientAlerts,
                onMarkRead = onMarkNotificationRead,
                onMarkAllRead = onMarkAllRead
            )
        }
    }
}

@Composable
private fun CaregiverNotificationsListView(
    patientName: String,
    notifications: List<CareNotification>,
    onMarkRead: (CareNotification) -> Unit,
    onMarkAllRead: () -> Unit
) {
    val unreadCount = notifications.count { !it.isRead }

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
                        text = "$patientName's Medicine Alerts",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Receive real-time alerts when a medicine is missed, marked Not Taken, or when a schedule changes.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (unreadCount > 0) {
                        SecondaryOutlinedButton(
                            text = "Mark All Read ($unreadCount)",
                            leadingIcon = Icons.Rounded.DoneAll,
                            onClick = onMarkAllRead,
                            modifier = Modifier.testTag("caregiver_mark_all_read_button")
                        )
                    }
                }
            }

            if (notifications.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.NotificationsNone,
                        title = "No Medicine Alerts Yet",
                        message = "You are all caught up. Missed medicine, Not Taken, and schedule change alerts for $patientName will appear here."
                    )
                }
            } else {
                items(notifications, key = { it.resolvedId }) { notif ->
                    val isUrgent = notif.parsedType == CareNotificationType.MISSED_MEDICINE ||
                        notif.parsedType == CareNotificationType.NOT_TAKEN_MEDICINE
                    HealthcareCard(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .clickable { onMarkRead(notif) }
                            .testTag("caregiver_alert_${notif.resolvedId}"),
                        containerColor = if (!notif.isRead && isUrgent) {
                            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)
                        } else if (!notif.isRead) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        borderColor = if (!notif.isRead && isUrgent) {
                            MaterialTheme.colorScheme.error.copy(alpha = 0.4f)
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusPill(
                                label = notif.parsedType.displayLabel,
                                containerColor = if (isUrgent) {
                                    MaterialTheme.colorScheme.errorContainer
                                } else {
                                    MaterialTheme.colorScheme.secondaryContainer
                                },
                                contentColor = if (isUrgent) {
                                    MaterialTheme.colorScheme.onErrorContainer
                                } else {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                },
                                icon = if (isUrgent) Icons.Rounded.WarningAmber else null
                            )
                            Text(
                                text = if (notif.isRead) "Read" else "Unread",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (notif.isRead) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    MaterialTheme.colorScheme.primary
                                }
                            )
                        }
                        Text(
                            text = notif.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = notif.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = ValidationUtils.formatDateTimeShort(notif.createdAt),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
