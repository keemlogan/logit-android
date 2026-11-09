package com.logit.app.data.model

import java.util.UUID

data class Spot(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val location: GeoPoint,
    val time: Long = System.currentTimeMillis(),
    val photoUrl: String? = null,
    val type: SpotType? = null,
    val note: String? = null
)
