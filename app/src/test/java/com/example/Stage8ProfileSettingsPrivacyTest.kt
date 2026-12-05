package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.AppLanguage
import com.example.data.model.AppTextSize
import com.example.data.model.AppThemeMode
import com.example.data.model.CaregiverConnection
import com.example.data.model.CaregiverPermissionSet
import com.example.data.model.DiaryEntry
import com.example.data.model.EntryPrivacy
import com.example.data.model.MemoryItem
import com.example.data.model.PersonalDataExportBuilder
import com.example.data.model.PersonalDataInventory
import com.example.data.model.PrivacySettings
import com.example.data.model.Stage8Validation
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.data.model.UserSettings
import com.example.ui.theme.AccessibilityUiConfig
import com.example.utils.LocaleHelper
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Stage8ProfileSettingsPrivacyTest {

    private val appContext: Context
        get() = ApplicationProvider.getApplicationContext()

    @Test
    fun profileValidationAndRoleImmutabilityGuard() {
        assertNotNull(Stage8Validation.validateProfileEdit("A", "", "", ""))
        assertNotNull(Stage8Validation.validateProfileEdit("Valid Name", "1".repeat(33), "", ""))
        assertNotNull(Stage8Validation.validateProfileEdit("Valid Name", "", "1".repeat(33), ""))
        assertNotNull(Stage8Validation.validateProfileEdit("Valid Name", "", "", "n".repeat(401)))
        assertNull(
            Stage8Validation.validateProfileEdit(
                fullName = "Meera Sharma",
                phoneNumber = "+91 9876543210",
                dateOfBirth = "14 Aug 1952",
                personalNote = "Enjoys evening tea and classical music"
            )
        )
        assertFalse("Account role must never be editable from Profile UI", Stage8Validation.canAttemptRoleChange())
    }

    @Test
    fun multiLanguageLocalizationResolvesEnglishKannadaAndHindiResources() {
        LocaleHelper.persistLanguage(appContext, "kn")
        assertEquals("kn", LocaleHelper.loadPersistedLanguage(appContext))

        LocaleHelper.persistLanguage(appContext, "unsupported_code")
        assertEquals("en", LocaleHelper.loadPersistedLanguage(appContext))

        val enContext = LocaleHelper.createLocalizedContext(appContext, AppLanguage.ENGLISH.code)
        val knContext = LocaleHelper.createLocalizedContext(appContext, AppLanguage.KANNADA.code)
        val hiContext = LocaleHelper.createLocalizedContext(appContext, AppLanguage.HINDI.code)

        val enSettings = enContext.getString(R.string.screen_settings)
        val knSettings = knContext.getString(R.string.screen_settings)
        val hiSettings = hiContext.getString(R.string.screen_settings)

        assertTrue(enSettings.isNotBlank())
        assertTrue(knSettings.isNotBlank())
        assertTrue(hiSettings.isNotBlank())
        assertNotEquals(enSettings, knSettings)
        assertNotEquals(enSettings, hiSettings)
        assertNotEquals(knSettings, hiSettings)

        val enHome = enContext.getString(R.string.nav_home)
        val knHome = knContext.getString(R.string.nav_home)
        val hiHome = hiContext.getString(R.string.nav_home)
        assertNotEquals(enHome, knHome)
        assertNotEquals(enHome, hiHome)

        val enPrivacy = enContext.getString(R.string.screen_privacy_dashboard)
        val knPrivacy = knContext.getString(R.string.screen_privacy_dashboard)
        val hiPrivacy = hiContext.getString(R.string.screen_privacy_dashboard)
        assertNotEquals(enPrivacy, knPrivacy)
        assertNotEquals(enPrivacy, hiPrivacy)
    }

    @Test
    fun accessibilityScaleFactorsAndConfigMapping() {
        assertTrue(AppTextSize.SMALL.scaleFactor < AppTextSize.NORMAL.scaleFactor)
        assertTrue(AppTextSize.NORMAL.scaleFactor < AppTextSize.LARGE.scaleFactor)
        assertTrue(AppTextSize.LARGE.scaleFactor < AppTextSize.EXTRA_LARGE.scaleFactor)

        val settings = UserSettings(
            uid = "patient_1",
            preferredLanguage = AppLanguage.KANNADA.code,
            theme = AppThemeMode.DARK.value,
            textSize = AppTextSize.EXTRA_LARGE.value,
            highContrast = true,
            reducedMotion = true,
            simplifiedInterface = true,
            voiceAssistantEnabled = true,
            spokenNotificationsEnabled = true
        )
        val config = AccessibilityUiConfig.fromUserSettings(settings)
        assertEquals(AppTextSize.EXTRA_LARGE, config.textSize)
        assertEquals(AppTextSize.EXTRA_LARGE.scaleFactor, config.textSize.scaleFactor, 0.001f)
        assertTrue(config.highContrast)
        assertTrue(config.reducedMotion)
        assertTrue(config.simplifiedInterface)
        assertEquals(AppThemeMode.DARK, settings.parsedTheme)
        assertEquals(AppLanguage.KANNADA, config.language)
    }

    @Test
    fun notificationSafetyConfirmationAndDefaults() {
        assertTrue(Stage8Validation.requiresSafetyConfirmationToDisable("emergencyAlertsEnabled"))
        assertFalse(Stage8Validation.requiresSafetyConfirmationToDisable("medicineRemindersEnabled"))
        assertFalse(Stage8Validation.requiresSafetyConfirmationToDisable("generalAnnouncementsEnabled"))

        val defaults = UserSettings(uid = "user_1")
        assertTrue(defaults.medicineRemindersEnabled)
        assertTrue(defaults.routineRemindersEnabled)
        assertTrue(defaults.eventRemindersEnabled)
        assertTrue(defaults.caregiverMessagesEnabled)
        assertTrue(defaults.emergencyAlertsEnabled)
        assertTrue(defaults.memoryUpdatesEnabled)
        assertTrue(defaults.generalAnnouncementsEnabled)
        assertEquals(10, defaults.snoozeDurationMinutes)
    }

    @Test
    fun caregiverPermissionPresetsEnforceLeastPrivilegeAndFullRevocation() {
        val leastPrivilege = CaregiverPermissionSet.LEAST_PRIVILEGE_DEFAULT
        assertTrue(leastPrivilege.canViewMemories)
        assertFalse(leastPrivilege.canEditMemories)
        assertFalse(leastPrivilege.canViewSharedDiary)
        assertFalse(leastPrivilege.canManageMedicineSchedules)
        assertFalse(leastPrivilege.canViewSosLocation)
        assertTrue(leastPrivilege.canReceiveEmergencyAlerts)

        val revoked = CaregiverPermissionSet.REVOKED_ALL_FALSE
        assertTrue(revoked.toFirestoreMap().values.all { it == false })

        val connection = CaregiverConnection(
            connectionId = "patient_1_caregiver_1",
            patientUid = "patient_1",
            caregiverUid = "caregiver_1",
            canViewMemories = true,
            canAddMemories = true,
            canEditMemories = false,
            canViewSharedDiary = true,
            canViewMedicineSchedules = true,
            canManageMedicineSchedules = false,
            canViewMedicineHistory = true,
            canViewRoutines = true,
            canViewMoodRecords = true,
            canViewGameProgress = false,
            canReceiveEmergencyAlerts = true,
            canViewSosLocation = true
        )
        val mapped = connection.toPermissionSet()
        assertTrue(mapped.canAddMemories)
        assertTrue(mapped.canViewSharedDiary)
        assertTrue(mapped.canViewMoodRecords)
        assertFalse(mapped.canViewGameProgress)
        assertTrue(mapped.canViewSosLocation)
    }

    @Test
    fun personalDataExportBuilderStrictlyExcludesOtherUsersRecords() {
        val owner = UserProfile(
            uid = "patient_owner",
            fullName = "Lakshmi Rao",
            email = "lakshmi@example.com",
            role = UserRole.PATIENT.value,
            phoneNumber = "+91 9000011111"
        )
        val inventory = PersonalDataInventory(
            memories = listOf(
                MemoryItem(
                    memoryId = "mem_own",
                    patientUid = "patient_owner",
                    title = "Mysuru Garden Walk",
                    description = "Peaceful morning"
                ),
                MemoryItem(
                    memoryId = "mem_other",
                    patientUid = "other_patient_uid",
                    title = "LEAKED OTHER MEMORY",
                    description = "Must never appear in export"
                )
            ),
            diaryEntries = listOf(
                DiaryEntry(
                    entryId = "diary_own",
                    patientUid = "patient_owner",
                    title = "My Private Journal",
                    content = "Only for me",
                    privacy = EntryPrivacy.PRIVATE.value
                ),
                DiaryEntry(
                    entryId = "diary_other",
                    patientUid = "another_uid",
                    title = "LEAKED DIARY",
                    content = "Forbidden"
                )
            )
        )

        val (jsonString, summary) = PersonalDataExportBuilder.buildOwnerOnlyJson(
            ownerProfile = owner,
            userSettings = UserSettings(uid = owner.uid, preferredLanguage = "hi"),
            privacySettings = PrivacySettings(patientUid = owner.uid, diarySharing = false),
            inventory = inventory,
            exportedAtMillis = 1_760_000_000_000L
        )

        val parsed = JSONObject(jsonString)
        assertEquals("patient_owner", parsed.getString("ownerUid"))
        assertEquals("hi", parsed.getJSONObject("userSettings").getString("preferredLanguage"))

        val memoriesArr = parsed.getJSONArray("memories")
        assertEquals(1, memoriesArr.length())
        assertEquals("mem_own", memoriesArr.getJSONObject(0).getString("memoryId"))

        val diaryArr = parsed.getJSONArray("diaryEntries")
        assertEquals(1, diaryArr.length())
        assertEquals("diary_own", diaryArr.getJSONObject(0).getString("entryId"))

        assertFalse("Export must never contain another user's memory", jsonString.contains("LEAKED OTHER MEMORY"))
        assertFalse("Export must never contain another user's diary", jsonString.contains("LEAKED DIARY"))
        assertTrue(summary.contains("1 memories"))
        assertTrue(summary.contains("1 diary"))
    }

    @Test
    fun accountDeletionRequiresBothReauthenticationAndExactDeleteConfirmation() {
        assertFalse(Stage8Validation.isAccountDeletionConfirmed(reauthenticated = false, typedConfirmation = "DELETE"))
        assertFalse(Stage8Validation.isAccountDeletionConfirmed(reauthenticated = true, typedConfirmation = "delete"))
        assertFalse(Stage8Validation.isAccountDeletionConfirmed(reauthenticated = true, typedConfirmation = "DEL"))
        assertFalse(Stage8Validation.isAccountDeletionConfirmed(reauthenticated = true, typedConfirmation = ""))
        assertTrue(Stage8Validation.isAccountDeletionConfirmed(reauthenticated = true, typedConfirmation = "DELETE"))
        assertTrue(Stage8Validation.isAccountDeletionConfirmed(reauthenticated = true, typedConfirmation = "  DELETE  "))
    }
}
