package com.logit.app.log.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "running_log")
data class RunningLogEntity(
    @PrimaryKey
    val id: Long = 1L,
    val startedAt: Long,
    val distanceMeters: Double
)
