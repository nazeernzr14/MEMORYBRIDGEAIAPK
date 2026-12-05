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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MarkEmailRead
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.auth.onGoogleSignInClicked
import com.example.auth.reloadAndCheckEmailVerification
import com.example.auth.sendVerificationEmailForCurrentUser
import com.example.data.model.UserRole
import com.example.ui.components.HealthcareCard
import com.example.ui.components.LogoutConfirmationDialog
import com.example.ui.components.MemoryBridgeLogo
import com.example.ui.components.PrimaryActionButton
import com.example.ui.components.SecondaryOutlinedButton
import com.example.utils.LocalActivityContext
import com.example.utils.ValidationResult
import com.example.utils.ValidationUtils
import kotlinx.coroutines.launch

@Composable
fun CommonSignInScreen(
    isRegistrationIntent: Boolean,
    onBackToOnboarding: () -> Unit,
    onAuthSuccess: () -> Unit
) {
    BackHandler { onBackToOnboarding() }

    val context = LocalActivityContext.current
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val scope = rememberCoroutineScope()
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBackToOnboarding,
                    modifier = Modifier.testTag("sign_in_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back to onboarding"
                    )
                }
                Text(
                    text = if (isRegistrationIntent) "Get Started" else "Sign In",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            Column(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                MemoryBridgeLogo(size = 84.dp)
                Spacer(modifier = Modifier.height(20.dp))
                Text(
                    text = if (isRegistrationIntent) {
                        "Create your MemoryBridge AI account"
                    } else {
                        "Welcome back to MemoryBridge AI"
                    },
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = if (isRegistrationIntent) {
                        "Sign in securely with Google first. On the next screen, you will confirm your name and choose whether you are living with Alzheimer's disease or supporting a loved one as a family caregiver."
                    } else {
                        "One sign-in for people living with Alzheimer's disease and their family caregivers. MemoryBridge AI checks your role in Cloud Firestore and opens the right dashboard."
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(24.dp))

                HealthcareCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.HealthAndSafety,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                        Text(
                            text = "Role-Protected Cloud Access",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = "People living with Alzheimer's disease stay in control of who can access their Care Space through explicit consent approvals enforced directly in Firebase Security Rules.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Protected by Firebase Authentication & zero-trust Cloud Firestore rules.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (errorMessage != null) {
                    Spacer(modifier = Modifier.height(16.dp))
                    HealthcareCard(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.4f)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = "Sign-in error",
                                tint = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Text(
                                text = errorMessage ?: "",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.testTag("sign_in_error_text")
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(28.dp))

                PrimaryActionButton(
                    text = stringResource(R.string.action_sign_in_google),
                    leadingIcon = Icons.Rounded.AccountCircle,
                    isLoading = isLoading,
                    onClick = {
                        errorMessage = null
                        isLoading = true
                        onGoogleSignInClicked(
                            context = context,
                            credentialManager = credentialManager,
                            onAuthSuccess = {
                                isLoading = false
                                onAuthSuccess()
                            },
                            onAuthError = { message ->
                                isLoading = false
                                errorMessage = message
                            },
                            onAuthCancelled = {
                                isLoading = false
                                errorMessage = "Google Sign-In was cancelled. Please select an account to continue."
                            },
                            scope = scope
                        )
                    },
                    modifier = Modifier.testTag("google_sign_in_button")
                )

                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
fun EmailVerificationScreen(
    email: String?,
    onVerified: () -> Unit,
    onSignOut: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var isWorking by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showLogoutDialog by rememberSaveable { mutableStateOf(false) }

    if (showLogoutDialog) {
        LogoutConfirmationDialog(
            onConfirm = {
                showLogoutDialog = false
                onSignOut()
            },
            onDismiss = { showLogoutDialog = false }
        )
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MarkEmailRead,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(36.dp)
                    )
                }

                Text(
                    text = "Verify Your Email Address",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("email_verification_title")
                )

                Text(
                    text = "To protect private healthcare data, please verify ${email ?: "your email address"} before entering your dashboard.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                if (statusMessage != null) {
                    HealthcareCard(
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        borderColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f)
                    ) {
                        Text(
                            text = statusMessage ?: "",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                }

                if (errorMessage != null) {
                    HealthcareCard(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.35f)
                    ) {
                        Text(
                            text = errorMessage ?: "",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }

                PrimaryActionButton(
                    text = "I've Verified — Check Status",
                    leadingIcon = Icons.Rounded.Refresh,
                    isLoading = isWorking,
                    onClick = {
                        scope.launch {
                            isWorking = true
                            errorMessage = null
                            statusMessage = null
                            reloadAndCheckEmailVerification()
                                .onSuccess { verified ->
                                    isWorking = false
                                    if (verified) {
                                        onVerified()
                                    } else {
                                        errorMessage = "Your email is not verified yet. Please click the verification link in your inbox and try again."
                                    }
                                }
                                .onFailure { err ->
                                    isWorking = false
                                    errorMessage = err.localizedMessage ?: "Could not refresh verification status."
                                }
                        }
                    },
                    modifier = Modifier.testTag("check_email_verified_button")
                )

                SecondaryOutlinedButton(
                    text = "Resend Verification Email",
                    leadingIcon = Icons.Rounded.Send,
                    enabled = !isWorking,
                    onClick = {
                        scope.launch {
                            isWorking = true
                            errorMessage = null
                            statusMessage = null
                            sendVerificationEmailForCurrentUser()
                                .onSuccess {
                                    isWorking = false
                                    statusMessage = "Verification email sent to ${email ?: "your inbox"}."
                                }
                                .onFailure { err ->
                                    isWorking = false
                                    errorMessage = err.localizedMessage ?: "Unable to send verification email right now."
                                }
                        }
                    },
                    modifier = Modifier.testTag("resend_verification_button")
                )

                SecondaryOutlinedButton(
                    text = stringResource(R.string.action_sign_out),
                    leadingIcon = Icons.AutoMirrored.Rounded.Logout,
                    onClick = { showLogoutDialog = true },
                    modifier = Modifier.testTag("verification_sign_out_button")
                )
            }
        }
    }
}

@Composable
fun RoleRegistrationScreen(
    initialFullName: String,
    userEmail: String?,
    isSubmitting: Boolean,
    onRegisterPatient: (fullName: String, emergencyContactName: String, emergencyContactPhone: String) -> Unit,
    onRegisterCaregiver: (fullName: String, optionalCareCode: String, optionalMessage: String) -> Unit,
    onSignOut: () -> Unit
) {
    var fullName by rememberSaveable { mutableStateOf(initialFullName) }
    var selectedRole by rememberSaveable { mutableStateOf<String?>(null) }
    var emergencyContactName by rememberSaveable { mutableStateOf("") }
    var emergencyContactPhone by rememberSaveable { mutableStateOf("") }
    var caregiverCareCode by rememberSaveable { mutableStateOf("") }
    var requestMessage by rememberSaveable { mutableStateOf("") }
    var validationError by rememberSaveable { mutableStateOf<String?>(null) }
    var showLogoutDialog by rememberSaveable { mutableStateOf(false) }

    val parsedRole = UserRole.fromValue(selectedRole)

    if (showLogoutDialog) {
        LogoutConfirmationDialog(
            onConfirm = {
                showLogoutDialog = false
                onSignOut()
            },
            onDismiss = { showLogoutDialog = false }
        )
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MemoryBridgeLogo(size = 48.dp)
                    Column {
                        Text(
                            text = "Complete Registration",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        if (!userEmail.isNullOrBlank()) {
                            Text(
                                text = "Signed in as $userEmail",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Text(
                    text = "Confirm your full name and select your account role. Your role is saved securely in Cloud Firestore and cannot be altered without authorization.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = fullName,
                    onValueChange = {
                        fullName = it.take(80)
                        validationError = null
                    },
                    label = { Text("Full Name") },
                    placeholder = { Text("Enter your full name") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("registration_full_name_input"),
                    shape = RoundedCornerShape(14.dp)
                )

                Text(
                    text = "Select Your Role",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )

                RoleSelectionCard(
                    icon = Icons.Rounded.Person,
                    title = stringResource(R.string.role_patient),
                    subtitle = "For people living with Alzheimer's disease—access Today's guidance, personal memories, medicine reminders, and full consent control.",
                    selected = parsedRole == UserRole.PATIENT,
                    onClick = {
                        selectedRole = UserRole.PATIENT.value
                        validationError = null
                    },
                    modifier = Modifier.testTag("role_patient_card")
                )

                RoleSelectionCard(
                    icon = Icons.Rounded.MedicalServices,
                    title = stringResource(R.string.role_caregiver),
                    subtitle = "For family caregivers and authorized family members—request a consent-gated connection using a Care Code to support daily routines and safety.",
                    selected = parsedRole == UserRole.CAREGIVER,
                    onClick = {
                        selectedRole = UserRole.CAREGIVER.value
                        validationError = null
                    },
                    modifier = Modifier.testTag("role_caregiver_card")
                )

                if (parsedRole == UserRole.PATIENT) {
                    HealthcareCard {
                        Text(
                            text = "Emergency Contact (Optional)",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "You can add a trusted family member now or update this anytime from your Account Profile.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = emergencyContactName,
                            onValueChange = { emergencyContactName = it.take(80) },
                            label = { Text("Emergency Contact Name") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("emergency_contact_name_input"),
                            shape = RoundedCornerShape(14.dp)
                        )
                        OutlinedTextField(
                            value = emergencyContactPhone,
                            onValueChange = { emergencyContactPhone = it.take(32) },
                            label = { Text("Emergency Contact Phone") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("emergency_contact_phone_input"),
                            shape = RoundedCornerShape(14.dp)
                        )
                    }
                } else if (parsedRole == UserRole.CAREGIVER) {
                    HealthcareCard {
                        Text(
                            text = "Request Patient Connection (Optional)",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Enter a patient's 6-character Care Code to send a pending request. Access is granted only after the patient approves.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = caregiverCareCode,
                            onValueChange = { raw ->
                                caregiverCareCode = raw.uppercase().filter { it.isLetterOrDigit() }.take(12)
                                validationError = null
                            },
                            label = { Text("6-Character Care Code") },
                            placeholder = { Text("e.g. K7M4P9") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("caregiver_care_code_input"),
                            shape = RoundedCornerShape(14.dp)
                        )
                        if (caregiverCareCode.isNotEmpty()) {
                            OutlinedTextField(
                                value = requestMessage,
                                onValueChange = { requestMessage = it.take(200) },
                                label = { Text("Introduction Note (Optional)") },
                                placeholder = { Text("e.g. Hi Mom, it's Maya") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("caregiver_request_message_input"),
                                shape = RoundedCornerShape(14.dp)
                            )
                        }
                    }
                }

                if (validationError != null) {
                    HealthcareCard(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.4f)
                    ) {
                        Text(
                            text = validationError ?: "",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.testTag("registration_error_text")
                        )
                    }
                }

                PrimaryActionButton(
                    text = "Complete Registration",
                    isLoading = isSubmitting,
                    onClick = {
                        val nameCheck = ValidationUtils.validateFullName(fullName)
                        when {
                            nameCheck is ValidationResult.Invalid -> {
                                validationError = nameCheck.message
                            }
                            parsedRole == null -> {
                                validationError = "Please choose either Patient or Caregiver."
                            }
                            parsedRole == UserRole.CAREGIVER &&
                                caregiverCareCode.isNotEmpty() &&
                                ValidationUtils.validateCareCode(caregiverCareCode) is ValidationResult.Invalid -> {
                                validationError = "Care Code must be 6 letters and numbers, or leave it blank for now."
                            }
                            parsedRole == UserRole.PATIENT -> {
                                validationError = null
                                onRegisterPatient(
                                    fullName.trim(),
                                    emergencyContactName.trim(),
                                    emergencyContactPhone.trim()
                                )
                            }
                            parsedRole == UserRole.CAREGIVER -> {
                                validationError = null
                                onRegisterCaregiver(
                                    fullName.trim(),
                                    caregiverCareCode.trim(),
                                    requestMessage.trim()
                                )
                            }
                        }
                    },
                    modifier = Modifier.testTag("complete_registration_button")
                )

                SecondaryOutlinedButton(
                    text = "Use a Different Account",
                    leadingIcon = Icons.AutoMirrored.Rounded.Logout,
                    onClick = { showLogoutDialog = true },
                    modifier = Modifier.testTag("registration_sign_out_button")
                )

                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun RoleSelectionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val containerColor = if (selected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }
    val borderColor = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(if (selected) 2.dp else 1.dp, borderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(
                        if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surface
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(26.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (selected) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Selected",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
