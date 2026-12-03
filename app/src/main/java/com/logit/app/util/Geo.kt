package com.logit.app.util

import com.logit.app.data.model.GeoPoint
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

private const val EARTH_RADIUS_METERS = 6371000.0

fun distanceMeters(a: GeoPoint, b: GeoPoint): Double {
    val lat1Rad = Math.toRadians(a.lat)
    val lat2Rad = Math.toRadians(b.lat)
    val deltaLatRad = Math.toRadians(b.lat - a.lat)
    val deltaLngRad = Math.toRadians(b.lng - a.lng)

    val sinLat = sin(deltaLatRad / 2.0)
    val sinLng = sin(deltaLngRad / 2.0)

    val h = sinLat * sinLat + cos(lat1Rad) * cos(lat2Rad) * sinLng * sinLng
    val c = 2.0 * asin(sqrt(h))

    return EARTH_RADIUS_METERS * c
}

fun routeLength(route: List<GeoPoint>): Double {
    if (route.size < 2) return 0.0
    var total = 0.0
    for (i in 0 until route.size - 1) {
        total += distanceMeters(route[i], route[i + 1])
    }
    return total
}

data class LocationFix(
    val lat: Double,
    val lng: Double,
    val accuracy: Float,
    val time: Long
)

sealed interface FilterResult {
    data object Ignored : FilterResult
    data class Accepted(
        val distanceDelta: Double,
        val startNewSegment: Boolean
    ) : FilterResult
}

fun filterLocation(
    prev: LocationFix?,
    newFix: LocationFix,
    maxAccuracyMeters: Float = 50f,
    maxSpeedMps: Double = 60.0
): FilterResult {
    if (newFix.accuracy > maxAccuracyMeters) {
        return FilterResult.Ignored
    }

    if (prev == null) {
        return FilterResult.Accepted(distanceDelta = 0.0, startNewSegment = true)
    }

    val prevPoint = GeoPoint(prev.lat, prev.lng)
    val newPoint = GeoPoint(newFix.lat, newFix.lng)
    val dist = distanceMeters(prevPoint, newPoint)
    val timeDeltaMs = newFix.time - prev.time

    if (timeDeltaMs <= 0) {
        if (dist == 0.0) {
            return FilterResult.Accepted(distanceDelta = 0.0, startNewSegment = false)
        } else {
            return FilterResult.Accepted(distanceDelta = 0.0, startNewSegment = true)
        }
    }

    val timeSeconds = timeDeltaMs / 1000.0
    val speedMps = dist / timeSeconds

    if (speedMps > maxSpeedMps) {
        return FilterResult.Accepted(distanceDelta = 0.0, startNewSegment = true)
    }

    return FilterResult.Accepted(distanceDelta = dist, startNewSegment = false)
}


