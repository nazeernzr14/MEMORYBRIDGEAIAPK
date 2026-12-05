package com.example

import com.example.data.model.FamilyMember
import com.example.data.model.MemoryCategory
import com.example.data.model.RelationshipCategory
import com.example.navigation.MemoryBridgeRoutes
import com.example.ui.screens.WelcomeScreenCopy
import com.example.ui.screens.buildFamiliarFaceHeadline
import com.example.ui.screens.buildFamiliarFaceSpokenIntro
import com.example.voice.VoiceCommandOutcome
import com.example.voice.VoiceCommandRouter
import com.example.voice.VoiceContextSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AlzheimersCoreExperienceTest {

    private fun richContext() = VoiceContextSnapshot(
        patientName = "Arthur Patel",
        preferredName = "Artie",
        personalNote = "Retired music teacher who loves gardening.",
        todayDayAndDate = "Monday, June 8, 2026",
        homeAddress = "42 Maple Lane, Springfield",
        memoryCount = 3,
        recentMemoriesSummary = listOf("Wedding Day in Mysuru", "First Piano Recital"),
        familyCount = 2,
        familyPeopleSummary = listOf("Aisha Patel (Daughter)", "Meera Patel (Spouse)"),
        dueMedicinesSummary = listOf("Donepezil (5mg at 08:00)"),
        routineSummary = listOf("Breakfast (08:30)", "Evening walk (17:30)"),
        nextActivitySummary = "Breakfast at 08:30",
        nextEventSummary = "Dr. Lin Checkup at 14:00",
        primaryContactName = "Aisha Patel",
        primaryContactPhone = "+1 555-0142",
        consentedCaregiverNames = listOf("Aisha Patel"),
        safePlaceNames = listOf("Home", "Springfield Clinic")
    )

    @Test
    fun welcomeScreen_usesExactAlzheimersSpecificCopy() {
        assertEquals(
            "A caring bridge between memories and everyday life",
            WelcomeScreenCopy.HEADLINE
        )
        assertEquals(
            "MemoryBridge AI is specially designed for people living with Alzheimer's disease and their caregivers, helping preserve personal memories, support daily routines, and keep loved ones connected.",
            WelcomeScreenCopy.DESCRIPTION
        )
        assertEquals(
            "Designed specifically for Alzheimer's support.",
            WelcomeScreenCopy.HIGHLIGHT_ALZHEIMERS
        )
        assertEquals(
            "Built around dignity, reassurance, and family connection.",
            WelcomeScreenCopy.HIGHLIGHT_DIGNITY
        )
        val combined = listOf(
            WelcomeScreenCopy.HEADLINE,
            WelcomeScreenCopy.DESCRIPTION,
            WelcomeScreenCopy.HIGHLIGHT_ALZHEIMERS,
            WelcomeScreenCopy.HIGHLIGHT_DIGNITY
        ).joinToString(" ").lowercase()
        assertFalse(combined.contains("older adult"))
        assertFalse(combined.contains("elderly"))
        assertFalse(combined.contains("senior"))
    }

    @Test
    fun personalMemoryAssistant_answersWhoAmI_strictlyFromSavedProfile() {
        val outcome = VoiceCommandRouter.parseAndResolve("Who am I?", richContext())
        assertTrue(outcome is VoiceCommandOutcome.Handled)
        val handled = outcome as VoiceCommandOutcome.Handled
        assertNull(handled.navigateToRoute)
        assertTrue(handled.spokenResponse.contains("Arthur Patel"))
        assertTrue(handled.spokenResponse.contains("Artie"))
        assertTrue(handled.spokenResponse.contains("Retired music teacher"))
        assertTrue(handled.spokenResponse.contains("42 Maple Lane, Springfield"))
    }

    @Test
    fun personalMemoryAssistant_answersWhereDoILive_withoutFabricatingAddress() {
        val withHome = VoiceCommandRouter.parseAndResolve("Where do I live?", richContext())
        assertTrue(withHome is VoiceCommandOutcome.Handled)
        assertTrue((withHome as VoiceCommandOutcome.Handled).spokenResponse.contains("42 Maple Lane, Springfield"))

        val withoutHome = VoiceCommandRouter.parseAndResolve(
            "Where do I live?",
            VoiceContextSnapshot(patientName = "Arthur Patel")
        )
        assertTrue(withoutHome is VoiceCommandOutcome.Handled)
        val missingHandled = withoutHome as VoiceCommandOutcome.Handled
        assertTrue(missingHandled.spokenResponse.contains("has not been saved yet"))
        assertEquals(MemoryBridgeRoutes.PATIENT_SOS, missingHandled.navigateToRoute)
    }

    @Test
    fun personalMemoryAssistant_answersNextStepAndTodayScheduleCalmly() {
        val nextStep = VoiceCommandRouter.parseAndResolve("What should I do next?", richContext())
        assertTrue(nextStep is VoiceCommandOutcome.Handled)
        val reply = (nextStep as VoiceCommandOutcome.Handled).spokenResponse
        assertTrue(reply.contains("Monday, June 8, 2026"))
        assertTrue(reply.contains("Breakfast at 08:30"))
        assertTrue(reply.contains("Dr. Lin Checkup at 14:00"))
    }

    @Test
    fun personalMemoryAssistant_readsSavedFamilyAndMemories() {
        val faces = VoiceCommandRouter.parseAndResolve("Who is this? Show familiar faces", richContext())
        assertTrue(faces is VoiceCommandOutcome.Handled)
        val facesHandled = faces as VoiceCommandOutcome.Handled
        assertEquals(MemoryBridgeRoutes.PATIENT_MEMORIES, facesHandled.navigateToRoute)
        assertTrue(facesHandled.spokenResponse.contains("Aisha Patel (Daughter)"))

        val memories = VoiceCommandRouter.parseAndResolve("Read my memories", richContext())
        assertTrue(memories is VoiceCommandOutcome.Handled)
        val memHandled = memories as VoiceCommandOutcome.Handled
        assertEquals(MemoryBridgeRoutes.PATIENT_MEMORIES, memHandled.navigateToRoute)
        assertTrue(memHandled.spokenResponse.contains("Wedding Day in Mysuru"))
    }

    @Test
    fun familiarFaceIntroduction_formatsRelationshipAndNotesWarmly() {
        val daughter = FamilyMember(
            personId = "p1",
            name = "Aisha",
            relationship = RelationshipCategory.DAUGHTER.value,
            description = "Lives ten minutes away",
            notes = "Visits every Sunday afternoon"
        )
        assertEquals("This is your daughter, Aisha.", buildFamiliarFaceHeadline(daughter))
        val intro = buildFamiliarFaceSpokenIntro(daughter)
        assertTrue(intro.startsWith("This is your daughter, Aisha."))
        assertTrue(intro.contains("Lives ten minutes away."))
        assertTrue(intro.contains("Visits every Sunday afternoon."))

        val other = FamilyMember(
            personId = "p2",
            name = "Dr. Sharma",
            relationship = RelationshipCategory.OTHER.value
        )
        assertEquals("This is Dr. Sharma, someone important to you.", buildFamiliarFaceHeadline(other))
        assertFalse(buildFamiliarFaceHeadline(other).contains("other"))
    }

    @Test
    fun lifeStory_supportsMarriageCategory() {
        assertEquals(MemoryCategory.MARRIAGE, MemoryCategory.fromValue("MARRIAGE"))
        assertEquals("Marriage", MemoryCategory.MARRIAGE.displayLabel)
    }
}
