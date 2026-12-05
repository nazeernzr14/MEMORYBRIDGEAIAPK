package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.CalendarEvent
import com.example.data.model.CaregiverConnection
import com.example.data.model.DailyRoutine
import com.example.data.model.DiaryEntry
import com.example.data.model.PresetRoutine
import com.example.data.model.UserProfile
import com.example.ui.components.HealthcareCard
import com.example.viewmodel.DailyLifeUiState
import com.example.viewmodel.DailyLifeViewModel

private sealed interface DailySubScreen {
    data object Root : DailySubScreen
    data class AddEditDiary(val existing: DiaryEntry?) : DailySubScreen
    data class DiaryDetails(val entryId: String) : DailySubScreen
    data class AddEditRoutine(val existing: DailyRoutine?, val preset: PresetRoutine?) : DailySubScreen
    data object RoutineTimeline : DailySubScreen
    data object RoutineHistory : DailySubScreen
    data object MoodHistory : DailySubScreen
    data class AddEditEvent(val existing: CalendarEvent?, val initialDateMillis: Long) : DailySubScreen
    data class EventDetails(val eventId: String) : DailySubScreen
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PatientDailyLifeHubScreen(
    profile: UserProfile,
    consentedCaregiverUids: List<String>,
    uiState: DailyLifeUiState,
    dailyLifeViewModel: DailyLifeViewModel,
    contentPadding: PaddingValues
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var subScreen by remember { mutableStateOf<DailySubScreen>(DailySubScreen.Root) }
    val tabs = listOf("Routines", "Diary", "Mood", "Calendar")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (subScreen == DailySubScreen.Root) {
            PrimaryTabRow(
                selectedTabIndex = selectedTab,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
            ) {
                tabs.forEachIndexed { index, label ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = {
                            selectedTab = index
                            dailyLifeViewModel.clearMessages()
                        },
                        text = { Text(label) },
                        modifier = Modifier.testTag("patient_daily_tab_${label.lowercase()}")
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            DailyLifeFeedbackBanners(
                errorMessage = uiState.errorMessage,
                statusMessage = uiState.statusMessage,
                onDismiss = dailyLifeViewModel::clearMessages
            )

            when (val current = subScreen) {
                DailySubScreen.Root -> when (selectedTab) {
                    0 -> DailyRoutineListScreen(
                        routines = uiState.routines,
                        routineLogs = uiState.routineLogs,
                        isPatientOwner = true,
                        isSubmitting = uiState.isSubmitting,
                        onAddRoutine = { preset -> subScreen = DailySubScreen.AddEditRoutine(null, preset) },
                        onEditRoutine = { routine -> subScreen = DailySubScreen.AddEditRoutine(routine, null) },
                        onDeleteRoutine = { routine -> dailyLifeViewModel.deleteRoutine(routine) {} },
                        onMarkStatus = { routine, millis, status ->
                            dailyLifeViewModel.markRoutineStatus(routine, millis, status)
                        },
                        onOpenTimeline = { subScreen = DailySubScreen.RoutineTimeline },
                        onOpenHistory = { subScreen = DailySubScreen.RoutineHistory }
                    )

                    1 -> PersonalDiaryListScreen(
                        entries = uiState.diaryEntries,
                        isPatientOwner = true,
                        patientName = profile.fullName,
                        onAddEntry = { subScreen = DailySubScreen.AddEditDiary(null) },
                        onSelectEntry = { entry -> subScreen = DailySubScreen.DiaryDetails(entry.resolvedId) }
                    )

                    2 -> MoodTrackerScreen(
                        moodRecords = uiState.moodRecords,
                        isSubmitting = uiState.isSubmitting,
                        onSaveMood = { mood, note, privacy ->
                            dailyLifeViewModel.saveMoodRecord(mood, note, privacy) {}
                        },
                        onOpenHistory = { subScreen = DailySubScreen.MoodHistory }
                    )

                    else -> CalendarOverviewScreen(
                        events = uiState.events,
                        onAddEvent = { dateMillis ->
                            subScreen = DailySubScreen.AddEditEvent(null, dateMillis)
                        },
                        onSelectEvent = { evt ->
                            subScreen = DailySubScreen.EventDetails(evt.resolvedId)
                        }
                    )
                }

                is DailySubScreen.AddEditDiary -> AddEditDiaryEntryScreen(
                    existing = current.existing,
                    isSubmitting = uiState.isSubmitting,
                    uploadProgress = uiState.uploadProgress,
                    onBack = { subScreen = DailySubScreen.Root },
                    onSave = { title, content, dateMillis, privacy, keptUrls, keptPaths, removedPaths, newUris ->
                        dailyLifeViewModel.saveDiaryEntry(
                            existing = current.existing,
                            title = title,
                            content = content,
                            entryDateMillis = dateMillis,
                            privacy = privacy,
                            keptPhotoUrls = keptUrls,
                            keptStoragePaths = keptPaths,
                            removedStoragePaths = removedPaths,
                            newPhotoUris = newUris,
                            onSuccess = { entryId -> subScreen = DailySubScreen.DiaryDetails(entryId) }
                        )
                    }
                )

                is DailySubScreen.DiaryDetails -> {
                    val liveEntry = uiState.diaryEntries.firstOrNull { it.resolvedId == current.entryId }
                    if (liveEntry == null) {
                        subScreen = DailySubScreen.Root
                    } else {
                        DiaryDetailsScreen(
                            entry = liveEntry,
                            isPatientOwner = true,
                            isSubmitting = uiState.isSubmitting,
                            onBack = { subScreen = DailySubScreen.Root },
                            onEdit = { subScreen = DailySubScreen.AddEditDiary(liveEntry) },
                            onTogglePrivacy = { nextPrivacy ->
                                dailyLifeViewModel.updateDiaryPrivacy(liveEntry, nextPrivacy)
                            },
                            onDelete = {
                                dailyLifeViewModel.deleteDiaryEntry(liveEntry) {
                                    subScreen = DailySubScreen.Root
                                }
                            }
                        )
                    }
                }

                is DailySubScreen.AddEditRoutine -> AddEditRoutineScreen(
                    existing = current.existing,
                    preset = current.preset,
                    isSubmitting = uiState.isSubmitting,
                    onBack = { subScreen = DailySubScreen.Root },
                    onSave = { title, desc, iconKey, time, days, active ->
                        dailyLifeViewModel.saveRoutine(
                            existing = current.existing,
                            title = title,
                            description = desc,
                            iconKey = iconKey,
                            scheduledTime = time,
                            recurringDays = days,
                            isActive = active,
                            onSuccess = { subScreen = DailySubScreen.Root }
                        )
                    }
                )

                DailySubScreen.RoutineTimeline -> RoutineTimelineScreen(
                    routines = uiState.routines,
                    routineLogs = uiState.routineLogs,
                    isPatientOwner = true,
                    isSubmitting = uiState.isSubmitting,
                    onBack = { subScreen = DailySubScreen.Root },
                    onMarkStatus = { routine, millis, status ->
                        dailyLifeViewModel.markRoutineStatus(routine, millis, status)
                    }
                )

                DailySubScreen.RoutineHistory -> RoutineHistoryScreen(
                    routineLogs = uiState.routineLogs,
                    onBack = { subScreen = DailySubScreen.Root }
                )

                DailySubScreen.MoodHistory -> MoodHistoryScreen(
                    moodRecords = uiState.moodRecords,
                    isPatientOwner = true,
                    patientName = profile.fullName,
                    isSubmitting = uiState.isSubmitting,
                    onBack = { subScreen = DailySubScreen.Root },
                    onTogglePrivacy = { record, nextPrivacy ->
                        dailyLifeViewModel.updateMoodPrivacy(record, nextPrivacy)
                    },
                    onDeleteRecord = { record ->
                        dailyLifeViewModel.deleteMoodRecord(record)
                    }
                )

                is DailySubScreen.AddEditEvent -> AddEditEventScreen(
                    existing = current.existing,
                    initialDateMillis = current.initialDateMillis,
                    isSubmitting = uiState.isSubmitting,
                    onBack = { subScreen = DailySubScreen.Root },
                    onSave = { title, desc, category, dateMillis, startTime, endTime, location, reminderMins ->
                        dailyLifeViewModel.saveEvent(
                            existing = current.existing,
                            title = title,
                            description = desc,
                            category = category,
                            eventDateMillis = dateMillis,
                            startTime = startTime,
                            endTime = endTime,
                            location = location,
                            reminderMinutesBefore = reminderMins,
                            actorUid = profile.uid,
                            actorName = profile.fullName,
                            consentedCaregiverUids = consentedCaregiverUids,
                            onSuccess = { eventId -> subScreen = DailySubScreen.EventDetails(eventId) }
                        )
                    }
                )

                is DailySubScreen.EventDetails -> {
                    val liveEvent = uiState.events.firstOrNull { it.resolvedId == current.eventId }
                    if (liveEvent == null) {
                        subScreen = DailySubScreen.Root
                    } else {
                        EventDetailsScreen(
                            event = liveEvent,
                            canEditOrDelete = true,
                            isSubmitting = uiState.isSubmitting,
                            onBack = { subScreen = DailySubScreen.Root },
                            onEdit = {
                                subScreen = DailySubScreen.AddEditEvent(
                                    existing = liveEvent,
                                    initialDateMillis = liveEvent.eventDate?.toDate()?.time
                                        ?: System.currentTimeMillis()
                                )
                            },
                            onDelete = {
                                dailyLifeViewModel.deleteEvent(liveEvent) {
                                    subScreen = DailySubScreen.Root
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CaregiverDailyLifeHubScreen(
    caregiverProfile: UserProfile,
    activeConnection: CaregiverConnection?,
    uiState: DailyLifeUiState,
    dailyLifeViewModel: DailyLifeViewModel,
    contentPadding: PaddingValues
) {
    if (activeConnection == null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            HealthcareCard {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Connect With a Patient First",
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = "Once your patient approves your family connection, you will be able to view their daily routines, shared diary entries, shared mood check-ins, and shared calendar here.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        return
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var subScreen by remember { mutableStateOf<DailySubScreen>(DailySubScreen.Root) }
    val tabs = listOf("Routines", "Shared Diary", "Shared Mood", "Calendar")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (subScreen == DailySubScreen.Root) {
            PrimaryTabRow(
                selectedTabIndex = selectedTab,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
            ) {
                tabs.forEachIndexed { index, label ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = {
                            selectedTab = index
                            dailyLifeViewModel.clearMessages()
                        },
                        text = { Text(label) },
                        modifier = Modifier.testTag("caregiver_daily_tab_$index")
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            DailyLifeFeedbackBanners(
                errorMessage = uiState.errorMessage,
                statusMessage = uiState.statusMessage,
                onDismiss = dailyLifeViewModel::clearMessages
            )

            when (val current = subScreen) {
                DailySubScreen.Root -> when (selectedTab) {
                    0 -> DailyRoutineListScreen(
                        routines = uiState.routines,
                        routineLogs = uiState.routineLogs,
                        isPatientOwner = false,
                        isSubmitting = uiState.isSubmitting,
                        onAddRoutine = {},
                        onEditRoutine = {},
                        onDeleteRoutine = {},
                        onMarkStatus = { _, _, _ -> },
                        onOpenTimeline = { subScreen = DailySubScreen.RoutineTimeline },
                        onOpenHistory = { subScreen = DailySubScreen.RoutineHistory }
                    )

                    1 -> PersonalDiaryListScreen(
                        entries = uiState.diaryEntries,
                        isPatientOwner = false,
                        patientName = activeConnection.patientName,
                        onAddEntry = {},
                        onSelectEntry = { entry -> subScreen = DailySubScreen.DiaryDetails(entry.resolvedId) }
                    )

                    2 -> MoodHistoryScreen(
                        moodRecords = uiState.moodRecords,
                        isPatientOwner = false,
                        patientName = activeConnection.patientName,
                        isSubmitting = uiState.isSubmitting,
                        onBack = null,
                        onTogglePrivacy = null,
                        onDeleteRecord = null
                    )

                    else -> CalendarOverviewScreen(
                        events = uiState.events,
                        onAddEvent = { dateMillis ->
                            subScreen = DailySubScreen.AddEditEvent(null, dateMillis)
                        },
                        onSelectEvent = { evt ->
                            subScreen = DailySubScreen.EventDetails(evt.resolvedId)
                        }
                    )
                }

                is DailySubScreen.DiaryDetails -> {
                    val liveEntry = uiState.diaryEntries.firstOrNull { it.resolvedId == current.entryId }
                    if (liveEntry == null) {
                        subScreen = DailySubScreen.Root
                    } else {
                        DiaryDetailsScreen(
                            entry = liveEntry,
                            isPatientOwner = false,
                            isSubmitting = uiState.isSubmitting,
                            onBack = { subScreen = DailySubScreen.Root },
                            onEdit = {},
                            onTogglePrivacy = {},
                            onDelete = {}
                        )
                    }
                }

                DailySubScreen.RoutineTimeline -> RoutineTimelineScreen(
                    routines = uiState.routines,
                    routineLogs = uiState.routineLogs,
                    isPatientOwner = false,
                    isSubmitting = uiState.isSubmitting,
                    onBack = { subScreen = DailySubScreen.Root },
                    onMarkStatus = { _, _, _ -> }
                )

                DailySubScreen.RoutineHistory -> RoutineHistoryScreen(
                    routineLogs = uiState.routineLogs,
                    onBack = { subScreen = DailySubScreen.Root }
                )

                is DailySubScreen.AddEditEvent -> AddEditEventScreen(
                    existing = current.existing,
                    initialDateMillis = current.initialDateMillis,
                    isSubmitting = uiState.isSubmitting,
                    onBack = { subScreen = DailySubScreen.Root },
                    onSave = { title, desc, category, dateMillis, startTime, endTime, location, reminderMins ->
                        dailyLifeViewModel.saveEvent(
                            existing = current.existing,
                            title = title,
                            description = desc,
                            category = category,
                            eventDateMillis = dateMillis,
                            startTime = startTime,
                            endTime = endTime,
                            location = location,
                            reminderMinutesBefore = reminderMins,
                            actorUid = caregiverProfile.uid,
                            actorName = caregiverProfile.fullName,
                            consentedCaregiverUids = emptyList(),
                            onSuccess = { eventId -> subScreen = DailySubScreen.EventDetails(eventId) }
                        )
                    }
                )

                is DailySubScreen.EventDetails -> {
                    val liveEvent = uiState.events.firstOrNull { it.resolvedId == current.eventId }
                    if (liveEvent == null) {
                        subScreen = DailySubScreen.Root
                    } else {
                        val canManageOwnEvent = liveEvent.createdBy == caregiverProfile.uid
                        EventDetailsScreen(
                            event = liveEvent,
                            canEditOrDelete = canManageOwnEvent,
                            isSubmitting = uiState.isSubmitting,
                            onBack = { subScreen = DailySubScreen.Root },
                            onEdit = {
                                subScreen = DailySubScreen.AddEditEvent(
                                    existing = liveEvent,
                                    initialDateMillis = liveEvent.eventDate?.toDate()?.time
                                        ?: System.currentTimeMillis()
                                )
                            },
                            onDelete = {
                                dailyLifeViewModel.deleteEvent(liveEvent) {
                                    subScreen = DailySubScreen.Root
                                }
                            }
                        )
                    }
                }

                else -> {
                    subScreen = DailySubScreen.Root
                }
            }
        }
    }
}

@Composable
private fun DailyLifeFeedbackBanners(
    errorMessage: String?,
    statusMessage: String?,
    onDismiss: () -> Unit
) {
    if (!errorMessage.isNullOrBlank()) {
        HealthcareCard(containerColor = MaterialTheme.colorScheme.errorContainer) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onDismiss) { Text("Dismiss") }
            }
        }
    }
    if (!statusMessage.isNullOrBlank()) {
        HealthcareCard(containerColor = MaterialTheme.colorScheme.tertiaryContainer) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onTertiaryContainer
                )
                Text(
                    text = statusMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 10.dp)
                )
                TextButton(onClick = onDismiss) { Text("OK") }
            }
        }
    }
}
