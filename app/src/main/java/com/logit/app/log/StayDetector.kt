package com.logit.app.log

import com.logit.app.BuildConfig
import com.logit.app.data.model.GeoPoint
import com.logit.app.util.distanceMeters

class StayDetector(
    private val stayMinutes: Int = try { BuildConfig.STAY_MINUTES } catch (e: Throwable) { 1 }
) {
    private data class TimedPoint(
        val point: GeoPoint,
        val time: Long
    )

    private val points = mutableListOf<TimedPoint>()
    private var hasReportedStay = false

    fun addPoint(lat: Double, lng: Double, time: Long): Boolean {
        return addPoint(GeoPoint(lat, lng), time)
    }

    fun addPoint(point: GeoPoint, time: Long): Boolean {
        points.add(TimedPoint(point, time))
        points.sortBy { it.time }

        val stayMinutesMs = stayMinutes * 60 * 1000L
        val cutoffTime = time - stayMinutesMs

        val windowPoints = points.filter { it.time >= cutoffTime }

        if (windowPoints.isEmpty()) {
            hasReportedStay = false
            return false
        }

        val firstPoint = windowPoints.first()
        val lastPoint = windowPoints.last()
        val timeSpan = lastPoint.time - firstPoint.time

        val durationReached = timeSpan >= stayMinutesMs
        val withinRadius = windowPoints.all { distanceMeters(firstPoint.point, it.point) <= 100.0 }

        if (durationReached && withinRadius) {
            if (!hasReportedStay) {
                hasReportedStay = true
                return true
            }
            return false
        } else {
            hasReportedStay = false
            return false
        }
    }

    fun reset() {
        points.clear()
        hasReportedStay = false
    }
}
