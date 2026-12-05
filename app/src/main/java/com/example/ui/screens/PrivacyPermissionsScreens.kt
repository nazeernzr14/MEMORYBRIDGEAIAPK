package com.example.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.CaregiverConnection
import com.example.data.model.CaregiverPermissionSet
import com.example.data.model.EntryPrivacy
import com.example.data.model.PrivacySettings
import com.example.data.model.UserProfile
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.HealthcareCard
import com.example.ui.components.PrimaryActionButton

// ============================================================================
// SCREEN 7: PRIVACY DASHBOARD SCREEN
// ============================================================================

@Composable
fun PrivacyDashboardScreen(
    profile: UserProfile,
    privacySettings: PrivacySettings,
    acceptedConnections: List<CaregiverConnection>,
    isBusy: Boolean,
    onUpdatePrivacy: ((PrivacySettings) -> PrivacySettings) -> Unit,
    onOpenCaregiverPermissions: (CaregiverConnection) -> Unit,
    onRevokeCaregiver: (CaregiverConnection) -> Unit,
    onOpenNotifications: () -> Unit,
    onBack: () -> Unit
) {
    var pendingRevokeConnection by remember { mutableStateOf<CaregiverConnection?>(null) }

    pendingRevokeConnection?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingRevokeConnection = null },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Block,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = { Text(stringResource(R.string.privacy_revoke_title)) },
            text = {
                Text("${target.caregiverName}: ${stringResource(R.string.privacy_revoke_body)}")
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingRevokeConnection = null
                        onRevokeCaregiver(target)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_revoke_caregiver_button")
                ) {
                    Text(stringResource(R.string.privacy_revoke_access))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRevokeConnection = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .testTag("stage8_privacy_dashboard_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Stage8SubScreenHeader(
                    title = stringResource(R.string.screen_privacy_dashboard),
                    subtitle = stringResource(R.string.privacy_least_privilege_note),
                    onBack = onBack
                )
            }

            // Global Personal Data Sharing Controls (enforced in Firestore rules!)
            item {
                HealthcareCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = stringResource(R.string.privacy_global_controls),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    SettingsSwitchRow(
                        title = stringResource(R.string.privacy_diary_sharing),
                        subtitle = stringResource(R.string.privacy_diary_sharing_desc),
                        checked = privacySettings.diarySharing,
                        testTag = "privacy_diary_sharing_switch",
                        onCheckedChange = { enabled ->
                            onUpdatePrivacy { it.copy(diarySharing = enabled) }
                        }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    SettingsSwitchRow(
                        title = stringResource(R.string.privacy_mood_sharing),
                        subtitle = stringResource(R.string.privacy_mood_sharing_desc),
                        checked = privacySettings.moodSharing,
                        testTag = "privacy_mood_sharing_switch",
                        onCheckedChange = { enabled ->
                            onUpdatePrivacy { it.copy(moodSharing = enabled) }
                        }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    SettingsSwitchRow(
                        title = stringResource(R.string.privacy_game_sharing),
                        subtitle = stringResource(R.string.privacy_game_sharing_desc),
                        checked = privacySettings.gameProgressSharing,
                        testTag = "privacy_game_sharing_switch",
                        onCheckedChange = { enabled ->
                            onUpdatePrivacy { it.copy(gameProgressSharing = enabled) }
                        }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    SettingsSwitchRow(
                        title = stringResource(R.string.privacy_location_sharing),
                        subtitle = stringResource(R.string.privacy_location_sharing_desc),
                        checked = privacySettings.locationSharing,
                        testTag = "privacy_location_sharing_switch",
                        onCheckedChange = { enabled ->
                            onUpdatePrivacy { it.copy(locationSharing = enabled) }
                        }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    SettingsSwitchRow(
                        title = "Keep New Diary Entries Private by Default",
                        subtitle = "Recommended: Every new entry starts as Private (Only Me)",
                        checked = privacySettings.parsedDefaultDiaryPrivacy == EntryPrivacy.PRIVATE,
                        testTag = "privacy_default_diary_private_switch",
                        onCheckedChange = { isPrivate ->
                            onUpdatePrivacy {
                                it.copy(
                                    defaultDiaryPrivacy = if (isPrivate) EntryPrivacy.PRIVATE.value
                                    else EntryPrivacy.SHARED_WITH_CAREGIVER.value
                                )
                            }
                        }
                    )
                }
            }

            // Connected Caregivers Section
            item {
                Text(
                    text = "${stringResource(R.string.privacy_connected_caregivers)} (${acceptedConnections.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            if (acceptedConnections.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.Security,
                        title = "No Active Caregivers Connected",
                        message = "Your records are currently visible only to you (${profile.fullName}). When you approve a caregiver, you can manage their exact permissions here."
                    )
                }
            } else {
                items(acceptedConnections, key = { it.resolvedId }) { conn ->
                    HealthcareCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = conn.caregiverName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = conn.caregiverEmail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        val perms = conn.toPermissionSet()
                        val enabledSummary = buildList {
                            if (perms.canViewMemories) add("Memories")
                            if (perms.canViewSharedDiary) add("Shared Diary")
                            if (perms.canViewMedicineSchedules) add("Medicines")
                            if (perms.canViewRoutines) add("Routines")
                            if (perms.canViewMoodRecords) add("Moods")
                            if (perms.canViewGameProgress) add("Games")
                            if (perms.canReceiveEmergencyAlerts) add("SOS Alerts")
                        }.joinToString(" • ").ifBlank { "Minimal access" }

                        Text(
                            text = "Active access: $enabledSummary",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { onOpenCaregiverPermissions(conn) },
                                enabled = !isBusy,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("manage_perms_${conn.caregiverUid}")
                            ) {
                                Icon(Icons.Rounded.Tune, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.privacy_manage_permissions))
                            }
                            OutlinedButton(
                                onClick = { pendingRevokeConnection = conn },
                                enabled = !isBusy,
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error
                                ),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("revoke_access_${conn.caregiverUid}")
                            ) {
                                Text(stringResource(R.string.privacy_revoke_access))
                            }
                        }
                    }
                }
            }

            item {
                Stage8NavigationTile(
                    icon = Icons.Rounded.Notifications,
                    title = stringResource(R.string.settings_notifications_title),
                    subtitle = stringResource(R.string.settings_notifications_subtitle),
                    testTag = "privacy_open_notifications_button",
                    onClick = onOpenNotifications
                )
            }
        }
    }
}

// ============================================================================
// SCREEN 8: GRANULAR CAREGIVER PERMISSIONS SCREEN
// ============================================================================

@Composable
fun CaregiverPermissionsScreen(
    connection: CaregiverConnection?,
    isBusy: Boolean,
    onSavePermissions: (CaregiverConnection, CaregiverPermissionSet) -> Unit,
    onBack: () -> Unit
) {
    if (connection == null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Stage8SubScreenHeader(
                title = stringResource(R.string.screen_caregiver_permissions),
                onBack = onBack
            )
            EmptyStateCard(
                icon = Icons.Rounded.Security,
                title = "Caregiver Connection Not Found",
                message = "This caregiver connection may have already been revoked."
            )
        }
        return
    }

    var perms by remember(connection.resolvedId) { mutableStateOf(connection.toPermissionSet()) }
    LaunchedEffect(connection) {
        perms = connection.toPermissionSet()
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .testTag("stage8_caregiver_permissions_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Stage8SubScreenHeader(
                    title = stringResource(R.string.screen_caregiver_permissions),
                    subtitle = "${connection.caregiverName} (${connection.caregiverEmail})",
                    onBack = onBack
                )
            }

            item {
                HealthcareCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = stringResource(R.string.privacy_least_privilege_note),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    SettingsSwitchRow(
                        title = stringResource(R.string.perm_view_memories),
                        subtitle = "Allow viewing your Memory Book cards and photographs",
                        checked = perms.canViewMemories,
                        testTag = "perm_can_view_memories",
                        onCheckedChange = { perms = perms.copy(canViewMemories = it) }
                    )
                    SettingsSwitchRow(
                        title = stringResource(R.string.perm_add_memories),
                        subtitle = "Allow contributing new memories to your Memory Book",
                        checked = perms.canAddMemories,
                        testTag = "perm_can_add_memories",
                        onCheckedChange = { perms = perms.copy(canAddMemories = it) }
                    )
                    SettingsSwitchRow(
                        title = stringResource(R.string.perm_edit_memories),
                        subtitle = "Allow editing existing Memory Book titles and stories",
                        checked = perms.canEditMemories,
                        testTag = "perm_can_edit_memories",
                        onCheckedChange = { perms = perms.copy(canEditMemories = it) }
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    SettingsSwitchRow(
                        title = stringResource(R.string.perm_view_shared_diary),
                        subtitle = "Only entries explicitly marked Shared with Caregiver (Private entries are NEVER visible)",
                        checked = perms.canViewSharedDiary,
                        testTag = "perm_can_view_shared_diary",
                        onCheckedChange = { perms = perms.copy(canViewSharedDiary = it) }
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    SettingsSwitchRow(
                        title = stringResource(R.string.perm_view_med_schedules),
                        subtitle = "Allow viewing your prescribed medicine schedule",
                        checked = perms.canViewMedicineSchedules,
                        testTag = "perm_can_view_med_schedules",
                        onCheckedChange = { perms = perms.copy(canViewMedicineSchedules = it) }
                    )
                    SettingsSwitchRow(
                        title = stringResource(R.string.perm_manage_med_schedules),
                        subtitle = "Allow adjusting reminder times only (Caregiver can never alter dosages)",
                        checked = perms.canManageMedicineSchedules,
                        testTag = "perm_can_manage_med_schedules",
                        onCheckedChange = { perms = perms.copy(canManageMedicineSchedules = it) }
                    )
                    SettingsSwitchRow(
                        title = stringResource(R.string.perm_view_med_history),
                        subtitle = "Allow viewing Taken / Missed / Snoozed medicine logs",
                        checked = perms.canViewMedicineHistory,
                        testTag = "perm_can_view_med_history",
                        onCheckedChange = { perms = perms.copy(canViewMedicineHistory = it) }
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    SettingsSwitchRow(
                        title = stringResource(R.string.perm_view_routines),
                        subtitle = "Allow viewing your daily routine schedule and completion status",
                        checked = perms.canViewRoutines,
                        testTag = "perm_can_view_routines",
                        onCheckedChange = { perms = perms.copy(canViewRoutines = it) }
                    )
                    SettingsSwitchRow(
                        title = stringResource(R.string.perm_view_moods),
                        subtitle = "Allow viewing mood check-ins you explicitly shared",
                        checked = perms.canViewMoodRecords,
                        testTag = "perm_can_view_moods",
                        onCheckedChange = { perms = perms.copy(canViewMoodRecords = it) }
                    )
                    SettingsSwitchRow(
                        title = stringResource(R.string.perm_view_games),
                        subtitle = "Allow viewing brain game activity summaries",
                        checked = perms.canViewGameProgress,
                        testTag = "perm_can_view_games",
                        onCheckedChange = { perms = perms.copy(canViewGameProgress = it) }
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    SettingsSwitchRow(
                        title = stringResource(R.string.perm_receive_sos),
                        subtitle = "Receive and acknowledge Emergency SOS alerts from you",
                        checked = perms.canReceiveEmergencyAlerts,
                        testTag = "perm_can_receive_sos",
                        onCheckedChange = { perms = perms.copy(canReceiveEmergencyAlerts = it) }
                    )
                    SettingsSwitchRow(
                        title = stringResource(R.string.perm_view_sos_location),
                        subtitle = "View your shared location ONLY during an active Emergency SOS",
                        checked = perms.canViewSosLocation,
                        testTag = "perm_can_view_sos_location",
                        onCheckedChange = { perms = perms.copy(canViewSosLocation = it) }
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    OutlinedButton(
                        onClick = { perms = CaregiverPermissionSet.LEAST_PRIVILEGE_DEFAULT },
                        enabled = !isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("reset_least_privilege_button")
                    ) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.privacy_reset_least_privilege))
                    }

                    PrimaryActionButton(
                        text = stringResource(R.string.action_save),
                        onClick = { onSavePermissions(connection, perms) },
                        enabled = !isBusy,
                        isLoading = isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("save_caregiver_permissions_button")
                    )
                }
            }
        }
    }
}
