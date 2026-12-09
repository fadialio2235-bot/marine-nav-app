package com.marine.navapp.location

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

data class MarineLocationData(
    val latitude: Double,
    val longitude: Double,
    val speedKnots: Double,
    val courseDegrees: Float,
    val accuracyMeters: Float,
    val timestampMillis: Long
)

class LocationTracker(private val context: Context) {
    private val locationManager =
        context.getSystemService(Context.LOCATION_SERVICE) as LocationManager

    @SuppressLint("MissingPermission")
    fun observeLocation(
        minTimeMs: Long = 1000L,
        minDistanceMeters: Float = 1f
    ): Flow<MarineLocationData> = callbackFlow {
        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                val speedKnots = (location.speed * 1.943844).coerceAtLeast(0.0)
                val course = if (location.hasBearing()) location.bearing else 0f

                trySend(
                    MarineLocationData(
                        latitude = location.latitude,
                        longitude = location.longitude,
                        speedKnots = speedKnots,
                        courseDegrees = course,
                        accuracyMeters = location.accuracy,
                        timestampMillis = location.time
                    )
                )
            }

            override fun onProviderEnabled(provider: String) {}
            override fun onProviderDisabled(provider: String) {}
            @Deprecated("Deprecated in Android")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
        }

        val hasGps = locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)
        val hasNetwork = locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)

        if (hasGps) {
            locationManager.requestLocationUpdates(
                LocationManager.GPS_PROVIDER,
                minTimeMs,
                minDistanceMeters,
                listener
            )
        }
        if (hasNetwork) {
            locationManager.requestLocationUpdates(
                LocationManager.NETWORK_PROVIDER,
                minTimeMs * 2,
                minDistanceMeters * 2,
                listener
            )
        }

        awaitClose {
            locationManager.removeUpdates(listener)
        }
    }
}
