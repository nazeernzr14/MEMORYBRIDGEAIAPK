package com.example.ui.screens

import android.speech.tts.TextToSpeech
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Elderly
import androidx.compose.material.icons.rounded.Emergency
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.MailOutline
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.CalendarEvent
import com.example.data.model.CareSpace
import com.example.data.model.CaregiverConnection
import com.example.data.model.CaregiverInvitation
import com.example.data.model.ConnectionStatus
import com.example.data.model.InvitationStatus
import com.example.data.model.MedicineLogStatus
import com.example.data.model.RoutineLogStatus
import com.example.data.model.ScheduledDoseItem
import com.example.data.model.ScheduledRoutineItem
import com.example.data.model.UserProfile
import com.example.ui.components.CareCodeCard
import com.example.ui.components.ConnectionStatusPill
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.HealthcareCard
import com.example.ui.components.NotificationReadinessCard
import com.example.ui.components.PrimaryActionButton
import com.example.ui.components.SecondaryOutlinedButton
import com.example.ui.components.StatusPill
import com.example.utils.ValidationResult
import com.example.utils.ValidationUtils
import com.example.voice.VoiceCommandOutcome
import com.example.voice.VoiceCommandRouter
import com.example.voice.VoiceContextSnapshot
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun PatientHomeScreen(
    profile: UserProfile,
    careSpace: CareSpace?,
    connections: List<CaregiverConnection>,
    memoryCount: Int,
    peopleCount: Int,
    activeMedicineCount: Int,
    activeRoutineCount: Int,
    gamesPlayedToday: Int,
    hasActiveSos: Boolean,
    isSubmitting: Boolean,
    voiceContext: VoiceContextSnapshot = VoiceContextSnapshot(patientName = profile.fullName),
    todayDoses: List<ScheduledDoseItem> = emptyList(),
    todayRoutines: List<ScheduledRoutineItem> = emptyList(),
    nextEvent: CalendarEvent? = null,
    use24HourFormat: Boolean = false,
    onRecordDoseAction: (ScheduledDoseItem, MedicineLogStatus) -> Unit = { _, _ -> },
    onMarkRoutineCompleted: (ScheduledRoutineItem) -> Unit = {},
    onOpenVoiceAssistant: () -> Unit,
    onOpenEmergencySos: () -> Unit,
    onOpenCaregiverChat: () -> Unit,
    onOpenDailyLife: () -> Unit,
    onOpenGames: () -> Unit,
    onOpenMedicines: () -> Unit,
    onOpenMemories: () -> Unit,
    onOpenFamilyConnections: () -> Unit,
    onApproveConnection: (CaregiverConnection, Boolean) -> Unit,
    onRejectConnection: (CaregiverConnection) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L)
            nowMillis = System.currentTimeMillis()
        }
    }

    var ttsReady by remember { mutableStateOf(false) }
    var isSpeaking by remember { mutableStateOf(false) }
    val tts = remember(context) {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                engine?.language = Locale.getDefault()
                engine?.setSpeechRate(0.92f)
                ttsReady = true
            }
        }
        engine
    }
    DisposableEffect(tts) {
        onDispose {
            tts.stop()
            tts.shutdown()
        }
    }

    val speakCalmly: (String) -> Unit = { text ->
        if (ttsReady && text.isNotBlank()) {
            tts.stop()
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "patient_today_${System.currentTimeMillis()}")
            isSpeaking = true
        }
    }

    val displayName = profile.preferredName.trim().ifBlank { profile.fullName.trim().ifBlank { "Friend" } }
    val greeting = remember(nowMillis) { timeOfDayGreeting() }
    val formattedDate = remember(nowMillis) {
        SimpleDateFormat("EEEE, MMMM d, yyyy", Locale.getDefault()).format(Date(nowMillis))
    }
    val formattedDayOnly = remember(nowMillis) {
        SimpleDateFormat("EEEE", Locale.getDefault()).format(Date(nowMillis))
    }
    val formattedTime = remember(nowMillis, use24HourFormat) {
        val pattern = if (use24HourFormat) "HH:mm" else "h:mm a"
        SimpleDateFormat(pattern, Locale.getDefault()).format(Date(nowMillis))
    }

    val pendingDoses = remember(todayDoses) {
        todayDoses.filter { dose ->
            val status = dose.matchingLog?.parsedStatus
            status == null || status == MedicineLogStatus.SNOOZED
        }
    }
    val nextDose = remember(pendingDoses, nowMillis) {
        pendingDoses.firstOrNull { it.scheduledMillis >= nowMillis - 3_600_000L } ?: pendingDoses.firstOrNull()
    }
    val upcomingRoutines = remember(todayRoutines) {
        todayRoutines.filter { it.matchingLog?.parsedStatus != RoutineLogStatus.COMPLETED }
    }
    val nextRoutine = remember(upcomingRoutines) { upcomingRoutines.firstOrNull() }

    val nextStepMessage = remember(nextDose, nextRoutine, nextEvent, use24HourFormat) {
        when {
            nextDose != null -> {
                val timeLabel = formatTimeTokenFriendly(nextDose.timeToken, use24HourFormat)
                "Your next medicine is ${nextDose.medicine.medicineName} (${nextDose.medicine.dosage}) at $timeLabel."
            }
            nextRoutine != null -> {
                val timeLabel = formatTimeTokenFriendly(nextRoutine.routine.scheduledTime, use24HourFormat)
                "Your next activity is ${nextRoutine.routine.title} at $timeLabel."
            }
            nextEvent != null -> {
                val timeLabel = nextEvent.startTime.takeIf { it.isNotBlank() }?.let { " at ${formatTimeTokenFriendly(it, use24HourFormat)}" }.orEmpty()
                "Upcoming today: ${nextEvent.title}$timeLabel."
            }
            else -> "You are all caught up for now. Take your time and enjoy your day."
        }
    }

    val orientationSpokenSummary = "$greeting, $displayName. The time is $formattedTime. Today is $formattedDayOnly, $formattedDate. $nextStepMessage"

    var selectedQuickQuestion by rememberSaveable { mutableStateOf<String?>(null) }
    var quickAnswerText by rememberSaveable { mutableStateOf<String?>(null) }

    val quickQuestions = remember {
        listOf(
            "Who am I?",
            "Who are my family members?",
            "What should I do next?",
            "Where do I live?",
            "What medicines do I need to take?",
            "What is happening today?"
        )
    }

    val pendingRequests = remember(connections) {
        connections.filter { it.patientUid == profile.uid && it.parsedStatus == ConnectionStatus.PENDING }
    }
    val acceptedCount = remember(connections) {
        connections.count {
            it.patientUid == profile.uid &&
                it.parsedStatus == ConnectionStatus.ACCEPTED &&
                it.patientConsent
        }
    }

    PatientSectionContainer {
        // 1. Calm Today Orientation Header (Live Time, Full Date & Next Step Guidance)
        item {
            HealthcareCard(
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusPill(
                        label = "Today",
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.primary,
                        icon = Icons.Rounded.Elderly
                    )
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AccessTime,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = formattedTime,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.testTag("patient_today_clock")
                            )
                        }
                    }
                }

                Text(
                    text = "$greeting, $displayName.",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.testTag("patient_greeting_text")
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarToday,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = "Today is $formattedDate",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("patient_today_date")
                    )
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "What's Next",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = nextStepMessage,
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.testTag("patient_next_step_text")
                        )
                    }
                }

                SecondaryOutlinedButton(
                    text = if (isSpeaking) "Stop Speaking" else "Hear Today's Summary Aloud",
                    leadingIcon = if (isSpeaking) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.VolumeUp,
                    onClick = {
                        if (isSpeaking) {
                            tts.stop()
                            isSpeaking = false
                        } else {
                            speakCalmly(orientationSpokenSummary)
                        }
                    },
                    modifier = Modifier.testTag("patient_hear_today_button")
                )
            }
        }

        // 2. Next Medicine Card (Direct 1-Tap Taken / Remind Me Later)
        if (nextDose != null) {
            item {
                HealthcareCard(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                    borderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (nextDose.medicine.imageUrl.isNotBlank()) {
                            AsyncImage(
                                model = nextDose.medicine.imageUrl,
                                contentDescription = nextDose.medicine.medicineName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(RoundedCornerShape(14.dp))
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer),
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
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Next Medicine • ${formatTimeTokenFriendly(nextDose.timeToken, use24HourFormat)}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = nextDose.medicine.medicineName,
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = listOf(nextDose.medicine.dosage, nextDose.medicine.instructions)
                                    .filter { it.isNotBlank() }
                                    .joinToString(" • "),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        PrimaryActionButton(
                            text = "Taken",
                            leadingIcon = Icons.Rounded.CheckCircle,
                            onClick = { onRecordDoseAction(nextDose, MedicineLogStatus.TAKEN) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("today_next_medicine_taken_button")
                        )
                        SecondaryOutlinedButton(
                            text = "Remind Later",
                            leadingIcon = Icons.Rounded.Snooze,
                            onClick = { onRecordDoseAction(nextDose, MedicineLogStatus.SNOOZED) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("today_next_medicine_snooze_button")
                        )
                    }
                }
            }
        }

        // 3. Personal Memory Assistant — Ask Anytime (Calm, Repeated-Friendly Q&A)
        item {
            HealthcareCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Mic,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(26.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Personal Memory Assistant",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Tap any question below as many times as you like. Answers use only your real saved details.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                quickQuestions.chunked(2).forEach { rowQuestions ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowQuestions.forEach { q ->
                            val isSelected = selectedQuickQuestion == q
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLow
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        selectedQuickQuestion = q
                                        val outcome = VoiceCommandRouter.parseAndResolve(q, voiceContext)
                                        val reply = when (outcome) {
                                            is VoiceCommandOutcome.Handled -> outcome.spokenResponse
                                            is VoiceCommandOutcome.Unmatched -> outcome.politeFallbackResponse
                                        }
                                        quickAnswerText = reply
                                    }
                                    .testTag("memory_quick_q_${q.lowercase().replace(Regex("[^a-z0-9]+"), "_")}")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 14.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    Text(
                                        text = q,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                if (!quickAnswerText.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("memory_quick_answer_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = quickAnswerText.orEmpty(),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            SecondaryOutlinedButton(
                                text = "Read Answer Aloud",
                                leadingIcon = Icons.AutoMirrored.Rounded.VolumeUp,
                                onClick = { speakCalmly(quickAnswerText.orEmpty()) },
                                modifier = Modifier.testTag("memory_quick_answer_speak_button")
                            )
                        }
                    }
                }

                PrimaryActionButton(
                    text = "Open Voice & Memory Assistant",
                    leadingIcon = Icons.Rounded.Mic,
                    onClick = onOpenVoiceAssistant,
                    modifier = Modifier.testTag("home_voice_assistant_button")
                )
            }
        }

        // 4. Today's Simple Routine & Appointments Checklist
        if (todayRoutines.isNotEmpty() || nextEvent != null) {
            item {
                HealthcareCard {
                    Text(
                        text = "Today's Simple Checklist",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    todayRoutines.take(4).forEach { item ->
                        val isDone = item.matchingLog?.parsedStatus == RoutineLogStatus.COMPLETED
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isDone) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(enabled = !isDone) { onMarkRoutineCompleted(item) }
                                .testTag("today_routine_row_${item.routine.resolvedId}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = if (isDone) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                    contentDescription = if (isDone) "Completed" else "Mark done",
                                    tint = if (isDone) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(28.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.routine.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = formatTimeTokenFriendly(item.routine.scheduledTime, use24HourFormat) +
                                            if (isDone) " • Completed" else " • Tap when done",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    if (nextEvent != null) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CalendarToday,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(24.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Upcoming Appointment",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                    Text(
                                        text = nextEvent.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    if (nextEvent.startTime.isNotBlank() || nextEvent.location.isNotBlank()) {
                                        Text(
                                            text = listOf(
                                                nextEvent.startTime.takeIf { it.isNotBlank() }?.let { formatTimeTokenFriendly(it, use24HourFormat) },
                                                nextEvent.location.takeIf { it.isNotBlank() }
                                            ).filterNotNull().joinToString(" • "),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }

                    SecondaryOutlinedButton(
                        text = "Open Full Daily Routine, Diary & Calendar",
                        leadingIcon = Icons.Rounded.Schedule,
                        onClick = onOpenDailyLife,
                        modifier = Modifier.testTag("home_open_daily_life_button")
                    )
                }
            }
        }

        // 5. Large, Clear Quick Tiles (Medicines, Life Story & Faces, Family Support)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                QuickSummaryTile(
                    icon = Icons.Rounded.Medication,
                    count = activeMedicineCount.toString(),
                    label = "Medicines",
                    onClick = onOpenMedicines,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_medicines_tile")
                )
                QuickSummaryTile(
                    icon = Icons.Rounded.PhotoLibrary,
                    count = memoryCount.toString(),
                    label = "Life Story",
                    onClick = onOpenMemories,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_memories_tile")
                )
                QuickSummaryTile(
                    icon = Icons.Rounded.Face,
                    count = peopleCount.toString(),
                    label = "Faces",
                    onClick = onOpenMemories,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_caregivers_tile")
                )
            }
        }

        // 6. Pending Caregiver Consent Requests
        if (pendingRequests.isNotEmpty()) {
            item {
                Text(
                    text = "Pending Caregiver Requests (${pendingRequests.size})",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            items(pendingRequests, key = { it.resolvedId }) { request ->
                PendingRequestApprovalCard(
                    request = request,
                    isSubmitting = isSubmitting,
                    onApprove = { allowEdit -> onApproveConnection(request, allowEdit) },
                    onReject = { onRejectConnection(request) }
                )
            }
        }

        // 7. Familiar Faces, Life Story, Medicines, Gentle Brain Activities & Caregiver Shortcuts
        item {
            HealthcareCard {
                Text(
                    text = "Explore Comfortably",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "$peopleCount Familiar Faces, $memoryCount Life Story memories, $activeRoutineCount daily routines, and $acceptedCount connected caregivers.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                PrimaryActionButton(
                    text = "Life Story & Familiar Faces",
                    leadingIcon = Icons.Rounded.PhotoLibrary,
                    onClick = onOpenMemories,
                    modifier = Modifier.testTag("home_open_memory_book_button")
                )
                PrimaryActionButton(
                    text = if (gamesPlayedToday > 0) {
                        "Gentle Brain Activities ($gamesPlayedToday Played Today)"
                    } else {
                        "Gentle Brain Activities"
                    },
                    leadingIcon = Icons.Rounded.Extension,
                    onClick = onOpenGames,
                    modifier = Modifier.testTag("home_open_games_button")
                )
                if (todayRoutines.isEmpty() && nextEvent == null) {
                    PrimaryActionButton(
                        text = "Daily Routines, Diary & Calendar",
                        leadingIcon = Icons.Rounded.Schedule,
                        onClick = onOpenDailyLife,
                        modifier = Modifier.testTag("home_open_daily_life_button")
                    )
                }
                SecondaryOutlinedButton(
                    text = "Open Medicine Schedule",
                    leadingIcon = Icons.Rounded.Medication,
                    onClick = onOpenMedicines,
                    modifier = Modifier.testTag("home_open_medicines_button")
                )
                SecondaryOutlinedButton(
                    text = "Message My Caregiver",
                    leadingIcon = Icons.AutoMirrored.Rounded.Chat,
                    onClick = onOpenCaregiverChat,
                    modifier = Modifier.testTag("home_caregiver_chat_button")
                )
                SecondaryOutlinedButton(
                    text = "Manage Family Connections",
                    leadingIcon = Icons.Rounded.Groups,
                    onClick = onOpenFamilyConnections,
                    modifier = Modifier.testTag("home_open_family_button")
                )
            }
        }

        // 8. Prominent Emergency Help & Safe Places Card
        item {
            HealthcareCard(
                containerColor = if (hasActiveSos) {
                    MaterialTheme.colorScheme.errorContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLow
                },
                borderColor = if (hasActiveSos) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                }
            ) {
                Text(
                    text = if (hasActiveSos) "Emergency SOS Active" else "Need Help Right Away?",
                    style = MaterialTheme.typography.titleLarge,
                    color = if (hasActiveSos) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "View your saved home address and safe places, call a loved one, or send an Emergency SOS alert.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (hasActiveSos) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant
                )
                PrimaryActionButton(
                    text = if (hasActiveSos) "View Active Emergency SOS" else "Emergency SOS & Safe Places",
                    leadingIcon = Icons.Rounded.Emergency,
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                    onClick = onOpenEmergencySos,
                    modifier = Modifier.testTag("home_emergency_sos_button")
                )
            }
        }

        // 9. Shareable 6-character Care Code
        if (profile.careCode.isNotBlank()) {
            item {
                CareCodeCard(
                    careCode = profile.careCode,
                    subtitle = "Share this code with a trusted family member or caregiver so they can request to connect with your approval.",
                    onCopied = { onShowMessage("Care Code copied to clipboard.") }
                )
            }
        }

        item {
            NotificationReadinessCard(onStatusFeedback = onShowMessage)
        }

        // 10. Clear Medical & Supportive Companion Notice
        item {
            HealthcareCard(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            ) {
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "MemoryBridge AI is a supportive daily companion designed for people living with Alzheimer's disease and their caregivers. It is not a medical device, does not diagnose, treat, prevent, or reverse dementia, and does not replace doctors or emergency services.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("patient_medical_disclaimer")
                    )
                }
            }
        }
    }
}

private fun formatTimeTokenFriendly(token: String, use24Hour: Boolean): String {
    val parts = token.trim().split(":")
    if (parts.size != 2) return token
    val hour = parts[0].toIntOrNull() ?: return token
    val minute = parts[1].toIntOrNull() ?: return token
    if (use24Hour) {
        return String.format(Locale.getDefault(), "%02d:%02d", hour, minute)
    }
    val amPm = if (hour < 12) "AM" else "PM"
    val h12 = when {
        hour == 0 -> 12
        hour > 12 -> hour - 12
        else -> hour
    }
    return String.format(Locale.getDefault(), "%d:%02d %s", h12, minute, amPm)
}

@Composable
fun PatientFamilyConnectionsScreen(
    profile: UserProfile,
    connections: List<CaregiverConnection>,
    sentInvitations: List<CaregiverInvitation>,
    isSubmitting: Boolean,
    onSendInvitation: (email: String, message: String, canEditMemories: Boolean) -> Unit,
    onCancelInvitation: (CaregiverInvitation) -> Unit,
    onApproveConnection: (CaregiverConnection, Boolean) -> Unit,
    onRejectConnection: (CaregiverConnection) -> Unit,
    onToggleEditPermission: (CaregiverConnection, Boolean) -> Unit,
    onToggleSchedulePermission: (CaregiverConnection, Boolean) -> Unit,
    onRevokeConnection: (CaregiverConnection) -> Unit,
    onShowMessage: (String) -> Unit
) {
    var inviteEmail by rememberSaveable { mutableStateOf("") }
    var inviteMessage by rememberSaveable { mutableStateOf("") }
    var inviteAllowEdit by rememberSaveable { mutableStateOf(false) }
    var inviteError by rememberSaveable { mutableStateOf<String?>(null) }
    var connectionToRevoke by remember { mutableStateOf<CaregiverConnection?>(null) }

    val pendingRequests = remember(connections) {
        connections.filter { it.patientUid == profile.uid && it.parsedStatus == ConnectionStatus.PENDING }
    }
    val acceptedCaregivers = remember(connections) {
        connections.filter {
            it.patientUid == profile.uid &&
                it.parsedStatus == ConnectionStatus.ACCEPTED &&
                it.patientConsent
        }
    }
    val activeInvitations = remember(sentInvitations) {
        sentInvitations.filter { it.parsedStatus == InvitationStatus.PENDING }
    }

    if (connectionToRevoke != null) {
        val target = connectionToRevoke!!
        AlertDialog(
            onDismissRequest = { connectionToRevoke = null },
            title = { Text("Revoke Caregiver Access?") },
            text = {
                Text(
                    "Revoking consent immediately blocks ${target.caregiverName} from viewing your Memory Book, Important People, and Care Space."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        connectionToRevoke = null
                        onRevokeConnection(target)
                    },
                    modifier = Modifier.testTag("confirm_revoke_caregiver_button")
                ) {
                    Text("Revoke Access", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { connectionToRevoke = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    PatientSectionContainer {
        item {
            Text(
                text = "Family Connections",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "You have complete control over who connects to your Care Space and whether they can edit memories.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // 1. Send Caregiver Invitation
        item {
            HealthcareCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MailOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Invite a Caregiver",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = "Enter your caregiver's Google account email address. When they sign in as a Caregiver, they can accept or decline your invitation.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = inviteEmail,
                    onValueChange = {
                        inviteEmail = it.take(160)
                        inviteError = null
                    },
                    label = { Text("Caregiver's Email Address") },
                    placeholder = { Text("caregiver@example.com") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("invite_caregiver_email_input")
                )
                OutlinedTextField(
                    value = inviteMessage,
                    onValueChange = {
                        inviteMessage = it.take(200)
                        inviteError = null
                    },
                    label = { Text("Personal Note (Optional)") },
                    placeholder = { Text("e.g. Join my MemoryBridge AI family circle") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("invite_caregiver_message_input")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Allow Editing Memories",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Caregivers can always view and add new memories. Enable this if they may also edit existing memories.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = inviteAllowEdit,
                        onCheckedChange = { inviteAllowEdit = it },
                        modifier = Modifier.testTag("invite_allow_edit_switch")
                    )
                }

                if (inviteError != null) {
                    Text(
                        text = inviteError ?: "",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("invite_caregiver_error")
                    )
                }

                PrimaryActionButton(
                    text = "Send Caregiver Invitation",
                    leadingIcon = Icons.Rounded.Send,
                    isLoading = isSubmitting,
                    onClick = {
                        val emailCheck = ValidationUtils.validateEmail(inviteEmail)
                        val msgCheck = ValidationUtils.validateRequestMessage(inviteMessage)
                        when {
                            emailCheck is ValidationResult.Invalid -> inviteError = emailCheck.message
                            msgCheck is ValidationResult.Invalid -> inviteError = msgCheck.message
                            else -> {
                                inviteError = null
                                onSendInvitation(inviteEmail.trim(), inviteMessage.trim(), inviteAllowEdit)
                                inviteEmail = ""
                                inviteMessage = ""
                                inviteAllowEdit = false
                            }
                        }
                    },
                    modifier = Modifier.testTag("send_caregiver_invitation_button")
                )
            }
        }

        // 2. Active Sent Invitations
        if (activeInvitations.isNotEmpty()) {
            item {
                Text(
                    text = "Sent Invitations (${activeInvitations.size})",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            items(activeInvitations, key = { it.resolvedId }) { invitation ->
                HealthcareCard {
                    StatusPill(
                        label = "Waiting for Caregiver to Accept",
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Text(
                        text = invitation.invitedCaregiverEmail,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (invitation.canEditMemories) {
                            "Permission included: View, add, and edit memories"
                        } else {
                            "Permission included: View and add memories only"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    SecondaryOutlinedButton(
                        text = "Cancel Invitation",
                        leadingIcon = Icons.Rounded.Cancel,
                        contentColor = MaterialTheme.colorScheme.error,
                        enabled = !isSubmitting,
                        onClick = { onCancelInvitation(invitation) },
                        modifier = Modifier.testTag("cancel_invitation_${invitation.resolvedId}")
                    )
                }
            }
        }

        // 3. Incoming Caregiver Requests
        if (pendingRequests.isNotEmpty()) {
            item {
                Text(
                    text = "Pending Requests for Approval (${pendingRequests.size})",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            items(pendingRequests, key = { it.resolvedId }) { request ->
                PendingRequestApprovalCard(
                    request = request,
                    isSubmitting = isSubmitting,
                    onApprove = { allowEdit -> onApproveConnection(request, allowEdit) },
                    onReject = { onRejectConnection(request) }
                )
            }
        }

        // 4. Connected Caregivers with Per-Caregiver Edit Permission Toggle
        item {
            Text(
                text = "Connected Caregivers (${acceptedCaregivers.size})",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        if (acceptedCaregivers.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.PersonAdd,
                    title = "No Caregivers Connected Yet",
                    message = "Send an invitation above or share your Care Code below. Caregivers never connect automatically."
                )
            }
        } else {
            items(acceptedCaregivers, key = { it.resolvedId }) { caregiver ->
                HealthcareCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.tertiaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Groups,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = caregiver.caregiverName,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (caregiver.caregiverEmail.isNotBlank()) {
                                Text(
                                    text = caregiver.caregiverEmail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    ConnectionStatusPill(status = ConnectionStatus.ACCEPTED)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Allow Editing Memories",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (caregiver.canEditMemories) {
                                    "Enabled: Can edit existing Memory Book entries."
                                } else {
                                    "Off: Can view and add new memories only."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = caregiver.canEditMemories,
                            enabled = !isSubmitting,
                            onCheckedChange = { enabled -> onToggleEditPermission(caregiver, enabled) },
                            modifier = Modifier.testTag("toggle_edit_permission_${caregiver.caregiverUid}")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Allow Adjusting Medicine Schedules",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (caregiver.canManageMedicineSchedules) {
                                    "Enabled: Can adjust reminder times only. Dosage and instructions stay locked."
                                } else {
                                    "Off: Can monitor medicine schedules and history read-only."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = caregiver.canManageMedicineSchedules,
                            enabled = !isSubmitting,
                            onCheckedChange = { enabled -> onToggleSchedulePermission(caregiver, enabled) },
                            modifier = Modifier.testTag("toggle_schedule_permission_${caregiver.caregiverUid}")
                        )
                    }

                    SecondaryOutlinedButton(
                        text = "Revoke Access",
                        leadingIcon = Icons.Rounded.LinkOff,
                        contentColor = MaterialTheme.colorScheme.error,
                        enabled = !isSubmitting,
                        onClick = { connectionToRevoke = caregiver },
                        modifier = Modifier.testTag("revoke_caregiver_button")
                    )
                }
            }
        }

        // 5. Shareable Care Code Card
        if (profile.careCode.isNotBlank()) {
            item {
                CareCodeCard(
                    careCode = profile.careCode,
                    subtitle = "Caregivers can also enter this 6-character code to send you a request for your approval.",
                    onCopied = { onShowMessage("Care Code copied to clipboard.") }
                )
            }
        }
    }
}

@Composable
private fun PendingRequestApprovalCard(
    request: CaregiverConnection,
    isSubmitting: Boolean,
    onApprove: (Boolean) -> Unit,
    onReject: () -> Unit
) {
    var grantEditPermission by rememberSaveable(request.resolvedId) { mutableStateOf(false) }

    HealthcareCard(
        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
        borderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)
    ) {
        ConnectionStatusPill(status = ConnectionStatus.PENDING)
        Text(
            text = request.caregiverName,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        if (request.caregiverEmail.isNotBlank()) {
            Text(
                text = request.caregiverEmail,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (request.requestMessage.isNotBlank()) {
            Text(
                text = "\"${request.requestMessage}\"",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Allow editing existing memories",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            Switch(
                checked = grantEditPermission,
                onCheckedChange = { grantEditPermission = it }
            )
        }
        PrimaryActionButton(
            text = "Approve & Grant Consent",
            leadingIcon = Icons.Rounded.CheckCircle,
            isLoading = isSubmitting,
            onClick = { onApprove(grantEditPermission) },
            modifier = Modifier.testTag("approve_connection_button")
        )
        SecondaryOutlinedButton(
            text = "Decline Request",
            leadingIcon = Icons.Rounded.Close,
            contentColor = MaterialTheme.colorScheme.error,
            enabled = !isSubmitting,
            onClick = onReject,
            modifier = Modifier.testTag("reject_connection_button")
        )
    }
}

@Composable
private fun QuickSummaryTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    count: String,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    HealthcareCard(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
        contentPadding = PaddingValues(14.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(24.dp)
        )
        Text(
            text = count,
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun PatientSectionContainer(
    content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit
) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            content = content
        )
    }
}

private fun timeOfDayGreeting(): String {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return when (hour) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        else -> "Good evening"
    }
}
