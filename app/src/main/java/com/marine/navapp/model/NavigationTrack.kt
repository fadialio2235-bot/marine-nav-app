package com.marine.navapp.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "navigation_tracks")
data class NavigationTrack(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val startTimeMillis: Long = System.currentTimeMillis(),
    val endTimeMillis: Long? = null,
    val distanceNauticalMiles: Double = 0.0,
    val notes: String = ""
)

@Entity(tableName = "track_points")
data class TrackPoint(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val trackId: Long,
    val latitude: Double,
    val longitude: Double,
    val speedKnots: Double = 0.0,
    val recordedAtMillis: Long = System.currentTimeMillis()
)
