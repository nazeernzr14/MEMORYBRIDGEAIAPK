package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.AppLanguage
import com.example.data.model.AppTextSize
import com.example.data.model.AppThemeMode
import com.example.data.model.CaregiverConnection
import com.example.data.model.ConnectionStatus
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.data.model.UserSettings
import com.example.ui.components.HealthcareCard
import com.example.ui.components.PrimaryActionButton
import com.example.ui.components.SecondaryOutlinedButton
import com.example.ui.theme.LocalAccessibilityPreferences
import com.example.viewmodel.SettingsPrivacyUiState
import com.example.viewmodel.SettingsPrivacyViewModel

enum class Stage8SubScreen {
    USER_PROFILE,
    EDIT_PROFILE,
    SETTINGS_DASHBOARD,
    NOTIFICATION_SETTINGS,
    ACCESSIBILITY_SETTINGS,
    LANGUAGE_SETTINGS,
    PRIVACY_DASHBOARD,
    CAREGIVER_PERMISSIONS,
    DATA_MANAGEMENT,
    EXPORT_MY_DATA,
    DELETE_PERSONAL_DATA,
    DELETE_ACCOUNT_CONFIRMATION
}

@Composable
fun Stage8ProfileSettingsHub(
    profile: UserProfile,
    connections: List<CaregiverConnection>,
    userEmail: String?,
    isEmailVerified: Boolean,
    credentialManager: CredentialManager,
    settingsViewModel: SettingsPrivacyViewModel,
    settingsUiState: SettingsPrivacyUiState,
    onCancelAllLocalAlarms: () -> Unit,
    onSignOut: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    var activeScreen by rememberSaveable { mutableStateOf(Stage8SubScreen.USER_PROFILE) }
    var selectedCaregiverConnectionId by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(settingsUiState.statusMessage) {
        val msg = settingsUiState.statusMessage ?: return@LaunchedEffect
        onShowMessage(msg)
        settingsViewModel.clearMessages()
    }
    LaunchedEffect(settingsUiState.errorMessage) {
        val err = settingsUiState.errorMessage ?: return@LaunchedEffect
        onShowMessage(err)
        settingsViewModel.clearMessages()
    }

    val navigateBack: () -> Unit = {
        activeScreen = when (activeScreen) {
            Stage8SubScreen.USER_PROFILE -> Stage8SubScreen.USER_PROFILE
            Stage8SubScreen.EDIT_PROFILE,
            Stage8SubScreen.SETTINGS_DASHBOARD,
            Stage8SubScreen.PRIVACY_DASHBOARD,
            Stage8SubScreen.DATA_MANAGEMENT -> Stage8SubScreen.USER_PROFILE
            Stage8SubScreen.NOTIFICATION_SETTINGS,
            Stage8SubScreen.ACCESSIBILITY_SETTINGS,
            Stage8SubScreen.LANGUAGE_SETTINGS -> Stage8SubScreen.SETTINGS_DASHBOARD
            Stage8SubScreen.CAREGIVER_PERMISSIONS -> Stage8SubScreen.PRIVACY_DASHBOARD
            Stage8SubScreen.EXPORT_MY_DATA,
            Stage8SubScreen.DELETE_PERSONAL_DATA,
            Stage8SubScreen.DELETE_ACCOUNT_CONFIRMATION -> Stage8SubScreen.DATA_MANAGEMENT
        }
    }

    BackHandler(enabled = activeScreen != Stage8SubScreen.USER_PROFILE) {
        navigateBack()
    }

    val acceptedConnections = remember(connections) {
        connections.filter { it.parsedStatus == ConnectionStatus.ACCEPTED && it.patientConsent }
    }

    when (activeScreen) {
        Stage8SubScreen.USER_PROFILE -> UserProfileScreen(
            profile = profile,
            userEmail = userEmail,
            isEmailVerified = isEmailVerified,
            userSettings = settingsUiState.userSettings,
            connectedCount = acceptedConnections.size,
            onOpenEditProfile = { activeScreen = Stage8SubScreen.EDIT_PROFILE },
            onOpenSettings = { activeScreen = Stage8SubScreen.SETTINGS_DASHBOARD },
            onOpenAccessibility = { activeScreen = Stage8SubScreen.ACCESSIBILITY_SETTINGS },
            onOpenLanguage = { activeScreen = Stage8SubScreen.LANGUAGE_SETTINGS },
            onOpenPrivacy = { activeScreen = Stage8SubScreen.PRIVACY_DASHBOARD },
            onOpenDataManagement = {
                settingsViewModel.refreshPersonalDataInventory(profile)
                activeScreen = Stage8SubScreen.DATA_MANAGEMENT
            },
            onSignOut = onSignOut
        )

        Stage8SubScreen.EDIT_PROFILE -> EditProfileScreen(
            profile = profile,
            isEmailVerified = isEmailVerified,
            isBusy = settingsUiState.isBusy,
            uploadProgress = settingsUiState.photoUploadProgress,
            onSave = { fullName, preferredName, phone, dob, note, emergName, emergPhone, photoUri ->
                settingsViewModel.saveExtendedProfile(
                    profile = profile,
                    fullName = fullName,
                    preferredName = preferredName,
                    phoneNumber = phone,
                    dateOfBirth = dob,
                    personalNote = note,
                    emergencyContactName = emergName,
                    emergencyContactPhone = emergPhone,
                    pendingPhotoUri = photoUri,
                    emailVerified = isEmailVerified,
                    onSaved = { activeScreen = Stage8SubScreen.USER_PROFILE }
                )
            },
            onBack = navigateBack
        )

        Stage8SubScreen.SETTINGS_DASHBOARD -> SettingsDashboardScreen(
            profile = profile,
            settings = settingsUiState.userSettings,
            onThemeSelected = settingsViewModel::setTheme,
            onSoundToggle = { enabled -> settingsViewModel.updateUserSettings { it.copy(soundEnabled = enabled) } },
            onTime24hToggle = { enabled -> settingsViewModel.updateUserSettings { it.copy(use24HourTime = enabled) } },
            onDateFormatSelected = { pattern -> settingsViewModel.updateUserSettings { it.copy(dateFormatPattern = pattern) } },
            onSnoozeSelected = { mins -> settingsViewModel.updateUserSettings { it.copy(snoozeDurationMinutes = mins) } },
            onOpenNotifications = { activeScreen = Stage8SubScreen.NOTIFICATION_SETTINGS },
            onOpenAccessibility = { activeScreen = Stage8SubScreen.ACCESSIBILITY_SETTINGS },
            onOpenLanguage = { activeScreen = Stage8SubScreen.LANGUAGE_SETTINGS },
            onOpenPrivacy = { activeScreen = Stage8SubScreen.PRIVACY_DASHBOARD },
            onOpenDataManagement = {
                settingsViewModel.refreshPersonalDataInventory(profile)
                activeScreen = Stage8SubScreen.DATA_MANAGEMENT
            },
            onSignOut = onSignOut,
            onBack = navigateBack
        )

        Stage8SubScreen.NOTIFICATION_SETTINGS -> NotificationSettingsScreen(
            settings = settingsUiState.userSettings,
            onUpdateSettings = settingsViewModel::updateUserSettings,
            onBack = navigateBack
        )

        Stage8SubScreen.ACCESSIBILITY_SETTINGS -> AccessibilitySettingsScreen(
            settings = settingsUiState.userSettings,
            onTextSizeSelected = settingsViewModel::setTextSize,
            onUpdateSettings = settingsViewModel::updateUserSettings,
            onBack = navigateBack
        )

        Stage8SubScreen.LANGUAGE_SETTINGS -> LanguageSettingsScreen(
            currentLanguage = settingsUiState.userSettings.parsedLanguage,
            onSelectLanguage = settingsViewModel::setLanguage,
            onBack = navigateBack
        )

        Stage8SubScreen.PRIVACY_DASHBOARD -> PrivacyDashboardScreen(
            profile = profile,
            privacySettings = settingsUiState.privacySettings,
            acceptedConnections = acceptedConnections,
            isBusy = settingsUiState.isBusy,
            onUpdatePrivacy = { transform ->
                settingsViewModel.updatePrivacySettings(profile.uid, transform)
            },
            onOpenCaregiverPermissions = { conn ->
                selectedCaregiverConnectionId = conn.resolvedId
                activeScreen = Stage8SubScreen.CAREGIVER_PERMISSIONS
            },
            onRevokeCaregiver = { conn ->
                settingsViewModel.revokeCaregiverAccess(profile.uid, conn)
            },
            onOpenNotifications = { activeScreen = Stage8SubScreen.NOTIFICATION_SETTINGS },
            onBack = navigateBack
        )

        Stage8SubScreen.CAREGIVER_PERMISSIONS -> {
            val targetConn = acceptedConnections.firstOrNull { it.resolvedId == selectedCaregiverConnectionId }
            CaregiverPermissionsScreen(
                connection = targetConn,
                isBusy = settingsUiState.isBusy,
                onSavePermissions = { conn, perms ->
                    settingsViewModel.updateCaregiverPermissions(profile.uid, conn, perms)
                },
                onBack = navigateBack
            )
        }

        Stage8SubScreen.DATA_MANAGEMENT -> DataManagementScreen(
            profile = profile,
            inventory = settingsUiState.inventory,
            isLoading = settingsUiState.isLoadingInventory,
            onRefresh = { settingsViewModel.refreshPersonalDataInventory(profile) },
            onOpenExport = { activeScreen = Stage8SubScreen.EXPORT_MY_DATA },
            onOpenSelectiveDelete = {
                settingsViewModel.refreshPersonalDataInventory(profile)
                activeScreen = Stage8SubScreen.DELETE_PERSONAL_DATA
            },
            onOpenDeleteAccount = {
                settingsViewModel.resetReauthenticationState()
                activeScreen = Stage8SubScreen.DELETE_ACCOUNT_CONFIRMATION
            },
            onBack = navigateBack
        )

        Stage8SubScreen.EXPORT_MY_DATA -> ExportMyDataScreen(
            profile = profile,
            latestBundle = settingsUiState.latestExportBundle,
            exportHistory = settingsUiState.exportRequests,
            isBusy = settingsUiState.isBusy,
            onGenerateExport = { settingsViewModel.generateJsonExport(profile) },
            onSaveToUri = settingsViewModel::writeExportJsonToUri,
            onBack = navigateBack
        )

        Stage8SubScreen.DELETE_PERSONAL_DATA -> DeletePersonalDataScreen(
            profile = profile,
            inventory = settingsUiState.inventory,
            deletionHistory = settingsUiState.deletionRequests,
            isBusy = settingsUiState.isBusy,
            onDeleteDiary = { selected -> settingsViewModel.deleteSelectedDiaryEntries(profile, selected) },
            onDeleteMemories = { selected -> settingsViewModel.deleteSelectedMemories(profile, selected) },
            onDeletePhotos = { selected -> settingsViewModel.deleteSelectedPhotos(profile, selected) },
            onDeleteCategories = { med, rout, mood, evt, game, place ->
                settingsViewModel.deleteSelectedRecordCategories(profile, med, rout, mood, evt, game, place)
            },
            onDeleteAllPersonalData = { settingsViewModel.deleteAllEligiblePersonalData(profile) },
            onOpenDeleteAccount = {
                settingsViewModel.resetReauthenticationState()
                activeScreen = Stage8SubScreen.DELETE_ACCOUNT_CONFIRMATION
            },
            onBack = navigateBack
        )

        Stage8SubScreen.DELETE_ACCOUNT_CONFIRMATION -> DeleteAccountConfirmationScreen(
            profile = profile,
            connections = connections,
            credentialManager = credentialManager,
            reauthenticated = settingsUiState.reauthenticatedForDeletion,
            isBusy = settingsUiState.isBusy,
            lastResult = settingsUiState.lastDeletionResult,
            onReauthenticate = { activityCtx ->
                settingsViewModel.reauthenticateForAccountDeletion(activityCtx, credentialManager)
            },
            onConfirmPermanentDeletion = { typedConfirm ->
                settingsViewModel.executePermanentAccountDeletion(
                    profile = profile,
                    connections = connections,
                    credentialManager = credentialManager,
                    typedConfirmation = typedConfirm,
                    onBeforeDelete = onCancelAllLocalAlarms,
                    onAccountDeleted = { /* Firebase authStateFlow automatically returns to Onboarding */ }
                )
            },
            onBack = navigateBack
        )
    }
}

@Composable
internal fun Stage8SubScreenHeader(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    backTestTag: String = "stage8_back_button"
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (onBack != null) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(48.dp)
                    .testTag(backTestTag)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.action_back),
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

// ============================================================================
// SCREEN 1: USER PROFILE SCREEN
// ============================================================================

@Composable
fun UserProfileScreen(
    profile: UserProfile,
    userEmail: String?,
    isEmailVerified: Boolean,
    userSettings: UserSettings,
    connectedCount: Int,
    onOpenEditProfile: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAccessibility: () -> Unit,
    onOpenLanguage: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenDataManagement: () -> Unit,
    onSignOut: () -> Unit
) {
    val a11y = LocalAccessibilityPreferences.current
    val itemSpacing = if (a11y.simplifiedInterface) 18.dp else 14.dp
    val roleLabel = if (profile.parsedRole == UserRole.PATIENT) {
        stringResource(R.string.role_patient)
    } else {
        stringResource(R.string.role_caregiver)
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .testTag("stage8_user_profile_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(itemSpacing)
        ) {
            item {
                Stage8SubScreenHeader(
                    title = stringResource(R.string.screen_user_profile),
                    subtitle = roleLabel
                )
            }

            item {
                HealthcareCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        ProfileAvatarCircle(
                            imageUrl = profile.profileImageUrl,
                            fullName = profile.fullName,
                            sizeDp = 76
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = profile.fullName.ifBlank { "MemoryBridge User" },
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (profile.preferredName.isNotBlank()) {
                                Text(
                                    text = "\"${profile.preferredName}\"",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(
                                text = userEmail ?: profile.email,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Lock,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "$roleLabel • ${if (isEmailVerified) "Verified" else "Unverified"}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    if (profile.phoneNumber.isNotBlank()) {
                        ProfileDetailRow(stringResource(R.string.profile_phone), profile.phoneNumber)
                    }
                    if (profile.dateOfBirth.isNotBlank()) {
                        ProfileDetailRow(stringResource(R.string.profile_dob), profile.dateOfBirth)
                    }
                    if (profile.personalNote.isNotBlank()) {
                        ProfileDetailRow(stringResource(R.string.profile_personal_note), profile.personalNote)
                    }
                    if (profile.parsedRole == UserRole.PATIENT) {
                        if (profile.careCode.isNotBlank()) {
                            ProfileDetailRow("Patient Care Code", profile.careCode)
                        }
                        if (profile.emergencyContactName.isNotBlank()) {
                            ProfileDetailRow(
                                stringResource(R.string.profile_emergency_name),
                                "${profile.emergencyContactName} ${profile.emergencyContactPhone}".trim()
                            )
                        }
                        ProfileDetailRow(
                            stringResource(R.string.privacy_connected_caregivers),
                            "$connectedCount active"
                        )
                    }

                    Text(
                        text = stringResource(R.string.profile_role_locked_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    PrimaryActionButton(
                        text = stringResource(R.string.profile_edit_button),
                        onClick = onOpenEditProfile,
                        leadingIcon = Icons.Rounded.Edit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("open_edit_profile_button")
                    )
                }
            }

            item {
                Stage8NavigationTile(
                    icon = Icons.Rounded.Settings,
                    title = stringResource(R.string.screen_settings),
                    subtitle = "${userSettings.parsedTheme.displayLabel} • ${userSettings.parsedLanguage.nativeLabel}",
                    testTag = "open_settings_dashboard_button",
                    onClick = onOpenSettings
                )
            }

            item {
                Stage8NavigationTile(
                    icon = Icons.Rounded.AccessibilityNew,
                    title = stringResource(R.string.settings_accessibility_title),
                    subtitle = "${userSettings.parsedTextSize.displayLabel} text" +
                        if (userSettings.highContrast) " • High Contrast" else "",
                    testTag = "open_accessibility_quick_button",
                    onClick = onOpenAccessibility
                )
            }

            item {
                Stage8NavigationTile(
                    icon = Icons.Rounded.Language,
                    title = stringResource(R.string.settings_language_title),
                    subtitle = userSettings.parsedLanguage.nativeLabel,
                    testTag = "open_language_quick_button",
                    onClick = onOpenLanguage
                )
            }

            if (profile.parsedRole == UserRole.PATIENT) {
                item {
                    Stage8NavigationTile(
                        icon = Icons.Rounded.PrivacyTip,
                        title = stringResource(R.string.settings_privacy_title),
                        subtitle = stringResource(R.string.settings_privacy_subtitle),
                        testTag = "open_privacy_dashboard_button",
                        onClick = onOpenPrivacy
                    )
                }
            }

            item {
                Stage8NavigationTile(
                    icon = Icons.Rounded.Storage,
                    title = stringResource(R.string.settings_data_mgmt_title),
                    subtitle = stringResource(R.string.settings_data_mgmt_subtitle),
                    testTag = "open_data_management_button",
                    onClick = onOpenDataManagement
                )
            }

            item {
                HealthcareCard(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Text(
                        text = "About MemoryBridge AI & Safety",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "MemoryBridge AI is a supportive companion tool built for people living with Alzheimer's disease and their family caregivers. It is not a medical device, does not diagnose, treat, prevent, or reverse Alzheimer's disease or dementia, and does not replace doctors, pharmacists, or emergency medical services.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("profile_medical_safety_notice")
                    )
                }
            }

            item {
                SecondaryOutlinedButton(
                    text = stringResource(R.string.action_sign_out),
                    onClick = onSignOut,
                    leadingIcon = Icons.AutoMirrored.Rounded.Logout,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("stage8_sign_out_button")
                )
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun ProfileDetailRow(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun ProfileAvatarCircle(
    imageUrl: String,
    fullName: String,
    sizeDp: Int = 72
) {
    val initials = remember(fullName) {
        fullName.trim().split(" ").filter { it.isNotBlank() }.take(2)
            .joinToString("") { it.first().uppercase() }.ifBlank { "MB" }
    }
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center
    ) {
        if (imageUrl.isNotBlank()) {
            AsyncImage(
                model = imageUrl,
                contentDescription = "Profile photo of $fullName",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = initials,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}

@Composable
internal fun Stage8NavigationTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    testTag: String,
    isDestructive: Boolean = false,
    onClick: () -> Unit
) {
    val a11y = LocalAccessibilityPreferences.current
    val border = if (a11y.highContrast) {
        BorderStroke(2.dp, MaterialTheme.colorScheme.outline)
    } else {
        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
            .clickable(role = Role.Button, onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        border = border,
        colors = CardDefaults.cardColors(
            containerColor = if (isDestructive) {
                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(
                        if (isDestructive) MaterialTheme.colorScheme.errorContainer
                        else MaterialTheme.colorScheme.primaryContainer
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

// ============================================================================
// SCREEN 2: EDIT PROFILE SCREEN (Zero-Permission Photo Picker + Locked Role)
// ============================================================================

@Composable
fun EditProfileScreen(
    profile: UserProfile,
    isEmailVerified: Boolean,
    isBusy: Boolean,
    uploadProgress: Float?,
    onSave: (
        fullName: String,
        preferredName: String,
        phoneNumber: String,
        dateOfBirth: String,
        personalNote: String,
        emergencyContactName: String,
        emergencyContactPhone: String,
        pendingPhotoUri: Uri?
    ) -> Unit,
    onBack: () -> Unit
) {
    var fullName by rememberSaveable(profile.uid) { mutableStateOf(profile.fullName) }
    var preferredName by rememberSaveable(profile.uid) { mutableStateOf(profile.preferredName) }
    var phoneNumber by rememberSaveable(profile.uid) { mutableStateOf(profile.phoneNumber) }
    var dateOfBirth by rememberSaveable(profile.uid) { mutableStateOf(profile.dateOfBirth) }
    var personalNote by rememberSaveable(profile.uid) { mutableStateOf(profile.personalNote) }
    var emergencyName by rememberSaveable(profile.uid) { mutableStateOf(profile.emergencyContactName) }
    var emergencyPhone by rememberSaveable(profile.uid) { mutableStateOf(profile.emergencyContactPhone) }
    var pendingPhotoUri by remember { mutableStateOf<Uri?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) pendingPhotoUri = uri
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .testTag("stage8_edit_profile_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Stage8SubScreenHeader(
                    title = stringResource(R.string.screen_edit_profile),
                    onBack = onBack
                )
            }

            item {
                HealthcareCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(80.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            val displayModel: Any? = pendingPhotoUri ?: profile.profileImageUrl.takeIf { it.isNotBlank() }
                            if (displayModel != null) {
                                AsyncImage(
                                    model = displayModel,
                                    contentDescription = "Selected profile photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Person,
                                    contentDescription = null,
                                    modifier = Modifier.size(38.dp),
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    photoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                enabled = !isBusy,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("change_profile_photo_button")
                            ) {
                                Icon(Icons.Rounded.PhotoCamera, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.profile_change_photo))
                            }
                            if (uploadProgress != null) {
                                Text(
                                    text = stringResource(R.string.profile_photo_uploading),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                LinearProgressIndicator(
                                    progress = { uploadProgress },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = fullName,
                        onValueChange = { fullName = it.take(80) },
                        label = { Text(stringResource(R.string.profile_full_name)) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_profile_full_name_input")
                    )

                    OutlinedTextField(
                        value = preferredName,
                        onValueChange = { preferredName = it.take(80) },
                        label = { Text(stringResource(R.string.profile_preferred_name)) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_profile_preferred_name_input")
                    )

                    OutlinedTextField(
                        value = phoneNumber,
                        onValueChange = { phoneNumber = it.take(32) },
                        label = { Text(stringResource(R.string.profile_phone)) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_profile_phone_input")
                    )

                    OutlinedTextField(
                        value = dateOfBirth,
                        onValueChange = { dateOfBirth = it.take(32) },
                        label = { Text(stringResource(R.string.profile_dob)) },
                        placeholder = { Text("YYYY-MM-DD") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_profile_dob_input")
                    )

                    OutlinedTextField(
                        value = personalNote,
                        onValueChange = { personalNote = it.take(400) },
                        label = { Text(stringResource(R.string.profile_personal_note)) },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_profile_note_input")
                    )

                    if (profile.parsedRole == UserRole.PATIENT) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        OutlinedTextField(
                            value = emergencyName,
                            onValueChange = { emergencyName = it.take(80) },
                            label = { Text(stringResource(R.string.profile_emergency_name)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = emergencyPhone,
                            onValueChange = { emergencyPhone = it.take(32) },
                            label = { Text(stringResource(R.string.profile_emergency_phone)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    // Read-only locked fields (Email & Role cannot be changed)
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "${stringResource(R.string.profile_email)}: ${profile.email}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${stringResource(R.string.profile_role)}: ${profile.role} (Locked)",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.profile_role_locked_note),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    PrimaryActionButton(
                        text = stringResource(R.string.action_save),
                        onClick = {
                            onSave(
                                fullName,
                                preferredName,
                                phoneNumber,
                                dateOfBirth,
                                personalNote,
                                emergencyName,
                                emergencyPhone,
                                pendingPhotoUri
                            )
                        },
                        enabled = !isBusy && fullName.trim().length >= 2,
                        isLoading = isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("save_profile_changes_button")
                    )
                }
            }
        }
    }
}

// ============================================================================
// SCREEN 3: SETTINGS DASHBOARD SCREEN
// ============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsDashboardScreen(
    profile: UserProfile,
    settings: UserSettings,
    onThemeSelected: (AppThemeMode) -> Unit,
    onSoundToggle: (Boolean) -> Unit,
    onTime24hToggle: (Boolean) -> Unit,
    onDateFormatSelected: (String) -> Unit,
    onSnoozeSelected: (Int) -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenAccessibility: () -> Unit,
    onOpenLanguage: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenDataManagement: () -> Unit,
    onSignOut: () -> Unit,
    onBack: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .testTag("stage8_settings_dashboard_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Stage8SubScreenHeader(
                    title = stringResource(R.string.screen_settings),
                    onBack = onBack
                )
            }

            // General Settings
            item {
                HealthcareCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = stringResource(R.string.settings_general_section),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Text(
                        text = stringResource(R.string.settings_theme),
                        style = MaterialTheme.typography.labelLarge
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AppThemeMode.entries.forEach { mode ->
                            val label = when (mode) {
                                AppThemeMode.SYSTEM -> stringResource(R.string.settings_theme_system)
                                AppThemeMode.LIGHT -> stringResource(R.string.settings_theme_light)
                                AppThemeMode.DARK -> stringResource(R.string.settings_theme_dark)
                            }
                            FilterChip(
                                selected = settings.parsedTheme == mode,
                                onClick = { onThemeSelected(mode) },
                                label = { Text(label) },
                                modifier = Modifier.testTag("theme_chip_${mode.value.lowercase()}")
                            )
                        }
                    }

                    SettingsSwitchRow(
                        title = stringResource(R.string.settings_sound),
                        subtitle = "Audio chimes for button taps and reminders",
                        checked = settings.soundEnabled,
                        testTag = "setting_sound_switch",
                        onCheckedChange = onSoundToggle
                    )

                    SettingsSwitchRow(
                        title = stringResource(R.string.settings_time_24h),
                        subtitle = if (settings.use24HourTime) "Example: 14:30" else "Example: 2:30 PM",
                        checked = settings.use24HourTime,
                        testTag = "setting_24h_switch",
                        onCheckedChange = onTime24hToggle
                    )

                    Text(
                        text = stringResource(R.string.settings_date_format),
                        style = MaterialTheme.typography.labelLarge
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("dd MMM yyyy", "MM/dd/yyyy", "yyyy-MM-dd").forEach { pattern ->
                            FilterChip(
                                selected = settings.dateFormatPattern == pattern,
                                onClick = { onDateFormatSelected(pattern) },
                                label = { Text(pattern) }
                            )
                        }
                    }
                }
            }

            // Reminder Settings
            item {
                HealthcareCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = stringResource(R.string.settings_reminders_section),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = stringResource(R.string.settings_snooze_duration),
                        style = MaterialTheme.typography.labelLarge
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(5, 10, 15, 30).forEach { mins ->
                            FilterChip(
                                selected = settings.snoozeDurationMinutes == mins,
                                onClick = { onSnoozeSelected(mins) },
                                label = { Text("$mins min") },
                                modifier = Modifier.testTag("snooze_chip_$mins")
                            )
                        }
                    }
                }
            }

            item {
                Stage8NavigationTile(
                    icon = Icons.Rounded.Notifications,
                    title = stringResource(R.string.settings_notifications_title),
                    subtitle = stringResource(R.string.settings_notifications_subtitle),
                    testTag = "open_notification_settings_button",
                    onClick = onOpenNotifications
                )
            }

            item {
                Stage8NavigationTile(
                    icon = Icons.Rounded.AccessibilityNew,
                    title = stringResource(R.string.settings_accessibility_title),
                    subtitle = stringResource(R.string.settings_accessibility_subtitle),
                    testTag = "open_accessibility_settings_button",
                    onClick = onOpenAccessibility
                )
            }

            item {
                Stage8NavigationTile(
                    icon = Icons.Rounded.Language,
                    title = stringResource(R.string.settings_language_title),
                    subtitle = stringResource(R.string.settings_language_subtitle),
                    testTag = "open_language_settings_button",
                    onClick = onOpenLanguage
                )
            }

            if (profile.parsedRole == UserRole.PATIENT) {
                item {
                    Stage8NavigationTile(
                        icon = Icons.Rounded.PrivacyTip,
                        title = stringResource(R.string.settings_privacy_title),
                        subtitle = stringResource(R.string.settings_privacy_subtitle),
                        testTag = "settings_open_privacy_button",
                        onClick = onOpenPrivacy
                    )
                }
            }

            item {
                Stage8NavigationTile(
                    icon = Icons.Rounded.Storage,
                    title = stringResource(R.string.settings_data_mgmt_title),
                    subtitle = stringResource(R.string.settings_data_mgmt_subtitle),
                    testTag = "settings_open_data_mgmt_button",
                    onClick = onOpenDataManagement
                )
            }

            item {
                SecondaryOutlinedButton(
                    text = stringResource(R.string.action_sign_out),
                    onClick = onSignOut,
                    leadingIcon = Icons.AutoMirrored.Rounded.Logout,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

// ============================================================================
// SCREEN 4: NOTIFICATION SETTINGS SCREEN (7 Granular Toggles + Emergency Safety Dialog)
// ============================================================================

@Composable
fun NotificationSettingsScreen(
    settings: UserSettings,
    onUpdateSettings: ((UserSettings) -> UserSettings) -> Unit,
    onBack: () -> Unit
) {
    var showEmergencyDisableDialog by remember { mutableStateOf(false) }

    if (showEmergencyDisableDialog) {
        AlertDialog(
            onDismissRequest = { showEmergencyDisableDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = { Text(stringResource(R.string.notif_emergency_disable_title)) },
            text = { Text(stringResource(R.string.notif_emergency_disable_body)) },
            confirmButton = {
                Button(
                    onClick = {
                        showEmergencyDisableDialog = false
                        onUpdateSettings { it.copy(emergencyAlertsEnabled = false) }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_disable_emergency_alerts")
                ) {
                    Text(stringResource(R.string.notif_emergency_disable_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showEmergencyDisableDialog = false }) {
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
                .testTag("stage8_notification_settings_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Stage8SubScreenHeader(
                    title = stringResource(R.string.screen_notification_settings),
                    subtitle = stringResource(R.string.settings_notifications_subtitle),
                    onBack = onBack
                )
            }

            item {
                HealthcareCard(modifier = Modifier.fillMaxWidth()) {
                    SettingsSwitchRow(
                        title = stringResource(R.string.notif_medicine),
                        subtitle = stringResource(R.string.notif_medicine_desc),
                        checked = settings.medicineRemindersEnabled,
                        testTag = "notif_medicine_switch",
                        onCheckedChange = { enabled -> onUpdateSettings { it.copy(medicineRemindersEnabled = enabled) } }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsSwitchRow(
                        title = stringResource(R.string.notif_routine),
                        subtitle = stringResource(R.string.notif_routine_desc),
                        checked = settings.routineRemindersEnabled,
                        testTag = "notif_routine_switch",
                        onCheckedChange = { enabled -> onUpdateSettings { it.copy(routineRemindersEnabled = enabled) } }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsSwitchRow(
                        title = stringResource(R.string.notif_events),
                        subtitle = stringResource(R.string.notif_events_desc),
                        checked = settings.eventRemindersEnabled,
                        testTag = "notif_events_switch",
                        onCheckedChange = { enabled -> onUpdateSettings { it.copy(eventRemindersEnabled = enabled) } }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsSwitchRow(
                        title = stringResource(R.string.notif_caregiver_messages),
                        subtitle = stringResource(R.string.notif_caregiver_messages_desc),
                        checked = settings.caregiverMessagesEnabled,
                        testTag = "notif_messages_switch",
                        onCheckedChange = { enabled -> onUpdateSettings { it.copy(caregiverMessagesEnabled = enabled) } }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsSwitchRow(
                        title = stringResource(R.string.notif_emergency_alerts),
                        subtitle = stringResource(R.string.notif_emergency_alerts_desc),
                        checked = settings.emergencyAlertsEnabled,
                        testTag = "notif_emergency_switch",
                        onCheckedChange = { enabled ->
                            if (!enabled) {
                                showEmergencyDisableDialog = true
                            } else {
                                onUpdateSettings { it.copy(emergencyAlertsEnabled = true) }
                            }
                        }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsSwitchRow(
                        title = stringResource(R.string.notif_memory_updates),
                        subtitle = stringResource(R.string.notif_memory_updates_desc),
                        checked = settings.memoryUpdatesEnabled,
                        testTag = "notif_memory_switch",
                        onCheckedChange = { enabled -> onUpdateSettings { it.copy(memoryUpdatesEnabled = enabled) } }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsSwitchRow(
                        title = stringResource(R.string.notif_general),
                        subtitle = stringResource(R.string.notif_general_desc),
                        checked = settings.generalAnnouncementsEnabled,
                        testTag = "notif_general_switch",
                        onCheckedChange = { enabled -> onUpdateSettings { it.copy(generalAnnouncementsEnabled = enabled) } }
                    )
                }
            }
        }
    }
}

// ============================================================================
// SCREEN 5: ACCESSIBILITY SETTINGS SCREEN (Live Scaling, High Contrast, Simplified UI)
// ============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AccessibilitySettingsScreen(
    settings: UserSettings,
    onTextSizeSelected: (AppTextSize) -> Unit,
    onUpdateSettings: ((UserSettings) -> UserSettings) -> Unit,
    onBack: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .testTag("stage8_accessibility_settings_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Stage8SubScreenHeader(
                    title = stringResource(R.string.screen_accessibility_settings),
                    subtitle = stringResource(R.string.settings_accessibility_subtitle),
                    onBack = onBack
                )
            }

            // Live Readability Preview
            item {
                HealthcareCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = stringResource(R.string.a11y_preview_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = stringResource(R.string.a11y_preview_sample),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text(
                        text = stringResource(R.string.a11y_text_size),
                        style = MaterialTheme.typography.labelLarge
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AppTextSize.entries.forEach { size ->
                            val label = when (size) {
                                AppTextSize.SMALL -> stringResource(R.string.a11y_text_small)
                                AppTextSize.NORMAL -> stringResource(R.string.a11y_text_normal)
                                AppTextSize.LARGE -> stringResource(R.string.a11y_text_large)
                                AppTextSize.EXTRA_LARGE -> stringResource(R.string.a11y_text_extra_large)
                            }
                            FilterChip(
                                selected = settings.parsedTextSize == size,
                                onClick = { onTextSizeSelected(size) },
                                label = { Text(label) },
                                modifier = Modifier.testTag("text_size_chip_${size.value.lowercase()}")
                            )
                        }
                    }
                }
            }

            item {
                HealthcareCard(modifier = Modifier.fillMaxWidth()) {
                    SettingsSwitchRow(
                        title = stringResource(R.string.a11y_high_contrast),
                        subtitle = stringResource(R.string.a11y_high_contrast_desc),
                        checked = settings.highContrast,
                        testTag = "a11y_high_contrast_switch",
                        onCheckedChange = { enabled -> onUpdateSettings { it.copy(highContrast = enabled) } }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsSwitchRow(
                        title = stringResource(R.string.a11y_reduced_motion),
                        subtitle = stringResource(R.string.a11y_reduced_motion_desc),
                        checked = settings.reducedMotion,
                        testTag = "a11y_reduced_motion_switch",
                        onCheckedChange = { enabled -> onUpdateSettings { it.copy(reducedMotion = enabled) } }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsSwitchRow(
                        title = stringResource(R.string.a11y_simplified_ui),
                        subtitle = stringResource(R.string.a11y_simplified_ui_desc),
                        checked = settings.simplifiedInterface,
                        testTag = "a11y_simplified_ui_switch",
                        onCheckedChange = { enabled -> onUpdateSettings { it.copy(simplifiedInterface = enabled) } }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsSwitchRow(
                        title = stringResource(R.string.a11y_voice_assistant),
                        subtitle = stringResource(R.string.a11y_voice_assistant_desc),
                        checked = settings.voiceAssistantEnabled,
                        testTag = "a11y_voice_assistant_switch",
                        onCheckedChange = { enabled -> onUpdateSettings { it.copy(voiceAssistantEnabled = enabled) } }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsSwitchRow(
                        title = stringResource(R.string.a11y_spoken_notifications),
                        subtitle = stringResource(R.string.a11y_spoken_notifications_desc),
                        checked = settings.spokenNotificationsEnabled,
                        testTag = "a11y_spoken_notifications_switch",
                        onCheckedChange = { enabled -> onUpdateSettings { it.copy(spokenNotificationsEnabled = enabled) } }
                    )
                }
            }
        }
    }
}

// ============================================================================
// SCREEN 6: LANGUAGE SETTINGS SCREEN (English, Kannada, Hindi — Immediate Live Switch)
// ============================================================================

@Composable
fun LanguageSettingsScreen(
    currentLanguage: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    onBack: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .testTag("stage8_language_settings_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Stage8SubScreenHeader(
                    title = stringResource(R.string.screen_language_settings),
                    subtitle = stringResource(R.string.lang_subtitle),
                    onBack = onBack
                )
            }

            items(AppLanguage.entries.size) { index ->
                val lang = AppLanguage.entries[index]
                val isSelected = currentLanguage == lang
                val label = when (lang) {
                    AppLanguage.ENGLISH -> stringResource(R.string.lang_english)
                    AppLanguage.KANNADA -> stringResource(R.string.lang_kannada)
                    AppLanguage.HINDI -> stringResource(R.string.lang_hindi)
                }
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("language_option_${lang.code}")
                        .clickable(role = Role.RadioButton) { onSelectLanguage(lang) },
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(
                        width = if (isSelected) 2.dp else 1.dp,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    ),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        }
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        RadioButton(
                            selected = isSelected,
                            onClick = { onSelectLanguage(lang) }
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = lang.englishLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Selected",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            modifier = Modifier.testTag(testTag)
        )
    }
}
