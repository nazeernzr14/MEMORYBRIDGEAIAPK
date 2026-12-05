package com.example.voice

import com.example.navigation.MemoryBridgeRoutes

data class VoiceContextSnapshot(
    val patientName: String = "",
    val preferredName: String = "",
    val personalNote: String = "",
    val todayDayAndDate: String = "",
    val homeAddress: String? = null,
    val memoryCount: Int = 0,
    val recentMemoriesSummary: List<String> = emptyList(),
    val familyCount: Int = 0,
    val familyPeopleSummary: List<String> = emptyList(),
    val dueMedicinesSummary: List<String> = emptyList(),
    val routineSummary: List<String> = emptyList(),
    val nextActivitySummary: String? = null,
    val nextEventSummary: String? = null,
    val primaryContactName: String? = null,
    val primaryContactPhone: String? = null,
    val consentedCaregiverNames: List<String> = emptyList(),
    val safePlaceNames: List<String> = emptyList()
)

sealed interface PendingVoiceAction {
    data class CallEmergencyContact(
        val contactName: String,
        val phoneNumber: String
    ) : PendingVoiceAction

    data object OpenEmergencySos : PendingVoiceAction
}

sealed interface VoiceCommandOutcome {
    data class Handled(
        val spokenResponse: String,
        val navigateToRoute: String? = null,
        val pendingAction: PendingVoiceAction? = null
    ) : VoiceCommandOutcome

    data class Unmatched(
        val normalizedQuery: String,
        val politeFallbackResponse: String
    ) : VoiceCommandOutcome
}

object VoiceCommandRouter {

    val suggestedCommands = listOf(
        "Who am I?",
        "Who are my family members?",
        "What should I do next?",
        "What medicines do I need to take?",
        "What is happening today?",
        "Where do I live?",
        "Read my memories",
        "Call my caregiver"
    )

    fun parseAndResolve(
        rawQuery: String,
        context: VoiceContextSnapshot
    ): VoiceCommandOutcome {
        val cleaned = rawQuery.trim()
            .lowercase()
            .replace(Regex("[^a-z0-9\\s']"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

        if (cleaned.isEmpty()) {
            return VoiceCommandOutcome.Unmatched(
                normalizedQuery = "",
                politeFallbackResponse = "Please tap the microphone or type a question such as Who am I, What should I do next, or Show my memories."
            )
        }

        if (matchesAny(cleaned, listOf("sos", "emergency", "i need help", "help me", "send alert"))) {
            return VoiceCommandOutcome.Handled(
                spokenResponse = "Please confirm on screen to open Emergency SOS. Nothing is sent until you confirm.",
                navigateToRoute = null,
                pendingAction = PendingVoiceAction.OpenEmergencySos
            )
        }

        if (matchesAny(cleaned, listOf("call my caregiver", "call caregiver", "call emergency", "call family", "phone caregiver", "dial caregiver"))) {
            val phone = context.primaryContactPhone?.trim().orEmpty()
            val name = context.primaryContactName?.trim().takeIf { !it.isNullOrBlank() }
                ?: context.consentedCaregiverNames.firstOrNull()
                ?: "your emergency contact"
            return if (phone.isNotBlank()) {
                VoiceCommandOutcome.Handled(
                    spokenResponse = "Should I open your phone dialer to call $name at $phone? Tap Confirm Call below.",
                    pendingAction = PendingVoiceAction.CallEmergencyContact(name, phone)
                )
            } else {
                VoiceCommandOutcome.Handled(
                    spokenResponse = "No emergency phone number is saved yet. Opening Emergency Safety so you can add a contact.",
                    navigateToRoute = MemoryBridgeRoutes.PATIENT_SOS
                )
            }
        }

        if (matchesAny(cleaned, listOf("message my caregiver", "message caregiver", "chat with caregiver", "send message", "open chat"))) {
            return VoiceCommandOutcome.Handled(
                spokenResponse = "Opening your caregiver messages.",
                navigateToRoute = MemoryBridgeRoutes.PATIENT_CHAT
            )
        }

        // Personal Memory Assistant: Identity & Reassurance ("Who am I?")
        if (matchesAny(cleaned, listOf("who am i", "what is my name", "tell me about myself", "my name"))) {
            val name = context.patientName.trim().ifBlank { "Friend" }
            val parts = mutableListOf("Your name is $name.")
            val preferred = context.preferredName.trim()
            if (preferred.isNotBlank() && !preferred.equals(name, ignoreCase = true)) {
                parts += "People close to you also call you $preferred."
            }
            val note = context.personalNote.trim()
            if (note.isNotBlank()) {
                parts += note.ensurePeriod()
            }
            val home = context.homeAddress?.trim().orEmpty()
            if (home.isNotBlank()) {
                parts += "Your saved home address is $home."
            }
            if (context.consentedCaregiverNames.isNotEmpty()) {
                parts += "Your connected family support includes ${context.consentedCaregiverNames.take(2).joinToString(" and ")}."
            }
            return VoiceCommandOutcome.Handled(
                spokenResponse = parts.joinToString(" "),
                navigateToRoute = null
            )
        }

        // Personal Memory Assistant: Home & Safe Places ("Where do I live?")
        if (matchesAny(cleaned, listOf("where do i live", "my home address", "what is my address", "where am i living"))) {
            val home = context.homeAddress?.trim().orEmpty()
            return if (home.isNotBlank()) {
                VoiceCommandOutcome.Handled(
                    spokenResponse = "Your saved home address is $home.",
                    navigateToRoute = null
                )
            } else if (context.safePlaceNames.isNotEmpty()) {
                VoiceCommandOutcome.Handled(
                    spokenResponse = "Your saved safe places include ${context.safePlaceNames.take(3).joinToString(", ")}. Opening Safe Places so you can view details.",
                    navigateToRoute = MemoryBridgeRoutes.PATIENT_SOS
                )
            } else {
                VoiceCommandOutcome.Handled(
                    spokenResponse = "Your home address has not been saved yet. Opening Safe Places so you or your caregiver can add it.",
                    navigateToRoute = MemoryBridgeRoutes.PATIENT_SOS
                )
            }
        }

        if (matchesAny(cleaned, listOf("safe place", "safe places", "where is home", "my address"))) {
            val home = context.homeAddress?.trim().orEmpty()
            val note = when {
                home.isNotBlank() -> "Your saved home address is $home. Opening Safe Places."
                context.safePlaceNames.isEmpty() -> "Opening Safe Places where you can store your home and familiar locations."
                else -> "Opening Safe Places. Saved locations include ${context.safePlaceNames.take(3).joinToString(", ")}."
            }
            return VoiceCommandOutcome.Handled(
                spokenResponse = note,
                navigateToRoute = MemoryBridgeRoutes.PATIENT_SOS
            )
        }

        // Personal Memory Assistant: Today & Next Step Guidance
        if (matchesAny(
                cleaned,
                listOf(
                    "what should i do next",
                    "what should i do now",
                    "what is next",
                    "what is happening today",
                    "what day is it",
                    "what is today",
                    "today's schedule",
                    "todays schedule",
                    "show today"
                )
            )
        ) {
            val parts = mutableListOf<String>()
            if (context.todayDayAndDate.isNotBlank()) {
                parts += "Today is ${context.todayDayAndDate}."
            }
            val nextStep = context.nextActivitySummary?.trim().orEmpty()
            if (nextStep.isNotBlank()) {
                parts += "Your next scheduled item is $nextStep."
            } else if (context.routineSummary.isNotEmpty()) {
                parts += "Today's daily routine includes ${context.routineSummary.take(3).joinToString(", ")}."
            } else if (context.dueMedicinesSummary.isNotEmpty()) {
                parts += "Your saved medicine schedule includes ${context.dueMedicinesSummary.take(2).joinToString("; ")}."
            } else {
                parts += "There are no scheduled activities remaining right now. Take your time and relax."
            }
            if (!context.nextEventSummary.isNullOrBlank()) {
                parts += "Upcoming appointment or event: ${context.nextEventSummary}."
            }
            return VoiceCommandOutcome.Handled(
                spokenResponse = parts.joinToString(" "),
                navigateToRoute = null
            )
        }

        if (matchesAny(cleaned, listOf("medicine", "medicines", "medication", "meds", "pills", "dose"))) {
            val reply = if (context.dueMedicinesSummary.isEmpty()) {
                "Opening Medicines. No pending doses are listed right now. Always follow your doctor's directions."
            } else {
                "Opening Medicines. Your saved schedule lists: ${context.dueMedicinesSummary.take(4).joinToString("; ")}."
            }
            return VoiceCommandOutcome.Handled(
                spokenResponse = reply,
                navigateToRoute = MemoryBridgeRoutes.PATIENT_MEDICINES
            )
        }

        if (matchesAny(cleaned, listOf("memory game", "brain game", "brain activities", "game", "games", "puzzle", "play"))) {
            return VoiceCommandOutcome.Handled(
                spokenResponse = "Opening Brain Activities so you can choose a calm game at your own pace.",
                navigateToRoute = MemoryBridgeRoutes.PATIENT_GAMES
            )
        }

        if (matchesAny(cleaned, listOf("read my memories", "life story", "memories", "memory book", "my photos", "my pictures", "show memory"))) {
            val intro = when (context.memoryCount) {
                0 -> "Opening your Life Story and Memory Book. You or your family can add cherished stories and photographs anytime."
                1 -> "Opening your Life Story. You have 1 saved memory."
                else -> "Opening your Life Story. You have ${context.memoryCount} saved memories."
            }
            val titles = if (context.recentMemoriesSummary.isNotEmpty()) {
                " Recent memories include ${context.recentMemoriesSummary.take(3).joinToString("; ")}."
            } else {
                ""
            }
            return VoiceCommandOutcome.Handled(
                spokenResponse = intro + titles,
                navigateToRoute = MemoryBridgeRoutes.PATIENT_MEMORIES
            )
        }

        if (matchesAny(cleaned, listOf("daily routine", "my routine", "routines", "activities"))) {
            val reply = if (context.routineSummary.isEmpty()) {
                "Opening your Daily Routine."
            } else {
                "Opening your Daily Routine. Today includes ${context.routineSummary.take(4).joinToString(", ")}."
            }
            return VoiceCommandOutcome.Handled(
                spokenResponse = reply,
                navigateToRoute = MemoryBridgeRoutes.PATIENT_DAILY_LIFE
            )
        }

        if (matchesAny(cleaned, listOf("next event", "upcoming event", "events", "calendar", "appointment"))) {
            val reply = if (context.nextEventSummary.isNullOrBlank()) {
                "Opening your Daily calendar. There are no upcoming events scheduled yet."
            } else {
                "Your next event is ${context.nextEventSummary}. Opening your Daily calendar."
            }
            return VoiceCommandOutcome.Handled(
                spokenResponse = reply,
                navigateToRoute = MemoryBridgeRoutes.PATIENT_DAILY_LIFE
            )
        }

        if (matchesAny(cleaned, listOf("diary", "journal"))) {
            return VoiceCommandOutcome.Handled(
                spokenResponse = "Opening your Personal Diary section. Your private entries stay private.",
                navigateToRoute = MemoryBridgeRoutes.PATIENT_DAILY_LIFE
            )
        }

        if (matchesAny(cleaned, listOf("who is this", "familiar faces", "recognize family", "family photos"))) {
            val peopleLine = if (context.familyPeopleSummary.isNotEmpty()) {
                "Your saved familiar faces include ${context.familyPeopleSummary.take(4).joinToString(", ")}."
            } else {
                "No familiar faces have been added yet."
            }
            return VoiceCommandOutcome.Handled(
                spokenResponse = "$peopleLine Opening Life Story and Familiar Faces.",
                navigateToRoute = MemoryBridgeRoutes.PATIENT_MEMORIES
            )
        }

        if (matchesAny(cleaned, listOf("family", "important people", "caregiver", "caregivers", "loved ones"))) {
            val peoplePart = if (context.familyPeopleSummary.isNotEmpty()) {
                " Saved family and friends include ${context.familyPeopleSummary.take(4).joinToString(", ")}."
            } else {
                ""
            }
            val caregiverPart = if (context.consentedCaregiverNames.isNotEmpty()) {
                " Connected caregivers: ${context.consentedCaregiverNames.joinToString(", ")}."
            } else {
                ""
            }
            return VoiceCommandOutcome.Handled(
                spokenResponse = "Opening Family Connections.$peoplePart$caregiverPart",
                navigateToRoute = MemoryBridgeRoutes.PATIENT_FAMILY
            )
        }

        return VoiceCommandOutcome.Unmatched(
            normalizedQuery = cleaned,
            politeFallbackResponse = "I did not recognize that command yet. You can always ask Who am I, What should I do next, Where do I live, Show my memories, What medicines do I need to take, Show my daily routine, What is my next event, Show my family members, or Call my caregiver."
        )
    }

    private fun String.ensurePeriod(): String {
        val trimmed = trim()
        return if (trimmed.endsWith(".") || trimmed.endsWith("!") || trimmed.endsWith("?")) trimmed else "$trimmed."
    }

    private fun matchesAny(text: String, keywords: List<String>): Boolean {
        return keywords.any { phrase ->
            if (phrase.contains(" ")) {
                text.contains(phrase)
            } else {
                Regex("\\b${Regex.escape(phrase)}\\b").containsMatchIn(text)
            }
        }
    }
}
