package com.logit.app.log.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "running_point")
data class RunningPointEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val lat: Double,
    val lng: Double,
    val time: Long
)
