package com.marine.navapp.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import com.marine.navapp.model.MarinePoint
import com.marine.navapp.model.MarinePointType
import com.marine.navapp.model.NavigationTrack
import com.marine.navapp.model.TrackPoint

class MarineConverters {
    @TypeConverter
    fun fromType(type: MarinePointType): String = type.name

    @TypeConverter
    fun toType(value: String): MarinePointType =
        runCatching { MarinePointType.valueOf(value) }.getOrDefault(MarinePointType.OTHER)
}

@Database(
    entities = [
        MarinePoint::class,
        NavigationTrack::class,
        TrackPoint::class
    ],
    version = 2,
    exportSchema = false
)
@TypeConverters(MarineConverters::class)
abstract class MarineDatabase : RoomDatabase() {
    abstract fun marinePointDao(): MarinePointDao
    abstract fun trackDao(): TrackDao

    companion object {
        @Volatile
        private var INSTANCE: MarineDatabase? = null

        fun getInstance(context: Context): MarineDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    MarineDatabase::class.java,
                    "marine_nav.db"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
