package com.example.navigation

import com.example.data.model.AccountStatus
import com.example.data.model.UserProfile
import com.example.data.model.UserRole

object MemoryBridgeRoutes {
    const val SPLASH = "splash"
    const val ONBOARDING = "onboarding"
    const val SIGN_IN = "sign_in"
    const val GET_STARTED = "get_started"

    // Patient Dashboard destinations
    const val PATIENT_HOME = "patient_home"
    const val PATIENT_DAILY_LIFE = "patient_daily_life"
    const val PATIENT_MEDICINES = "patient_medicines"
    const val PATIENT_MEMORIES = "patient_memories"
    const val PATIENT_FAMILY = "patient_family"
    const val PATIENT_GAMES = "patient_games"
    const val PATIENT_ASSISTANT = "patient_assistant"
    const val PATIENT_SOS = "patient_sos"
    const val PATIENT_CHAT = "patient_chat"
    const val PATIENT_SUPPORT = "patient_support"

    // Caregiver Dashboard destinations
    const val CAREGIVER_HOME = "caregiver_home"
    const val CAREGIVER_DAILY_LIFE = "caregiver_daily_life"
    const val CAREGIVER_MEDICINES = "caregiver_medicines"
    const val CAREGIVER_MEMORIES = "caregiver_memories"
    const val CAREGIVER_CONNECTIONS = "caregiver_connections"
    const val CAREGIVER_GAMES = "caregiver_games"
    const val CAREGIVER_ALERTS = "caregiver_alerts"
    const val CAREGIVER_CHAT = "caregiver_chat"
    const val CAREGIVER_ACCOUNT = "caregiver_account"
}

enum class AuthGateDestination {
    UNAUTHENTICATED,
    EMAIL_VERIFICATION,
    ROLE_REGISTRATION,
    PATIENT_DASHBOARD,
    CAREGIVER_DASHBOARD
}

/**
 * Pure deterministic role-based & session-based access resolver.
 * Prevents unauthenticated, unverified, or mismatched-role navigation.
 */
object SessionRouteGuard {
    fun resolveDestination(
        isSignedIn: Boolean,
        isEmailVerified: Boolean,
        profile: UserProfile?
    ): AuthGateDestination {
        if (!isSignedIn) return AuthGateDestination.UNAUTHENTICATED
        if (!isEmailVerified) return AuthGateDestination.EMAIL_VERIFICATION
        if (profile == null) return AuthGateDestination.ROLE_REGISTRATION
        if (profile.parsedAccountStatus == AccountStatus.DEACTIVATED) {
            return AuthGateDestination.ROLE_REGISTRATION
        }
        return when (profile.parsedRole) {
            UserRole.PATIENT -> AuthGateDestination.PATIENT_DASHBOARD
            UserRole.CAREGIVER -> AuthGateDestination.CAREGIVER_DASHBOARD
            null -> AuthGateDestination.ROLE_REGISTRATION
        }
    }

    fun canAccessRoute(role: UserRole?, route: String): Boolean {
        return when (role) {
            UserRole.PATIENT -> route in setOf(
                MemoryBridgeRoutes.PATIENT_HOME,
                MemoryBridgeRoutes.PATIENT_DAILY_LIFE,
                MemoryBridgeRoutes.PATIENT_MEDICINES,
                MemoryBridgeRoutes.PATIENT_MEMORIES,
                MemoryBridgeRoutes.PATIENT_FAMILY,
                MemoryBridgeRoutes.PATIENT_GAMES,
                MemoryBridgeRoutes.PATIENT_ASSISTANT,
                MemoryBridgeRoutes.PATIENT_SOS,
                MemoryBridgeRoutes.PATIENT_CHAT,
                MemoryBridgeRoutes.PATIENT_SUPPORT
            )
            UserRole.CAREGIVER -> route in setOf(
                MemoryBridgeRoutes.CAREGIVER_HOME,
                MemoryBridgeRoutes.CAREGIVER_DAILY_LIFE,
                MemoryBridgeRoutes.CAREGIVER_MEDICINES,
                MemoryBridgeRoutes.CAREGIVER_MEMORIES,
                MemoryBridgeRoutes.CAREGIVER_CONNECTIONS,
                MemoryBridgeRoutes.CAREGIVER_GAMES,
                MemoryBridgeRoutes.CAREGIVER_ALERTS,
                MemoryBridgeRoutes.CAREGIVER_CHAT,
                MemoryBridgeRoutes.CAREGIVER_ACCOUNT
            )
            null -> false
        }
    }
}
