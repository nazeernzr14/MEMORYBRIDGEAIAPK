package com.example.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.example.data.model.UploadedPhoto
import com.google.firebase.Firebase
import com.google.firebase.storage.StorageException
import com.google.firebase.storage.storage
import com.google.firebase.storage.storageMetadata
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Handles secure photograph compression, upload with progress reporting, and deletion
 * in Firebase Storage using patient-scoped paths enforced by storage.rules.
 */
class FirebasePhotoStorageRepository(context: Context) {
    private val appContext = context.applicationContext
    private val storage by lazy { Firebase.storage }

    suspend fun uploadMemoryPhoto(
        patientUid: String,
        memoryId: String,
        uri: Uri,
        onProgress: (Float) -> Unit
    ): Result<UploadedPhoto> {
        require(isSafePathSegment(patientUid) && isSafePathSegment(memoryId)) {
            "Valid Patient ID and Memory ID are required for photo upload."
        }
        val fileName = "mem_${UUID.randomUUID().toString().take(12)}.jpg"
        val path = "patients/$patientUid/memories/$memoryId/$fileName"
        return uploadCompressedImage(path = path, uri = uri, onProgress = onProgress)
    }

    suspend fun uploadFamilyMemberPhoto(
        patientUid: String,
        personId: String,
        uri: Uri,
        onProgress: (Float) -> Unit
    ): Result<UploadedPhoto> {
        require(isSafePathSegment(patientUid) && isSafePathSegment(personId)) {
            "Valid Patient ID and Person ID are required for portrait upload."
        }
        val fileName = "person_${UUID.randomUUID().toString().take(12)}.jpg"
        val path = "patients/$patientUid/familyMembers/$personId/$fileName"
        return uploadCompressedImage(path = path, uri = uri, onProgress = onProgress)
    }

    suspend fun uploadMedicinePhoto(
        patientUid: String,
        medicineId: String,
        uri: Uri,
        onProgress: (Float) -> Unit
    ): Result<UploadedPhoto> {
        require(isSafePathSegment(patientUid) && isSafePathSegment(medicineId)) {
            "Valid Patient ID and Medicine ID are required for medicine photo upload."
        }
        val fileName = "med_${UUID.randomUUID().toString().take(12)}.jpg"
        val path = "patients/$patientUid/medicines/$medicineId/$fileName"
        return uploadCompressedImage(path = path, uri = uri, onProgress = onProgress)
    }

    suspend fun uploadDiaryPhoto(
        patientUid: String,
        entryId: String,
        uri: Uri,
        onProgress: (Float) -> Unit
    ): Result<UploadedPhoto> {
        require(isSafePathSegment(patientUid) && isSafePathSegment(entryId)) {
            "Valid Patient ID and Diary Entry ID are required for photo upload."
        }
        val fileName = "diary_${UUID.randomUUID().toString().take(12)}.jpg"
        val path = "patients/$patientUid/diaryEntries/$entryId/$fileName"
        return uploadCompressedImage(path = path, uri = uri, onProgress = onProgress)
    }

    suspend fun uploadProfilePhoto(
        userId: String,
        uri: Uri,
        onProgress: (Float) -> Unit
    ): Result<UploadedPhoto> {
        require(isSafePathSegment(userId)) {
            "Valid User ID is required for profile photo upload."
        }
        val fileName = "avatar_${UUID.randomUUID().toString().take(12)}.jpg"
        val path = "profileImages/$userId/$fileName"
        return uploadCompressedImage(path = path, uri = uri, onProgress = onProgress)
    }

    suspend fun deleteStoragePaths(paths: List<String>) {
        val cleanPaths = paths
            .map { it.trim() }
            .filter { isSafeStoragePath(it) }
            .distinct()
        if (cleanPaths.isEmpty()) return
        withContext(Dispatchers.IO) {
            cleanPaths.forEach { path ->
                try {
                    storage.reference.child(path).delete().await()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: StorageException) {
                    // Ignore already-deleted objects; allow Firestore record cleanup to proceed cleanly
                    if (e.errorCode != StorageException.ERROR_OBJECT_NOT_FOUND) {
                        // Best-effort cleanup; log only
                        android.util.Log.w("MemoryBridgeStorage", "Could not delete $path: ${e.message}")
                    }
                } catch (e: Exception) {
                    android.util.Log.w("MemoryBridgeStorage", "Could not delete $path: ${e.message}")
                }
            }
        }
    }

    private suspend fun uploadCompressedImage(
        path: String,
        uri: Uri,
        onProgress: (Float) -> Unit
    ): Result<UploadedPhoto> {
        return try {
            val jpegBytes = withContext(Dispatchers.IO) {
                compressUriToJpegBytes(uri)
            }
            if (jpegBytes.size > MAX_IMAGE_BYTES) {
                return Result.failure(
                    IllegalArgumentException("Selected photo exceeds the 5 MB limit even after optimization.")
                )
            }

            val ref = storage.reference.child(path)
            val metadata = storageMetadata {
                contentType = "image/jpeg"
            }

            val uploadTask = ref.putBytes(jpegBytes, metadata)
            uploadTask.addOnProgressListener { taskSnapshot ->
                val total = taskSnapshot.totalByteCount
                if (total > 0L) {
                    val progress = (taskSnapshot.bytesTransferred.toFloat() / total.toFloat())
                        .coerceIn(0f, 1f)
                    onProgress(progress)
                }
            }

            uploadTask.await()
            val downloadUrl = ref.downloadUrl.await().toString()
            onProgress(1f)
            Result.success(UploadedPhoto(downloadUrl = downloadUrl, storagePath = path))
        } catch (e: CancellationException) {
            throw e
        } catch (e: StorageException) {
            android.util.Log.e(
                "MemoryBridgeStorage",
                "Firebase Storage photo upload failed (code=${e.errorCode})",
                e
            )
            val friendly = when (e.errorCode) {
                StorageException.ERROR_NOT_AUTHORIZED ->
                    "Photo upload denied by Firebase Storage rules. Verify patient consent or deploy storage.rules."
                StorageException.ERROR_BUCKET_NOT_FOUND,
                StorageException.ERROR_PROJECT_NOT_FOUND ->
                    "Firebase Storage is not activated for this Firebase project yet. Enable Storage in the Firebase Console and deploy storage.rules."
                else -> e.localizedMessage ?: "Photo upload failed. Check your connection and Firebase Storage setup."
            }
            Result.failure(IllegalStateException(friendly, e))
        } catch (e: Exception) {
            android.util.Log.e(
                "MemoryBridgeStorage",
                "Photo processing or upload failed",
                e
            )
            Result.failure(
                IllegalStateException(
                    e.localizedMessage ?: "Unable to upload photograph right now.",
                    e
                )
            )
        }
    }

    /**
     * Open our copied app-private file URIs directly. ContentResolver is used
     * only for provider-backed content URIs returned by Android document providers.
     */
    private fun openPhotoInputStream(uri: Uri): InputStream? {
        return when (uri.scheme) {
            "file" -> {
                val path = uri.path
                    ?: throw IllegalArgumentException("Selected photo file path is missing.")
                val file = File(path)
                if (!file.isFile || !file.canRead()) {
                    throw IllegalArgumentException(
                        "The app's temporary photo copy is missing or unreadable."
                    )
                }
                FileInputStream(file)
            }
            else -> appContext.contentResolver.openInputStream(uri)
        }
    }

    private fun compressUriToJpegBytes(uri: Uri): ByteArray {
        val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }

        // With inJustDecodeBounds=true, BitmapFactory intentionally returns null after
        // filling outWidth/outHeight. Check that the stream opened separately; do not
        // interpret decodeStream's expected null return as a file-access failure.
        val boundsStream = openPhotoInputStream(uri)
            ?: throw IllegalArgumentException("Unable to open the selected photograph stream.")
        boundsStream.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOptions)
        }

        val rawWidth = boundsOptions.outWidth
        val rawHeight = boundsOptions.outHeight
        if (rawWidth <= 0 || rawHeight <= 0) {
            throw IllegalArgumentException("The selected file is not a valid image.")
        }

        var sampleSize = 1
        val maxSide = max(rawWidth, rawHeight)
        while (maxSide / sampleSize > MAX_DIMENSION_PX * 2) {
            sampleSize *= 2
        }

        val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = openPhotoInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOptions)
        } ?: throw IllegalArgumentException("Android could not decode the selected photograph.")

        val scaledBitmap = scaleBitmapIfNeeded(decoded, MAX_DIMENSION_PX)
        if (scaledBitmap !== decoded) {
            decoded.recycle()
        }

        val output = ByteArrayOutputStream()
        scaledBitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, output)
        scaledBitmap.recycle()
        return output.toByteArray()
    }

    private fun scaleBitmapIfNeeded(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        val longest = max(width, height)
        if (longest <= maxDimension) return bitmap
        val ratio = maxDimension.toFloat() / longest.toFloat()
        val targetW = (width * ratio).roundToInt().coerceAtLeast(1)
        val targetH = (height * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }

    companion object {
        private const val MAX_DIMENSION_PX = 1600
        private const val JPEG_QUALITY = 82
        private const val MAX_IMAGE_BYTES = 5 * 1024 * 1024

        fun isSafePathSegment(segment: String): Boolean {
            val trimmed = segment.trim()
            return trimmed.isNotEmpty() &&
                trimmed.length <= 128 &&
                !trimmed.contains("/") &&
                !trimmed.contains("\\") &&
                !trimmed.contains("..") &&
                !trimmed.contains('\u0000')
        }

        fun isSafeStoragePath(path: String): Boolean {
            val trimmed = path.trim()
            if (trimmed.isEmpty() || trimmed.length > 512) return false
            if (trimmed.startsWith("/") || trimmed.contains("..") || trimmed.contains("\\") || trimmed.contains('\u0000')) {
                return false
            }
            return trimmed.startsWith("patients/") || trimmed.startsWith("profileImages/")
        }
    }
}
