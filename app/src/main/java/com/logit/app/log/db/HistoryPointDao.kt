package com.logit.app.log.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction

@Dao
interface HistoryPointDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPoint(point: HistoryPointEntity)

    @Query("DELETE FROM history_point WHERE time < :cutoffTime")
    suspend fun deletePointsOlderThan(cutoffTime: Long)

    @Transaction
    suspend fun insertPointAndDeleteOld(point: HistoryPointEntity, cutoffTime: Long) {
        insertPoint(point)
        deletePointsOlderThan(cutoffTime)
    }

    @Query("SELECT * FROM history_point ORDER BY time ASC")
    suspend fun getAllPoints(): List<HistoryPointEntity>

    @Query("DELETE FROM history_point")
    suspend fun deleteAll()
}
