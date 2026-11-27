package com.logit.app.log.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "running_spot")
data class RunningSpotEntity(
    @PrimaryKey
    val id: String,
    val title: String,
    val lat: Double,
    val lng: Double,
    val time: Long,
    val type: String?,
    val note: String?,
    val photoUri: String?
)
