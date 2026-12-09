package com.marine.navapp.model

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class MarinePointType(val arabicLabel: String) {
    FISHING_SPOT("مكان صيد"),
    WRECK("سفينة غارقة"),
    ISLAND("جزيرة"),
    ROUTE_WAYPOINT("طريق / ممر"),
    OTHER("نقطة أخرى")
}

@Entity(tableName = "marine_points")
data class MarinePoint(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val type: MarinePointType,
    val latitude: Double,
    val longitude: Double,
    val depthMeters: Double? = null,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)
