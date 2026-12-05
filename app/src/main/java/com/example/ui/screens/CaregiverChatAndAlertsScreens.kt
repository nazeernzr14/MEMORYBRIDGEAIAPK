package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Emergency
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.dp
import com.example.data.model.CaregiverConnection
import com.example.data.model.ChatMessage
import com.example.data.model.EmergencyContact
import com.example.data.model.SafetyValidation
import com.example.data.model.SosEvent
import com.example.data.model.SosStatus
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.HealthcareCard
import com.example.ui.components.PrimaryActionButton
import com.example.ui.components.SecondaryOutlinedButton
import com.example.ui.components.StatusPill
import com.example.utils.launchActivitySafely
import com.example.viewmodel.MessagingUiState
import com.example.viewmodel.SafetySosUiState
import java.text.DateFormat
import java.util.Date

@Composable
fun CaregiverChatScreen(
    currentUser: UserProfile,
    approvedConnections: List<CaregiverConnection>,
    selectedPartnerUid: String,
    messagingState: MessagingUiState,
    onSelectPartner: (CaregiverConnection) -> Unit,
    onSendMessage: (CaregiverConnection, String, () -> Unit) -> Unit,
    onMarkMessagesRead: () -> Unit,
    onOpenConnections: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val isPatient = currentUser.parsedRole == UserRole.PATIENT
    val activeConnection = approvedConnections.firstOrNull { conn ->
        if (isPatient) conn.caregiverUid == selectedPartnerUid else conn.patientUid == selectedPartnerUid
    } ?: approvedConnections.firstOrNull()

    var draftText by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(activeConnection?.connectionId, messagingState.messages.size) {
        if (activeConnection != null) {
            onMarkMessagesRead()
            if (messagingState.messages.isNotEmpty()) {
                listState.animateScrollToItem(messagingState.messages.lastIndex)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("caregiver_chat_screen")
    ) {
        // Header
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("chat_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isPatient) "Messages with Caregivers" else "Messages with Patient",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = activeConnection?.let {
                                val partnerName = if (isPatient) it.caregiverName else it.patientName
                                "Connected with $partnerName"
                            } ?: "Consent-protected private care chat",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (approvedConnections.size > 1) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        items(approvedConnections, key = { it.connectionId }) { conn ->
                            val label = if (isPatient) conn.caregiverName else conn.patientName
                            FilterChip(
                                selected = activeConnection?.connectionId == conn.connectionId,
                                onClick = { onSelectPartner(conn) },
                                label = { Text(label) },
                                modifier = Modifier.heightIn(min = 44.dp)
                            )
                        }
                    }
                }
            }
        }

        if (activeConnection == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier.widthIn(max = 520.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    EmptyStateCard(
                        icon = Icons.Rounded.Lock,
                        title = "Authorized Connection Required",
                        message = if (isPatient) {
                            "Approve a caregiver in Family Connections before exchanging private messages."
                        } else {
                            "Messaging is available only after a patient approves your Care Code connection."
                        }
                    )
                    PrimaryActionButton(
                        text = "Open Family Connections",
                        leadingIcon = Icons.Rounded.Groups,
                        onClick = onOpenConnections
                    )
                }
            }
            return
        }

        // Messages List
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (messagingState.isLoading && messagingState.messages.isEmpty()) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            } else if (messagingState.messages.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyStateCard(
                        icon = Icons.AutoMirrored.Rounded.Chat,
                        title = "Start the Conversation",
                        message = "Send a warm hello, a check-in, or a helpful reminder. Only you and ${if (isPatient) activeConnection.caregiverName else activeConnection.patientName} can see these messages.",
                        modifier = Modifier.widthIn(max = 520.dp)
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(messagingState.messages, key = { it.messageId }) { msg ->
                        val isMine = msg.senderUid == currentUser.uid
                        ChatBubbleItem(
                            message = msg,
                            isMine = isMine
                        )
                    }
                }
            }
        }

        // Compose Bar
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = draftText,
                    onValueChange = { draftText = it },
                    placeholder = { Text("Write a clear message…") },
                    maxLines = 4,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (draftText.isNotBlank() && !messagingState.isSending) {
                                val textToSend = draftText
                                onSendMessage(activeConnection, textToSend) {
                                    draftText = ""
                                }
                            }
                        }
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_message_input")
                )
                Surface(
                    shape = CircleShape,
                    color = if (draftText.isNotBlank() && !messagingState.isSending) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    modifier = Modifier.size(52.dp)
                ) {
                    IconButton(
                        enabled = draftText.isNotBlank() && !messagingState.isSending,
                        onClick = {
                            val textToSend = draftText
                            onSendMessage(activeConnection, textToSend) {
                                draftText = ""
                            }
                        },
                        modifier = Modifier
                            .size(52.dp)
                            .testTag("chat_send_button")
                    ) {
                        if (messagingState.isSending) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = "Send message",
                                tint = if (draftText.isNotBlank()) {
                                    MaterialTheme.colorScheme.onPrimary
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

@Composable
private fun ChatBubbleItem(
    message: ChatMessage,
    isMine: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isMine) 18.dp else 4.dp,
                bottomEnd = if (isMine) 4.dp else 18.dp
            ),
            color = if (isMine) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            },
            border = BorderStroke(
                1.dp,
                if (isMine) MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                else MaterialTheme.colorScheme.outlineVariant
            ),
            modifier = Modifier.widthIn(max = 310.dp)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = message.messageText,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (isMine) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier.align(Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(message.sentAt)),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (isMine) {
                        Icon(
                            imageVector = if (message.isRead) Icons.Rounded.DoneAll else Icons.Rounded.Done,
                            contentDescription = if (message.isRead) "Read" else "Sent",
                            tint = if (message.isRead) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CaregiverEmergencyAlertsScreen(
    caregiverProfile: UserProfile,
    activeConnection: CaregiverConnection?,
    safetyState: SafetySosUiState,
    onAcknowledgeSos: (SosEvent) -> Unit,
    onResolveSos: (SosEvent) -> Unit,
    onOpenChat: () -> Unit,
    onOpenConnections: () -> Unit,
    onShowMessage: (String) -> Unit,
    onBack: () -> Unit
) {
    var selectedSosId by rememberSaveable { mutableStateOf<String?>(null) }
    var showSafePlaces by rememberSaveable { mutableStateOf(false) }

    if (showSafePlaces) {
        SafePlacesScreen(
            safePlaces = safetyState.safePlaces,
            isPatientOwner = false,
            isSubmitting = false,
            onAddPlace = {},
            onEditPlace = {},
            onDeletePlace = {},
            onBack = { showSafePlaces = false }
        )
        return
    }

    val detailEvent = selectedSosId?.let { id -> safetyState.sosEvents.firstOrNull { it.sosId == id } }
    if (detailEvent != null) {
        SosDetailsScreen(
            event = detailEvent,
            isPatientOwner = false,
            primaryContact = safetyState.primaryContact,
            isSubmitting = safetyState.isSubmitting,
            onPatientCancel = {},
            onPatientResolve = {},
            onCaregiverAcknowledge = { onAcknowledgeSos(detailEvent) },
            onCaregiverResolve = { onResolveSos(detailEvent) },
            onShowMessage = onShowMessage,
            onBack = { selectedSosId = null }
        )
        return
    }

    BackHandler { onBack() }

    val context = LocalContext.current
    var contactPendingCall by remember { mutableStateOf<EmergencyContact?>(null) }

    if (contactPendingCall != null) {
        val target = contactPendingCall!!
        ConfirmDialDialog(
            contactName = target.name,
            phoneNumber = target.phoneNumber,
            onConfirm = {
                contactPendingCall = null
                val intent = SafetyValidation.buildDialIntent(target.phoneNumber)
                if (intent != null && !context.launchActivitySafely(intent)) {
                    onShowMessage("Phone dialer is unavailable on this device.")
                }
            },
            onDismiss = { contactPendingCall = null }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("caregiver_emergency_alerts_screen"),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(
                modifier = Modifier.widthIn(max = 640.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("caregiver_alerts_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Emergency Alerts & Safety",
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Text(
                            text = activeConnection?.let { "Monitoring ${it.patientName}'s SOS alerts" }
                                ?: "Connect with a patient to receive SOS alerts",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        if (activeConnection == null) {
            item {
                Column(
                    modifier = Modifier.widthIn(max = 640.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    EmptyStateCard(
                        icon = Icons.Rounded.Lock,
                        title = "Patient Consent Required",
                        message = "You will see Emergency SOS alerts and Safe Places here after a patient approves your caregiver connection."
                    )
                    PrimaryActionButton(
                        text = "Open Family Connections",
                        leadingIcon = Icons.Rounded.Groups,
                        onClick = onOpenConnections
                    )
                }
            }
            return@LazyColumn
        }

        item {
            Row(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SecondaryOutlinedButton(
                    text = "Message Patient",
                    leadingIcon = Icons.AutoMirrored.Rounded.Chat,
                    onClick = onOpenChat,
                    modifier = Modifier.weight(1f)
                )
                SecondaryOutlinedButton(
                    text = "Safe Places (${safetyState.safePlaces.size})",
                    leadingIcon = Icons.Rounded.Place,
                    onClick = { showSafePlaces = true },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (safetyState.sosEvents.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.NotificationsActive,
                    title = "No Emergency Alerts",
                    message = "All quiet right now. If ${activeConnection.patientName} activates Emergency SOS, it will appear here in real time.",
                    modifier = Modifier.widthIn(max = 640.dp)
                )
            }
        } else {
            items(safetyState.sosEvents, key = { it.sosId }) { ev ->
                val isUrgent = ev.parsedStatus == SosStatus.ACTIVE
                HealthcareCard(
                    modifier = Modifier.widthIn(max = 640.dp),
                    containerColor = if (isUrgent) {
                        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    borderColor = if (isUrgent) {
                        MaterialTheme.colorScheme.error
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
                            text = ev.patientName.ifBlank { activeConnection.patientName },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        StatusPill(
                            label = ev.parsedStatus.label,
                            containerColor = when (ev.parsedStatus) {
                                SosStatus.ACTIVE -> MaterialTheme.colorScheme.error
                                SosStatus.ACKNOWLEDGED -> MaterialTheme.colorScheme.secondaryContainer
                                SosStatus.RESOLVED -> MaterialTheme.colorScheme.tertiaryContainer
                                SosStatus.CANCELLED -> MaterialTheme.colorScheme.surfaceVariant
                            },
                            contentColor = when (ev.parsedStatus) {
                                SosStatus.ACTIVE -> MaterialTheme.colorScheme.onError
                                SosStatus.ACKNOWLEDGED -> MaterialTheme.colorScheme.onSecondaryContainer
                                SosStatus.RESOLVED -> MaterialTheme.colorScheme.onTertiaryContainer
                                SosStatus.CANCELLED -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }

                    Text(
                        text = "Activated: ${DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(ev.activatedAt))}",
                        style = MaterialTheme.typography.bodyMedium
                    )

                    if (ev.locationAddress.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocationOn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = ev.locationAddress,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }

                    if (ev.notes.isNotBlank()) {
                        Text(
                            text = "Note: ${ev.notes}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (ev.parsedStatus == SosStatus.ACTIVE) {
                            PrimaryActionButton(
                                text = "Acknowledge",
                                leadingIcon = Icons.Rounded.CheckCircle,
                                isLoading = safetyState.isSubmitting,
                                onClick = { onAcknowledgeSos(ev) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("caregiver_ack_sos_button")
                            )
                        }
                        if (ev.isOpen) {
                            SecondaryOutlinedButton(
                                text = "Resolve",
                                leadingIcon = Icons.Rounded.TaskAlt,
                                enabled = !safetyState.isSubmitting,
                                onClick = { onResolveSos(ev) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("caregiver_resolve_sos_button")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SecondaryOutlinedButton(
                            text = "View SOS Details",
                            onClick = { selectedSosId = ev.sosId },
                            modifier = Modifier.weight(1f)
                        )
                        val primaryContact = safetyState.primaryContact
                        if (primaryContact != null) {
                            Spacer(modifier = Modifier.width(10.dp))
                            SecondaryOutlinedButton(
                                text = "Call Contact",
                                leadingIcon = Icons.Rounded.Call,
                                onClick = { contactPendingCall = primaryContact },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        item {
            Surface(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Safety Notice: In-app SOS alerts depend on network connectivity and do not contact emergency services. If you believe ${activeConnection.patientName} is in immediate danger, contact local emergency services directly.",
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
fun SosDetailsScreen(
    event: SosEvent,
    isPatientOwner: Boolean,
    primaryContact: EmergencyContact?,
    isSubmitting: Boolean,
    onPatientCancel: (String) -> Unit,
    onPatientResolve: (String) -> Unit,
    onCaregiverAcknowledge: () -> Unit,
    onCaregiverResolve: () -> Unit,
    onShowMessage: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    var showDialConfirm by remember { mutableStateOf(false) }

    if (showDialConfirm && primaryContact != null) {
        ConfirmDialDialog(
            contactName = primaryContact.name,
            phoneNumber = primaryContact.phoneNumber,
            onConfirm = {
                showDialConfirm = false
                val intent = SafetyValidation.buildDialIntent(primaryContact.phoneNumber)
                if (intent != null && !context.launchActivitySafely(intent)) {
                    onShowMessage("Phone dialer is unavailable on this device.")
                }
            },
            onDismiss = { showDialConfirm = false }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("sos_details_screen"),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(
                modifier = Modifier.widthIn(max = 640.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("sos_details_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                    Text(
                        text = "SOS Event Details",
                        style = MaterialTheme.typography.headlineSmall
                    )
                }

                HealthcareCard {
                    StatusPill(
                        label = event.parsedStatus.label,
                        containerColor = when (event.parsedStatus) {
                            SosStatus.ACTIVE -> MaterialTheme.colorScheme.error
                            SosStatus.ACKNOWLEDGED -> MaterialTheme.colorScheme.secondaryContainer
                            SosStatus.RESOLVED -> MaterialTheme.colorScheme.tertiaryContainer
                            SosStatus.CANCELLED -> MaterialTheme.colorScheme.surfaceVariant
                        },
                        contentColor = when (event.parsedStatus) {
                            SosStatus.ACTIVE -> MaterialTheme.colorScheme.onError
                            SosStatus.ACKNOWLEDGED -> MaterialTheme.colorScheme.onSecondaryContainer
                            SosStatus.RESOLVED -> MaterialTheme.colorScheme.onTertiaryContainer
                            SosStatus.CANCELLED -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        icon = Icons.Rounded.Emergency
                    )

                    Text(
                        text = "Patient: ${event.patientName}",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = "Activated: ${DateFormat.getDateTimeInstance(DateFormat.LONG, DateFormat.SHORT).format(Date(event.activatedAt))}",
                        style = MaterialTheme.typography.bodyLarge
                    )

                    if (event.locationAddress.isNotBlank() || event.hasCoordinates) {
                        HealthcareCard(
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                        ) {
                            Text(
                                text = "Shared Foreground Location",
                                style = MaterialTheme.typography.titleSmall
                            )
                            if (event.locationAddress.isNotBlank()) {
                                Text(
                                    text = event.locationAddress,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            if (event.hasCoordinates) {
                                Text(
                                    text = "Coordinates: ${SafetyValidation.formatCoordinates(event.latitude, event.longitude)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        Text(
                            text = "Location: Not shared for this alert.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (event.notes.isNotBlank()) {
                        Text(
                            text = "Notes: ${event.notes}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }

                    if (event.acknowledgedByName.isNotBlank()) {
                        val ackTime = event.acknowledgedAt?.let {
                            DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(it))
                        }.orEmpty()
                        Text(
                            text = "Acknowledged by ${event.acknowledgedByName}${if (ackTime.isNotBlank()) " at $ackTime" else ""}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    if (event.resolvedAt != null) {
                        Text(
                            text = "Closed at ${DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(event.resolvedAt))}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (event.isOpen) {
                        if (isPatientOwner) {
                            PrimaryActionButton(
                                text = "Mark Myself Safe (Resolved)",
                                leadingIcon = Icons.Rounded.CheckCircle,
                                isLoading = isSubmitting,
                                onClick = { onPatientResolve(event.notes) }
                            )
                            SecondaryOutlinedButton(
                                text = "Cancel Alert",
                                enabled = !isSubmitting,
                                onClick = { onPatientCancel(event.notes) },
                                contentColor = MaterialTheme.colorScheme.error
                            )
                        } else {
                            if (event.parsedStatus == SosStatus.ACTIVE) {
                                PrimaryActionButton(
                                    text = "Acknowledge SOS Alert",
                                    leadingIcon = Icons.Rounded.CheckCircle,
                                    isLoading = isSubmitting,
                                    onClick = onCaregiverAcknowledge
                                )
                            }
                            SecondaryOutlinedButton(
                                text = "Mark SOS Resolved",
                                leadingIcon = Icons.Rounded.TaskAlt,
                                enabled = !isSubmitting,
                                onClick = onCaregiverResolve
                            )
                        }
                    }

                    if (primaryContact != null) {
                        SecondaryOutlinedButton(
                            text = "Call ${primaryContact.name} (${primaryContact.phoneNumber})",
                            leadingIcon = Icons.Rounded.Call,
                            onClick = { showDialConfirm = true }
                        )
                    }
                }
            }
        }
    }
}
