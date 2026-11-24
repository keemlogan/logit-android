package com.logit.app.data.model

import java.util.UUID

data class LogEntry(
    val id: String = UUID.randomUUID().toString(),
    val authorId: String,
    val authorName: String,
    val title: String,
    val caption: String = "",
    val tags: List<String> = emptyList(),
    val countryCode: String = "",
    val area: String = "",
    val route: List<GeoPoint> = emptyList(),
    val segments: List<Segment> = emptyList(),
    val spots: List<Spot> = emptyList(),
    val startedAt: Long = System.currentTimeMillis(),
    val endedAt: Long = System.currentTimeMillis(),
    val distanceMeters: Double = 0.0,
    val visibility: Visibility = Visibility.FOLLOWERS,
    val saveCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
) {
    val durationMillis: Long
        get() = endedAt - startedAt
}
