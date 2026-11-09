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

object Geo {
    fun distanceMeters(a: GeoPoint, b: GeoPoint): Double = com.logit.app.util.distanceMeters(a, b)
    fun routeLength(route: List<GeoPoint>): Double = com.logit.app.util.routeLength(route)
}
