package com.logit.app.log.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "history_point")
data class HistoryPointEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val lat: Double,
    val lng: Double,
    val time: Long
)
