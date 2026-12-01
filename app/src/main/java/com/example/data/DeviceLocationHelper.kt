package com.example.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import com.example.model.LocationInfo
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Request
import org.json.JSONObject
import java.util.Locale
import kotlin.coroutines.resume

class LocationDisabledException(message: String) : IllegalStateException(message)

/**
 * Multi-tier device location resolver that works across Google Play Services FusedLocation,
 * native Android LocationManager (GPS + Cellular/Wi-Fi Network provider), and multi-source
 * reverse geocoding so any Android phone gets its real-time location reliably.
 */
class DeviceLocationHelper(private val context: Context) {

    private val appContext = context.applicationContext
    private val fusedClient by lazy { LocationServices.getFusedLocationProviderClient(appContext) }
    private val locationManager by lazy {
        appContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
    }

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    fun hasFineLocationPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun isDeviceLocationEnabled(): Boolean {
        val lm = locationManager ?: return false
        return runCatching { LocationManagerCompat.isLocationEnabled(lm) }.getOrDefault(false)
    }

    @SuppressLint("MissingPermission")
    suspend fun getCurrentLocationInfo(): Result<LocationInfo> = withContext(Dispatchers.IO) {
        if (!hasLocationPermission()) {
            return@withContext Result.failure(
                SecurityException("Location permission is required to check weather at your current spot.")
            )
        }

        if (!isDeviceLocationEnabled()) {
            return@withContext Result.failure(
                LocationDisabledException("Device Location is turned off. Turn on Location to view your real-time spot.")
            )
        }

        val location = withTimeoutOrNull(10_000L) {
            resolveBestLocation()
        } ?: getBestLastKnownSystemLocation()

        if (location == null) {
            return@withContext Result.failure(
                IllegalStateException("Could not acquire GPS/network fix yet. Move near a window or check mobile/Wi-Fi location.")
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
    private suspend fun resolveBestLocation(): Location? {
        val priority = if (hasFineLocationPermission()) {
            Priority.PRIORITY_HIGH_ACCURACY
        } else {
            Priority.PRIORITY_BALANCED_POWER_ACCURACY
        }

        // 1. Try FusedLocationProviderClient current location (short 5.5s window)
        val fusedCurrent = withTimeoutOrNull(5_500L) {
            suspendCancellableCoroutine<Location?> { cont ->
                val cts = CancellationTokenSource()
                cont.invokeOnCancellation { cts.cancel() }
                try {
                    fusedClient.getCurrentLocation(priority, cts.token)
                        .addOnSuccessListener { loc ->
                            if (cont.isActive) cont.resume(loc)
                        }
                        .addOnFailureListener { e ->
                            Log.w("DeviceLocation", "Fused getCurrentLocation failed: ${e.message}")
                            if (cont.isActive) cont.resume(null)
                        }
                } catch (e: Exception) {
                    Log.w("DeviceLocation", "Fused client unavailable: ${e.message}")
                    if (cont.isActive) cont.resume(null)
                }
            }
        }
        if (fusedCurrent != null) return fusedCurrent

        // 2. Try Fused lastLocation if reasonably fresh (< 15 min)
        val fusedLast = withTimeoutOrNull(1_500L) {
            suspendCancellableCoroutine<Location?> { cont ->
                try {
                    fusedClient.lastLocation
                        .addOnSuccessListener { loc -> if (cont.isActive) cont.resume(loc) }
                        .addOnFailureListener { if (cont.isActive) cont.resume(null) }
                } catch (_: Exception) {
                    if (cont.isActive) cont.resume(null)
                }
            }
        }
        if (fusedLast != null && isRecentEnough(fusedLast)) return fusedLast

        // 3. Fallback to Android LocationManager active request (works on devices without Play Services)
        val systemCurrent = requestSystemCurrentLocation()
        if (systemCurrent != null) return systemCurrent

        // 4. Finally accept any available last-known location (Fused or System)
        return fusedLast ?: getBestLastKnownSystemLocation()
    }

    private fun isRecentEnough(location: Location): Boolean {
        val ageMs = System.currentTimeMillis() - location.time
        return ageMs in 0..15 * 60 * 1000L
    }

    @SuppressLint("MissingPermission")
    private suspend fun requestSystemCurrentLocation(): Location? {
        val lm = locationManager ?: return null
        val provider = when {
            hasFineLocationPermission() && runCatching { lm.isProviderEnabled(LocationManager.GPS_PROVIDER) }.getOrDefault(false) ->
                LocationManager.GPS_PROVIDER
            runCatching { lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) }.getOrDefault(false) ->
                LocationManager.NETWORK_PROVIDER
            else -> return null
        }

        return withTimeoutOrNull(4_000L) {
            suspendCancellableCoroutine { cont ->
                val signal = CancellationSignal()
                cont.invokeOnCancellation { signal.cancel() }
                try {
                    LocationManagerCompat.getCurrentLocation(
                        lm,
                        provider,
                        signal,
                        ContextCompat.getMainExecutor(appContext)
                    ) { loc ->
                        if (cont.isActive) cont.resume(loc)
                    }
                } catch (e: Exception) {
                    Log.w("DeviceLocation", "LocationManagerCompat.getCurrentLocation failed: ${e.message}")
                    if (cont.isActive) cont.resume(null)
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun getBestLastKnownSystemLocation(): Location? {
        val lm = locationManager ?: return null
        val providers = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        )
        var best: Location? = null
        for (provider in providers) {
            val candidate = runCatching { lm.getLastKnownLocation(provider) }.getOrNull() ?: continue
            if (best == null || candidate.time > best.time) {
                best = candidate
            }
        }
        return best
    }

    private suspend fun reverseGeocode(lat: Double, lon: Double): Pair<String, String> {
        // 1. Try Android platform Geocoder first
        val androidGeo = try {
            if (Geocoder.isPresent()) {
                val geocoder = Geocoder(appContext, Locale.getDefault())
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    withTimeoutOrNull(2_500L) {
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
                ?: androidGeo.subLocality
                ?: androidGeo.subAdminArea
                ?: androidGeo.adminArea
                ?: ""
            val country = androidGeo.countryName ?: androidGeo.countryCode ?: ""
            if (city.isNotBlank()) {
                return city to country
            }
        }

        // 2. Fallback to BigDataCloud free reverse-geocode endpoint
        try {
            val url = "https://api.bigdatacloud.net/data/reverse-geocode-client?latitude=$lat&longitude=$lon&localityLanguage=en"
            val request = Request.Builder().url(url).build()
            HttpClientProvider.weatherClient.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val json = JSONObject(response.body?.string() ?: "{}")
                    val city = json.optString("city", "")
                        .ifBlank { json.optString("locality", "") }
                        .ifBlank { json.optString("principalSubdivision", "") }
                    val country = json.optString("countryName", "")
                        .ifBlank { json.optString("countryCode", "") }
                    if (city.isNotBlank()) return city to country
                }
            }
        } catch (e: Exception) {
            Log.w("DeviceLocation", "BigDataCloud reverse geocode failed: ${e.message}")
        }

        // 3. Final fallback to OpenStreetMap Nominatim reverse geocoding
        return try {
            val url = "https://nominatim.openstreetmap.org/reverse?format=jsonv2&lat=$lat&lon=$lon&zoom=12"
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "WeatherVisualizerAndroid/1.0")
                .build()
            HttpClientProvider.weatherClient.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val json = JSONObject(response.body?.string() ?: "{}")
                    val address = json.optJSONObject("address")
                    val city = address?.optString("city", "").orEmpty()
                        .ifBlank { address?.optString("town", "").orEmpty() }
                        .ifBlank { address?.optString("village", "").orEmpty() }
                        .ifBlank { address?.optString("suburb", "").orEmpty() }
                        .ifBlank { address?.optString("county", "").orEmpty() }
                    val country = address?.optString("country", "").orEmpty()
                    city to country
                } else {
                    "" to ""
                }
            }
        } catch (e: Exception) {
            Log.w("DeviceLocation", "Nominatim reverse geocode failed: ${e.message}")
            "" to ""
        }
    }
}
