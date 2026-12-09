package com.marine.navapp.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.marine.navapp.model.NavigationTrack
import com.marine.navapp.model.TrackPoint
import kotlinx.coroutines.flow.Flow

@Dao
interface TrackDao {

    @Query("SELECT * FROM navigation_tracks ORDER BY startTimeMillis DESC")
    fun observeAllTracks(): Flow<List<NavigationTrack>>

    @Query("SELECT * FROM track_points WHERE trackId = :trackId ORDER BY recordedAtMillis ASC")
    fun observeTrackPoints(trackId: Long): Flow<List<TrackPoint>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTrack(track: NavigationTrack): Long

    @Update
    suspend fun updateTrack(track: NavigationTrack)

    @Delete
    suspend fun deleteTrack(track: NavigationTrack)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTrackPoint(point: TrackPoint): Long

    @Query("DELETE FROM track_points WHERE trackId = :trackId")
    suspend fun deleteTrackPoints(trackId: Long)
}
