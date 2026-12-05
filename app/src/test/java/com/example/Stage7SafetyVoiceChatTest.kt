package com.example

import android.app.Application
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.SafetyValidation
import com.example.data.model.SosEvent
import com.example.data.model.SosStatus
import com.example.data.model.UserRole
import com.example.data.model.VoiceHistoryEntry
import com.example.navigation.MemoryBridgeRoutes
import com.example.navigation.SessionRouteGuard
import com.example.viewmodel.VoiceAssistantViewModel
import com.example.voice.ConversationalAiProvider
import com.example.voice.PendingVoiceAction
import com.example.voice.VoiceCommandOutcome
import com.example.voice.VoiceCommandRouter
import com.example.voice.VoiceContextSnapshot
import com.example.voice.VoiceHistoryStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Stage7SafetyVoiceChatTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var app: Application

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        app = ApplicationProvider.getApplicationContext()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun sampleContext() = VoiceContextSnapshot(
        patientName = "Arthur",
        memoryCount = 4,
        familyCount = 3,
        dueMedicinesSummary = listOf("Donepezil (5mg at 08:00)"),
        routineSummary = listOf("Morning walk (09:00)"),
        nextEventSummary = "Cardiology Checkup at 14:30",
        primaryContactName = "Maya Patel",
        primaryContactPhone = "+1 555-0199",
        consentedCaregiverNames = listOf("Maya Patel"),
        safePlaceNames = listOf("Home", "City General Hospital")
    )

    @Test
    fun voiceRouter_handlesAllEightRequiredCommands_andConfirmationGates() {
        val ctx = sampleContext()

        val memories = VoiceCommandRouter.parseAndResolve("Show my memories.", ctx)
        assertTrue(memories is VoiceCommandOutcome.Handled)
        assertEquals(MemoryBridgeRoutes.PATIENT_MEMORIES, (memories as VoiceCommandOutcome.Handled).navigateToRoute)

        val meds = VoiceCommandRouter.parseAndResolve("What medicines do I need to take?", ctx)
        assertTrue(meds is VoiceCommandOutcome.Handled)
        assertEquals(MemoryBridgeRoutes.PATIENT_MEDICINES, (meds as VoiceCommandOutcome.Handled).navigateToRoute)
        assertTrue(meds.spokenResponse.contains("Donepezil"))

        val routine = VoiceCommandRouter.parseAndResolve("Show my daily routine.", ctx)
        assertTrue(routine is VoiceCommandOutcome.Handled)
        assertEquals(MemoryBridgeRoutes.PATIENT_DAILY_LIFE, (routine as VoiceCommandOutcome.Handled).navigateToRoute)

        val nextEvent = VoiceCommandRouter.parseAndResolve("What is my next event?", ctx)
        assertTrue(nextEvent is VoiceCommandOutcome.Handled)
        assertEquals(MemoryBridgeRoutes.PATIENT_DAILY_LIFE, (nextEvent as VoiceCommandOutcome.Handled).navigateToRoute)
        assertTrue(nextEvent.spokenResponse.contains("Cardiology Checkup"))

        val diary = VoiceCommandRouter.parseAndResolve("Open my diary.", ctx)
        assertTrue(diary is VoiceCommandOutcome.Handled)
        assertEquals(MemoryBridgeRoutes.PATIENT_DAILY_LIFE, (diary as VoiceCommandOutcome.Handled).navigateToRoute)

        val game = VoiceCommandRouter.parseAndResolve("Start a memory game.", ctx)
        assertTrue(game is VoiceCommandOutcome.Handled)
        assertEquals(MemoryBridgeRoutes.PATIENT_GAMES, (game as VoiceCommandOutcome.Handled).navigateToRoute)

        val family = VoiceCommandRouter.parseAndResolve("Show my family members.", ctx)
        assertTrue(family is VoiceCommandOutcome.Handled)
        assertEquals(MemoryBridgeRoutes.PATIENT_FAMILY, (family as VoiceCommandOutcome.Handled).navigateToRoute)

        // Calling caregiver requires explicit confirmation and does not auto-dial
        val call = VoiceCommandRouter.parseAndResolve("Call my caregiver.", ctx)
        assertTrue(call is VoiceCommandOutcome.Handled)
        val callAction = (call as VoiceCommandOutcome.Handled).pendingAction
        assertTrue(callAction is PendingVoiceAction.CallEmergencyContact)
        assertEquals("+1 555-0199", (callAction as PendingVoiceAction.CallEmergencyContact).phoneNumber)

        // SOS requires explicit confirmation
        val sos = VoiceCommandRouter.parseAndResolve("Emergency SOS I need help", ctx)
        assertTrue(sos is VoiceCommandOutcome.Handled)
        assertEquals(PendingVoiceAction.OpenEmergencySos, (sos as VoiceCommandOutcome.Handled).pendingAction)
    }

    @Test
    fun voiceRouter_handlesUnsupportedCommandPolitely() {
        val outcome = VoiceCommandRouter.parseAndResolve("Tell me the weather on Mars", sampleContext())
        assertTrue(outcome is VoiceCommandOutcome.Unmatched)
        assertTrue((outcome as VoiceCommandOutcome.Unmatched).politeFallbackResponse.contains("Show my memories"))
    }

    @Test
    fun voiceAssistantViewModel_handlesGeminiFailureGracefullyWithoutBreakingAppCommands() = runTest {
        val failingProvider = object : ConversationalAiProvider {
            override suspend fun askStream(
                userPrompt: String,
                onPartialText: (String) -> Unit
            ): Result<String> = Result.failure(IllegalStateException("Network unavailable"))
        }

        val vm = VoiceAssistantViewModel(app, aiProvider = failingProvider)
        vm.bindPatient("patient_test_1")

        // 1. With AI consent OFF, unmatched query stays local & never throws error
        vm.submitQuery(
            rawQuery = "Tell me a calming story about trees",
            contextSnapshot = sampleContext(),
            allowAiAssistant = false,
            saveVoiceHistory = false
        )
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.conversation.size)
        assertFalse(vm.uiState.value.conversation.last().isError)
        assertFalse(vm.uiState.value.conversation.last().isAiGenerated)

        // 2. With AI consent ON and provider failing, real error is surfaced (never mocked!)
        vm.submitQuery(
            rawQuery = "Tell me a calming story about trees",
            contextSnapshot = sampleContext(),
            allowAiAssistant = true,
            saveVoiceHistory = true
        )
        advanceUntilIdle()
        val errorTurn = vm.uiState.value.conversation.last()
        assertTrue(errorTurn.isError)
        assertTrue(errorTurn.assistantText.contains("Network unavailable"))

        // 3. Local voice command still works seamlessly right after Gemini failure
        vm.submitQuery(
            rawQuery = "Show my memories",
            contextSnapshot = sampleContext(),
            allowAiAssistant = true,
            saveVoiceHistory = true
        )
        advanceUntilIdle()
        assertEquals(MemoryBridgeRoutes.PATIENT_MEMORIES, vm.uiState.value.pendingNavigationRoute)
        assertEquals(1, vm.uiState.value.history.size)
    }

    @Test
    fun voiceHistoryStore_isolatesPerPatient_andSupportsDeleteAndClear() {
        val store = VoiceHistoryStore(app)
        store.clearHistory("p1")
        store.clearHistory("p2")

        val e1 = VoiceHistoryEntry(id = "h1", spokenQuery = "Show my memories", assistantResponse = "Opening", wasAiGenerated = false)
        val e2 = VoiceHistoryEntry(id = "h2", spokenQuery = "Open my diary", assistantResponse = "Opening", wasAiGenerated = false)
        store.appendEntry("p1", e1)
        store.appendEntry("p1", e2)

        assertEquals(2, store.loadHistory("p1").size)
        assertEquals(0, store.loadHistory("p2").size)

        store.deleteEntry("p1", "h1")
        assertEquals(1, store.loadHistory("p1").size)
        assertEquals("h2", store.loadHistory("p1").first().id)

        store.clearHistory("p1")
        assertTrue(store.loadHistory("p1").isEmpty())
    }

    @Test
    fun sosDuplicateGuard_blocksConcurrentActiveSos_andAllowsAfterResolution() {
        val now = 1_700_000_000_000L
        assertTrue(SafetyValidation.canActivateNewSos(emptyList(), now))

        val activeEvent = SosEvent(
            sosId = "sos_1",
            patientUid = "p1",
            status = SosStatus.ACTIVE.name,
            activatedAt = now - 5_000L
        )
        assertFalse(SafetyValidation.canActivateNewSos(listOf(activeEvent), now))

        val recentAck = activeEvent.copy(status = SosStatus.ACKNOWLEDGED.name, activatedAt = now - 10_000L)
        assertFalse(SafetyValidation.canActivateNewSos(listOf(recentAck), now))

        val resolvedEvent = activeEvent.copy(status = SosStatus.RESOLVED.name, activatedAt = now - 10_000L)
        assertTrue(SafetyValidation.canActivateNewSos(listOf(resolvedEvent), now))
    }

    @Test
    fun emergencyContactValidation_andActionDialIntent() {
        assertNotNull(SafetyValidation.validateEmergencyContact("", "Daughter", "555-1234", ""))
        assertNotNull(SafetyValidation.validateEmergencyContact("Maya", "Daughter", "12", ""))
        assertNotNull(SafetyValidation.validateEmergencyContact("Maya", "Daughter", "555-1234", "invalid-email"))
        assertNull(SafetyValidation.validateEmergencyContact("Maya Patel", "Daughter", "+1 (555) 234-5678", "maya@example.com"))

        val dialIntent = SafetyValidation.buildDialIntent("+1 (555) 234-5678")
        assertNotNull(dialIntent)
        assertEquals(Intent.ACTION_DIAL, dialIntent?.action)
        assertEquals("tel:+15552345678", dialIntent?.data?.toString())
        assertNull(SafetyValidation.buildDialIntent("12"))
    }

    @Test
    fun safePlaceValidation_acceptsManualAddressWithoutGps_andRejectsInvalidCoords() {
        assertNull(SafetyValidation.validateSafePlace("My Home", "42 Maple St", null, null))
        assertNull(SafetyValidation.validateSafePlace("City Hospital", "100 Health Way", 37.7749, -122.4194))
        assertNotNull(SafetyValidation.validateSafePlace("", "42 Maple St", null, null))
        assertNotNull(SafetyValidation.validateSafePlace("Home", "42 Maple St", 37.77, null))
        assertNotNull(SafetyValidation.validateSafePlace("Home", "42 Maple St", 120.0, -122.0))
    }

    @Test
    fun conversationId_andStage7RouteGuard_enforceRoleIsolation() {
        assertEquals("patientA_caregiverB", SafetyValidation.conversationIdFor("patientA", "caregiverB"))

        assertTrue(SessionRouteGuard.canAccessRoute(UserRole.PATIENT, MemoryBridgeRoutes.PATIENT_ASSISTANT))
        assertTrue(SessionRouteGuard.canAccessRoute(UserRole.PATIENT, MemoryBridgeRoutes.PATIENT_SOS))
        assertTrue(SessionRouteGuard.canAccessRoute(UserRole.PATIENT, MemoryBridgeRoutes.PATIENT_CHAT))
        assertFalse(SessionRouteGuard.canAccessRoute(UserRole.PATIENT, MemoryBridgeRoutes.CAREGIVER_ALERTS))
        assertFalse(SessionRouteGuard.canAccessRoute(UserRole.PATIENT, MemoryBridgeRoutes.CAREGIVER_CHAT))

        assertTrue(SessionRouteGuard.canAccessRoute(UserRole.CAREGIVER, MemoryBridgeRoutes.CAREGIVER_ALERTS))
        assertTrue(SessionRouteGuard.canAccessRoute(UserRole.CAREGIVER, MemoryBridgeRoutes.CAREGIVER_CHAT))
        assertFalse(SessionRouteGuard.canAccessRoute(UserRole.CAREGIVER, MemoryBridgeRoutes.PATIENT_ASSISTANT))
        assertFalse(SessionRouteGuard.canAccessRoute(UserRole.CAREGIVER, MemoryBridgeRoutes.PATIENT_SOS))
        assertFalse(SessionRouteGuard.canAccessRoute(UserRole.CAREGIVER, MemoryBridgeRoutes.PATIENT_CHAT))
        assertFalse(SessionRouteGuard.canAccessRoute(null, MemoryBridgeRoutes.PATIENT_SOS))
    }
}
