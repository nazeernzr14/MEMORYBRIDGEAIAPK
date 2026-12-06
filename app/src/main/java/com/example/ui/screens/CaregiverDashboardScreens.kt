package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Emergency
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MailOutline
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.example.data.model.CareSpace
import com.example.data.model.CaregiverConnection
import com.example.data.model.CaregiverInvitation
import com.example.data.model.ConnectionStatus
import com.example.data.model.InvitationStatus
import com.example.data.model.UserProfile
import com.example.ui.components.ConnectionStatusPill
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.HealthcareCard
import com.example.ui.components.HomeFeatureTile
import com.example.ui.components.NotificationReadinessCard
import com.example.ui.components.PrimaryActionButton
import com.example.ui.components.SecondaryOutlinedButton
import com.example.ui.components.StatusPill
import com.example.utils.ValidationResult
import com.example.utils.ValidationUtils

data class CaregiverDailySupportSummary(
    val dosesTakenToday: Int = 0,
    val totalDosesToday: Int = 0,
    val routinesCompletedToday: Int = 0,
    val totalRoutinesToday: Int = 0,
    val upcomingEventsCount: Int = 0,
    val nextEventLabel: String? = null,
    val latestSharedMoodLabel: String? = null,
    val gamesPlayedToday: Int = 0,
    val gamesPlayedThisWeek: Int = 0
)

@Composable
fun CaregiverHomeScreen(
    profile: UserProfile,
    careSpace: CareSpace?,
    connections: List<CaregiverConnection>,
    incomingInvitations: List<CaregiverInvitation>,
    selectedPatientUid: String,
    unreadMedicineAlertsCount: Int,
    activeSosAlertsCount: Int,
    isSubmitting: Boolean,
    dailySummary: CaregiverDailySupportSummary = CaregiverDailySupportSummary(),
    onSelectPatient: (String) -> Unit,
    onOpenConnections: () -> Unit,
    onOpenAccount: () -> Unit,
    onOpenEmergencyAlerts: () -> Unit,
    onOpenPatientChat: () -> Unit,
    onOpenDailyLife: () -> Unit,
    onOpenGames: () -> Unit,
    onOpenMedicines: () -> Unit,
    onOpenMemories: () -> Unit,
    onAcceptInvitation: (CaregiverInvitation) -> Unit,
    onDeclineInvitation: (CaregiverInvitation) -> Unit,
    onRequestConnection: (careCode: String, message: String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val approvedConnections = remember(connections) {
        connections.filter {
            it.caregiverUid == profile.uid &&
                it.parsedStatus == ConnectionStatus.ACCEPTED &&
                it.patientConsent
        }
    }
    val pendingInvitations = remember(incomingInvitations) {
        incomingInvitations.filter { it.parsedStatus == InvitationStatus.PENDING }
    }
    val pendingOutgoing = remember(connections) {
        connections.filter { it.caregiverUid == profile.uid && it.parsedStatus == ConnectionStatus.PENDING }
    }
    val activeConnection = approvedConnections.firstOrNull { it.patientUid == selectedPatientUid }
        ?: approvedConnections.firstOrNull()

    CaregiverSectionContainer {
        // Caregiver Header Card
        item {
            HealthcareCard(
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
            ) {
                StatusPill(
                    label = "Family Caregiver Dashboard",
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.primary,
                    icon = Icons.Rounded.MedicalServices
                )
                Text(
                    text = "Welcome, ${profile.fullName}",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.testTag("caregiver_greeting_text")
                )
                Text(
                    text = if (approvedConnections.isNotEmpty()) {
                        "Supporting ${approvedConnections.size} connected ${if (approvedConnections.size == 1) "loved one" else "loved ones"} living with Alzheimer's disease with calm, consent-based daily visibility."
                    } else {
                        "Accept an invitation from your loved one or send a connection request using their 6-character Care Code."
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Urgent Active Emergency SOS Banner for Caregiver
        if (activeSosAlertsCount > 0) {
            item {
                HealthcareCard(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    borderColor = MaterialTheme.colorScheme.error
                ) {
                    StatusPill(
                        label = "$activeSosAlertsCount Active SOS Alert${if (activeSosAlertsCount == 1) "" else "s"}",
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                        icon = Icons.Rounded.Emergency
                    )
                    Text(
                        text = "${activeConnection?.patientName ?: "Your patient"} requested urgent help.",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                    PrimaryActionButton(
                        text = "Open Emergency Alerts Now",
                        leadingIcon = Icons.Rounded.Emergency,
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                        onClick = onOpenEmergencyAlerts,
                        modifier = Modifier.testTag("caregiver_urgent_sos_button")
                    )
                }
            }
        }


        // Caregiver feature hub: the primary tools stay visible from the home screen.
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Care Tools",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Choose a card to open a feature.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    HomeFeatureTile(
                        title = "Connections",
                        description = "${approvedConnections.size} connected • ${pendingInvitations.size} invitations",
                        icon = Icons.Rounded.Groups,
                        onClick = onOpenConnections,
                        modifier = Modifier.weight(1f)
                    )
                    HomeFeatureTile(
                        title = "Messages",
                        description = "Chat with your loved one",
                        icon = Icons.AutoMirrored.Rounded.Chat,
                        onClick = onOpenPatientChat,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    HomeFeatureTile(
                        title = "Medicines",
                        description = if (activeConnection == null) "Connect a patient first" else "Schedules & medicine history",
                        icon = Icons.Rounded.Medication,
                        onClick = onOpenMedicines,
                        modifier = Modifier.weight(1f)
                    )
                    HomeFeatureTile(
                        title = "Daily Routine",
                        description = "Tasks, diary & appointments",
                        icon = Icons.Rounded.CalendarMonth,
                        onClick = onOpenDailyLife,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    HomeFeatureTile(
                        title = "Brain Activities",
                        description = "View activity progress",
                        icon = Icons.Rounded.Extension,
                        onClick = onOpenGames,
                        modifier = Modifier.weight(1f)
                    )
                    HomeFeatureTile(
                        title = "Life Story & Faces",
                        description = "View shared memories",
                        icon = Icons.Rounded.PhotoLibrary,
                        onClick = onOpenMemories,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    HomeFeatureTile(
                        title = "Emergency Alerts",
                        description = if (activeSosAlertsCount > 0) "${activeSosAlertsCount} active alert(s)" else "Review urgent requests",
                        icon = Icons.Rounded.Emergency,
                        onClick = onOpenEmergencyAlerts,
                        modifier = Modifier.weight(1f),
                        isEmergency = activeSosAlertsCount > 0
                    )
                    HomeFeatureTile(
                        title = "Caregiver Settings",
                        description = "Profile & preferences",
                        icon = Icons.Rounded.Person,
                        onClick = onOpenAccount,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Daily Support Overview for Selected Approved Patient (Respecting Granular Permissions)
        if (activeConnection != null) {
            item {
                HealthcareCard(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                ) {
                    Text(
                        text = "Today's Care Overview • ${activeConnection.patientName}",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("caregiver_daily_overview_header")
                    )
                    Text(
                        text = "Live summary based only on permissions ${activeConnection.patientName} has granted you.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (activeConnection.canViewMedicineSchedules || activeConnection.canViewMedicineHistory) {
                            CaregiverOverviewMetricTile(
                                label = "Medicines Today",
                                value = if (dailySummary.totalDosesToday > 0) {
                                    "${dailySummary.dosesTakenToday}/${dailySummary.totalDosesToday} taken"
                                } else {
                                    "None due"
                                },
                                onClick = onOpenMedicines,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("caregiver_overview_medicines")
                            )
                        }
                        if (activeConnection.canViewRoutines) {
                            CaregiverOverviewMetricTile(
                                label = "Daily Routines",
                                value = if (dailySummary.totalRoutinesToday > 0) {
                                    "${dailySummary.routinesCompletedToday}/${dailySummary.totalRoutinesToday} done"
                                } else {
                                    "None set"
                                },
                                onClick = onOpenDailyLife,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("caregiver_overview_routines")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CaregiverOverviewMetricTile(
                            label = "Appointments",
                            value = dailySummary.nextEventLabel?.take(28)
                                ?: if (dailySummary.upcomingEventsCount > 0) {
                                    "${dailySummary.upcomingEventsCount} upcoming"
                                } else {
                                    "None scheduled"
                                },
                            onClick = onOpenDailyLife,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("caregiver_overview_events")
                        )
                        if (activeConnection.canViewGameProgress) {
                            CaregiverOverviewMetricTile(
                                label = "Brain Activities",
                                value = "${dailySummary.gamesPlayedToday} today • ${dailySummary.gamesPlayedThisWeek}/wk",
                                onClick = onOpenGames,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("caregiver_overview_games")
                            )
                        }
                    }

                    if (activeConnection.canViewMoodRecords && !dailySummary.latestSharedMoodLabel.isNullOrBlank()) {
                        Text(
                            text = "Latest shared mood check-in: ${dailySummary.latestSharedMoodLabel}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.testTag("caregiver_overview_mood")
                        )
                    }

                    SecondaryOutlinedButton(
                        text = "Send Caregiver Note or Message",
                        leadingIcon = Icons.AutoMirrored.Rounded.Chat,
                        onClick = onOpenPatientChat,
                        modifier = Modifier.testTag("caregiver_overview_chat_button")
                    )
                }
            }
        }

        // Incoming Patient Invitations
        if (pendingInvitations.isNotEmpty()) {
            item {
                Text(
                    text = "Patient Invitations (${pendingInvitations.size})",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            items(pendingInvitations, key = { it.resolvedId }) { invitation ->
                IncomingInvitationCard(
                    invitation = invitation,
                    isSubmitting = isSubmitting,
                    onAccept = { onAcceptInvitation(invitation) },
                    onDecline = { onDeclineInvitation(invitation) }
                )
            }
        }

        // Approved Patients Overview
        item {
            Text(
                text = "Approved Patients (${approvedConnections.size})",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        if (approvedConnections.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.Person,
                    title = "No Authorized Connections Yet",
                    message = "Family caregivers and authorized family members can only view a loved one's Care Space after explicit invitation or approval. Enter their Care Code below to request access."
                )
            }
            item {
                CareCodeRequestCard(
                    isSubmitting = isSubmitting,
                    onSubmit = onRequestConnection
                )
            }
        } else {
            items(approvedConnections, key = { it.resolvedId }) { conn ->
                val isSelected = conn.patientUid == activeConnection?.patientUid
                ApprovedPatientCard(
                    connection = conn,
                    isSelected = isSelected,
                    unreadAlertsCount = if (isSelected) unreadMedicineAlertsCount else 0,
                    activeSosCount = if (isSelected) activeSosAlertsCount else 0,
                    onSelect = { onSelectPatient(conn.patientUid) },
                    onOpenEmergencyAlerts = {
                        onSelectPatient(conn.patientUid)
                        onOpenEmergencyAlerts()
                    },
                    onOpenPatientChat = {
                        onSelectPatient(conn.patientUid)
                        onOpenPatientChat()
                    },
                    onOpenDailyLife = {
                        onSelectPatient(conn.patientUid)
                        onOpenDailyLife()
                    },
                    onOpenGames = {
                        onSelectPatient(conn.patientUid)
                        onOpenGames()
                    },
                    onOpenMedicines = {
                        onSelectPatient(conn.patientUid)
                        onOpenMedicines()
                    },
                    onOpenMemories = {
                        onSelectPatient(conn.patientUid)
                        onOpenMemories()
                    }
                )
            }
        }

        if (pendingOutgoing.isNotEmpty()) {
            item {
                HealthcareCard(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                    borderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.3f)
                ) {
                    Text(
                        text = "${pendingOutgoing.size} outgoing request${if (pendingOutgoing.size == 1) "" else "s"} awaiting patient approval.",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Text(
                        text = "You can review or cancel pending requests in the Connections tab.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }

        item {
            NotificationReadinessCard(onStatusFeedback = onShowMessage)
        }

        item {
            HealthcareCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                Text(
                    text = "Family Caregiver Notice: MemoryBridge AI supports authorized family caregivers with consent-based daily visibility for people living with Alzheimer's disease. It is not a medical device and never replaces physicians, clinical care, or local emergency services.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("caregiver_medical_disclaimer")
                )
            }
        }
    }
}

@Composable
private fun CaregiverOverviewMetricTile(
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun CaregiverConnectionsScreen(
    profile: UserProfile,
    connections: List<CaregiverConnection>,
    incomingInvitations: List<CaregiverInvitation>,
    selectedPatientUid: String,
    isSubmitting: Boolean,
    onSelectPatient: (String) -> Unit,
    onAcceptInvitation: (CaregiverInvitation) -> Unit,
    onDeclineInvitation: (CaregiverInvitation) -> Unit,
    onRequestConnection: (careCode: String, message: String) -> Unit,
    onCancelPendingConnection: (CaregiverConnection) -> Unit,
    onRevokeConnection: (CaregiverConnection) -> Unit
) {
    val pendingInvitations = remember(incomingInvitations) {
        incomingInvitations.filter { it.parsedStatus == InvitationStatus.PENDING }
    }
    val approvedConnections = remember(connections) {
        connections.filter {
            it.caregiverUid == profile.uid &&
                it.parsedStatus == ConnectionStatus.ACCEPTED &&
                it.patientConsent
        }
    }
    val pendingRequests = remember(connections) {
        connections.filter { it.caregiverUid == profile.uid && it.parsedStatus == ConnectionStatus.PENDING }
    }
    val pastConnections = remember(connections) {
        connections.filter {
            it.caregiverUid == profile.uid &&
                (it.parsedStatus == ConnectionStatus.REJECTED || it.parsedStatus == ConnectionStatus.REVOKED)
        }
    }

    var connectionToRevoke by remember { mutableStateOf<CaregiverConnection?>(null) }

    if (connectionToRevoke != null) {
        val target = connectionToRevoke!!
        AlertDialog(
            onDismissRequest = { connectionToRevoke = null },
            title = { Text("Disconnect from ${target.patientName}?") },
            text = {
                Text(
                    "You will immediately lose access to ${target.patientName}'s Memory Book and Important People until re-approved."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        connectionToRevoke = null
                        onRevokeConnection(target)
                    },
                    modifier = Modifier.testTag("confirm_caregiver_disconnect_button")
                ) {
                    Text("Disconnect", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { connectionToRevoke = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    CaregiverSectionContainer {
        item {
            Text(
                text = "Family Connections",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Accept patient invitations, send secure Care Code requests, and view only patients who have granted consent.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Incoming Invitations from Patients
        if (pendingInvitations.isNotEmpty()) {
            item {
                Text(
                    text = "Incoming Patient Invitations (${pendingInvitations.size})",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            items(pendingInvitations, key = { it.resolvedId }) { invitation ->
                IncomingInvitationCard(
                    invitation = invitation,
                    isSubmitting = isSubmitting,
                    onAccept = { onAcceptInvitation(invitation) },
                    onDecline = { onDeclineInvitation(invitation) }
                )
            }
        }

        // Send Request via Care Code
        item {
            CareCodeRequestCard(
                isSubmitting = isSubmitting,
                onSubmit = onRequestConnection
            )
        }

        // Outgoing Pending Requests
        if (pendingRequests.isNotEmpty()) {
            item {
                Text(
                    text = "Pending Requests (${pendingRequests.size})",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            items(pendingRequests, key = { it.resolvedId }) { req ->
                HealthcareCard {
                    ConnectionStatusPill(status = ConnectionStatus.PENDING)
                    Text(
                        text = req.patientName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Care Code used: ${req.careCodeUsed}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    SecondaryOutlinedButton(
                        text = "Cancel Pending Request",
                        leadingIcon = Icons.Rounded.Cancel,
                        contentColor = MaterialTheme.colorScheme.error,
                        enabled = !isSubmitting,
                        onClick = { onCancelPendingConnection(req) },
                        modifier = Modifier.testTag("cancel_pending_request_${req.resolvedId}")
                    )
                }
            }
        }

        // Approved Patients
        item {
            Text(
                text = "Connected Patients (${approvedConnections.size})",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        if (approvedConnections.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.PersonAdd,
                    title = "No Active Patient Connections",
                    message = "Once a patient approves your request or you accept their invitation, they will appear here."
                )
            }
        } else {
            items(approvedConnections, key = { it.resolvedId }) { conn ->
                HealthcareCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = conn.patientName,
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (conn.patientUid == selectedPatientUid) "Currently selected in Memory Book" else "Tap below to switch active patient",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    ConnectionStatusPill(status = ConnectionStatus.ACCEPTED)
                    StatusPill(
                        label = if (conn.canEditMemories) "Can View, Add & Edit Memories" else "Can View & Add Memories Only",
                        containerColor = if (conn.canEditMemories) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        contentColor = if (conn.canEditMemories) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        icon = if (conn.canEditMemories) Icons.Rounded.Edit else Icons.Rounded.Lock
                    )
                    StatusPill(
                        label = if (conn.canManageMedicineSchedules) {
                            "Medicines: Can Adjust Reminder Schedule"
                        } else {
                            "Medicines: Read-Only Monitoring"
                        },
                        containerColor = if (conn.canManageMedicineSchedules) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        contentColor = if (conn.canManageMedicineSchedules) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        icon = Icons.Rounded.Medication
                    )
                    if (conn.patientUid != selectedPatientUid) {
                        PrimaryActionButton(
                            text = "Select ${conn.patientName}",
                            onClick = { onSelectPatient(conn.patientUid) }
                        )
                    }
                    SecondaryOutlinedButton(
                        text = "Disconnect from Patient",
                        leadingIcon = Icons.Rounded.LinkOff,
                        contentColor = MaterialTheme.colorScheme.error,
                        enabled = !isSubmitting,
                        onClick = { connectionToRevoke = conn },
                        modifier = Modifier.testTag("caregiver_revoke_${conn.patientUid}")
                    )
                }
            }
        }

        if (pastConnections.isNotEmpty()) {
            item {
                Text(
                    text = "Previous Connections",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            items(pastConnections, key = { it.resolvedId }) { past ->
                HealthcareCard {
                    Text(
                        text = past.patientName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    ConnectionStatusPill(status = past.parsedStatus)
                }
            }
        }
    }
}

@Composable
private fun IncomingInvitationCard(
    invitation: CaregiverInvitation,
    isSubmitting: Boolean,
    onAccept: () -> Unit,
    onDecline: () -> Unit
) {
    HealthcareCard(
        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
        borderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)
    ) {
        StatusPill(
            label = "Patient Invitation",
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.primary,
            icon = Icons.Rounded.MailOutline
        )
        Text(
            text = "${invitation.patientName} invited you to connect",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        if (invitation.inviteMessage.isNotBlank()) {
            Text(
                text = "\"${invitation.inviteMessage}\"",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Text(
            text = if (invitation.canEditMemories) {
                "Permissions: View Memory Book, add memories, and edit memories."
            } else {
                "Permissions: View Memory Book, Important People, and add new memories."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        PrimaryActionButton(
            text = "Accept Invitation",
            leadingIcon = Icons.Rounded.CheckCircle,
            isLoading = isSubmitting,
            onClick = onAccept,
            modifier = Modifier.testTag("accept_invitation_button")
        )
        SecondaryOutlinedButton(
            text = "Decline",
            leadingIcon = Icons.Rounded.Close,
            contentColor = MaterialTheme.colorScheme.error,
            enabled = !isSubmitting,
            onClick = onDecline,
            modifier = Modifier.testTag("decline_invitation_button")
        )
    }
}

@Composable
private fun ApprovedPatientCard(
    connection: CaregiverConnection,
    isSelected: Boolean,
    unreadAlertsCount: Int,
    activeSosCount: Int,
    onSelect: () -> Unit,
    onOpenEmergencyAlerts: () -> Unit,
    onOpenPatientChat: () -> Unit,
    onOpenDailyLife: () -> Unit,
    onOpenGames: () -> Unit,
    onOpenMedicines: () -> Unit,
    onOpenMemories: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onSelect),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            }
        ),
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = connection.patientName,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (connection.canManageMedicineSchedules) {
                            "Medicine schedule updates permitted"
                        } else {
                            "Medicine & memory monitoring active"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            PrimaryActionButton(
                text = if (unreadAlertsCount > 0) {
                    "Medicines & Alerts ($unreadAlertsCount New)"
                } else {
                    "Open ${connection.patientName}'s Medicines"
                },
                leadingIcon = Icons.Rounded.Medication,
                onClick = onOpenMedicines,
                modifier = Modifier.testTag("caregiver_open_medicines_${connection.patientUid}")
            )
            SecondaryOutlinedButton(
                text = "Routines, Shared Diary & Calendar",
                leadingIcon = Icons.Rounded.CalendarMonth,
                onClick = onOpenDailyLife,
                modifier = Modifier.testTag("caregiver_open_daily_${connection.patientUid}")
            )
            SecondaryOutlinedButton(
                text = "Open ${connection.patientName}'s Memory Book",
                leadingIcon = Icons.Rounded.PhotoLibrary,
                onClick = onOpenMemories,
                modifier = Modifier.testTag("caregiver_open_memories_${connection.patientUid}")
            )
            SecondaryOutlinedButton(
                text = if (activeSosCount > 0) {
                    "Emergency Alerts ($activeSosCount Active)"
                } else {
                    "Emergency Alerts & Safe Places"
                },
                leadingIcon = Icons.Rounded.Emergency,
                contentColor = if (activeSosCount > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                onClick = onOpenEmergencyAlerts,
                modifier = Modifier.testTag("caregiver_open_alerts_${connection.patientUid}")
            )
            SecondaryOutlinedButton(
                text = "Message ${connection.patientName}",
                leadingIcon = Icons.AutoMirrored.Rounded.Chat,
                onClick = onOpenPatientChat,
                modifier = Modifier.testTag("caregiver_open_chat_${connection.patientUid}")
            )
            SecondaryOutlinedButton(
                text = "View Brain Activities Progress",
                leadingIcon = Icons.Rounded.Extension,
                onClick = onOpenGames,
                modifier = Modifier.testTag("caregiver_open_games_${connection.patientUid}")
            )
        }
    }
}

@Composable
private fun CareCodeRequestCard(
    isSubmitting: Boolean,
    onSubmit: (careCode: String, message: String) -> Unit
) {
    var careCode by rememberSaveable { mutableStateOf("") }
    var message by rememberSaveable { mutableStateOf("") }
    var errorText by rememberSaveable { mutableStateOf<String?>(null) }

    HealthcareCard {
        Text(
            text = "Request Patient Connection",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = "Enter a patient's 6-character Care Code to submit a consent request. Access starts only after the patient approves.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedTextField(
            value = careCode,
            onValueChange = { raw ->
                careCode = raw.uppercase().filter { it.isLetterOrDigit() }.take(12)
                errorText = null
            },
            label = { Text("6-Character Patient Care Code") },
            placeholder = { Text("e.g. K7M4P9") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("caregiver_connect_code_input")
        )
        OutlinedTextField(
            value = message,
            onValueChange = {
                message = it.take(200)
                errorText = null
            },
            label = { Text("Introduction Note (Optional)") },
            placeholder = { Text("e.g. Hi Mom, it's Maya") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("caregiver_connect_message_input")
        )
        if (errorText != null) {
            Text(
                text = errorText ?: "",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.testTag("caregiver_connect_error")
            )
        }
        PrimaryActionButton(
            text = "Send Connection Request",
            leadingIcon = Icons.Rounded.Send,
            isLoading = isSubmitting,
            onClick = {
                val codeCheck = ValidationUtils.validateCareCode(careCode)
                val msgCheck = ValidationUtils.validateRequestMessage(message)
                when {
                    codeCheck is ValidationResult.Invalid -> errorText = codeCheck.message
                    msgCheck is ValidationResult.Invalid -> errorText = msgCheck.message
                    else -> {
                        errorText = null
                        onSubmit(careCode.trim(), message.trim())
                        careCode = ""
                        message = ""
                    }
                }
            },
            modifier = Modifier.testTag("caregiver_send_request_button")
        )
    }
}

@Composable
private fun CaregiverSectionContainer(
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
