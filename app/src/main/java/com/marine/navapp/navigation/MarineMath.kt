package com.marine.navapp.navigation

import android.location.Location
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

object MarineMath {
    private const val METERS_PER_NAUTICAL_MILE = 1852.0

    fun distanceInNauticalMiles(
        fromLat: Double,
        fromLon: Double,
        toLat: Double,
        toLon: Double
    ): Double {
        val results = FloatArray(1)
        Location.distanceBetween(fromLat, fromLon, toLat, toLon, results)
        return results[0] / METERS_PER_NAUTICAL_MILE
    }

    fun bearingDegrees(
        fromLat: Double,
        fromLon: Double,
        toLat: Double,
        toLon: Double
    ): Double {
        val lat1 = Math.toRadians(fromLat)
        val lat2 = Math.toRadians(toLat)
        val dLon = Math.toRadians(toLon - fromLon)

        val y = sin(dLon) * cos(lat2)
        val x = cos(lat1) * sin(lat2) - sin(lat1) * cos(lat2) * cos(dLon)
        val deg = Math.toDegrees(atan2(y, x))
        return (deg + 360.0) % 360.0
    }

    fun speedKnotsFromMps(speedMetersPerSecond: Float): Double {
        return speedMetersPerSecond * 1.943844
    }
}
