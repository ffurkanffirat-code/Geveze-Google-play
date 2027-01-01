package com.example.data

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Looper
import androidx.core.content.ContextCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.launch
import java.util.Locale

class LocationTracker(private val context: Context) {

    private val fusedClient: FusedLocationProviderClient =
        LocationServices.getFusedLocationProviderClient(context)
    private val locationManager =
        context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _telemetry = MutableStateFlow(GpsTelemetry(permissionGranted = hasLocationPermission()))
    val telemetry: StateFlow<GpsTelemetry> = _telemetry.asStateFlow()

    private var isTracking = false
    private val trackingHolders = linkedSetOf<String>()
    private var lastGeocodeTime = 0L
    private var lastDistanceLocation: Location? = null

    companion object {
        const val HOLDER_PHONE = "phone"
        const val HOLDER_AUTO = "auto"
        const val HOLDER_DRIVE = "drive"
    }

    private val fusedCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            result.lastLocation?.let { handleNewLocation(it) }
        }
    }

    private val fallbackListener = LocationListener { location ->
        handleNewLocation(location)
    }

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context, android.Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context, android.Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    fun isGpsProviderEnabled(): Boolean {
        return locationManager?.let {
            runCatching {
                it.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                    it.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
            }.getOrDefault(false)
        } ?: false
    }

    @SuppressLint("MissingPermission")
    fun startTracking(holder: String = HOLDER_PHONE) {
        trackingHolders.add(holder)
        val granted = hasLocationPermission()
        val enabled = isGpsProviderEnabled()
        _telemetry.update { it.copy(permissionGranted = granted, gpsEnabled = enabled) }
        if (!granted || isTracking) return
        isTracking = true

        // Grab last known location immediately for snappy initial map centering
        runCatching {
            fusedClient.lastLocation.addOnSuccessListener { loc ->
                if (loc != null) handleNewLocation(loc)
            }
        }

        // High-accuracy Fused Location updates (1 Hz automotive speedometer feel)
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1000L)
            .setMinUpdateIntervalMillis(500L)
            .setWaitForAccurateLocation(false)
            .build()

        runCatching {
            fusedClient.requestLocationUpdates(request, fusedCallback, Looper.getMainLooper())
        }.onFailure {
            // Fallback directly to GPS_PROVIDER when Play Services is unavailable
            runCatching {
                locationManager?.requestLocationUpdates(
                    LocationManager.GPS_PROVIDER,
                    1000L,
                    0.5f,
                    fallbackListener,
                    Looper.getMainLooper(),
                )
            }
        }
    }

    fun hasHolder(holder: String): Boolean = holder in trackingHolders

    suspend fun awaitCoordinates(timeoutMs: Long? = 10_000L): Pair<Double, Double>? {
        telemetry.value.let { current ->
            val lat = current.latitude
            val lon = current.longitude
            if (lat != null && lon != null) return lat to lon
        }
        val awaitFix: suspend () -> Pair<Double, Double> = {
            val fix = telemetry.first { it.latitude != null && it.longitude != null }
            fix.latitude!! to fix.longitude!!
        }
        // A null timeout keeps an external route waiting through the permission prompt and a cold GPS fix.
        return if (timeoutMs == null) awaitFix() else withTimeoutOrNull(timeoutMs) { awaitFix() }
    }

    fun stopTracking(holder: String = HOLDER_PHONE) {
        trackingHolders.remove(holder)
        if (trackingHolders.isNotEmpty() || !isTracking) return
        isTracking = false
        runCatching { fusedClient.removeLocationUpdates(fusedCallback) }
        runCatching { locationManager?.removeUpdates(fallbackListener) }
    }

    fun resetMaxSpeed() {
        _telemetry.update { it.copy(maxSpeedKmh = it.speedKmh) }
    }

    fun resetTripDistance() {
        lastDistanceLocation = null
        _telemetry.update { it.copy(tripDistanceKm = 0f) }
    }

    private fun handleNewLocation(location: Location) {
        val speedMs = if (location.hasSpeed()) location.speed.coerceAtLeast(0f) else 0f
        // Suppress tiny GPS drift noise below 1.2 km/h when stationary
        val rawKmh = speedMs * 3.6f
        val smoothedKmh = if (rawKmh < 1.2f) 0f else rawKmh
        val hasHeading = location.hasBearing() || _telemetry.value.hasHeading
        val heading = if (location.hasBearing()) location.bearing else _telemetry.value.headingDeg
        val accuracy = if (location.hasAccuracy()) location.accuracy else null
        val altitude = if (location.hasAltitude()) location.altitude else _telemetry.value.altitudeMeters

        var deltaKm = 0f
        val prevLoc = lastDistanceLocation
        if (prevLoc != null) {
            val result = FloatArray(1)
            Location.distanceBetween(
                prevLoc.latitude,
                prevLoc.longitude,
                location.latitude,
                location.longitude,
                result,
            )
            val distM = result[0]
            // Reject stationary GPS jitter (< 3m) and impossible jumps (> 600m per update)
            if (distM in 3f..600f && (accuracy == null || accuracy < 65f)) {
                deltaKm = distM / 1000f
                lastDistanceLocation = location
            } else if (distM > 600f) {
                lastDistanceLocation = location
            }
        } else {
            lastDistanceLocation = location
        }

        _telemetry.update { current ->
            current.copy(
                latitude = location.latitude,
                longitude = location.longitude,
                speedKmh = smoothedKmh,
                maxSpeedKmh = maxOf(current.maxSpeedKmh, smoothedKmh),
                tripDistanceKm = current.tripDistanceKm + deltaKm,
                headingDeg = heading,
                hasHeading = hasHeading,
                accuracyMeters = accuracy,
                altitudeMeters = altitude,
                hasFix = true,
                permissionGranted = true,
                gpsEnabled = true,
                lastUpdateMillis = System.currentTimeMillis(),
            )
        }

        val now = System.currentTimeMillis()
        if (now - lastGeocodeTime > 20_000L) {
            lastGeocodeTime = now
            reverseGeocode(location.latitude, location.longitude)
        }
    }

    private fun reverseGeocode(lat: Double, lon: Double) {
        if (!Geocoder.isPresent()) return
        scope.launch {
            runCatching {
                val geocoder = Geocoder(context, Locale.forLanguageTag("tr-TR"))
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    geocoder.getFromLocation(lat, lon, 1) { addresses ->
                        val addr = addresses.firstOrNull()
                        val label = listOfNotNull(addr?.subAdminArea, addr?.adminArea)
                            .distinct()
                            .joinToString(", ")
                            .ifBlank { addr?.locality }
                        if (!label.isNullOrBlank()) {
                            _telemetry.update { it.copy(locationLabel = label) }
                        }
                    }
                } else {
                    @Suppress("DEPRECATION")
                    val addr = geocoder.getFromLocation(lat, lon, 1)?.firstOrNull()
                    val label = listOfNotNull(addr?.subAdminArea, addr?.adminArea)
                        .distinct()
                        .joinToString(", ")
                        .ifBlank { addr?.locality }
                    if (!label.isNullOrBlank()) {
                        _telemetry.update { it.copy(locationLabel = label) }
                    }
                }
            }
        }
    }
}
