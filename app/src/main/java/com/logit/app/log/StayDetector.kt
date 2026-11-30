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

    private var anchor: TimedPoint? = null
    private var hasReportedStay = false

    fun addPoint(lat: Double, lng: Double, time: Long): Boolean {
        return addPoint(GeoPoint(lat, lng), time)
    }

    fun addPoint(point: GeoPoint, time: Long): Boolean {
        val currentAnchor = anchor
        val stayMinutesMs = stayMinutes * 60 * 1000L

        if (currentAnchor == null) {
            anchor = TimedPoint(point, time)
            hasReportedStay = false
            return false
        }

        val distance = distanceMeters(currentAnchor.point, point)
        if (distance > 100.0) {
            anchor = TimedPoint(point, time)
            hasReportedStay = false
            return false
        }

        val durationReached = (time - currentAnchor.time) >= stayMinutesMs
        if (durationReached) {
            if (!hasReportedStay) {
                hasReportedStay = true
                return true
            }
            return false
        }

        return false
    }

    fun reset() {
        anchor = null
        hasReportedStay = false
    }
}
