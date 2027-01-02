package com.myperfectoutfit.data.location

import android.annotation.SuppressLint
import android.content.Context
import android.location.Geocoder
import android.os.Build
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.*
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

@Singleton
class OneShotLocationDataSource @Inject constructor(
    @param:ApplicationContext private val context: Context
) {
    private val fusedLocationClient = LocationServices.getFusedLocationProviderClient(context)

    @SuppressLint("MissingPermission")
    suspend fun getCurrentCity(): SavedCity? = withContext(Dispatchers.IO) {
        try {
            var location: android.location.Location? = null
            try {
                location = suspendCancellableCoroutine { continuation ->
                    fusedLocationClient.getCurrentLocation(
                        Priority.PRIORITY_BALANCED_POWER_ACCURACY,
                        CancellationTokenSource().token
                    ).addOnSuccessListener { loc ->
                        continuation.resume(loc)
                    }.addOnFailureListener {
                        continuation.resume(null)
                    }
                }
            } catch (_: Exception) {}

            // Fallback to lastLocation if getCurrentLocation returns null (very common in emulators)
            if (location == null) {
                try {
                    location = fusedLocationClient.lastLocation.await()
                } catch (_: Exception) {}
            }

            if (location == null) return@withContext null

            val geocoder = Geocoder(context, Locale.getDefault())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                var resolvedCity: SavedCity? = null
                geocoder.getFromLocation(location.latitude, location.longitude, 1) { addresses ->
                    if (addresses.isNotEmpty()) {
                        val addr = addresses[0]
                        val label = addr.locality ?: addr.subAdminArea ?: addr.adminArea ?: "Ubicación GPS"
                        resolvedCity = SavedCity(
                            label = label,
                            countryCode = addr.countryCode,
                            lat = location.latitude,
                            lon = location.longitude
                        )
                    }
                }
                delay(600)
                resolvedCity ?: SavedCity(
                    label = "GPS (${String.format(Locale.getDefault(), "%.2f", location.latitude)}, ${String.format(Locale.getDefault(), "%.2f", location.longitude)})",
                    lat = location.latitude,
                    lon = location.longitude
                )
            } else {
                @Suppress("DEPRECATION")
                val addresses = geocoder.getFromLocation(location.latitude, location.longitude, 1)
                if (!addresses.isNullOrEmpty()) {
                    val addr = addresses[0]
                    val label = addr.locality ?: addr.subAdminArea ?: addr.adminArea ?: "Ubicación GPS"
                    SavedCity(
                        label = label,
                        countryCode = addr.countryCode,
                    lat = location.latitude,
                    lon = location.longitude
                )
            } else {
                SavedCity(
                    label = "GPS (${String.format(Locale.getDefault(), "%.2f", location.latitude)}, ${String.format(Locale.getDefault(), "%.2f", location.longitude)})",
                    lat = location.latitude,
                    lon = location.longitude
                )
            }
            }
        } catch (_: Exception) {
            null
        }
    }
}
