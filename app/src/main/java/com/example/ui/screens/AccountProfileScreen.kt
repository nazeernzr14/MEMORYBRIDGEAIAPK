package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.ui.components.DeleteAccountConfirmationDialog
import com.example.ui.components.HealthcareCard
import com.example.ui.components.LogoutConfirmationDialog
import com.example.ui.components.PrimaryActionButton
import com.example.ui.components.SecondaryOutlinedButton
import com.example.ui.components.StatusPill
import com.example.utils.ValidationResult
import com.example.utils.ValidationUtils

@Composable
fun AccountProfileSection(
    profile: UserProfile,
    userEmail: String?,
    isEmailVerified: Boolean,
    isSubmitting: Boolean,
    onSaveProfile: (
        fullName: String,
        profileImageUrl: String,
        emergencyContactName: String,
        emergencyContactPhone: String
    ) -> Unit,
    onConfirmSignOut: () -> Unit,
    onConfirmDeleteAccount: () -> Unit
) {
    var fullName by rememberSaveable(profile.fullName) { mutableStateOf(profile.fullName) }
    var profileImageUrl by rememberSaveable(profile.profileImageUrl) { mutableStateOf(profile.profileImageUrl) }
    var emergencyName by rememberSaveable(profile.emergencyContactName) { mutableStateOf(profile.emergencyContactName) }
    var emergencyPhone by rememberSaveable(profile.emergencyContactPhone) { mutableStateOf(profile.emergencyContactPhone) }
    var validationError by rememberSaveable { mutableStateOf<String?>(null) }

    var showLogoutDialog by rememberSaveable { mutableStateOf(false) }
    var showDeleteDialog by rememberSaveable { mutableStateOf(false) }

    val hasChanges = fullName.trim() != profile.fullName ||
        profileImageUrl.trim() != profile.profileImageUrl ||
        emergencyName.trim() != profile.emergencyContactName ||
        emergencyPhone.trim() != profile.emergencyContactPhone

    if (showLogoutDialog) {
        LogoutConfirmationDialog(
            onConfirm = {
                showLogoutDialog = false
                onConfirmSignOut()
            },
            onDismiss = { showLogoutDialog = false }
        )
    }

    if (showDeleteDialog) {
        DeleteAccountConfirmationDialog(
            onConfirm = {
                showDeleteDialog = false
                onConfirmDeleteAccount()
            },
            onDismiss = { showDeleteDialog = false }
        )
    }

    val initials = profile.fullName
        .split(" ")
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString("") { it.first().uppercase() }
        .ifBlank { "MB" }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // Identity Overview Card
        HealthcareCard {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = initials,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = profile.fullName,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("profile_display_name")
                    )
                    val shownEmail = userEmail?.ifBlank { profile.email } ?: profile.email
                    if (shownEmail.isNotBlank()) {
                        Text(
                            text = shownEmail,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusPill(
                    label = if (profile.parsedRole == UserRole.PATIENT) "Patient Role" else "Caregiver Role",
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    icon = Icons.Rounded.Lock
                )
                StatusPill(
                    label = if (isEmailVerified) "Email Verified" else "Unverified",
                    containerColor = if (isEmailVerified) {
                        MaterialTheme.colorScheme.tertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.errorContainer
                    },
                    contentColor = if (isEmailVerified) {
                        MaterialTheme.colorScheme.onTertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.onErrorContainer
                    },
                    icon = if (isEmailVerified) Icons.Rounded.VerifiedUser else Icons.Rounded.ErrorOutline
                )
            }

            Text(
                text = "Account Status: ${profile.accountStatus} • Role is locked by backend security rules.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Editable Profile Form Card
        HealthcareCard {
            Text(
                text = "Profile Details",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            OutlinedTextField(
                value = fullName,
                onValueChange = {
                    fullName = it.take(80)
                    validationError = null
                },
                label = { Text("Full Name") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_full_name_input"),
                shape = RoundedCornerShape(14.dp)
            )

            OutlinedTextField(
                value = profileImageUrl,
                onValueChange = {
                    profileImageUrl = it.take(500)
                    validationError = null
                },
                label = { Text("Profile Image URL (Optional HTTPS)") },
                placeholder = { Text("https://...") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_image_url_input"),
                shape = RoundedCornerShape(14.dp)
            )

            if (profile.parsedRole == UserRole.PATIENT) {
                OutlinedTextField(
                    value = emergencyName,
                    onValueChange = { emergencyName = it.take(80) },
                    label = { Text("Emergency Contact Name") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("patient_emergency_name_input"),
                    shape = RoundedCornerShape(14.dp)
                )
                OutlinedTextField(
                    value = emergencyPhone,
                    onValueChange = { emergencyPhone = it.take(32) },
                    label = { Text("Emergency Contact Phone") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("patient_emergency_phone_input"),
                    shape = RoundedCornerShape(14.dp)
                )
            }

            if (validationError != null) {
                Text(
                    text = validationError ?: "",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.testTag("profile_validation_error")
                )
            }

            PrimaryActionButton(
                text = "Save Profile Changes",
                leadingIcon = Icons.Rounded.Save,
                enabled = hasChanges,
                isLoading = isSubmitting,
                onClick = {
                    val nameResult = ValidationUtils.validateFullName(fullName)
                    val urlResult = ValidationUtils.validateProfileImageUrl(profileImageUrl)
                    when {
                        nameResult is ValidationResult.Invalid -> validationError = nameResult.message
                        urlResult is ValidationResult.Invalid -> validationError = urlResult.message
                        else -> {
                            validationError = null
                            onSaveProfile(
                                fullName.trim(),
                                profileImageUrl.trim(),
                                emergencyName.trim(),
                                emergencyPhone.trim()
                            )
                        }
                    }
                },
                modifier = Modifier.testTag("save_profile_button")
            )
        }

        // Session & Account Actions Card
        HealthcareCard {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Session & Security",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            SecondaryOutlinedButton(
                text = stringResource(R.string.action_sign_out),
                leadingIcon = Icons.AutoMirrored.Rounded.Logout,
                onClick = { showLogoutDialog = true },
                modifier = Modifier.testTag("account_sign_out_button")
            )

            SecondaryOutlinedButton(
                text = "Delete Account",
                leadingIcon = Icons.Rounded.DeleteForever,
                contentColor = MaterialTheme.colorScheme.error,
                enabled = !isSubmitting,
                onClick = { showDeleteDialog = true },
                modifier = Modifier.testTag("account_delete_button")
            )
        }
    }
}
