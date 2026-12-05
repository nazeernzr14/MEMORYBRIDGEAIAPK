package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContactPhone
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Emergency
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.CaregiverConnection
import com.example.data.model.CapturedLocation
import com.example.data.model.EmergencyContact
import com.example.data.model.SafePlace
import com.example.data.model.SafePlaceType
import com.example.data.model.SafetyValidation
import com.example.data.model.SosEvent
import com.example.data.model.SosStatus
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.HealthcareCard
import com.example.ui.components.PrimaryActionButton
import com.example.ui.components.SecondaryOutlinedButton
import com.example.ui.components.StatusPill
import com.example.utils.ForegroundLocationHelper
import com.example.utils.launchActivitySafely
import com.example.viewmodel.SafetySosUiState
import java.text.DateFormat
import java.util.Date

private enum class PatientSosSubScreen {
    SOS_HOME,
    CONTACTS,
    ADD_EDIT_CONTACT,
    SAFE_PLACES,
    ADD_EDIT_SAFE_PLACE,
    SOS_DETAILS
}

@Composable
fun PatientEmergencySosHubScreen(
    uiState: SafetySosUiState,
    approvedCaregivers: List<CaregiverConnection>,
    onActivateSos: (List<String>, String) -> Unit,
    onPatientUpdateSos: (SosEvent, SosStatus, String) -> Unit,
    onSaveContact: (EmergencyContact?, String, String, String, String, Boolean, () -> Unit) -> Unit,
    onSetPrimaryContact: (EmergencyContact) -> Unit,
    onDeleteContact: (EmergencyContact) -> Unit,
    onUpdateShareLocationOnSos: (Boolean) -> Unit,
    onUpdateSosCaregiverRecipients: (List<String>) -> Unit,
    onCaptureCurrentLocation: ((CapturedLocation?) -> Unit) -> Unit,
    onSaveSafePlace: (SafePlace?, String, SafePlaceType, String, Double?, Double?, String, () -> Unit) -> Unit,
    onDeleteSafePlace: (SafePlace) -> Unit,
    onShowMessage: (String) -> Unit,
    onBack: () -> Unit
) {
    var subScreen by rememberSaveable { mutableStateOf(PatientSosSubScreen.SOS_HOME) }
    var editingContact by remember { mutableStateOf<EmergencyContact?>(null) }
    var editingSafePlace by remember { mutableStateOf<SafePlace?>(null) }
    var selectedSosId by rememberSaveable { mutableStateOf<String?>(null) }

    when (subScreen) {
        PatientSosSubScreen.CONTACTS -> {
            EmergencyContactsScreen(
                contacts = uiState.emergencyContacts,
                isSubmitting = uiState.isSubmitting,
                onAddContact = {
                    editingContact = null
                    subScreen = PatientSosSubScreen.ADD_EDIT_CONTACT
                },
                onEditContact = { contact ->
                    editingContact = contact
                    subScreen = PatientSosSubScreen.ADD_EDIT_CONTACT
                },
                onSetPrimary = onSetPrimaryContact,
                onDeleteContact = onDeleteContact,
                onShowMessage = onShowMessage,
                onBack = { subScreen = PatientSosSubScreen.SOS_HOME }
            )
            return
        }

        PatientSosSubScreen.ADD_EDIT_CONTACT -> {
            AddEditEmergencyContactScreen(
                existing = editingContact,
                isSubmitting = uiState.isSubmitting,
                onSave = { name, rel, phone, email, primary ->
                    onSaveContact(editingContact, name, rel, phone, email, primary) {
                        editingContact = null
                        subScreen = PatientSosSubScreen.CONTACTS
                    }
                },
                onCancel = {
                    editingContact = null
                    subScreen = PatientSosSubScreen.CONTACTS
                }
            )
            return
        }

        PatientSosSubScreen.SAFE_PLACES -> {
            SafePlacesScreen(
                safePlaces = uiState.safePlaces,
                isPatientOwner = true,
                isSubmitting = uiState.isSubmitting,
                onAddPlace = {
                    editingSafePlace = null
                    subScreen = PatientSosSubScreen.ADD_EDIT_SAFE_PLACE
                },
                onEditPlace = { place ->
                    editingSafePlace = place
                    subScreen = PatientSosSubScreen.ADD_EDIT_SAFE_PLACE
                },
                onDeletePlace = onDeleteSafePlace,
                onBack = { subScreen = PatientSosSubScreen.SOS_HOME }
            )
            return
        }

        PatientSosSubScreen.ADD_EDIT_SAFE_PLACE -> {
            AddEditSafePlaceScreen(
                existing = editingSafePlace,
                isSubmitting = uiState.isSubmitting,
                isCapturingLocation = uiState.isCapturingLocation,
                onCaptureCurrentLocation = onCaptureCurrentLocation,
                onSave = { name, type, addr, lat, lng, notes ->
                    onSaveSafePlace(editingSafePlace, name, type, addr, lat, lng, notes) {
                        editingSafePlace = null
                        subScreen = PatientSosSubScreen.SAFE_PLACES
                    }
                },
                onCancel = {
                    editingSafePlace = null
                    subScreen = PatientSosSubScreen.SAFE_PLACES
                }
            )
            return
        }

        PatientSosSubScreen.SOS_DETAILS -> {
            val selectedEvent = uiState.sosEvents.firstOrNull { it.sosId == selectedSosId }
                ?: uiState.activeSosEvent
            if (selectedEvent != null) {
                SosDetailsScreen(
                    event = selectedEvent,
                    isPatientOwner = true,
                    primaryContact = uiState.primaryContact,
                    isSubmitting = uiState.isSubmitting,
                    onPatientCancel = { notes -> onPatientUpdateSos(selectedEvent, SosStatus.CANCELLED, notes) },
                    onPatientResolve = { notes -> onPatientUpdateSos(selectedEvent, SosStatus.RESOLVED, notes) },
                    onCaregiverAcknowledge = {},
                    onCaregiverResolve = {},
                    onShowMessage = onShowMessage,
                    onBack = { subScreen = PatientSosSubScreen.SOS_HOME }
                )
                return
            } else {
                subScreen = PatientSosSubScreen.SOS_HOME
            }
        }

        PatientSosSubScreen.SOS_HOME -> Unit
    }

    BackHandler { onBack() }

    val context = LocalContext.current
    var showSosConfirmDialog by remember { mutableStateOf(false) }
    var sosOptionalNote by rememberSaveable { mutableStateOf("") }
    var contactPendingCall by remember { mutableStateOf<EmergencyContact?>(null) }
    var showLocationConsentDialog by remember { mutableStateOf(false) }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        onUpdateShareLocationOnSos(granted)
        if (!granted) {
            onShowMessage("Location sharing stayed off. Emergency SOS will still work without location.")
        }
    }

    if (showSosConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showSosConfirmDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Emergency,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(32.dp)
                )
            },
            title = { Text("Do You Need Help Right Now?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Confirming will notify your selected caregivers in MemoryBridge AI" +
                            if (uiState.safetyPreferences.shareLocationOnSos) {
                                " and attach your current foreground location if available."
                            } else {
                                "."
                            }
                    )
                    OutlinedTextField(
                        value = sosOptionalNote,
                        onValueChange = { sosOptionalNote = it },
                        label = { Text("Optional short note") },
                        placeholder = { Text("e.g., Feeling dizzy, please call me") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "Reminder: MemoryBridge SOS notifies caregivers in the app and does not guarantee emergency services or immediate response. For life-threatening emergencies, call local emergency services directly.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSosConfirmDialog = false
                        val note = sosOptionalNote
                        sosOptionalNote = ""
                        onActivateSos(approvedCaregivers.map { it.caregiverUid }, note)
                    },
                    modifier = Modifier.testTag("confirm_activate_sos_button")
                ) {
                    Text("Yes, Send SOS", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showSosConfirmDialog = false },
                    modifier = Modifier.testTag("cancel_activate_sos_button")
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showLocationConsentDialog) {
        AlertDialog(
            onDismissRequest = { showLocationConsentDialog = false },
            title = { Text("Share Foreground Location During SOS?") },
            text = {
                Text(
                    "If you allow foreground location permission, MemoryBridge AI will attach your location once only when you confirm an Emergency SOS. Your location is never tracked in the background and you can turn this off anytime."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLocationConsentDialog = false
                        locationPermissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        )
                    },
                    modifier = Modifier.testTag("confirm_sos_location_permission_button")
                ) {
                    Text("Allow Location on SOS")
                }
            },
            dismissButton = {
                TextButton(onClick = { showLocationConsentDialog = false }) {
                    Text("Keep Off")
                }
            }
        )
    }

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

    val activeSos = uiState.activeSosEvent

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("patient_sos_screen"),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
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
                            .testTag("patient_sos_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                    Column {
                        Text(
                            text = "Emergency Safety & SOS",
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Text(
                            text = "Alert caregivers, call emergency contacts, and manage Safe Places",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Active SOS Banner OR Large SOS Trigger Card
                if (activeSos != null) {
                    HealthcareCard(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        borderColor = MaterialTheme.colorScheme.error
                    ) {
                        StatusPill(
                            label = activeSos.parsedStatus.label,
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError,
                            icon = Icons.Rounded.Emergency
                        )
                        Text(
                            text = if (activeSos.parsedStatus == SosStatus.ACKNOWLEDGED) {
                                "${activeSos.acknowledgedByName.ifBlank { "Your caregiver" }} acknowledged your SOS alert."
                            } else {
                                "Your Emergency SOS Alert is Active"
                            },
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Text(
                            text = "Activated ${DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(activeSos.activatedAt))}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        if (activeSos.locationAddress.isNotBlank()) {
                            Text(
                                text = "Location shared: ${activeSos.locationAddress}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            PrimaryActionButton(
                                text = "I'm Safe (Resolve)",
                                leadingIcon = Icons.Rounded.CheckCircle,
                                isLoading = uiState.isSubmitting,
                                onClick = { onPatientUpdateSos(activeSos, SosStatus.RESOLVED, activeSos.notes) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("patient_resolve_sos_button")
                            )
                            SecondaryOutlinedButton(
                                text = "Cancel Alert",
                                enabled = !uiState.isSubmitting,
                                onClick = { onPatientUpdateSos(activeSos, SosStatus.CANCELLED, activeSos.notes) },
                                contentColor = MaterialTheme.colorScheme.error,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("patient_cancel_sos_button")
                            )
                        }
                        TextButton(
                            onClick = {
                                selectedSosId = activeSos.sosId
                                subScreen = PatientSosSubScreen.SOS_DETAILS
                            }
                        ) {
                            Text("View Full SOS Details")
                        }
                    }
                } else {
                    HealthcareCard(
                        containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                        borderColor = MaterialTheme.colorScheme.error
                    ) {
                        Text(
                            text = "Need Immediate Help from Family?",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Press the button below to notify your approved caregivers. You will be asked to confirm before any alert is sent.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        PrimaryActionButton(
                            text = "ACTIVATE EMERGENCY SOS",
                            leadingIcon = Icons.Rounded.Emergency,
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError,
                            isLoading = uiState.isSubmitting,
                            onClick = { showSosConfirmDialog = true },
                            modifier = Modifier.testTag("trigger_sos_button")
                        )
                    }
                }

                // Primary Emergency Contact Quick-Call Card
                val primary = uiState.primaryContact
                HealthcareCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Primary Emergency Contact",
                            style = MaterialTheme.typography.titleMedium
                        )
                        TextButton(
                            onClick = { subScreen = PatientSosSubScreen.CONTACTS },
                            modifier = Modifier.testTag("manage_emergency_contacts_button")
                        ) {
                            Text("Manage (${uiState.emergencyContacts.size})")
                        }
                    }
                    if (primary == null) {
                        Text(
                            text = "Add a trusted family member or caregiver so you can reach them with one tap.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        SecondaryOutlinedButton(
                            text = "Add Emergency Contact",
                            leadingIcon = Icons.Rounded.ContactPhone,
                            onClick = {
                                editingContact = null
                                subScreen = PatientSosSubScreen.ADD_EDIT_CONTACT
                            }
                        )
                    } else {
                        Text(
                            text = "${primary.name} • ${primary.relationship}",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = primary.phoneNumber,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        PrimaryActionButton(
                            text = "Call ${primary.name}",
                            leadingIcon = Icons.Rounded.Call,
                            onClick = { contactPendingCall = primary },
                            modifier = Modifier.testTag("call_primary_contact_button")
                        )
                    }
                }

                // Safe Places Entry Card
                HealthcareCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Safe Places (${uiState.safePlaces.size})",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Store Home, Hospital, and family addresses for calm reassurance.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.Place,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    SecondaryOutlinedButton(
                        text = "Open Safe Places",
                        leadingIcon = Icons.Rounded.LocationOn,
                        onClick = { subScreen = PatientSosSubScreen.SAFE_PLACES },
                        modifier = Modifier.testTag("open_safe_places_button")
                    )
                }

                // Consent-Based Location Sharing & Caregiver Alert Selection
                HealthcareCard {
                    Text(
                        text = "SOS Privacy & Caregiver Recipients",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Attach Current Location on SOS",
                                style = MaterialTheme.typography.bodyLarge
                            )
                            Text(
                                text = "Foreground-only when you confirm SOS. Never tracked in the background.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = uiState.safetyPreferences.shareLocationOnSos,
                            onCheckedChange = { enable ->
                                if (enable) {
                                    if (ForegroundLocationHelper.hasForegroundLocationPermission(context)) {
                                        onUpdateShareLocationOnSos(true)
                                    } else {
                                        showLocationConsentDialog = true
                                    }
                                } else {
                                    onUpdateShareLocationOnSos(false)
                                }
                            },
                            modifier = Modifier.testTag("sos_location_sharing_switch")
                        )
                    }

                    if (approvedCaregivers.isNotEmpty()) {
                        Text(
                            text = "Authorized Caregivers to Alert:",
                            style = MaterialTheme.typography.labelLarge
                        )
                        val selectedUids = uiState.safetyPreferences.sosNotifyCaregiverUids
                            .ifEmpty { approvedCaregivers.map { it.caregiverUid } }
                            .toSet()

                        approvedCaregivers.forEach { conn ->
                            val isChecked = conn.caregiverUid in selectedUids
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = isChecked,
                                    onCheckedChange = { checked ->
                                        val next = if (checked) {
                                            selectedUids + conn.caregiverUid
                                        } else {
                                            selectedUids - conn.caregiverUid
                                        }
                                        onUpdateSosCaregiverRecipients(next.toList())
                                    }
                                )
                                Text(
                                    text = conn.caregiverName,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    } else {
                        Text(
                            text = "No approved caregivers connected yet. Approve a caregiver in Family Connections to send them SOS alerts.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Past SOS History
        if (uiState.sosEvents.isNotEmpty()) {
            item {
                Text(
                    text = "Recent SOS History",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier
                        .widthIn(max = 640.dp)
                        .fillMaxWidth()
                )
            }
            items(uiState.sosEvents.take(5), key = { it.sosId }) { ev ->
                HealthcareCard(modifier = Modifier.widthIn(max = 640.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                                    .format(Date(ev.activatedAt)),
                                style = MaterialTheme.typography.titleSmall
                            )
                            if (ev.acknowledgedByName.isNotBlank()) {
                                Text(
                                    text = "Acknowledged by ${ev.acknowledgedByName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        StatusPill(
                            label = ev.parsedStatus.label,
                            containerColor = when (ev.parsedStatus) {
                                SosStatus.ACTIVE -> MaterialTheme.colorScheme.errorContainer
                                SosStatus.ACKNOWLEDGED -> MaterialTheme.colorScheme.secondaryContainer
                                SosStatus.RESOLVED -> MaterialTheme.colorScheme.tertiaryContainer
                                SosStatus.CANCELLED -> MaterialTheme.colorScheme.surfaceVariant
                            },
                            contentColor = when (ev.parsedStatus) {
                                SosStatus.ACTIVE -> MaterialTheme.colorScheme.onErrorContainer
                                SosStatus.ACKNOWLEDGED -> MaterialTheme.colorScheme.onSecondaryContainer
                                SosStatus.RESOLVED -> MaterialTheme.colorScheme.onTertiaryContainer
                                SosStatus.CANCELLED -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                    TextButton(
                        onClick = {
                            selectedSosId = ev.sosId
                            subScreen = PatientSosSubScreen.SOS_DETAILS
                        }
                    ) {
                        Text("Inspect Details")
                    }
                }
            }
        }

        // Honest Safety Disclaimer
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
                        text = "Safety Notice: MemoryBridge Emergency SOS alerts your authorized caregivers in the app. It does not contact 911/local emergency services and cannot guarantee caregiver availability or response time.",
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
fun EmergencyContactsScreen(
    contacts: List<EmergencyContact>,
    isSubmitting: Boolean,
    onAddContact: () -> Unit,
    onEditContact: (EmergencyContact) -> Unit,
    onSetPrimary: (EmergencyContact) -> Unit,
    onDeleteContact: (EmergencyContact) -> Unit,
    onShowMessage: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    var contactPendingCall by remember { mutableStateOf<EmergencyContact?>(null) }
    var contactPendingDelete by remember { mutableStateOf<EmergencyContact?>(null) }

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

    if (contactPendingDelete != null) {
        val target = contactPendingDelete!!
        AlertDialog(
            onDismissRequest = { contactPendingDelete = null },
            title = { Text("Delete Emergency Contact?") },
            text = { Text("Remove ${target.name} from your emergency contacts?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        contactPendingDelete = null
                        onDeleteContact(target)
                    },
                    modifier = Modifier.testTag("confirm_delete_contact_button")
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { contactPendingDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("emergency_contacts_screen"),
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
                            .testTag("emergency_contacts_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                    Text(
                        text = "Emergency Contacts",
                        style = MaterialTheme.typography.headlineSmall
                    )
                }

                PrimaryActionButton(
                    text = "Add Emergency Contact",
                    leadingIcon = Icons.Rounded.Add,
                    enabled = !isSubmitting,
                    onClick = onAddContact,
                    modifier = Modifier.testTag("add_emergency_contact_button")
                )
            }
        }

        if (contacts.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.ContactPhone,
                    title = "No Emergency Contacts Yet",
                    message = "Add family members, friends, or caregivers you trust so you can dial them quickly.",
                    modifier = Modifier.widthIn(max = 640.dp)
                )
            }
        } else {
            items(contacts, key = { it.contactId }) { contact ->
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
                            if (contact.isPrimary) {
                                StatusPill(
                                    label = "Primary Contact",
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    icon = Icons.Rounded.Star
                                )
                            }
                            Text(
                                text = contact.name,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = contact.relationship,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = contact.phoneNumber,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            if (contact.email.isNotBlank()) {
                                Text(
                                    text = contact.email,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Row {
                            IconButton(
                                onClick = { onEditContact(contact) },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = "Edit contact",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            IconButton(
                                onClick = { contactPendingDelete = contact },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Delete,
                                    contentDescription = "Delete contact",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        PrimaryActionButton(
                            text = "Call",
                            leadingIcon = Icons.Rounded.Call,
                            onClick = { contactPendingCall = contact },
                            modifier = Modifier.weight(1f)
                        )
                        if (!contact.isPrimary) {
                            SecondaryOutlinedButton(
                                text = "Set Primary",
                                leadingIcon = Icons.Rounded.Star,
                                enabled = !isSubmitting,
                                onClick = { onSetPrimary(contact) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AddEditEmergencyContactScreen(
    existing: EmergencyContact?,
    isSubmitting: Boolean,
    onSave: (String, String, String, String, Boolean) -> Unit,
    onCancel: () -> Unit
) {
    BackHandler { onCancel() }

    var name by rememberSaveable(existing?.contactId) { mutableStateOf(existing?.name.orEmpty()) }
    var relationship by rememberSaveable(existing?.contactId) { mutableStateOf(existing?.relationship.orEmpty()) }
    var phone by rememberSaveable(existing?.contactId) { mutableStateOf(existing?.phoneNumber.orEmpty()) }
    var email by rememberSaveable(existing?.contactId) { mutableStateOf(existing?.email.orEmpty()) }
    var setAsPrimary by rememberSaveable(existing?.contactId) { mutableStateOf(existing?.isPrimary ?: true) }
    var validationError by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("add_edit_emergency_contact_screen"),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Column(
                modifier = Modifier.widthIn(max = 640.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onCancel,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                    Text(
                        text = if (existing == null) "Add Emergency Contact" else "Edit Emergency Contact",
                        style = MaterialTheme.typography.headlineSmall
                    )
                }

                HealthcareCard {
                    OutlinedTextField(
                        value = name,
                        onValueChange = {
                            name = it
                            validationError = null
                        },
                        label = { Text("Full Name *") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("contact_name_input")
                    )
                    OutlinedTextField(
                        value = relationship,
                        onValueChange = {
                            relationship = it
                            validationError = null
                        },
                        label = { Text("Relationship *") },
                        placeholder = { Text("e.g., Daughter, Spouse, Doctor, Caregiver") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("contact_relationship_input")
                    )
                    OutlinedTextField(
                        value = phone,
                        onValueChange = {
                            phone = it
                            validationError = null
                        },
                        label = { Text("Phone Number *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("contact_phone_input")
                    )
                    OutlinedTextField(
                        value = email,
                        onValueChange = {
                            email = it
                            validationError = null
                        },
                        label = { Text("Email (Optional)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("contact_email_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Set as Primary Emergency Contact",
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Switch(
                            checked = setAsPrimary,
                            onCheckedChange = { setAsPrimary = it },
                            modifier = Modifier.testTag("contact_primary_switch")
                        )
                    }

                    if (validationError != null) {
                        Text(
                            text = validationError.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    PrimaryActionButton(
                        text = if (existing == null) "Save Contact" else "Update Contact",
                        isLoading = isSubmitting,
                        onClick = {
                            val err = SafetyValidation.validateEmergencyContact(name, relationship, phone, email)
                            if (err != null) {
                                validationError = err
                            } else {
                                onSave(name, relationship, phone, email, setAsPrimary)
                            }
                        },
                        modifier = Modifier.testTag("save_emergency_contact_button")
                    )
                }
            }
        }
    }
}

@Composable
fun ConfirmDialDialog(
    contactName: String,
    phoneNumber: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Call,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = { Text("Open Phone Dialer?") },
        text = {
            Text("This will open your phone dialer with $contactName ($phoneNumber). You can then place the call.")
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                modifier = Modifier.testTag("confirm_dial_dialog_button")
            ) {
                Text("Open Dialer")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
