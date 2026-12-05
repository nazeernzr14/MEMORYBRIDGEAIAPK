package com.example

import androidx.test.core.app.ApplicationProvider
import com.example.data.model.AccountStatus
import com.example.data.model.CaregiverConnection
import com.example.data.model.CaregiverInvitation
import com.example.data.model.ConnectionStatus
import com.example.data.model.FamilyMember
import com.example.data.model.InvitationStatus
import com.example.data.model.MemoryCategory
import com.example.data.model.MemoryItem
import com.example.data.model.RelationshipCategory
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.navigation.AuthGateDestination
import com.example.navigation.MemoryBridgeRoutes
import com.example.navigation.SessionRouteGuard
import com.example.utils.ValidationResult
import com.example.utils.ValidationUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Stage3MemoryBridgeTest {

    @Test
    fun appResources_matchMemoryBridgeIdentityAndNamedDatabase() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        assertEquals("MemoryBridge AI", context.getString(R.string.app_name))
        assertTrue(context.getString(R.string.firestore_database_id).isNotBlank())
    }

    @Test
    fun sessionRouteGuard_enforcesAuthVerificationAndRoleIsolation() {
        val patient = UserProfile(uid = "p1", role = "PATIENT", accountStatus = "ACTIVE")
        val caregiver = UserProfile(uid = "c1", role = "CAREGIVER", accountStatus = "ACTIVE")
        val deactivated = UserProfile(uid = "p2", role = "PATIENT", accountStatus = "DEACTIVATED")

        assertEquals(
            AuthGateDestination.UNAUTHENTICATED,
            SessionRouteGuard.resolveDestination(isSignedIn = false, isEmailVerified = false, profile = null)
        )
        assertEquals(
            AuthGateDestination.EMAIL_VERIFICATION,
            SessionRouteGuard.resolveDestination(isSignedIn = true, isEmailVerified = false, profile = patient)
        )
        assertEquals(
            AuthGateDestination.ROLE_REGISTRATION,
            SessionRouteGuard.resolveDestination(isSignedIn = true, isEmailVerified = true, profile = null)
        )
        assertEquals(
            AuthGateDestination.ROLE_REGISTRATION,
            SessionRouteGuard.resolveDestination(isSignedIn = true, isEmailVerified = true, profile = deactivated)
        )
        assertEquals(
            AuthGateDestination.PATIENT_DASHBOARD,
            SessionRouteGuard.resolveDestination(isSignedIn = true, isEmailVerified = true, profile = patient)
        )
        assertEquals(
            AuthGateDestination.CAREGIVER_DASHBOARD,
            SessionRouteGuard.resolveDestination(isSignedIn = true, isEmailVerified = true, profile = caregiver)
        )

        // Cross-role route blocking
        assertTrue(SessionRouteGuard.canAccessRoute(UserRole.PATIENT, MemoryBridgeRoutes.PATIENT_MEMORIES))
        assertTrue(SessionRouteGuard.canAccessRoute(UserRole.PATIENT, MemoryBridgeRoutes.PATIENT_FAMILY))
        assertFalse(SessionRouteGuard.canAccessRoute(UserRole.PATIENT, MemoryBridgeRoutes.CAREGIVER_MEMORIES))
        assertTrue(SessionRouteGuard.canAccessRoute(UserRole.CAREGIVER, MemoryBridgeRoutes.CAREGIVER_MEMORIES))
        assertTrue(SessionRouteGuard.canAccessRoute(UserRole.CAREGIVER, MemoryBridgeRoutes.CAREGIVER_CONNECTIONS))
        assertFalse(SessionRouteGuard.canAccessRoute(UserRole.CAREGIVER, MemoryBridgeRoutes.PATIENT_FAMILY))
    }

    @Test
    fun validationUtils_validatesStage2AndStage3Inputs() {
        assertEquals(ValidationResult.Valid, ValidationUtils.validateFullName("Elena Ramirez"))
        assertTrue(ValidationUtils.validateFullName(" ") is ValidationResult.Invalid)

        assertEquals(ValidationResult.Valid, ValidationUtils.validateEmail("maya@example.com"))
        assertTrue(ValidationUtils.validateEmail("not-an-email") is ValidationResult.Invalid)

        assertEquals(ValidationResult.Valid, ValidationUtils.validatePassword("SecurePass1"))
        assertTrue(ValidationUtils.validatePassword("short") is ValidationResult.Invalid)
        assertEquals(ValidationResult.Valid, ValidationUtils.validatePasswordConfirmation("Pass1234", "Pass1234"))
        assertTrue(ValidationUtils.validatePasswordConfirmation("Pass1234", "Different1") is ValidationResult.Invalid)

        assertEquals("K7M4P2", ValidationUtils.normalizeCareCode(" k7m-4p2 "))
        assertEquals(ValidationResult.Valid, ValidationUtils.validateCareCode("k7m-4p2"))
        assertTrue(ValidationUtils.validateCareCode("12") is ValidationResult.Invalid)

        assertEquals(ValidationResult.Valid, ValidationUtils.validateMemoryTitle("Lake Tahoe Summer"))
        assertTrue(ValidationUtils.validateMemoryTitle("") is ValidationResult.Invalid)
        assertEquals(ValidationResult.Valid, ValidationUtils.validateMemoryDescription("Sunset by the water."))
        assertTrue(ValidationUtils.validateMemoryDescription("   ") is ValidationResult.Invalid)
        assertEquals(ValidationResult.Valid, ValidationUtils.validatePersonName("Maya Ramirez"))
        assertTrue(ValidationUtils.validatePersonName("") is ValidationResult.Invalid)
        assertTrue(ValidationUtils.validateProfileImageUrl("http://insecure.example.com/a.jpg") is ValidationResult.Invalid)
        assertEquals(ValidationResult.Valid, ValidationUtils.validateProfileImageUrl("https://example.com/a.jpg"))
    }

    @Test
    fun stage3Models_coverAllCategoriesRelationshipsAndConsentStatuses() {
        assertEquals(10, MemoryCategory.entries.size)
        assertEquals(MemoryCategory.MARRIAGE, MemoryCategory.fromValue("MARRIAGE"))
        assertEquals(MemoryCategory.SPECIAL_OCCASIONS, MemoryCategory.fromValue("SPECIAL_OCCASIONS"))
        assertEquals(MemoryCategory.OTHER, MemoryCategory.fromValue("UNKNOWN"))

        assertEquals(10, RelationshipCategory.entries.size)
        assertEquals(RelationshipCategory.GRANDPARENT, RelationshipCategory.fromValue("GRANDPARENT"))
        assertEquals(RelationshipCategory.OTHER, RelationshipCategory.fromValue(null))

        val memory = MemoryItem(memoryId = "m1", category = "TRAVEL")
        assertEquals("m1", memory.resolvedId)
        assertEquals(MemoryCategory.TRAVEL, memory.parsedCategory)

        val person = FamilyMember(personId = "f1", relationship = "DAUGHTER")
        assertEquals("f1", person.resolvedId)
        assertEquals(RelationshipCategory.DAUGHTER, person.parsedRelationship)

        val conn = CaregiverConnection(connectionId = "p1_c1", status = "ACCEPTED", patientConsent = true, canEditMemories = true)
        assertEquals(ConnectionStatus.ACCEPTED, conn.parsedStatus)
        assertTrue(conn.patientConsent && conn.canEditMemories)

        val invite = CaregiverInvitation(invitationId = "inv1", status = "PENDING")
        assertEquals(InvitationStatus.PENDING, invite.parsedStatus)

        val profile = UserProfile(accountStatus = "ACTIVE", role = "PATIENT")
        assertEquals(AccountStatus.ACTIVE, profile.parsedAccountStatus)
        assertEquals(UserRole.PATIENT, profile.parsedRole)
    }
}
