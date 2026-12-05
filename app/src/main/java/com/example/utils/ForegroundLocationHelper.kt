package com.example.utils

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.data.model.CapturedLocation
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume

/**
 * Consent-based foreground-only one-shot location helper.
 * Never tracks location in the background and never blocks SOS if GPS or permissions are unavailable.
 */
object ForegroundLocationHelper {

    fun hasForegroundLocationPermission(context: Context): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    @SuppressLint("MissingPermission")
    suspend fun captureCurrentLocationOnce(
        context: Context,
        timeoutMs: Long = 6_000L
    ): CapturedLocation? {
        if (!hasForegroundLocationPermission(context)) return null

        val location = withTimeoutOrNull(timeoutMs) {
            runCatching {
                val client = LocationServices.getFusedLocationProviderClient(context)
                val tokenSource = CancellationTokenSource()
                val fresh = suspendCancellableCoroutine<Location?> { cont ->
                    cont.invokeOnCancellation { tokenSource.cancel() }
                    client.getCurrentLocation(
                        Priority.PRIORITY_BALANCED_POWER_ACCURACY,
                        tokenSource.token
                    ).addOnSuccessListener { loc ->
                        if (cont.isActive) cont.resume(loc)
                    }.addOnFailureListener {
                        if (cont.isActive) cont.resume(null)
                    }
                }
                fresh ?: suspendCancellableCoroutine<Location?> { cont ->
                    client.lastLocation
                        .addOnSuccessListener { loc ->
                            if (cont.isActive) cont.resume(loc)
                        }
                        .addOnFailureListener {
                            if (cont.isActive) cont.resume(null)
                        }
                }
            }.getOrNull()
        } ?: return null

        val addressText = reverseGeocodeOrFallback(context, location.latitude, location.longitude)
        return CapturedLocation(
            latitude = location.latitude,
            longitude = location.longitude,
            address = addressText
        )
    }

    private suspend fun reverseGeocodeOrFallback(
        context: Context,
        latitude: Double,
        longitude: Double
    ): String = withContext(Dispatchers.IO) {
        val fallback = "Coordinates: %.5f, %.5f".format(Locale.US, latitude, longitude)
        if (!Geocoder.isPresent()) return@withContext fallback

        runCatching {
            val geocoder = Geocoder(context, Locale.getDefault())
            val addressLine = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                suspendCancellableCoroutine<String?> { cont ->
                    geocoder.getFromLocation(latitude, longitude, 1) { list ->
                        val line = list.firstOrNull()?.getAddressLine(0)
                        if (cont.isActive) cont.resume(line)
                    }
                }
            } else {
                @Suppress("DEPRECATION")
                geocoder.getFromLocation(latitude, longitude, 1)?.firstOrNull()?.getAddressLine(0)
            }
            addressLine?.take(240)?.takeIf { it.isNotBlank() } ?: fallback
        }.getOrDefault(fallback)
    }
}
