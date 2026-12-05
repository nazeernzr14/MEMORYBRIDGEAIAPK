package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Emergency
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AssistantTurn
import com.example.data.model.SafetyPreferences
import com.example.data.model.SafetyValidation
import com.example.data.model.VoiceHistoryEntry
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.HealthcareCard
import com.example.ui.components.PrimaryActionButton
import com.example.ui.components.SecondaryOutlinedButton
import com.example.ui.components.StatusPill
import com.example.utils.launchActivitySafely
import com.example.viewmodel.VoiceAssistantUiState
import com.example.voice.PendingVoiceAction
import com.example.voice.VoiceCommandRouter
import com.example.voice.VoiceContextSnapshot
import com.example.voice.VoiceSpeechController
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VoiceAssistantScreen(
    uiState: VoiceAssistantUiState,
    safetyPreferences: SafetyPreferences,
    voiceContext: VoiceContextSnapshot,
    onSubmitQuery: (String) -> Unit,
    onSetReadAloud: (Boolean) -> Unit,
    onUpdateAiConsent: (Boolean) -> Unit,
    onUpdateSaveHistory: (Boolean) -> Unit,
    onDeleteHistoryEntry: (String) -> Unit,
    onClearHistory: () -> Unit,
    onDismissPendingAction: () -> Unit,
    onNavigateRoute: (String) -> Unit,
    onConsumePendingNavigation: () -> Unit,
    onShowMessage: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var showHistoryScreen by rememberSaveable { mutableStateOf(false) }
    var typedInput by rememberSaveable { mutableStateOf("") }
    var showMicRationaleDialog by remember { mutableStateOf(false) }
    var showAiConsentDialog by remember { mutableStateOf(false) }

    val speechController = remember(context) {
        VoiceSpeechController(
            context = context,
            onFinalTranscript = { spokenText ->
                onSubmitQuery(spokenText)
            }
        )
    }
    val speechStatus by speechController.status.collectAsStateWithLifecycle()

    DisposableEffect(speechController) {
        onDispose { speechController.release() }
    }

    LaunchedEffect(uiState.lastSpokenNonce) {
        val textToSpeak = uiState.lastSpokenMessage
        if (!textToSpeak.isNullOrBlank() && uiState.readResponsesAloud) {
            speechController.speak(textToSpeak)
        }
    }

    LaunchedEffect(uiState.pendingNavigationRoute) {
        val route = uiState.pendingNavigationRoute ?: return@LaunchedEffect
        onConsumePendingNavigation()
        onNavigateRoute(route)
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            speechController.startListening()
        } else {
            onShowMessage("Microphone permission was not granted. You can type your command below anytime.")
        }
    }

    if (showHistoryScreen) {
        BackHandler { showHistoryScreen = false }
        VoiceHistoryScreen(
            history = uiState.history,
            saveHistoryEnabled = safetyPreferences.saveVoiceHistory,
            onToggleSaveHistory = onUpdateSaveHistory,
            onDeleteEntry = onDeleteHistoryEntry,
            onClearAll = onClearHistory,
            onReplayCommand = { command ->
                showHistoryScreen = false
                onSubmitQuery(command)
            },
            onBack = { showHistoryScreen = false }
        )
        return
    }

    BackHandler { onBack() }

    if (showMicRationaleDialog) {
        AlertDialog(
            onDismissRequest = { showMicRationaleDialog = false },
            title = { Text("Allow Microphone for Voice Commands?") },
            text = {
                Text(
                    "MemoryBridge Assistant uses your microphone only while you tap Listen so you can speak commands like \"Show my memories\" or \"What medicines do I need to take?\"."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showMicRationaleDialog = false
                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    },
                    modifier = Modifier.testTag("confirm_mic_rationale_button")
                ) {
                    Text("Continue")
                }
            },
            dismissButton = {
                TextButton(onClick = { showMicRationaleDialog = false }) {
                    Text("Not Now")
                }
            }
        )
    }

    if (showAiConsentDialog) {
        AlertDialog(
            onDismissRequest = { showAiConsentDialog = false },
            title = { Text("Enable Optional AI Companion?") },
            text = {
                Text(
                    "When enabled, general questions that are not built-in app commands are sent securely to Gemini via Firebase AI Logic. Private diary entries and medical records are never sent automatically. The assistant cannot diagnose medical conditions or change medicine dosages."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showAiConsentDialog = false
                        onUpdateAiConsent(true)
                    },
                    modifier = Modifier.testTag("confirm_ai_consent_button")
                ) {
                    Text("Enable AI Assistant")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAiConsentDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("voice_assistant_screen"),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(
                modifier = Modifier.widthIn(max = 640.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("voice_assistant_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back"
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Column {
                            Text(
                                text = "MemoryBridge Assistant",
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Speak or type to open sections & get calm help",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(
                        onClick = { showHistoryScreen = true },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("open_voice_history_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = "Voice Command History",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                // Large Elderly-Friendly Microphone Card
                HealthcareCard(
                    containerColor = if (speechStatus.isListening) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    borderColor = if (speechStatus.isListening) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    }
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Surface(
                            modifier = Modifier
                                .size(92.dp)
                                .clip(CircleShape)
                                .clickable {
                                    if (speechStatus.isListening) {
                                        speechController.stopListening()
                                    } else {
                                        val granted = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.RECORD_AUDIO
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (granted) {
                                            speechController.startListening()
                                        } else {
                                            showMicRationaleDialog = true
                                        }
                                    }
                                }
                                .testTag("voice_mic_button"),
                            shape = CircleShape,
                            color = if (speechStatus.isListening) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.primary
                            }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (speechStatus.isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                                    contentDescription = if (speechStatus.isListening) "Stop listening" else "Tap to speak",
                                    tint = if (speechStatus.isListening) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(44.dp)
                                )
                            }
                        }

                        Text(
                            text = when {
                                speechStatus.isListening -> "Listening… Speak clearly now"
                                uiState.isThinking -> "Assistant is preparing a response…"
                                else -> "Tap the Microphone to Speak"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )

                        if (speechStatus.partialTranscript.isNotBlank()) {
                            Text(
                                text = "\"${speechStatus.partialTranscript}\"",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.primary,
                                textAlign = TextAlign.Center
                            )
                        }

                        if (!speechStatus.speechError.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = speechStatus.speechError.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        // Text input alternative
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = typedInput,
                                onValueChange = { typedInput = it },
                                placeholder = { Text("Or type a command or question…") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                keyboardActions = KeyboardActions(
                                    onSend = {
                                        if (typedInput.isNotBlank()) {
                                            val q = typedInput
                                            typedInput = ""
                                            onSubmitQuery(q)
                                        }
                                    }
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("voice_text_input")
                            )
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(CircleShape)
                                    .clickable(enabled = typedInput.isNotBlank() && !uiState.isThinking) {
                                        val q = typedInput
                                        typedInput = ""
                                        onSubmitQuery(q)
                                    }
                                    .testTag("voice_send_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Send,
                                        contentDescription = "Send command",
                                        tint = MaterialTheme.colorScheme.onPrimary
                                    )
                                }
                            }
                        }

                        // Controls Row: Read Aloud + Optional Gemini Consent
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (uiState.readResponsesAloud) {
                                        Icons.AutoMirrored.Rounded.VolumeUp
                                    } else {
                                        Icons.AutoMirrored.Rounded.VolumeOff
                                    },
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Speak Replies Aloud",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            Switch(
                                checked = uiState.readResponsesAloud,
                                onCheckedChange = { enabled ->
                                    if (!enabled) speechController.stopSpeaking()
                                    onSetReadAloud(enabled)
                                },
                                modifier = Modifier.testTag("voice_tts_switch")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Optional AI Companion (Gemini)",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                                Text(
                                    text = "Answers general questions. Built-in voice commands always work even when off.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = safetyPreferences.allowAiAssistant,
                                onCheckedChange = { enable ->
                                    if (enable) {
                                        showAiConsentDialog = true
                                    } else {
                                        onUpdateAiConsent(false)
                                    }
                                },
                                modifier = Modifier.testTag("voice_ai_consent_switch")
                            )
                        }
                    }
                }
            }
        }

        // Pending Sensitive Action Confirmation Banner
        val pendingAction = uiState.pendingAction
        if (pendingAction != null) {
            item {
                HealthcareCard(
                    modifier = Modifier.widthIn(max = 640.dp),
                    containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                    borderColor = MaterialTheme.colorScheme.error
                ) {
                    when (pendingAction) {
                        is PendingVoiceAction.CallEmergencyContact -> {
                            Text(
                                text = "Confirm Phone Call",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Text(
                                text = "Open your phone dialer to call ${pendingAction.contactName} (${pendingAction.phoneNumber})?",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                PrimaryActionButton(
                                    text = "Confirm Call",
                                    leadingIcon = Icons.Rounded.Call,
                                    onClick = {
                                        val intent = SafetyValidation.buildDialIntent(pendingAction.phoneNumber)
                                        onDismissPendingAction()
                                        if (intent != null && !context.launchActivitySafely(intent)) {
                                            onShowMessage("Phone dialer could not be opened on this device.")
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("confirm_voice_call_button")
                                )
                                SecondaryOutlinedButton(
                                    text = "Cancel",
                                    onClick = onDismissPendingAction,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        PendingVoiceAction.OpenEmergencySos -> {
                            Text(
                                text = "Open Emergency SOS?",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Text(
                                text = "No SOS alert has been sent yet. Tap below to open Emergency SOS where you can confirm or cancel.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                PrimaryActionButton(
                                    text = "Open SOS Screen",
                                    leadingIcon = Icons.Rounded.Emergency,
                                    containerColor = MaterialTheme.colorScheme.error,
                                    contentColor = MaterialTheme.colorScheme.onError,
                                    onClick = {
                                        onDismissPendingAction()
                                        onNavigateRoute(com.example.navigation.MemoryBridgeRoutes.PATIENT_SOS)
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("confirm_voice_open_sos_button")
                                )
                                SecondaryOutlinedButton(
                                    text = "Cancel",
                                    onClick = onDismissPendingAction,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Quick Voice Command Suggestions
        item {
            HealthcareCard(modifier = Modifier.widthIn(max = 640.dp)) {
                Text(
                    text = "Quick Commands You Can Tap or Say",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VoiceCommandRouter.suggestedCommands.forEach { cmd ->
                        SuggestionChip(
                            onClick = { onSubmitQuery(cmd) },
                            label = {
                                Text(
                                    text = cmd,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            },
                            modifier = Modifier.heightIn(min = 44.dp)
                        )
                    }
                }
            }
        }

        // Live Streaming AI Response Card
        if (uiState.isThinking || uiState.streamingReply.isNotBlank()) {
            item {
                HealthcareCard(
                    modifier = Modifier.widthIn(max = 640.dp),
                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp
                        )
                        StatusPill(
                            label = "AI Assistant Response",
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            icon = Icons.Rounded.AutoAwesome
                        )
                    }
                    Text(
                        text = uiState.streamingReply.ifBlank { "Thinking carefully…" },
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        // Conversation History in Current Session
        if (uiState.conversation.isEmpty() && !uiState.isThinking) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.Mic,
                    title = "Ready Whenever You Are",
                    message = "Ask to see your memories, check today's medicines or routine, start a brain game, or reach your caregiver.",
                    modifier = Modifier.widthIn(max = 640.dp)
                )
            }
        } else {
            items(uiState.conversation.reversed(), key = { it.id }) { turn ->
                AssistantTurnCard(
                    turn = turn,
                    onSpeakAgain = { speechController.speak(turn.assistantText) },
                    modifier = Modifier.widthIn(max = 640.dp)
                )
            }
        }

        // Medical & Privacy Boundary Disclaimer
        item {
            Surface(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "MemoryBridge Assistant supports navigation and everyday questions. It never diagnoses medical conditions, never modifies medicine doses, and never shares private diary entries.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun AssistantTurnCard(
    turn: AssistantTurn,
    onSpeakAgain: () -> Unit,
    modifier: Modifier = Modifier
) {
    HealthcareCard(
        modifier = modifier,
        containerColor = if (turn.isError) {
            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        borderColor = if (turn.isError) {
            MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
        } else {
            MaterialTheme.colorScheme.outlineVariant
        }
    ) {
        Text(
            text = "You: \"${turn.userText}\"",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            when {
                turn.isError -> StatusPill(
                    label = "Assistant Notice",
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    icon = Icons.Rounded.WarningAmber
                )
                turn.isAiGenerated -> StatusPill(
                    label = "AI Assistant Response",
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    icon = Icons.Rounded.AutoAwesome
                )
                else -> StatusPill(
                    label = "MemoryBridge Command",
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    icon = Icons.Rounded.Mic
                )
            }
            IconButton(
                onClick = onSpeakAgain,
                modifier = Modifier.size(44.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = "Read response aloud",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
        Text(
            text = turn.assistantText,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun VoiceHistoryScreen(
    history: List<VoiceHistoryEntry>,
    saveHistoryEnabled: Boolean,
    onToggleSaveHistory: (Boolean) -> Unit,
    onDeleteEntry: (String) -> Unit,
    onClearAll: () -> Unit,
    onReplayCommand: (String) -> Unit,
    onBack: () -> Unit
) {
    var confirmClearAll by remember { mutableStateOf(false) }

    if (confirmClearAll) {
        AlertDialog(
            onDismissRequest = { confirmClearAll = false },
            title = { Text("Clear Voice Command History?") },
            text = { Text("This deletes all saved voice command records from this device.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmClearAll = false
                        onClearAll()
                    },
                    modifier = Modifier.testTag("confirm_clear_voice_history_button")
                ) {
                    Text("Clear All", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearAll = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("voice_history_screen"),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(
                modifier = Modifier.widthIn(max = 640.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("voice_history_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back"
                            )
                        }
                        Text(
                            text = "Voice Command History",
                            style = MaterialTheme.typography.headlineSmall
                        )
                    }
                    if (history.isNotEmpty()) {
                        IconButton(
                            onClick = { confirmClearAll = true },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("clear_voice_history_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteSweep,
                                contentDescription = "Clear all history",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }

                HealthcareCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Save Voice History on This Device",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Off by default for your privacy. Stored only on your phone and never shared with caregivers.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = saveHistoryEnabled,
                            onCheckedChange = onToggleSaveHistory,
                            modifier = Modifier.testTag("voice_save_history_switch")
                        )
                    }
                }
            }
        }

        if (history.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.History,
                    title = "No Saved Voice History",
                    message = if (saveHistoryEnabled) {
                        "Your recent voice commands will appear here so you can repeat them easily."
                    } else {
                        "Voice history saving is currently turned off. Turn it on above if you want to keep recent commands."
                    },
                    modifier = Modifier.widthIn(max = 640.dp)
                )
            }
        } else {
            items(history, key = { it.id }) { entry ->
                HealthcareCard(modifier = Modifier.widthIn(max = 640.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "\"${entry.spokenQuery}\"",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = entry.assistantResponse,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                                    .format(Date(entry.timestampMillis)),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = { onDeleteEntry(entry.id) },
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Delete,
                                contentDescription = "Delete history item",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    SecondaryOutlinedButton(
                        text = "Run Command Again",
                        leadingIcon = Icons.Rounded.Mic,
                        onClick = { onReplayCommand(entry.spokenQuery) }
                    )
                }
            }
        }
    }
}
