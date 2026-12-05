package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mood
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.SentimentDissatisfied
import androidx.compose.material.icons.rounded.SentimentNeutral
import androidx.compose.material.icons.rounded.SentimentSatisfied
import androidx.compose.material.icons.rounded.SentimentVeryDissatisfied
import androidx.compose.material.icons.rounded.SentimentVerySatisfied
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.EntryPrivacy
import com.example.data.model.MoodLevel
import com.example.data.model.MoodRecord
import com.example.notifications.DailyLifeScheduleCalculator
import com.example.ui.components.HealthcareCard
import com.example.ui.components.PrimaryActionButton
import com.example.ui.components.SecondaryOutlinedButton
import com.example.ui.components.StatusPill
import com.example.utils.ValidationResult
import com.example.utils.ValidationUtils

internal fun iconForMood(level: MoodLevel): ImageVector = when (level) {
    MoodLevel.VERY_HAPPY -> Icons.Rounded.SentimentVerySatisfied
    MoodLevel.HAPPY -> Icons.Rounded.SentimentSatisfied
    MoodLevel.NEUTRAL -> Icons.Rounded.SentimentNeutral
    MoodLevel.TIRED -> Icons.Rounded.Bedtime
    MoodLevel.SAD -> Icons.Rounded.SentimentDissatisfied
    MoodLevel.ANXIOUS -> Icons.Rounded.SentimentVeryDissatisfied
}

// =============================================================================
// Screen 8: Mood Tracker (Patient Check-In)
// =============================================================================

@Composable
fun MoodTrackerScreen(
    moodRecords: List<MoodRecord>,
    isSubmitting: Boolean,
    onSaveMood: (MoodLevel, String, EntryPrivacy) -> Unit,
    onOpenHistory: () -> Unit
) {
    var selectedMood by remember { mutableStateOf<MoodLevel?>(MoodLevel.HAPPY) }
    var note by remember { mutableStateOf("") }
    var privacy by remember { mutableStateOf(EntryPrivacy.PRIVATE) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val moodRows = remember {
        listOf(
            listOf(MoodLevel.VERY_HAPPY, MoodLevel.HAPPY),
            listOf(MoodLevel.NEUTRAL, MoodLevel.SAD),
            listOf(MoodLevel.ANXIOUS, MoodLevel.TIRED)
        )
    }

    val weeklySummary = remember(moodRecords) {
        DailyLifeScheduleCalculator.buildWeeklyMoodSummary(moodRecords, System.currentTimeMillis())
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        HealthcareCard(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        ) {
            Text(
                text = "How Are You Feeling Today?",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Tap the face that matches your current mood and optionally add a short note.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            moodRows.forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowItems.forEach { level ->
                        val isChosen = selectedMood == level
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 76.dp)
                                .clickable {
                                    selectedMood = level
                                    validationError = null
                                }
                                .testTag("mood_option_${level.value}"),
                            shape = RoundedCornerShape(16.dp),
                            color = if (isChosen) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            border = BorderStroke(
                                width = if (isChosen) 2.dp else 1.dp,
                                color = if (isChosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            )
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp, horizontal = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = iconForMood(level),
                                    contentDescription = level.displayLabel,
                                    tint = if (isChosen) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(30.dp)
                                )
                                Text(
                                    text = level.displayLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (isChosen) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = note,
                onValueChange = {
                    note = it
                    validationError = null
                },
                label = { Text("Optional Note") },
                placeholder = { Text("Anything you'd like to remember about this moment?") },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("mood_note_input")
            )

            Text(
                text = "Who can view this mood check-in?",
                style = MaterialTheme.typography.titleSmall
            )
            PrivacyChoiceRow(
                selected = privacy == EntryPrivacy.PRIVATE,
                icon = Icons.Rounded.Lock,
                title = "Private (Only Me)",
                subtitle = "Kept strictly private to your account.",
                onClick = { privacy = EntryPrivacy.PRIVATE },
                modifier = Modifier.testTag("mood_privacy_private")
            )
            PrivacyChoiceRow(
                selected = privacy == EntryPrivacy.SHARED_WITH_CAREGIVER,
                icon = Icons.Rounded.People,
                title = "Shared with Caregiver",
                subtitle = "Lets connected caregivers check in and support you.",
                onClick = { privacy = EntryPrivacy.SHARED_WITH_CAREGIVER },
                modifier = Modifier.testTag("mood_privacy_shared")
            )

            if (validationError != null) {
                Text(
                    text = validationError.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }

            PrimaryActionButton(
                text = "Save Mood Check-In",
                isLoading = isSubmitting,
                onClick = {
                    val chosen = selectedMood
                    val noteRes = ValidationUtils.validateMoodNote(note)
                    when {
                        chosen == null -> validationError = "Please select a mood option first."
                        noteRes is ValidationResult.Invalid -> validationError = noteRes.message
                        else -> {
                            onSaveMood(chosen, note, privacy)
                            note = ""
                        }
                    }
                },
                modifier = Modifier.testTag("save_mood_button")
            )
        }

        // Weekly Mood Summary Preview Card
        WeeklyMoodSummaryCard(
            summary = weeklySummary,
            title = "Last 7 Days Summary"
        )

        SecondaryOutlinedButton(
            text = "View Full Mood History (${moodRecords.size})",
            onClick = onOpenHistory,
            leadingIcon = Icons.Rounded.History,
            modifier = Modifier.testTag("open_mood_history_button")
        )

        Text(
            text = "Note: Mood tracking in MemoryBridge AI is for personal reflection and family connection only. It does not provide medical or mental health diagnosis.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

// =============================================================================
// Screen 9: Mood History & Weekly Chart (Patient & Caregiver Shared View)
// =============================================================================

@Composable
fun MoodHistoryScreen(
    moodRecords: List<MoodRecord>,
    isPatientOwner: Boolean,
    patientName: String,
    isSubmitting: Boolean,
    onBack: (() -> Unit)?,
    onTogglePrivacy: ((MoodRecord, EntryPrivacy) -> Unit)?,
    onDeleteRecord: ((MoodRecord) -> Unit)?
) {
    if (onBack != null) {
        BackHandler(onBack = onBack)
    }

    val weeklySummary = remember(moodRecords) {
        DailyLifeScheduleCalculator.buildWeeklyMoodSummary(moodRecords, System.currentTimeMillis())
    }
    var recordToDelete by remember { mutableStateOf<MoodRecord?>(null) }

    if (recordToDelete != null && onDeleteRecord != null) {
        val target = recordToDelete!!
        AlertDialog(
            onDismissRequest = { recordToDelete = null },
            title = { Text("Delete Mood Check-In?") },
            text = { Text("Remove this ${target.parsedMood.displayLabel} check-in from your mood history?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        recordToDelete = null
                        onDeleteRecord(target)
                    }
                ) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { recordToDelete = null }) { Text("Cancel") }
            }
        )
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (onBack != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("mood_history_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to mood tracker")
                }
                Text(text = "Mood History", style = MaterialTheme.typography.headlineSmall)
            }
        } else {
            HealthcareCard(
                containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Mood,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = "Shared Mood Updates", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Only mood check-ins that $patientName explicitly shared with caregivers are shown here.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        WeeklyMoodSummaryCard(
            summary = weeklySummary,
            title = if (isPatientOwner) "7-Day Mood Overview" else "7-Day Shared Mood Overview"
        )

        if (moodRecords.isEmpty()) {
            HealthcareCard {
                Text(
                    text = if (isPatientOwner) "No mood check-ins recorded yet" else "No shared mood check-ins yet",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = if (isPatientOwner) {
                        "Your daily mood check-ins and weekly summary will appear here."
                    } else {
                        "When $patientName chooses to share a mood check-in, it will appear here."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            moodRecords.forEach { record ->
                val isShared = record.parsedPrivacy == EntryPrivacy.SHARED_WITH_CAREGIVER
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
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = iconForMood(record.parsedMood),
                                contentDescription = record.parsedMood.displayLabel,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = record.parsedMood.displayLabel,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = ValidationUtils.formatDateTimeShort(record.moodDate ?: record.createdAt),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusPill(
                            label = if (isShared) "Shared" else "Private",
                            containerColor = if (isShared) {
                                MaterialTheme.colorScheme.tertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.secondaryContainer
                            },
                            contentColor = if (isShared) {
                                MaterialTheme.colorScheme.onTertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            },
                            icon = if (isShared) Icons.Rounded.People else Icons.Rounded.Lock
                        )
                    }

                    if (record.note.isNotBlank()) {
                        Text(
                            text = record.note,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    if (isPatientOwner && onTogglePrivacy != null && onDeleteRecord != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                enabled = !isSubmitting,
                                onClick = {
                                    val next = if (isShared) EntryPrivacy.PRIVATE else EntryPrivacy.SHARED_WITH_CAREGIVER
                                    onTogglePrivacy(record, next)
                                }
                            ) {
                                Icon(
                                    imageVector = if (isShared) Icons.Rounded.VisibilityOff else Icons.Rounded.People,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.size(6.dp))
                                Text(if (isShared) "Make Private" else "Share with Caregiver")
                            }
                            IconButton(
                                enabled = !isSubmitting,
                                onClick = { recordToDelete = record },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Delete,
                                    contentDescription = "Delete mood check-in",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }

        Text(
            text = "Mood records are descriptive personal check-ins only and are not used for clinical or mental health diagnosis.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun WeeklyMoodSummaryCard(
    summary: com.example.notifications.WeeklyMoodSummary,
    title: String
) {
    HealthcareCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            StatusPill(
                label = "${summary.totalEntries} check-ins",
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
            )
        }
        if (summary.mostFrequentMood != null) {
            Text(
                text = "Most often recorded this week: ${summary.mostFrequentMood.displayLabel}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }

        // Clean 7-day bar chart
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            summary.dailyPoints.forEach { point ->
                val barHeightDp = when (point.primaryMood?.score) {
                    6 -> 72.dp
                    5 -> 60.dp
                    4 -> 48.dp
                    3 -> 36.dp
                    2 -> 26.dp
                    1 -> 18.dp
                    else -> 8.dp
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (point.primaryMood != null) {
                        Icon(
                            imageVector = iconForMood(point.primaryMood),
                            contentDescription = point.primaryMood.displayLabel,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Spacer(modifier = Modifier.height(18.dp))
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.55f)
                            .height(barHeightDp)
                            .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                            .background(
                                if (point.primaryMood != null) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant
                            )
                    )
                    Text(
                        text = point.dayShortLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
