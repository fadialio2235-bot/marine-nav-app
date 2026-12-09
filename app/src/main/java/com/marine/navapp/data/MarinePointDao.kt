package com.marine.navapp.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.marine.navapp.model.MarinePoint
import com.marine.navapp.model.MarinePointType
import kotlinx.coroutines.flow.Flow

@Dao
interface MarinePointDao {

    @Query("SELECT * FROM marine_points ORDER BY createdAt DESC")
    fun observeAllPoints(): Flow<List<MarinePoint>>

    @Query("SELECT * FROM marine_points WHERE type = :type ORDER BY createdAt DESC")
    fun observePointsByType(type: MarinePointType): Flow<List<MarinePoint>>

    @Query("SELECT * FROM marine_points WHERE title LIKE '%' || :query || '%' OR notes LIKE '%' || :query || '%' ORDER BY createdAt DESC")
    fun searchPoints(query: String): Flow<List<MarinePoint>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPoint(point: MarinePoint): Long

    @Update
    suspend fun updatePoint(point: MarinePoint)

    @Delete
    suspend fun deletePoint(point: MarinePoint)
}
