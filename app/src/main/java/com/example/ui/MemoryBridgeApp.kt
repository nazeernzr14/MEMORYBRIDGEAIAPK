package com.example.ui

import android.app.Application
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Medication
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Emergency
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.auth.attemptAutoSignIn
import com.example.auth.authStateFlow
import com.example.auth.signOutUser
import com.example.data.model.CareSpace
import com.example.data.model.CaregiverConnection
import com.example.data.model.CaregiverInvitation
import com.example.data.model.ConnectionStatus
import com.example.data.model.MedicineLogStatus
import com.example.data.model.RoutineLogStatus
import com.example.data.model.SafePlaceType
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.navigation.AuthGateDestination
import com.example.navigation.MemoryBridgeRoutes
import com.example.navigation.SessionRouteGuard
import com.example.notifications.DailyLifeScheduleCalculator
import com.example.notifications.MedicineScheduleCalculator
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.HealthcareCard
import com.example.ui.components.MemoryBridgeLogo
import com.example.ui.components.PrimaryActionButton
import com.example.ui.components.SecondaryOutlinedButton
import com.example.ui.screens.CaregiverChatScreen
import com.example.ui.screens.CaregiverConnectionsScreen
import com.example.ui.screens.CaregiverDailyLifeHubScreen
import com.example.ui.screens.CaregiverDailySupportSummary
import com.example.ui.screens.CaregiverEmergencyAlertsScreen
import com.example.ui.screens.CaregiverGamesProgressScreen
import com.example.ui.screens.CaregiverHomeScreen
import com.example.ui.screens.CaregiverMedicinesHubScreen
import com.example.ui.screens.CommonSignInScreen
import com.example.ui.screens.EmailVerificationScreen
import com.example.ui.screens.MemoryBookHubScreen
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PatientBrainActivitiesScreen
import com.example.ui.screens.PatientDailyLifeHubScreen
import com.example.ui.screens.PatientEmergencySosHubScreen
import com.example.ui.screens.PatientFamilyConnectionsScreen
import com.example.ui.screens.PatientHomeScreen
import com.example.ui.screens.PatientMedicinesHubScreen
import com.example.ui.screens.RoleRegistrationScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.Stage8ProfileSettingsHub
import com.example.ui.screens.VoiceAssistantScreen
import com.example.ui.theme.AccessibilityUiConfig
import com.example.ui.theme.MemoryBridgeTheme
import com.example.utils.LocalActivityContext
import com.example.utils.LocaleHelper
import com.example.utils.launchActivitySafely
import com.example.viewmodel.CollectionLoadState
import com.example.viewmodel.DailyLifeViewModel
import com.example.viewmodel.GamesViewModel
import com.example.viewmodel.MedicineViewModel
import com.example.viewmodel.MemoryBookViewModel
import com.example.viewmodel.MemoryBridgeViewModel
import com.example.viewmodel.MessagingViewModel
import com.example.viewmodel.SafetySosViewModel
import com.example.viewmodel.SessionUiState
import com.example.viewmodel.SettingsPrivacyUiState
import com.example.viewmodel.SettingsPrivacyViewModel
import com.example.viewmodel.VoiceAssistantViewModel
import com.example.voice.VoiceContextSnapshot
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth

private data class DashboardDestination(
    val route: String,
    @StringRes val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val PatientDestinations = listOf(
    DashboardDestination(
        route = MemoryBridgeRoutes.PATIENT_HOME,
        labelRes = R.string.nav_today,
        selectedIcon = Icons.Rounded.Today,
        unselectedIcon = Icons.Outlined.Today,
        testTag = "nav_patient_home"
    ),
    DashboardDestination(
        route = MemoryBridgeRoutes.PATIENT_MEMORIES,
        labelRes = R.string.nav_memories,
        selectedIcon = Icons.Rounded.PhotoLibrary,
        unselectedIcon = Icons.Outlined.PhotoLibrary,
        testTag = "nav_patient_memories"
    ),
    DashboardDestination(
        route = MemoryBridgeRoutes.PATIENT_MEDICINES,
        labelRes = R.string.nav_medicines,
        selectedIcon = Icons.Rounded.Medication,
        unselectedIcon = Icons.Outlined.Medication,
        testTag = "nav_patient_medicines"
    ),
    DashboardDestination(
        route = MemoryBridgeRoutes.PATIENT_FAMILY,
        labelRes = R.string.nav_family,
        selectedIcon = Icons.Rounded.Groups,
        unselectedIcon = Icons.Outlined.Groups,
        testTag = "nav_patient_family"
    ),
    DashboardDestination(
        route = MemoryBridgeRoutes.PATIENT_SOS,
        labelRes = R.string.nav_help,
        selectedIcon = Icons.Rounded.HealthAndSafety,
        unselectedIcon = Icons.Outlined.HealthAndSafety,
        testTag = "nav_patient_help"
    )
)

private val CaregiverDestinations = listOf(
    DashboardDestination(
        route = MemoryBridgeRoutes.CAREGIVER_HOME,
        labelRes = R.string.nav_home,
        selectedIcon = Icons.Rounded.Dashboard,
        unselectedIcon = Icons.Outlined.Dashboard,
        testTag = "nav_caregiver_home"
    ),
    DashboardDestination(
        route = MemoryBridgeRoutes.CAREGIVER_DAILY_LIFE,
        labelRes = R.string.nav_daily_life,
        selectedIcon = Icons.Rounded.CalendarMonth,
        unselectedIcon = Icons.Outlined.CalendarMonth,
        testTag = "nav_caregiver_daily"
    ),
    DashboardDestination(
        route = MemoryBridgeRoutes.CAREGIVER_MEDICINES,
        labelRes = R.string.nav_medicines,
        selectedIcon = Icons.Rounded.Medication,
        unselectedIcon = Icons.Outlined.Medication,
        testTag = "nav_caregiver_medicines"
    ),
    DashboardDestination(
        route = MemoryBridgeRoutes.CAREGIVER_MEMORIES,
        labelRes = R.string.nav_memories,
        selectedIcon = Icons.Rounded.PhotoLibrary,
        unselectedIcon = Icons.Outlined.PhotoLibrary,
        testTag = "nav_caregiver_memories"
    ),
    DashboardDestination(
        route = MemoryBridgeRoutes.CAREGIVER_CONNECTIONS,
        labelRes = R.string.nav_patients,
        selectedIcon = Icons.Rounded.Groups,
        unselectedIcon = Icons.Outlined.Groups,
        testTag = "nav_caregiver_connections"
    )
)


private fun findActivityResultRegistryOwner(context: Context): ActivityResultRegistryOwner {
    var current: Context? = context
    while (current != null) {
        if (current is ActivityResultRegistryOwner) return current
        current = (current as? ContextWrapper)?.baseContext
    }
    error("MemoryBridgeApp must be hosted inside an ActivityResultRegistryOwner.")
}

@Composable
fun MemoryBridgeApp() {
    val activityContext = LocalContext.current
    val activityResultRegistryOwner = remember(activityContext) {
        findActivityResultRegistryOwner(activityContext)
    }
    val credentialManager = remember(activityContext) { CredentialManager.create(activityContext) }
    val scope = rememberCoroutineScope()

    val settingsViewModel: SettingsPrivacyViewModel = viewModel()
    val settingsState by settingsViewModel.uiState.collectAsStateWithLifecycle()

    val localizedContext = remember(activityContext, settingsState.userSettings.preferredLanguage) {
        LocaleHelper.createLocalizedContext(activityContext, settingsState.userSettings.preferredLanguage)
    }
    val accessibilityConfig = remember(settingsState.userSettings) {
        AccessibilityUiConfig.fromUserSettings(settingsState.userSettings)
    }

    val currentUser by remember { Firebase.auth.authStateFlow() }
        .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    var isAuthBootstrapped by rememberSaveable { mutableStateOf(false) }
    var splashCompleted by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = activityContext,
            credentialManager = credentialManager,
            onAuthSuccess = { isAuthBootstrapped = true },
            onUnauthenticated = { isAuthBootstrapped = true },
            scope = scope
        )
    }

    LaunchedEffect(currentUser?.uid) {
        if (currentUser == null) {
            settingsViewModel.bindUser(null)
        }
    }

    CompositionLocalProvider(
        LocalActivityResultRegistryOwner provides activityResultRegistryOwner,
        LocalActivityContext provides activityContext,
        LocalContext provides localizedContext
    ) {
        MemoryBridgeTheme(
            themeMode = settingsState.userSettings.parsedTheme,
            accessibilityConfig = accessibilityConfig
        ) {
            if (!splashCompleted) {
                SplashScreen(
                    isAuthResolved = isAuthBootstrapped,
                    isAuthenticated = currentUser != null,
                    onContinueToOnboarding = { splashCompleted = true },
                    onContinueToApp = { splashCompleted = true }
                )
            } else {
                val activeUser = currentUser
                if (activeUser == null) {
                    UnauthenticatedFlow()
                } else {
                    key(activeUser.uid) {
                        AuthenticatedGate(
                            user = activeUser,
                            credentialManager = credentialManager,
                            settingsViewModel = settingsViewModel,
                            settingsState = settingsState,
                            onSignOut = {
                                signOutUser(
                                    credentialManager = credentialManager,
                                    scope = scope
                                )
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun UnauthenticatedFlow() {
    val navController = rememberNavController()
    NavHost(
        navController = navController,
        startDestination = MemoryBridgeRoutes.ONBOARDING
    ) {
        composable(MemoryBridgeRoutes.ONBOARDING) {
            OnboardingScreen(
                onGetStarted = {
                    navController.navigate(MemoryBridgeRoutes.GET_STARTED) { launchSingleTop = true }
                },
                onSignIn = {
                    navController.navigate(MemoryBridgeRoutes.SIGN_IN) { launchSingleTop = true }
                }
            )
        }
        composable(MemoryBridgeRoutes.GET_STARTED) {
            CommonSignInScreen(
                isRegistrationIntent = true,
                onBackToOnboarding = { navController.popBackStack() },
                onAuthSuccess = { /* Reactive authStateFlow switches straight into AuthenticatedGate */ }
            )
        }
        composable(MemoryBridgeRoutes.SIGN_IN) {
            CommonSignInScreen(
                isRegistrationIntent = false,
                onBackToOnboarding = { navController.popBackStack() },
                onAuthSuccess = { /* Reactive authStateFlow switches straight into AuthenticatedGate */ }
            )
        }
    }
}

@Composable
private fun AuthenticatedGate(
    user: FirebaseUser,
    credentialManager: CredentialManager,
    settingsViewModel: SettingsPrivacyViewModel,
    settingsState: SettingsPrivacyUiState,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    var emailVerified by remember(user.uid) { mutableStateOf(user.isEmailVerified) }

    val viewModel: MemoryBridgeViewModel = viewModel(
        key = user.uid,
        factory = MemoryBridgeViewModel.factory(
            context = context.applicationContext,
            uid = user.uid,
            authEmail = user.email.orEmpty()
        )
    )
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.snackbarMessage) {
        val message = uiState.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearSnackbar()
    }

    if (!emailVerified) {
        EmailVerificationScreen(
            email = user.email,
            onVerified = {
                emailVerified = true
                viewModel.syncEmailVerifiedStatus(true)
            },
            onSignOut = onSignOut
        )
        return
    }

    when (val session = uiState.sessionState) {
        SessionUiState.Loading -> {
            SessionLoadingScreen()
        }

        is SessionUiState.Error -> {
            SessionErrorScreen(
                message = session.message,
                onRetry = viewModel::retrySessionLoad,
                onSignOut = onSignOut
            )
        }

        SessionUiState.NeedsProfileSetup -> {
            Scaffold(
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                contentWindowInsets = WindowInsets(0, 0, 0, 0)
            ) { innerPadding ->
                Box(modifier = Modifier.padding(innerPadding)) {
                    RoleRegistrationScreen(
                        initialFullName = user.displayName.orEmpty(),
                        userEmail = user.email,
                        isSubmitting = uiState.isSubmitting,
                        onRegisterPatient = { name, contactName, contactPhone ->
                            viewModel.registerAsPatient(
                                fullName = name,
                                email = user.email.orEmpty(),
                                profileImageUrl = user.photoUrl?.toString().orEmpty(),
                                emailVerified = emailVerified,
                                emergencyContactName = contactName,
                                emergencyContactPhone = contactPhone
                            )
                        },
                        onRegisterCaregiver = { name, careCode, requestMsg ->
                            viewModel.registerAsCaregiver(
                                fullName = name,
                                email = user.email.orEmpty(),
                                profileImageUrl = user.photoUrl?.toString().orEmpty(),
                                emailVerified = emailVerified,
                                optionalCareCode = careCode,
                                optionalRequestMessage = requestMsg
                            )
                        },
                        onSignOut = onSignOut
                    )
                }
            }
        }

        is SessionUiState.Ready -> {
            LaunchedEffect(session.profile.uid, session.profile.role) {
                settingsViewModel.bindUser(session.profile)
            }

            val destination = SessionRouteGuard.resolveDestination(
                isSignedIn = true,
                isEmailVerified = emailVerified,
                profile = session.profile
            )

            when (destination) {
                AuthGateDestination.PATIENT_DASHBOARD -> PatientDashboardShell(
                    profile = session.profile,
                    careSpace = session.careSpace,
                    connections = session.connections,
                    sentInvitations = session.sentInvitations,
                    userEmail = user.email,
                    isEmailVerified = emailVerified,
                    isSubmitting = uiState.isSubmitting,
                    credentialManager = credentialManager,
                    settingsViewModel = settingsViewModel,
                    settingsState = settingsState,
                    snackbarHostState = snackbarHostState,
                    onSendInvitation = { email, msg, canEdit ->
                        viewModel.sendCaregiverInvitation(session.profile, email, msg, canEdit)
                    },
                    onCancelInvitation = viewModel::cancelCaregiverInvitation,
                    onApproveConnection = { conn, canEdit ->
                        viewModel.approveCaregiverConnection(session.profile, conn, canEdit)
                    },
                    onRejectConnection = viewModel::rejectCaregiverConnection,
                    onToggleEditPermission = viewModel::updateCaregiverEditPermission,
                    onToggleSchedulePermission = viewModel::updateCaregiverSchedulePermission,
                    onRevokeConnection = viewModel::revokeCaregiverConnection,
                    onShowMessage = viewModel::showMessage,
                    onSignOut = onSignOut
                )

                AuthGateDestination.CAREGIVER_DASHBOARD -> CaregiverDashboardShell(
                    profile = session.profile,
                    careSpace = session.careSpace,
                    connections = session.connections,
                    incomingInvitations = session.incomingInvitations,
                    selectedPatientUid = uiState.selectedPatientUid,
                    userEmail = user.email,
                    isEmailVerified = emailVerified,
                    isSubmitting = uiState.isSubmitting,
                    credentialManager = credentialManager,
                    settingsViewModel = settingsViewModel,
                    settingsState = settingsState,
                    snackbarHostState = snackbarHostState,
                    onSelectPatient = viewModel::selectConnectedPatient,
                    onAcceptInvitation = { inv ->
                        viewModel.acceptCaregiverInvitation(session.profile, inv)
                    },
                    onDeclineInvitation = viewModel::declineCaregiverInvitation,
                    onRequestConnection = { careCode, message ->
                        viewModel.requestCaregiverConnection(session.profile, careCode, message)
                    },
                    onCancelPendingConnection = viewModel::cancelPendingConnection,
                    onRevokeConnection = viewModel::revokeCaregiverConnection,
                    onShowMessage = viewModel::showMessage,
                    onSignOut = onSignOut
                )

                else -> RoleRegistrationScreen(
                    initialFullName = session.profile.fullName.ifBlank { user.displayName.orEmpty() },
                    userEmail = user.email,
                    isSubmitting = uiState.isSubmitting,
                    onRegisterPatient = { name, contactName, contactPhone ->
                        viewModel.registerAsPatient(
                            fullName = name,
                            email = user.email.orEmpty(),
                            profileImageUrl = user.photoUrl?.toString().orEmpty(),
                            emailVerified = emailVerified,
                            emergencyContactName = contactName,
                            emergencyContactPhone = contactPhone
                        )
                    },
                    onRegisterCaregiver = { name, careCode, requestMsg ->
                        viewModel.registerAsCaregiver(
                            fullName = name,
                            email = user.email.orEmpty(),
                            profileImageUrl = user.photoUrl?.toString().orEmpty(),
                            emailVerified = emailVerified,
                            optionalCareCode = careCode,
                            optionalRequestMessage = requestMsg
                        )
                    },
                    onSignOut = onSignOut
                )
            }
        }
    }
}

@Composable
private fun PatientDashboardShell(
    profile: UserProfile,
    careSpace: CareSpace?,
    connections: List<CaregiverConnection>,
    sentInvitations: List<CaregiverInvitation>,
    userEmail: String?,
    isEmailVerified: Boolean,
    isSubmitting: Boolean,
    credentialManager: CredentialManager,
    settingsViewModel: SettingsPrivacyViewModel,
    settingsState: SettingsPrivacyUiState,
    snackbarHostState: SnackbarHostState,
    onSendInvitation: (String, String, Boolean) -> Unit,
    onCancelInvitation: (CaregiverInvitation) -> Unit,
    onApproveConnection: (CaregiverConnection, Boolean) -> Unit,
    onRejectConnection: (CaregiverConnection) -> Unit,
    onToggleEditPermission: (CaregiverConnection, Boolean) -> Unit,
    onToggleSchedulePermission: (CaregiverConnection, Boolean) -> Unit,
    onRevokeConnection: (CaregiverConnection) -> Unit,
    onShowMessage: (String) -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val memoryBookViewModel: MemoryBookViewModel = viewModel(
        key = "patient_memories_${profile.uid}",
        factory = MemoryBookViewModel.factory(context.applicationContext, profile.uid)
    )
    val memoryBookState by memoryBookViewModel.uiState.collectAsStateWithLifecycle()

    val medicineViewModel: MedicineViewModel = viewModel(
        key = "patient_medicines_${profile.uid}",
        factory = MedicineViewModel.factory(context.applicationContext, profile.uid)
    )
    val medicineState by medicineViewModel.uiState.collectAsStateWithLifecycle()

    val dailyLifeViewModel: DailyLifeViewModel = viewModel(
        key = "patient_daily_life_${profile.uid}"
    )
    val dailyLifeState by dailyLifeViewModel.uiState.collectAsStateWithLifecycle()

    val gamesViewModel: GamesViewModel = viewModel(
        key = "patient_games_${profile.uid}"
    )
    val gamesState by gamesViewModel.uiState.collectAsStateWithLifecycle()

    val safetySosViewModel: SafetySosViewModel = viewModel(
        key = "patient_safety_${profile.uid}"
    )
    val safetyState by safetySosViewModel.uiState.collectAsStateWithLifecycle()

    val messagingViewModel: MessagingViewModel = viewModel(
        key = "patient_messaging_${profile.uid}"
    )
    val messagingState by messagingViewModel.uiState.collectAsStateWithLifecycle()

    val voiceAssistantViewModel: VoiceAssistantViewModel = viewModel(
        key = "patient_voice_${profile.uid}",
        factory = VoiceAssistantViewModel.factory(
            LocalContext.current.applicationContext as Application
        )
    )
    val voiceState by voiceAssistantViewModel.uiState.collectAsStateWithLifecycle()

    val approvedCaregivers = remember(connections, profile.uid) {
        connections.filter {
            it.patientUid == profile.uid &&
                it.parsedStatus == ConnectionStatus.ACCEPTED &&
                it.patientConsent
        }
    }
    val consentedCaregiverUids = remember(approvedCaregivers) {
        approvedCaregivers.map { it.caregiverUid }
    }
    var selectedChatCaregiverUid by rememberSaveable(profile.uid) { mutableStateOf("") }
    val activeChatCaregiver = approvedCaregivers.firstOrNull { it.caregiverUid == selectedChatCaregiverUid }
        ?: approvedCaregivers.firstOrNull()

    LaunchedEffect(profile.uid, profile.fullName, consentedCaregiverUids) {
        medicineViewModel.bindPatientScope(
            patientUid = profile.uid,
            role = UserRole.PATIENT,
            patientName = profile.fullName,
            consentedCaregiverUids = consentedCaregiverUids
        )
        dailyLifeViewModel.bindPatientScope(
            patientUid = profile.uid,
            patientName = profile.fullName,
            isPatientOwner = true
        )
        gamesViewModel.bindPatientScope(
            patientUid = profile.uid,
            patientName = profile.fullName,
            isPatientOwner = true
        )
        safetySosViewModel.bindScope(
            patientUid = profile.uid,
            patientName = profile.fullName,
            isPatientOwner = true
        )
        messagingViewModel.bindUser(profile.uid, UserRole.PATIENT)
        voiceAssistantViewModel.bindPatient(profile.uid)
    }

    LaunchedEffect(activeChatCaregiver?.caregiverUid, activeChatCaregiver?.caregiverName) {
        messagingViewModel.bindActiveThread(
            patientUid = profile.uid,
            caregiverUid = activeChatCaregiver?.caregiverUid.orEmpty(),
            partnerDisplayName = activeChatCaregiver?.caregiverName.orEmpty()
        )
    }

    LaunchedEffect(memoryBookState.statusMessage) {
        val msg = memoryBookState.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        memoryBookViewModel.clearStatusMessage()
    }

    LaunchedEffect(medicineState.snackbarMessage) {
        val msg = medicineState.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        medicineViewModel.clearSnackbar()
    }

    LaunchedEffect(gamesState.statusMessage) {
        val msg = gamesState.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        gamesViewModel.clearBannerMessages()
    }

    LaunchedEffect(safetyState.snackbarMessage) {
        val msg = safetyState.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        safetySosViewModel.clearSnackbar()
    }

    LaunchedEffect(messagingState.snackbarMessage) {
        val msg = messagingState.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        messagingViewModel.clearSnackbar()
    }

    val memoriesList = (memoryBookState.memoriesState as? CollectionLoadState.Success)?.items.orEmpty()
    val peopleList = (memoryBookState.familyMembersState as? CollectionLoadState.Success)?.items.orEmpty()
    val memoryCount = memoriesList.size
    val peopleCount = peopleList.size
    val activeMedicineCount = medicineState.medicines.count { it.isActive }
    val activeRoutineCount = dailyLifeState.routines.count { it.isActive }

    val todayDoses = remember(medicineState.medicines, medicineState.logs) {
        MedicineScheduleCalculator.buildScheduleForDate(
            medicines = medicineState.medicines,
            logs = medicineState.logs,
            dayReferenceMillis = System.currentTimeMillis()
        )
    }
    val todayRoutines = remember(dailyLifeState.routines, dailyLifeState.routineLogs) {
        DailyLifeScheduleCalculator.buildDailyRoutineSchedule(
            routines = dailyLifeState.routines,
            logs = dailyLifeState.routineLogs,
            dayEpochMillis = System.currentTimeMillis()
        )
    }
    val nextUpcomingEvent = remember(dailyLifeState.events) {
        val nowMillis = System.currentTimeMillis()
        dailyLifeState.events
            .filter { (it.eventDate?.toDate()?.time ?: 0L) >= nowMillis - 86_400_000L }
            .minByOrNull { it.eventDate?.toDate()?.time ?: Long.MAX_VALUE }
    }

    val voiceContext = remember(
        profile.fullName,
        profile.preferredName,
        profile.personalNote,
        memoriesList,
        peopleList,
        medicineState.medicines,
        todayDoses,
        todayRoutines,
        dailyLifeState.routines,
        nextUpcomingEvent,
        safetyState.primaryContact,
        safetyState.safePlaces,
        approvedCaregivers
    ) {
        val nextEventLabel = nextUpcomingEvent?.let { ev ->
            val timePart = ev.startTime.takeIf { it.isNotBlank() }?.let { " at $it" }.orEmpty()
            "${ev.title}$timePart"
        }
        val homeSafePlace = safetyState.safePlaces.firstOrNull { it.parsedType == SafePlaceType.HOME }
            ?: safetyState.safePlaces.firstOrNull()
        val homeAddressText = homeSafePlace?.let { place ->
            place.address.trim().ifBlank { place.placeName.trim() }
        }?.takeIf { it.isNotBlank() }

        val nextPendingDose = todayDoses.firstOrNull {
            val status = it.matchingLog?.parsedStatus
            status == null || status == MedicineLogStatus.SNOOZED
        }
        val nextPendingRoutine = todayRoutines.firstOrNull {
            it.matchingLog?.parsedStatus != RoutineLogStatus.COMPLETED
        }
        val nextActivityText = when {
            nextPendingDose != null -> "${nextPendingDose.medicine.medicineName} (${nextPendingDose.medicine.dosage}) at ${nextPendingDose.timeToken}"
            nextPendingRoutine != null -> "${nextPendingRoutine.routine.title} at ${nextPendingRoutine.routine.scheduledTime}"
            else -> nextEventLabel
        }
        val todayDayAndDate = SimpleDateFormat("EEEE, MMMM d, yyyy", Locale.getDefault()).format(Date())

        VoiceContextSnapshot(
            patientName = profile.fullName,
            preferredName = profile.preferredName,
            personalNote = profile.personalNote,
            todayDayAndDate = todayDayAndDate,
            homeAddress = homeAddressText,
            memoryCount = memoryCount,
            recentMemoriesSummary = memoriesList.take(4).map { it.title }.filter { it.isNotBlank() },
            familyCount = peopleCount,
            familyPeopleSummary = peopleList.take(6).map { person ->
                "${person.name} (${person.parsedRelationship.displayLabel})"
            },
            dueMedicinesSummary = medicineState.medicines
                .filter { it.isActive }
                .map { med ->
                    val times = med.reminderTimes.take(3).joinToString(", ")
                    "${med.medicineName} (${med.dosage}${if (times.isNotBlank()) " at $times" else ""})"
                },
            routineSummary = dailyLifeState.routines
                .filter { it.isActive }
                .map { "${it.title} (${it.scheduledTime})" },
            nextActivitySummary = nextActivityText,
            nextEventSummary = nextEventLabel,
            primaryContactName = safetyState.primaryContact?.name,
            primaryContactPhone = safetyState.primaryContact?.phoneNumber,
            consentedCaregiverNames = approvedCaregivers.map { it.caregiverName },
            safePlaceNames = safetyState.safePlaces.map { it.placeName }
        )
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: MemoryBridgeRoutes.PATIENT_HOME

    val navigateToTab: (String) -> Unit = { route ->
        if (SessionRouteGuard.canAccessRoute(UserRole.PATIENT, route)) {
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    val safeSignOut: () -> Unit = {
        medicineViewModel.cancelLocalAlarmsOnSignOut()
        dailyLifeViewModel.cancelAllLocalAlarms()
        onSignOut()
    }

    AdaptiveDashboardScaffold(
        title = stringResource(R.string.app_name),
        subtitle = "Alzheimer's Support Space",
        destinations = PatientDestinations,
        currentRoute = currentRoute,
        quickActionIcon = Icons.Rounded.Mic,
        quickActionDescription = "MemoryBridge Voice Assistant",
        quickActionTestTag = "topbar_voice_assistant_button",
        quickActionIsAlert = false,
        isQuickActionSelected = currentRoute == MemoryBridgeRoutes.PATIENT_ASSISTANT,
        onOpenQuickAction = { navigateToTab(MemoryBridgeRoutes.PATIENT_ASSISTANT) },
        isGamesSelected = currentRoute == MemoryBridgeRoutes.PATIENT_GAMES,
        onOpenGames = { navigateToTab(MemoryBridgeRoutes.PATIENT_GAMES) },
        isAccountSelected = currentRoute == MemoryBridgeRoutes.PATIENT_SUPPORT,
        onOpenAccount = { navigateToTab(MemoryBridgeRoutes.PATIENT_SUPPORT) },
        onSelectDestination = navigateToTab,
        snackbarHostState = snackbarHostState
    ) {
        NavHost(
            navController = navController,
            startDestination = MemoryBridgeRoutes.PATIENT_HOME
        ) {
            composable(MemoryBridgeRoutes.PATIENT_HOME) {
                PatientHomeScreen(
                    profile = profile,
                    careSpace = careSpace,
                    connections = connections,
                    memoryCount = memoryCount,
                    peopleCount = peopleCount,
                    activeMedicineCount = activeMedicineCount,
                    activeRoutineCount = activeRoutineCount,
                    gamesPlayedToday = gamesState.progressSummary.dailySessionsCount,
                    hasActiveSos = safetyState.activeSosEvent != null,
                    isSubmitting = isSubmitting,
                    voiceContext = voiceContext,
                    todayDoses = todayDoses,
                    todayRoutines = todayRoutines,
                    nextEvent = nextUpcomingEvent,
                    use24HourFormat = settingsState.userSettings.use24HourTime,
                    onRecordDoseAction = { dose, status ->
                        medicineViewModel.recordDoseAction(dose, status)
                    },
                    onMarkRoutineCompleted = { item ->
                        dailyLifeViewModel.markRoutineStatus(
                            routine = item.routine,
                            scheduledMillis = item.scheduledMillis,
                            status = RoutineLogStatus.COMPLETED
                        )
                    },
                    onOpenVoiceAssistant = { navigateToTab(MemoryBridgeRoutes.PATIENT_ASSISTANT) },
                    onOpenEmergencySos = { navigateToTab(MemoryBridgeRoutes.PATIENT_SOS) },
                    onOpenCaregiverChat = { navigateToTab(MemoryBridgeRoutes.PATIENT_CHAT) },
                    onOpenDailyLife = { navigateToTab(MemoryBridgeRoutes.PATIENT_DAILY_LIFE) },
                    onOpenGames = { navigateToTab(MemoryBridgeRoutes.PATIENT_GAMES) },
                    onOpenMedicines = { navigateToTab(MemoryBridgeRoutes.PATIENT_MEDICINES) },
                    onOpenMemories = { navigateToTab(MemoryBridgeRoutes.PATIENT_MEMORIES) },
                    onOpenFamilyConnections = { navigateToTab(MemoryBridgeRoutes.PATIENT_FAMILY) },
                    onApproveConnection = onApproveConnection,
                    onRejectConnection = onRejectConnection,
                    onShowMessage = onShowMessage
                )
            }
            composable(MemoryBridgeRoutes.PATIENT_DAILY_LIFE) {
                PatientDailyLifeHubScreen(
                    profile = profile,
                    consentedCaregiverUids = consentedCaregiverUids,
                    uiState = dailyLifeState,
                    dailyLifeViewModel = dailyLifeViewModel,
                    contentPadding = PaddingValues(0.dp)
                )
            }
            composable(MemoryBridgeRoutes.PATIENT_MEDICINES) {
                PatientMedicinesHubScreen(
                    patientProfile = profile,
                    uiState = medicineState,
                    canScheduleExactAlarms = medicineViewModel.canScheduleExactAlarms(),
                    onOpenExactAlarmSettings = {
                        medicineViewModel.exactAlarmSettingsIntent()?.let { intent ->
                            if (!context.launchActivitySafely(intent)) {
                                onShowMessage("Open Android Settings -> Alarms & Reminders to grant Exact Alarms.")
                            }
                        }
                    },
                    onResyncAlarms = medicineViewModel::resyncAlarmsNow,
                    onSaveMedicine = { existing, name, dosage, instr, freq, times, days, start, end, notes, active, uri, remove, onDone ->
                        medicineViewModel.saveMedicineByPatient(
                            patientProfile = profile,
                            existing = existing,
                            medicineName = name,
                            dosage = dosage,
                            instructions = instr,
                            frequency = freq,
                            reminderTimes = times,
                            selectedDays = days,
                            startDateMillis = start,
                            endDateMillis = end,
                            notes = notes,
                            isActive = active,
                            newPhotoUri = uri,
                            removeExistingPhoto = remove,
                            onComplete = onDone
                        )
                    },
                    onDeleteMedicine = medicineViewModel::deleteMedicine,
                    onRecordDoseAction = { dose, status ->
                        medicineViewModel.recordDoseAction(dose, status)
                    },
                    onSaveReminderSettings = medicineViewModel::saveReminderSettings,
                    onShowMessage = onShowMessage
                )
            }
            composable(MemoryBridgeRoutes.PATIENT_MEMORIES) {
                MemoryBookHubScreen(
                    headerTitle = "Life Story & Familiar Faces",
                    headerSubtitle = "Cherished photographs, life milestones, and familiar loved ones with calm spoken introductions.",
                    uiState = memoryBookState,
                    canAddMemories = true,
                    canEditMemories = true,
                    canDeleteMemories = true,
                    canManageImportantPeople = true,
                    onRetry = memoryBookViewModel::retry,
                    onSaveMemory = { existing, title, desc, dateMillis, loc, cat, keptPhotos, newUris, onDone ->
                        memoryBookViewModel.saveMemory(
                            existingMemory = existing,
                            actorUid = profile.uid,
                            actorName = profile.fullName,
                            title = title,
                            description = desc,
                            memoryDateMillis = dateMillis,
                            location = loc,
                            category = cat,
                            keptRemotePhotos = keptPhotos,
                            newLocalPhotoUris = newUris,
                            onSuccess = onDone
                        )
                    },
                    onDeleteMemory = memoryBookViewModel::deleteMemory,
                    onSaveFamilyMember = memoryBookViewModel::saveFamilyMember,
                    onDeleteFamilyMember = memoryBookViewModel::deleteFamilyMember,
                    onShowMessage = onShowMessage
                )
            }
            composable(MemoryBridgeRoutes.PATIENT_FAMILY) {
                PatientFamilyConnectionsScreen(
                    profile = profile,
                    connections = connections,
                    sentInvitations = sentInvitations,
                    isSubmitting = isSubmitting,
                    onSendInvitation = onSendInvitation,
                    onCancelInvitation = onCancelInvitation,
                    onApproveConnection = onApproveConnection,
                    onRejectConnection = onRejectConnection,
                    onToggleEditPermission = onToggleEditPermission,
                    onToggleSchedulePermission = onToggleSchedulePermission,
                    onRevokeConnection = onRevokeConnection,
                    onShowMessage = onShowMessage
                )
            }
            composable(MemoryBridgeRoutes.PATIENT_GAMES) {
                PatientBrainActivitiesScreen(
                    uiState = gamesState,
                    memories = memoriesList,
                    familyMembers = peopleList,
                    onOpenGame = gamesViewModel::openGame,
                    onCloseActiveGame = gamesViewModel::closeActiveGame,
                    onToggleFavourite = gamesViewModel::toggleFavourite,
                    onUpdatePreferredDifficulty = gamesViewModel::updatePreferredDifficulty,
                    onToggleShareWithCaregivers = gamesViewModel::updateShareProgressWithCaregivers,
                    onRecordGameResult = gamesViewModel::recordGameResult,
                    onSyncOfflineSessions = gamesViewModel::syncPendingOfflineSessions
                )
            }
            composable(MemoryBridgeRoutes.PATIENT_ASSISTANT) {
                VoiceAssistantScreen(
                    uiState = voiceState,
                    safetyPreferences = safetyState.safetyPreferences,
                    voiceContext = voiceContext,
                    onSubmitQuery = { query ->
                        voiceAssistantViewModel.submitQuery(
                            rawQuery = query,
                            contextSnapshot = voiceContext,
                            allowAiAssistant = safetyState.safetyPreferences.allowAiAssistant,
                            saveVoiceHistory = safetyState.safetyPreferences.saveVoiceHistory
                        )
                    },
                    onSetReadAloud = voiceAssistantViewModel::setReadResponsesAloud,
                    onUpdateAiConsent = { enabled ->
                        safetySosViewModel.updateSafetyPreferences(
                            allowAiAssistant = enabled,
                            confirmationText = if (enabled) "Optional AI Companion enabled." else "Optional AI Companion turned off."
                        )
                    },
                    onUpdateSaveHistory = { enabled ->
                        safetySosViewModel.updateSafetyPreferences(
                            saveVoiceHistory = enabled,
                            confirmationText = if (enabled) "Voice command history enabled on this device." else "Voice command history turned off."
                        )
                    },
                    onDeleteHistoryEntry = voiceAssistantViewModel::deleteHistoryEntry,
                    onClearHistory = voiceAssistantViewModel::clearAllHistory,
                    onDismissPendingAction = voiceAssistantViewModel::dismissPendingAction,
                    onNavigateRoute = navigateToTab,
                    onConsumePendingNavigation = voiceAssistantViewModel::consumePendingNavigation,
                    onShowMessage = onShowMessage,
                    onBack = { navigateToTab(MemoryBridgeRoutes.PATIENT_HOME) }
                )
            }
            composable(MemoryBridgeRoutes.PATIENT_SOS) {
                PatientEmergencySosHubScreen(
                    uiState = safetyState,
                    approvedCaregivers = approvedCaregivers,
                    onActivateSos = safetySosViewModel::activateEmergencySos,
                    onPatientUpdateSos = safetySosViewModel::cancelOrResolveSosByPatient,
                    onSaveContact = safetySosViewModel::saveEmergencyContact,
                    onSetPrimaryContact = safetySosViewModel::setPrimaryContact,
                    onDeleteContact = safetySosViewModel::deleteEmergencyContact,
                    onUpdateShareLocationOnSos = { enabled ->
                        safetySosViewModel.updateSafetyPreferences(
                            shareLocationOnSos = enabled,
                            confirmationText = if (enabled) "Foreground location sharing enabled for Emergency SOS." else "Location sharing on SOS turned off."
                        )
                    },
                    onUpdateSosCaregiverRecipients = { uids ->
                        safetySosViewModel.updateSafetyPreferences(
                            sosNotifyCaregiverUids = uids,
                            confirmationText = "Updated caregiver SOS recipients."
                        )
                    },
                    onCaptureCurrentLocation = safetySosViewModel::captureCurrentLocationForForm,
                    onSaveSafePlace = safetySosViewModel::saveSafePlace,
                    onDeleteSafePlace = safetySosViewModel::deleteSafePlace,
                    onShowMessage = onShowMessage,
                    onBack = { navigateToTab(MemoryBridgeRoutes.PATIENT_HOME) }
                )
            }
            composable(MemoryBridgeRoutes.PATIENT_CHAT) {
                CaregiverChatScreen(
                    currentUser = profile,
                    approvedConnections = approvedCaregivers,
                    selectedPartnerUid = activeChatCaregiver?.caregiverUid.orEmpty(),
                    messagingState = messagingState,
                    onSelectPartner = { conn ->
                        selectedChatCaregiverUid = conn.caregiverUid
                    },
                    onSendMessage = { conn, text, onSent ->
                        messagingViewModel.sendMessage(
                            patientUid = profile.uid,
                            caregiverUid = conn.caregiverUid,
                            patientName = profile.fullName,
                            caregiverName = conn.caregiverName,
                            senderUid = profile.uid,
                            senderName = profile.fullName,
                            receiverUid = conn.caregiverUid,
                            messageText = text,
                            onSent = onSent
                        )
                    },
                    onMarkMessagesRead = messagingViewModel::markActiveThreadRead,
                    onOpenConnections = { navigateToTab(MemoryBridgeRoutes.PATIENT_FAMILY) },
                    onBack = { navigateToTab(MemoryBridgeRoutes.PATIENT_HOME) }
                )
            }
            composable(MemoryBridgeRoutes.PATIENT_SUPPORT) {
                Stage8ProfileSettingsHub(
                    profile = profile,
                    connections = connections,
                    userEmail = userEmail,
                    isEmailVerified = isEmailVerified,
                    credentialManager = credentialManager,
                    settingsViewModel = settingsViewModel,
                    settingsUiState = settingsState,
                    onCancelAllLocalAlarms = {
                        medicineViewModel.cancelLocalAlarmsOnSignOut()
                        dailyLifeViewModel.cancelAllLocalAlarms()
                    },
                    onSignOut = safeSignOut,
                    onShowMessage = onShowMessage
                )
            }
        }
    }
}

@Composable
private fun CaregiverDashboardShell(
    profile: UserProfile,
    careSpace: CareSpace?,
    connections: List<CaregiverConnection>,
    incomingInvitations: List<CaregiverInvitation>,
    selectedPatientUid: String,
    userEmail: String?,
    isEmailVerified: Boolean,
    isSubmitting: Boolean,
    credentialManager: CredentialManager,
    settingsViewModel: SettingsPrivacyViewModel,
    settingsState: SettingsPrivacyUiState,
    snackbarHostState: SnackbarHostState,
    onSelectPatient: (String) -> Unit,
    onAcceptInvitation: (CaregiverInvitation) -> Unit,
    onDeclineInvitation: (CaregiverInvitation) -> Unit,
    onRequestConnection: (String, String) -> Unit,
    onCancelPendingConnection: (CaregiverConnection) -> Unit,
    onRevokeConnection: (CaregiverConnection) -> Unit,
    onShowMessage: (String) -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val approvedConnections = remember(connections) {
        connections.filter {
            it.caregiverUid == profile.uid &&
                it.parsedStatus == ConnectionStatus.ACCEPTED &&
                it.patientConsent
        }
    }
    val activeConnection = approvedConnections.firstOrNull { it.patientUid == selectedPatientUid }
        ?: approvedConnections.firstOrNull()

    val medicineViewModel: MedicineViewModel = viewModel(
        key = "caregiver_medicines_${profile.uid}",
        factory = MedicineViewModel.factory(context.applicationContext, profile.uid)
    )
    val medicineState by medicineViewModel.uiState.collectAsStateWithLifecycle()

    val dailyLifeViewModel: DailyLifeViewModel = viewModel(
        key = "caregiver_daily_life_${profile.uid}"
    )
    val dailyLifeState by dailyLifeViewModel.uiState.collectAsStateWithLifecycle()

    val gamesViewModel: GamesViewModel = viewModel(
        key = "caregiver_games_${profile.uid}"
    )
    val gamesState by gamesViewModel.uiState.collectAsStateWithLifecycle()

    val safetySosViewModel: SafetySosViewModel = viewModel(
        key = "caregiver_safety_${profile.uid}"
    )
    val safetyState by safetySosViewModel.uiState.collectAsStateWithLifecycle()

    val messagingViewModel: MessagingViewModel = viewModel(
        key = "caregiver_messaging_${profile.uid}"
    )
    val messagingState by messagingViewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(profile.uid, activeConnection?.patientUid, activeConnection?.patientName) {
        medicineViewModel.bindPatientScope(
            patientUid = activeConnection?.patientUid.orEmpty(),
            role = UserRole.CAREGIVER,
            patientName = activeConnection?.patientName.orEmpty(),
            consentedCaregiverUids = emptyList()
        )
        dailyLifeViewModel.bindPatientScope(
            patientUid = activeConnection?.patientUid.orEmpty(),
            patientName = activeConnection?.patientName.orEmpty(),
            isPatientOwner = false
        )
        gamesViewModel.bindPatientScope(
            patientUid = activeConnection?.patientUid.orEmpty(),
            patientName = activeConnection?.patientName.orEmpty(),
            isPatientOwner = false
        )
        safetySosViewModel.bindScope(
            patientUid = activeConnection?.patientUid.orEmpty(),
            patientName = activeConnection?.patientName.orEmpty(),
            isPatientOwner = false
        )
        messagingViewModel.bindUser(profile.uid, UserRole.CAREGIVER)
        messagingViewModel.bindActiveThread(
            patientUid = activeConnection?.patientUid.orEmpty(),
            caregiverUid = profile.uid,
            partnerDisplayName = activeConnection?.patientName.orEmpty()
        )
    }

    LaunchedEffect(medicineState.snackbarMessage) {
        val msg = medicineState.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        medicineViewModel.clearSnackbar()
    }

    LaunchedEffect(safetyState.snackbarMessage) {
        val msg = safetyState.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        safetySosViewModel.clearSnackbar()
    }

    LaunchedEffect(messagingState.snackbarMessage) {
        val msg = messagingState.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        messagingViewModel.clearSnackbar()
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: MemoryBridgeRoutes.CAREGIVER_HOME

    val navigateToTab: (String) -> Unit = { route ->
        if (SessionRouteGuard.canAccessRoute(UserRole.CAREGIVER, route)) {
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    AdaptiveDashboardScaffold(
        title = stringResource(R.string.app_name),
        subtitle = activeConnection?.let { "Supporting ${it.patientName}" } ?: "Family Caregiver Space",
        destinations = CaregiverDestinations,
        currentRoute = currentRoute,
        quickActionIcon = Icons.Rounded.Emergency,
        quickActionDescription = "Emergency SOS Alerts",
        quickActionTestTag = "topbar_caregiver_alerts_button",
        quickActionIsAlert = safetyState.activeUnacknowledgedCount > 0,
        isQuickActionSelected = currentRoute == MemoryBridgeRoutes.CAREGIVER_ALERTS,
        onOpenQuickAction = { navigateToTab(MemoryBridgeRoutes.CAREGIVER_ALERTS) },
        isGamesSelected = currentRoute == MemoryBridgeRoutes.CAREGIVER_GAMES,
        onOpenGames = { navigateToTab(MemoryBridgeRoutes.CAREGIVER_GAMES) },
        isAccountSelected = currentRoute == MemoryBridgeRoutes.CAREGIVER_ACCOUNT,
        onOpenAccount = { navigateToTab(MemoryBridgeRoutes.CAREGIVER_ACCOUNT) },
        onSelectDestination = navigateToTab,
        snackbarHostState = snackbarHostState
    ) {
        NavHost(
            navController = navController,
            startDestination = MemoryBridgeRoutes.CAREGIVER_HOME
        ) {
            composable(MemoryBridgeRoutes.CAREGIVER_HOME) {
                val cgDailySummary = remember(
                    medicineState.medicines,
                    medicineState.logs,
                    dailyLifeState.routines,
                    dailyLifeState.routineLogs,
                    dailyLifeState.events,
                    dailyLifeState.moodRecords,
                    gamesState.progressSummary
                ) {
                    val nowMillis = System.currentTimeMillis()
                    val dosesToday = MedicineScheduleCalculator.buildScheduleForDate(
                        medicines = medicineState.medicines,
                        logs = medicineState.logs,
                        dayReferenceMillis = nowMillis
                    )
                    val routinesToday = DailyLifeScheduleCalculator.buildDailyRoutineSchedule(
                        routines = dailyLifeState.routines,
                        logs = dailyLifeState.routineLogs,
                        dayEpochMillis = nowMillis
                    )
                    val upcomingEvents = dailyLifeState.events
                        .filter { (it.eventDate?.toDate()?.time ?: 0L) >= nowMillis - 86_400_000L }
                        .sortedBy { it.eventDate?.toDate()?.time ?: Long.MAX_VALUE }
                    val latestMood = dailyLifeState.moodRecords.firstOrNull()?.parsedMood?.displayLabel
                    CaregiverDailySupportSummary(
                        dosesTakenToday = dosesToday.count { it.matchingLog?.parsedStatus == MedicineLogStatus.TAKEN },
                        totalDosesToday = dosesToday.size,
                        routinesCompletedToday = routinesToday.count { it.matchingLog?.parsedStatus == RoutineLogStatus.COMPLETED },
                        totalRoutinesToday = routinesToday.size,
                        upcomingEventsCount = upcomingEvents.size,
                        nextEventLabel = upcomingEvents.firstOrNull()?.title,
                        latestSharedMoodLabel = latestMood,
                        gamesPlayedToday = gamesState.progressSummary.dailySessionsCount,
                        gamesPlayedThisWeek = gamesState.progressSummary.weeklySessionsCount
                    )
                }
                CaregiverHomeScreen(
                    profile = profile,
                    careSpace = careSpace,
                    connections = connections,
                    incomingInvitations = incomingInvitations,
                    selectedPatientUid = activeConnection?.patientUid.orEmpty(),
                    unreadMedicineAlertsCount = medicineState.unreadNotificationCount,
                    activeSosAlertsCount = safetyState.activeUnacknowledgedCount,
                    isSubmitting = isSubmitting,
                    dailySummary = cgDailySummary,
                    onSelectPatient = onSelectPatient,
                    onOpenConnections = { navigateToTab(MemoryBridgeRoutes.CAREGIVER_CONNECTIONS) },
                    onOpenAccount = { navigateToTab(MemoryBridgeRoutes.CAREGIVER_ACCOUNT) },
                    onOpenEmergencyAlerts = { navigateToTab(MemoryBridgeRoutes.CAREGIVER_ALERTS) },
                    onOpenPatientChat = { navigateToTab(MemoryBridgeRoutes.CAREGIVER_CHAT) },
                    onOpenDailyLife = { navigateToTab(MemoryBridgeRoutes.CAREGIVER_DAILY_LIFE) },
                    onOpenGames = { navigateToTab(MemoryBridgeRoutes.CAREGIVER_GAMES) },
                    onOpenMedicines = { navigateToTab(MemoryBridgeRoutes.CAREGIVER_MEDICINES) },
                    onOpenMemories = { navigateToTab(MemoryBridgeRoutes.CAREGIVER_MEMORIES) },
                    onAcceptInvitation = onAcceptInvitation,
                    onDeclineInvitation = onDeclineInvitation,
                    onRequestConnection = onRequestConnection,
                    onShowMessage = onShowMessage
                )
            }
            composable(MemoryBridgeRoutes.CAREGIVER_DAILY_LIFE) {
                CaregiverDailyLifeHubScreen(
                    caregiverProfile = profile,
                    activeConnection = activeConnection,
                    uiState = dailyLifeState,
                    dailyLifeViewModel = dailyLifeViewModel,
                    contentPadding = PaddingValues(0.dp)
                )
            }
            composable(MemoryBridgeRoutes.CAREGIVER_MEDICINES) {
                CaregiverMedicinesHubScreen(
                    caregiverProfile = profile,
                    activeConnection = activeConnection,
                    uiState = medicineState,
                    onOpenConnections = { navigateToTab(MemoryBridgeRoutes.CAREGIVER_CONNECTIONS) },
                    onUpdateScheduleByCaregiver = { med, freq, times, days, endMillis, notes, active, onDone ->
                        medicineViewModel.updateMedicineScheduleByCaregiver(
                            caregiverProfile = profile,
                            medicine = med,
                            frequency = freq,
                            reminderTimes = times,
                            selectedDays = days,
                            endDateMillis = endMillis,
                            notes = notes,
                            isActive = active,
                            onComplete = onDone
                        )
                    },
                    onMarkNotificationRead = medicineViewModel::markNotificationRead,
                    onMarkAllRead = medicineViewModel::markAllNotificationsRead
                )
            }
            composable(MemoryBridgeRoutes.CAREGIVER_MEMORIES) {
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
                                title = "Patient Consent Required",
                                message = "You can view a patient's Memory Book and Important People only after they invite you or approve your Care Code connection request."
                            )
                            PrimaryActionButton(
                                text = "Open Family Connections",
                                leadingIcon = Icons.Rounded.Groups,
                                onClick = { navigateToTab(MemoryBridgeRoutes.CAREGIVER_CONNECTIONS) },
                                modifier = Modifier.testTag("caregiver_goto_connections_button")
                            )
                        }
                    }
                } else {
                    val context = LocalContext.current
                    key(activeConnection.patientUid) {
                        val memoryBookViewModel: MemoryBookViewModel = viewModel(
                            key = "caregiver_memories_${profile.uid}_${activeConnection.patientUid}",
                            factory = MemoryBookViewModel.factory(
                                context = context.applicationContext,
                                patientUid = activeConnection.patientUid
                            )
                        )
                        val memoryBookState by memoryBookViewModel.uiState.collectAsStateWithLifecycle()

                        LaunchedEffect(memoryBookState.statusMessage) {
                            val msg = memoryBookState.statusMessage ?: return@LaunchedEffect
                            snackbarHostState.showSnackbar(msg)
                            memoryBookViewModel.clearStatusMessage()
                        }

                        MemoryBookHubScreen(
                            headerTitle = "${activeConnection.patientName}'s Life Story",
                            headerSubtitle = if (activeConnection.canEditMemories) {
                                "Real-time shared Life Story & Familiar Faces. You have permission to view, add, and edit memories."
                            } else {
                                "Real-time shared Life Story & Familiar Faces. You can view memories, add new memories, and view Familiar Faces."
                            },
                            uiState = memoryBookState,
                            canAddMemories = true,
                            canEditMemories = activeConnection.canEditMemories,
                            canDeleteMemories = false,
                            canManageImportantPeople = false,
                            onRetry = memoryBookViewModel::retry,
                            onSaveMemory = { existing, title, desc, dateMillis, loc, cat, keptPhotos, newUris, onDone ->
                                memoryBookViewModel.saveMemory(
                                    existingMemory = existing,
                                    actorUid = profile.uid,
                                    actorName = profile.fullName,
                                    title = title,
                                    description = desc,
                                    memoryDateMillis = dateMillis,
                                    location = loc,
                                    category = cat,
                                    keptRemotePhotos = keptPhotos,
                                    newLocalPhotoUris = newUris,
                                    onSuccess = onDone
                                )
                            },
                            onDeleteMemory = { _, _ ->
                                onShowMessage("Only the patient can permanently delete memories.")
                            },
                            onSaveFamilyMember = { _, _, _, _, _, _, _, _, _ ->
                                onShowMessage("Important People profiles are managed by the patient.")
                            },
                            onDeleteFamilyMember = { _, _ ->
                                onShowMessage("Important People profiles are managed by the patient.")
                            },
                            onShowMessage = onShowMessage
                        )
                    }
                }
            }
            composable(MemoryBridgeRoutes.CAREGIVER_CONNECTIONS) {
                CaregiverConnectionsScreen(
                    profile = profile,
                    connections = connections,
                    incomingInvitations = incomingInvitations,
                    selectedPatientUid = activeConnection?.patientUid.orEmpty(),
                    isSubmitting = isSubmitting,
                    onSelectPatient = onSelectPatient,
                    onAcceptInvitation = onAcceptInvitation,
                    onDeclineInvitation = onDeclineInvitation,
                    onRequestConnection = onRequestConnection,
                    onCancelPendingConnection = onCancelPendingConnection,
                    onRevokeConnection = onRevokeConnection
                )
            }
            composable(MemoryBridgeRoutes.CAREGIVER_GAMES) {
                CaregiverGamesProgressScreen(
                    activeConnection = activeConnection,
                    uiState = gamesState,
                    onOpenConnections = { navigateToTab(MemoryBridgeRoutes.CAREGIVER_CONNECTIONS) }
                )
            }
            composable(MemoryBridgeRoutes.CAREGIVER_ALERTS) {
                CaregiverEmergencyAlertsScreen(
                    caregiverProfile = profile,
                    activeConnection = activeConnection,
                    safetyState = safetyState,
                    onAcknowledgeSos = { ev ->
                        safetySosViewModel.acknowledgeSosByCaregiver(
                            event = ev,
                            caregiverUid = profile.uid,
                            caregiverName = profile.fullName
                        )
                    },
                    onResolveSos = { ev ->
                        safetySosViewModel.resolveSosByCaregiver(
                            event = ev,
                            caregiverUid = profile.uid,
                            caregiverName = profile.fullName
                        )
                    },
                    onOpenChat = { navigateToTab(MemoryBridgeRoutes.CAREGIVER_CHAT) },
                    onOpenConnections = { navigateToTab(MemoryBridgeRoutes.CAREGIVER_CONNECTIONS) },
                    onShowMessage = onShowMessage,
                    onBack = { navigateToTab(MemoryBridgeRoutes.CAREGIVER_HOME) }
                )
            }
            composable(MemoryBridgeRoutes.CAREGIVER_CHAT) {
                CaregiverChatScreen(
                    currentUser = profile,
                    approvedConnections = approvedConnections,
                    selectedPartnerUid = activeConnection?.patientUid.orEmpty(),
                    messagingState = messagingState,
                    onSelectPartner = { conn -> onSelectPatient(conn.patientUid) },
                    onSendMessage = { conn, text, onSent ->
                        messagingViewModel.sendMessage(
                            patientUid = conn.patientUid,
                            caregiverUid = profile.uid,
                            patientName = conn.patientName,
                            caregiverName = profile.fullName,
                            senderUid = profile.uid,
                            senderName = profile.fullName,
                            receiverUid = conn.patientUid,
                            messageText = text,
                            onSent = onSent
                        )
                    },
                    onMarkMessagesRead = messagingViewModel::markActiveThreadRead,
                    onOpenConnections = { navigateToTab(MemoryBridgeRoutes.CAREGIVER_CONNECTIONS) },
                    onBack = { navigateToTab(MemoryBridgeRoutes.CAREGIVER_HOME) }
                )
            }
            composable(MemoryBridgeRoutes.CAREGIVER_ACCOUNT) {
                Stage8ProfileSettingsHub(
                    profile = profile,
                    connections = connections,
                    userEmail = userEmail,
                    isEmailVerified = isEmailVerified,
                    credentialManager = credentialManager,
                    settingsViewModel = settingsViewModel,
                    settingsUiState = settingsState,
                    onCancelAllLocalAlarms = {},
                    onSignOut = onSignOut,
                    onShowMessage = onShowMessage
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AdaptiveDashboardScaffold(
    title: String,
    subtitle: String,
    destinations: List<DashboardDestination>,
    currentRoute: String,
    quickActionIcon: ImageVector? = null,
    quickActionDescription: String = "",
    quickActionTestTag: String = "",
    quickActionIsAlert: Boolean = false,
    isQuickActionSelected: Boolean = false,
    onOpenQuickAction: () -> Unit = {},
    isGamesSelected: Boolean,
    onOpenGames: () -> Unit,
    isAccountSelected: Boolean,
    onOpenAccount: () -> Unit,
    onSelectDestination: (String) -> Unit,
    snackbarHostState: SnackbarHostState,
    content: @Composable () -> Unit
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            MemoryBridgeLogo(size = 38.dp)
                            Column {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    },
                    actions = {
                        if (quickActionIcon != null) {
                            IconButton(
                                onClick = onOpenQuickAction,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag(quickActionTestTag)
                            ) {
                                Icon(
                                    imageVector = quickActionIcon,
                                    contentDescription = quickActionDescription,
                                    tint = when {
                                        quickActionIsAlert -> MaterialTheme.colorScheme.error
                                        isQuickActionSelected -> MaterialTheme.colorScheme.primary
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = onOpenGames,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("topbar_games_button")
                        ) {
                            Icon(
                                imageVector = if (isGamesSelected) Icons.Rounded.Extension else Icons.Outlined.Extension,
                                contentDescription = "Brain Activities",
                                tint = if (isGamesSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        IconButton(
                            onClick = onOpenAccount,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("topbar_account_button")
                        ) {
                            Icon(
                                imageVector = if (isAccountSelected) Icons.Rounded.AccountCircle else Icons.Outlined.AccountCircle,
                                contentDescription = "Account and Support",
                                tint = if (isAccountSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                )
            },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        tonalElevation = 0.dp
                    ) {
                        destinations.forEach { destination ->
                            val selected = currentRoute == destination.route
                            val labelText = stringResource(destination.labelRes)
                            NavigationBarItem(
                                selected = selected,
                                onClick = { onSelectDestination(destination.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) destination.selectedIcon else destination.unselectedIcon,
                                        contentDescription = labelText
                                    )
                                },
                                label = {
                                    Text(
                                        text = labelText,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                modifier = Modifier.testTag(destination.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            if (useNavigationRail) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(modifier = Modifier.height(12.dp))
                        destinations.forEach { destination ->
                            val selected = currentRoute == destination.route
                            val labelText = stringResource(destination.labelRes)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { onSelectDestination(destination.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) destination.selectedIcon else destination.unselectedIcon,
                                        contentDescription = labelText
                                    )
                                },
                                label = {
                                    Text(
                                        text = labelText,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                modifier = Modifier.testTag(destination.testTag)
                            )
                        }
                    }
                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        content()
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    content()
                }
            }
        }
    }
}

@Composable
private fun SessionLoadingScreen() {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                MemoryBridgeLogo(size = 76.dp)
                CircularProgressIndicator(
                    modifier = Modifier.size(36.dp),
                    strokeWidth = 3.dp,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Loading your Care Space...",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SessionErrorScreen(
    message: String,
    onRetry: () -> Unit,
    onSignOut: () -> Unit
) {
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
                modifier = Modifier.widthIn(max = 480.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = "Session error",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(48.dp)
                )
                Text(
                    text = "Unable to Open Your Care Space",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )
                HealthcareCard(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.35f)
                ) {
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
                PrimaryActionButton(
                    text = "Retry Connection",
                    leadingIcon = Icons.Rounded.Refresh,
                    onClick = onRetry,
                    modifier = Modifier.testTag("session_retry_button")
                )
                SecondaryOutlinedButton(
                    text = stringResource(R.string.action_sign_out),
                    leadingIcon = Icons.AutoMirrored.Rounded.Logout,
                    onClick = onSignOut,
                    modifier = Modifier.testTag("session_error_sign_out_button")
                )
            }
        }
    }
}
