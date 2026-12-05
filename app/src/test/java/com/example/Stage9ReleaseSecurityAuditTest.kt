package com.example

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.SafetyValidation
import com.example.data.repository.FirebasePhotoStorageRepository
import com.example.utils.LocaleHelper
import com.example.utils.launchActivitySafely
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Stage9ReleaseSecurityAuditTest {

    private val appContext: Context
        get() = ApplicationProvider.getApplicationContext()

    @Test
    fun storagePathValidationBlocksTraversalAndUnexpectedPrefixes() {
        // Valid paths
        assertTrue(FirebasePhotoStorageRepository.isSafePathSegment("patient_123"))
        assertTrue(FirebasePhotoStorageRepository.isSafeStoragePath("patients/uid1/memories/mem1/mem_abc.jpg"))
        assertTrue(FirebasePhotoStorageRepository.isSafeStoragePath("profileImages/uid1/avatar_123.jpg"))

        // Traversal and invalid path attacks must be blocked
        assertFalse(FirebasePhotoStorageRepository.isSafePathSegment("../other"))
        assertFalse(FirebasePhotoStorageRepository.isSafePathSegment("uid1/uid2"))
        assertFalse(FirebasePhotoStorageRepository.isSafePathSegment("uid\\evil"))
        assertFalse(FirebasePhotoStorageRepository.isSafePathSegment(""))
        assertFalse(FirebasePhotoStorageRepository.isSafeStoragePath("../etc/passwd"))
        assertFalse(FirebasePhotoStorageRepository.isSafeStoragePath("patients/uid1/../../other/file.jpg"))
        assertFalse(FirebasePhotoStorageRepository.isSafeStoragePath("/patients/uid1/file.jpg"))
        assertFalse(FirebasePhotoStorageRepository.isSafeStoragePath("admin/secrets/key.json"))
    }

    @Test
    fun dialIntentSanitizationAndSafeActivityLaunchFromLocalizedContext() {
        val cleanDial = SafetyValidation.buildDialIntent("+91 (987) 654-3210;evil")
        assertNotNull(cleanDial)
        assertEquals(Intent.ACTION_DIAL, cleanDial?.action)
        assertEquals("tel:+919876543210", cleanDial?.data?.toString())

        assertNull(SafetyValidation.buildDialIntent("abc"))
        assertNull(SafetyValidation.buildDialIntent(""))

        // Verify localized ConfigurationContext (non-Activity) does not throw AndroidRuntimeException
        val knContext = LocaleHelper.createLocalizedContext(appContext, "kn")
        val launched = knContext.launchActivitySafely(cleanDial!!)
        assertTrue("launchActivitySafely must handle non-Activity localized Context without crashing", launched)
    }

    @Test
    fun manifestEnforcesNoBackupAndPlayCompliantLeastPrivilegePermissions() {
        val pm = appContext.packageManager
        val pkgInfo = pm.getPackageInfo(appContext.packageName, PackageManager.GET_PERMISSIONS)
        val appInfo = pkgInfo.applicationInfo
        assertNotNull(appInfo)

        // Verify android:allowBackup="false"
        val allowBackupFlag = (appInfo!!.flags and ApplicationInfo.FLAG_ALLOW_BACKUP) != 0
        assertFalse("Healthcare app must disable Android Auto Backup (allowBackup=false)", allowBackupFlag)

        // Verify Play-compliant zero broad storage permissions
        val requested = pkgInfo.requestedPermissions?.toSet().orEmpty()
        assertFalse(requested.contains("android.permission.READ_EXTERNAL_STORAGE"))
        assertFalse(requested.contains("android.permission.WRITE_EXTERNAL_STORAGE"))
        assertFalse(requested.contains("android.permission.READ_MEDIA_IMAGES"))
        assertFalse(requested.contains("android.permission.READ_MEDIA_VIDEO"))
        assertFalse(requested.contains("android.permission.ACCESS_BACKGROUND_LOCATION"))
    }

    @Test
    fun releaseMetadataAndBrandingMeetGooglePlayRequirements() {
        val appName = appContext.getString(R.string.app_name)
        assertEquals("MemoryBridge AI", appName)
        assertTrue("Google Play title must be <= 30 characters", appName.length <= 30)
        assertEquals("com.memorybridge.ai", BuildConfig.APPLICATION_ID)
        assertEquals(1, BuildConfig.VERSION_CODE)
        assertEquals("1.0.0", BuildConfig.VERSION_NAME)
    }
}
