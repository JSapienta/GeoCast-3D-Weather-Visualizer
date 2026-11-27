package com.example.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.model.LocationInfo
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

class DeviceLocationHelper(private val context: Context) {

    private val fusedClient = LocationServices.getFusedLocationProviderClient(context)
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .callTimeout(6, TimeUnit.SECONDS)
        .build()

    fun hasLocationPermission(): Boolean {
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
    suspend fun getCurrentLocationInfo(): Result<LocationInfo> = withContext(Dispatchers.IO) {
        if (!hasLocationPermission()) {
            return@withContext Result.failure(
                SecurityException("Location permission is required to check your current weather.")
            )
        }

        val location = withTimeoutOrNull(8_000L) {
            fetchCurrentOrLastLocation()
        }

        if (location == null) {
            return@withContext Result.failure(
                IllegalStateException("Could not determine your GPS location. Ensure device location is enabled.")
            )
        }

        val (city, country) = reverseGeocode(location.latitude, location.longitude)
        val displayCity = city.ifBlank { "My Area" }
        val displayCountry = country.ifBlank { "Current Location" }

        Result.success(
            LocationInfo(
                name = displayCity,
                country = displayCountry,
                latitude = location.latitude,
                longitude = location.longitude,
                landmarkClusterDescription = "Real-time atmospheric street scene around $displayCity",
                iconicLandmarks = listOf("$displayCity Center", "Nearby Streets", "Local Skyline"),
                fallbackDrawableRes = null,
                isCurrentLocation = true
            )
        )
    }

    @SuppressLint("MissingPermission")
    private suspend fun fetchCurrentOrLastLocation(): Location? {
        val current = suspendCancellableCoroutine<Location?> { cont ->
            val cts = CancellationTokenSource()
            cont.invokeOnCancellation { cts.cancel() }
            fusedClient.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, cts.token)
                .addOnSuccessListener { loc ->
                    if (cont.isActive) cont.resume(loc)
                }
                .addOnFailureListener { e ->
                    Log.w("DeviceLocation", "getCurrentLocation failed: ${e.message}")
                    if (cont.isActive) cont.resume(null)
                }
        }
        if (current != null) return current

        return suspendCancellableCoroutine { cont ->
            fusedClient.lastLocation
                .addOnSuccessListener { loc ->
                    if (cont.isActive) cont.resume(loc)
                }
                .addOnFailureListener {
                    if (cont.isActive) cont.resume(null)
                }
        }
    }

    private suspend fun reverseGeocode(lat: Double, lon: Double): Pair<String, String> {
        // 1. Try Android Geocoder first
        val androidGeo = try {
            if (Geocoder.isPresent()) {
                val geocoder = Geocoder(context, Locale.getDefault())
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    withTimeoutOrNull(3_000L) {
                        suspendCancellableCoroutine<Address?> { cont ->
                            geocoder.getFromLocation(
                                lat,
                                lon,
                                1,
                                object : Geocoder.GeocodeListener {
                                    override fun onGeocode(addresses: MutableList<Address>) {
                                        if (cont.isActive) cont.resume(addresses.firstOrNull())
                                    }

                                    override fun onError(errorMessage: String?) {
                                        if (cont.isActive) cont.resume(null)
                                    }
                                }
                            )
                        }
                    }
                } else {
                    @Suppress("DEPRECATION")
                    geocoder.getFromLocation(lat, lon, 1)?.firstOrNull()
                }
            } else null
        } catch (e: Exception) {
            Log.w("DeviceLocation", "Android Geocoder error: ${e.message}")
            null
        }

        if (androidGeo != null) {
            val city = androidGeo.locality
                ?: androidGeo.subAdminArea
                ?: androidGeo.adminArea
                ?: ""
            val country = androidGeo.countryName ?: androidGeo.countryCode ?: ""
            if (city.isNotBlank()) {
                return city to country
            }
        }

        // 2. Fallback to BigDataCloud free client reverse-geocode endpoint
        return try {
            val url = "https://api.bigdatacloud.net/data/reverse-geocode-client?latitude=$lat&longitude=$lon&localityLanguage=en"
            val request = Request.Builder().url(url).build()
            httpClient.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val json = JSONObject(response.body?.string() ?: "{}")
                    val city = json.optString("city", "")
                        .ifBlank { json.optString("locality", "") }
                        .ifBlank { json.optString("principalSubdivision", "") }
                    val country = json.optString("countryName", "")
                        .ifBlank { json.optString("countryCode", "") }
                    city to country
                } else {
                    "" to ""
                }
            }
        } catch (e: Exception) {
            Log.w("DeviceLocation", "Reverse geocode HTTP fallback failed: ${e.message}")
            "" to ""
        }
    }
}
