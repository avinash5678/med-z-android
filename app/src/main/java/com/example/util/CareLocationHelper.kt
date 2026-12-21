package com.example.util

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Looper
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume

data class DetectedArea(
    val latitude: Double,
    val longitude: Double,
    val displayLabel: String
)

object IndiaLocationValidator {
    private val pinRegex = Regex("^\\d{6}$")

    fun isValidIndianPin(input: String): Boolean = pinRegex.matches(input.trim())

    fun isValidLocationInput(input: String): Boolean {
        val clean = input.trim()
        if (clean.length < 2) return false
        return if (clean.all { it.isDigit() }) {
            isValidIndianPin(clean)
        } else {
            true
        }
    }

    fun normalizeInput(input: String): String = input.trim().replace(Regex("\\s+"), " ")
}

class CareLocationHelper(context: Context) {
    private val appContext = context.applicationContext

    fun hasLocationPermission(): Boolean {
        val coarse = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val fine = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return coarse || fine
    }

    @SuppressLint("MissingPermission")
    suspend fun detectCurrentArea(): DetectedArea? {
        if (!hasLocationPermission()) return null
        val manager = appContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null

        val bestLast = listOf(
            LocationManager.NETWORK_PROVIDER,
            LocationManager.GPS_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        ).mapNotNull { provider ->
            runCatching { manager.getLastKnownLocation(provider) }.getOrNull()
        }.maxByOrNull { it.time }

        // If last known location is fresh (< 20 min), use it immediately; otherwise request one update
        val location = if (bestLast != null && (System.currentTimeMillis() - bestLast.time) < 20 * 60_000L) {
            bestLast
        } else {
            withTimeoutOrNull(8_000L) {
                requestSingleLocation(manager)
            } ?: bestLast
        } ?: return null

        val label = reverseGeocodeLabel(location.latitude, location.longitude)
            ?: String.format(Locale.US, "%.3f, %.3f", location.latitude, location.longitude)
        return DetectedArea(
            latitude = location.latitude,
            longitude = location.longitude,
            displayLabel = label
        )
    }

    @SuppressLint("MissingPermission")
    private suspend fun requestSingleLocation(manager: LocationManager): Location? =
        suspendCancellableCoroutine { cont ->
            val provider = when {
                runCatching { manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) }.getOrDefault(false) ->
                    LocationManager.NETWORK_PROVIDER
                runCatching { manager.isProviderEnabled(LocationManager.GPS_PROVIDER) }.getOrDefault(false) ->
                    LocationManager.GPS_PROVIDER
                else -> {
                    cont.resume(null)
                    return@suspendCancellableCoroutine
                }
            }

            val listener = object : LocationListener {
                override fun onLocationChanged(location: Location) {
                    runCatching { manager.removeUpdates(this) }
                    if (cont.isActive) cont.resume(location)
                }
                @Deprecated("Deprecated in Java")
                override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
                override fun onProviderEnabled(provider: String) = Unit
                override fun onProviderDisabled(provider: String) {
                    runCatching { manager.removeUpdates(this) }
                    if (cont.isActive) cont.resume(null)
                }
            }

            try {
                manager.requestLocationUpdates(provider, 0L, 0f, listener, Looper.getMainLooper())
            } catch (_: Exception) {
                if (cont.isActive) cont.resume(null)
            }

            cont.invokeOnCancellation {
                runCatching { manager.removeUpdates(listener) }
            }
        }

    private suspend fun reverseGeocodeLabel(lat: Double, lng: Double): String? =
        withContext(Dispatchers.IO) {
            if (!Geocoder.isPresent()) return@withContext null
            val geocoder = Geocoder(appContext, Locale.forLanguageTag("en-IN"))
            val address: Address? = try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    suspendCancellableCoroutine { cont ->
                        geocoder.getFromLocation(lat, lng, 1) { list ->
                            if (cont.isActive) cont.resume(list.firstOrNull())
                        }
                    }
                } else {
                    @Suppress("DEPRECATION")
                    geocoder.getFromLocation(lat, lng, 1)?.firstOrNull()
                }
            } catch (_: Exception) {
                null
            }
            val resolved = address ?: return@withContext null

            val sub = resolved.subLocality?.takeIf { it.isNotBlank() }
            val city = resolved.locality?.takeIf { it.isNotBlank() }
                ?: resolved.subAdminArea?.takeIf { it.isNotBlank() }
                ?: resolved.adminArea?.takeIf { it.isNotBlank() }
            val pin = resolved.postalCode?.takeIf { it.isNotBlank() }

            listOfNotNull(sub, city).distinct().joinToString(", ")
                .ifBlank { pin ?: resolved.getAddressLine(0)?.take(40).orEmpty() }
                .takeIf { it.isNotBlank() }
        }
}
