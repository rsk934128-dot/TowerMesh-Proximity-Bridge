package com.example.core

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.GnssStatus
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Looper
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class SatelliteInfo(
    val svid: Int,
    val constellation: String,
    val cn0DbHz: Float,
    val elevationDeg: Float,
    val azimuthDeg: Float,
    val usedInFix: Boolean,
    val hasEphemeris: Boolean = false,
    val hasAlmanac: Boolean = false
)

data class GnssSummary(
    val totalSatellites: Int = 0,
    val usedInFixCount: Int = 0,
    val averageCn0DbHz: Float = 0f,
    val constellationCounts: Map<String, Int> = emptyMap()
)

data class GnssSnapshot(
    val isListening: Boolean = false,
    val isGpsEnabled: Boolean = false,
    val hasPermission: Boolean = false,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val altitudeMeters: Double? = null,
    val accuracyMeters: Float? = null,
    val speedMps: Float? = null,
    val fixTimestamp: Long? = null,
    val totalSatellites: Int = 0,
    val usedInFixCount: Int = 0,
    val averageCn0DbHz: Float = 0f,
    val constellationCounts: Map<String, Int> = emptyMap(),
    val satellites: List<SatelliteInfo> = emptyList(),
    val statusMessage: String? = null
) {
    val hasFix: Boolean get() = latitude != null && longitude != null
}

/**
 * Real hardware GPS location & GNSS satellite monitor using LocationManager and GnssStatus.Callback.
 * Works completely offline (zero SIM, zero internet) on API 24+.
 */
class GnssSatelliteMonitor(context: Context) {
    private val appContext = context.applicationContext
    private val locationManager =
        appContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager

    private val _snapshot = MutableStateFlow(buildInitialSnapshot())
    val snapshot: StateFlow<GnssSnapshot> = _snapshot.asStateFlow()

    private var isRegistered = false

    private val gnssCallback = object : GnssStatus.Callback() {
        override fun onStarted() {
            _snapshot.value = _snapshot.value.copy(
                isListening = true,
                isGpsEnabled = isGpsProviderEnabled(),
                statusMessage = null
            )
        }

        override fun onStopped() {
            _snapshot.value = _snapshot.value.copy(isListening = false)
        }

        override fun onSatelliteStatusChanged(status: GnssStatus) {
            val list = buildList {
                for (i in 0 until status.satelliteCount) {
                    add(
                        SatelliteInfo(
                            svid = status.getSvid(i),
                            constellation = constellationName(status.getConstellationType(i)),
                            cn0DbHz = status.getCn0DbHz(i),
                            elevationDeg = status.getElevationDegrees(i),
                            azimuthDeg = status.getAzimuthDegrees(i),
                            usedInFix = status.usedInFix(i),
                            hasEphemeris = status.hasEphemerisData(i),
                            hasAlmanac = status.hasAlmanacData(i)
                        )
                    )
                }
            }.sortedWith(
                compareByDescending<SatelliteInfo> { it.usedInFix }
                    .thenByDescending { it.cn0DbHz }
            )
            val summary = summarize(list)
            _snapshot.value = _snapshot.value.copy(
                isListening = true,
                isGpsEnabled = isGpsProviderEnabled(),
                totalSatellites = summary.totalSatellites,
                usedInFixCount = summary.usedInFixCount,
                averageCn0DbHz = summary.averageCn0DbHz,
                constellationCounts = summary.constellationCounts,
                satellites = list,
                statusMessage = null
            )
        }
    }

    private val locationListener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            applyLocation(location)
        }

        override fun onProviderEnabled(provider: String) {
            _snapshot.value = _snapshot.value.copy(
                isGpsEnabled = isGpsProviderEnabled(),
                statusMessage = null
            )
        }

        override fun onProviderDisabled(provider: String) {
            _snapshot.value = _snapshot.value.copy(isGpsEnabled = isGpsProviderEnabled())
        }

        @Deprecated("Deprecated in Java")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {
            // Required for API < 29 compatibility
        }
    }

    fun hasFineLocationPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun isGpsProviderEnabled(): Boolean {
        return try {
            locationManager?.isProviderEnabled(LocationManager.GPS_PROVIDER) == true
        } catch (_: Exception) {
            false
        }
    }

    private fun buildInitialSnapshot(): GnssSnapshot {
        return GnssSnapshot(
            isListening = false,
            isGpsEnabled = isGpsProviderEnabled(),
            hasPermission = hasFineLocationPermission()
        )
    }

    fun refreshPermissionState() {
        _snapshot.value = _snapshot.value.copy(
            hasPermission = hasFineLocationPermission(),
            isGpsEnabled = isGpsProviderEnabled()
        )
    }

    @SuppressLint("MissingPermission")
    fun start() {
        val hasPerm = hasFineLocationPermission()
        val gpsEnabled = isGpsProviderEnabled()
        if (!hasPerm) {
            _snapshot.value = _snapshot.value.copy(
                isListening = false,
                hasPermission = false,
                isGpsEnabled = gpsEnabled,
                statusMessage = "Fine location permission required for GPS satellites"
            )
            return
        }
        val lm = locationManager ?: run {
            _snapshot.value = _snapshot.value.copy(
                isListening = false,
                hasPermission = true,
                isGpsEnabled = false,
                statusMessage = "Location service unavailable on this device"
            )
            return
        }
        if (isRegistered) return

        // Show last cached GPS fix immediately while waiting for fresh lock
        try {
            val cached = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                ?: lm.getLastKnownLocation(LocationManager.PASSIVE_PROVIDER)
            if (cached != null) applyLocation(cached)
        } catch (_: SecurityException) {
        } catch (_: Exception) {
        }

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                lm.registerGnssStatusCallback(ContextCompat.getMainExecutor(appContext), gnssCallback)
            } else {
                @Suppress("DEPRECATION")
                lm.registerGnssStatusCallback(gnssCallback)
            }
            if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                lm.requestLocationUpdates(
                    LocationManager.GPS_PROVIDER,
                    2_000L,
                    0f,
                    locationListener,
                    Looper.getMainLooper()
                )
            }
            isRegistered = true
            _snapshot.value = _snapshot.value.copy(
                isListening = true,
                hasPermission = true,
                isGpsEnabled = gpsEnabled,
                statusMessage = if (gpsEnabled) null else "Turn on device GPS / Location for satellite lock"
            )
        } catch (se: SecurityException) {
            _snapshot.value = _snapshot.value.copy(
                isListening = false,
                hasPermission = false,
                statusMessage = se.localizedMessage
            )
        } catch (e: Exception) {
            _snapshot.value = _snapshot.value.copy(
                isListening = false,
                statusMessage = e.localizedMessage ?: "Unable to start GNSS monitor"
            )
        }
    }

    fun stop() {
        val lm = locationManager
        if (lm != null && isRegistered) {
            try {
                lm.unregisterGnssStatusCallback(gnssCallback)
            } catch (_: Exception) {
            }
            try {
                lm.removeUpdates(locationListener)
            } catch (_: Exception) {
            }
        }
        isRegistered = false
        _snapshot.value = _snapshot.value.copy(isListening = false)
    }

    private fun applyLocation(location: Location) {
        _snapshot.value = _snapshot.value.copy(
            latitude = location.latitude,
            longitude = location.longitude,
            altitudeMeters = if (location.hasAltitude()) location.altitude else null,
            accuracyMeters = if (location.hasAccuracy()) location.accuracy else null,
            speedMps = if (location.hasSpeed()) location.speed else null,
            fixTimestamp = location.time.takeIf { it > 0L } ?: System.currentTimeMillis()
        )
    }

    companion object {
        fun constellationName(type: Int): String = when (type) {
            GnssStatus.CONSTELLATION_GPS -> "GPS"
            GnssStatus.CONSTELLATION_GLONASS -> "GLONASS"
            GnssStatus.CONSTELLATION_GALILEO -> "GALILEO"
            GnssStatus.CONSTELLATION_BEIDOU -> "BEIDOU"
            GnssStatus.CONSTELLATION_QZSS -> "QZSS"
            GnssStatus.CONSTELLATION_SBAS -> "SBAS"
            GnssStatus.CONSTELLATION_IRNSS -> "IRNSS"
            else -> "OTHER"
        }

        fun signalQualityLabel(cn0DbHz: Float): String = when {
            cn0DbHz >= 38f -> "STRONG"
            cn0DbHz >= 28f -> "GOOD"
            cn0DbHz >= 18f -> "FAIR"
            else -> "WEAK"
        }

        fun summarize(satellites: List<SatelliteInfo>): GnssSummary {
            if (satellites.isEmpty()) return GnssSummary()
            val usedCount = satellites.count { it.usedInFix }
            val validCn0 = satellites.map { it.cn0DbHz }.filter { it > 0f }
            val avg = if (validCn0.isNotEmpty()) validCn0.average().toFloat() else 0f
            val counts = satellites.groupingBy { it.constellation }.eachCount()
            return GnssSummary(
                totalSatellites = satellites.size,
                usedInFixCount = usedCount,
                averageCn0DbHz = avg,
                constellationCounts = counts
            )
        }
    }
}
