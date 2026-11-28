package com.logit.app.log.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction

@Dao
interface RunningLogDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: RunningLogEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPoints(points: List<RunningPointEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPoint(point: RunningPointEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSpots(spots: List<RunningSpotEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSpot(spot: RunningSpotEntity)

    @Query("SELECT * FROM running_log WHERE id = 1")
    suspend fun getRunning(): RunningLogEntity?

    @Query("SELECT * FROM running_point ORDER BY id ASC")
    suspend fun getPoints(): List<RunningPointEntity>

    @Query("SELECT * FROM running_spot ORDER BY time ASC")
    suspend fun getSpots(): List<RunningSpotEntity>

    @Query("DELETE FROM running_log")
    suspend fun deleteLog()

    @Query("DELETE FROM running_point")
    suspend fun deletePoints()

    @Query("DELETE FROM running_spot")
    suspend fun deleteSpots()

    @Transaction
    suspend fun clearAll() {
        deleteLog()
        deletePoints()
        deleteSpots()
    }

    @Transaction
    suspend fun insert(log: RunningLogEntity, points: List<RunningPointEntity>, spots: List<RunningSpotEntity>) {
        clearAll()
        insertLog(log)
        if (points.isNotEmpty()) {
            insertPoints(points)
        }
        if (spots.isNotEmpty()) {
            insertSpots(spots)
        }
    }
}
