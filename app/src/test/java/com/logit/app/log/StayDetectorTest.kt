package com.logit.app.log

import com.logit.app.data.model.GeoPoint
import com.logit.app.data.model.Spot
import com.logit.app.util.distanceMeters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StayDetectorTest {

    private val baseLat = 37.7749
    private val baseLng = -122.4194

    @Test
    fun tenMinuteStayWith5SecondIntervalsFiresOnce() {
        val detector = StayDetector(stayMinutes = 10)
        val startTime = 0L
        val intervalMs = 5 * 1000L // 5 seconds
        val totalDurationMs = 10 * 60 * 1000L // 10 minutes

        var fireCount = 0
        var time = startTime
        while (time <= totalDurationMs) {
            if (detector.addPoint(baseLat, baseLng, time)) {
                fireCount++
            }
            time += intervalMs
        }

        assertEquals("10 minute stay with 5s intervals should fire exactly once", 1, fireCount)
    }

    @Test
    fun nineMinutes55SecondsDoesNotFire() {
        val detector = StayDetector(stayMinutes = 10)
        val startTime = 0L
        val intervalMs = 5 * 1000L
        val durationMs = (10 * 60 * 1000L) - 5000L // 9 minutes 55 seconds

        var fired = false
        var time = startTime
        while (time <= durationMs) {
            if (detector.addPoint(baseLat, baseLng, time)) {
                fired = true
            }
            time += intervalMs
        }

        assertFalse("9 minutes 55 seconds should not fire", fired)
    }

    @Test
    fun thirtyMinutesStayingStillFiresOnce() {
        val detector = StayDetector(stayMinutes = 10)
        val startTime = 0L
        val intervalMs = 5 * 1000L
        val totalDurationMs = 30 * 60 * 1000L // 30 minutes

        var fireCount = 0
        var time = startTime
        while (time <= totalDurationMs) {
            if (detector.addPoint(baseLat, baseLng, time)) {
                fireCount++
            }
            time += intervalMs
        }

        assertEquals("Staying 30 minutes should still fire exactly once", 1, fireCount)
    }

    @Test
    fun walking200mAwayAndStaying10MinutesFiresAgain() {
        val detector = StayDetector(stayMinutes = 10)
        val startTime = 0L
        val intervalMs = 5 * 1000L
        val firstStayDuration = 10 * 60 * 1000L

        var fireCount = 0
        var time = startTime

        // First stay at base location for 10 minutes
        while (time <= firstStayDuration) {
            if (detector.addPoint(baseLat, baseLng, time)) {
                fireCount++
            }
            time += intervalMs
        }
        assertEquals("First 10 minute stay should fire once", 1, fireCount)

        // Walk 200m away at t = 12 minutes (720s)
        time = 12 * 60 * 1000L
        val farLat = baseLat + 0.002 // ~222 meters north
        val farLng = baseLng
        assertFalse(detector.addPoint(farLat, farLng, time))

        // Stay at new location for 10 minutes (from t = 720s to t = 1320s)
        val secondStayStart = time
        val secondStayDuration = 10 * 60 * 1000L
        time += intervalMs
        while (time <= secondStayStart + secondStayDuration) {
            if (detector.addPoint(farLat, farLng, time)) {
                fireCount++
            }
            time += intervalMs
        }

        assertEquals("Walking 200m away and staying 10 minutes should fire again (total 2)", 2, fireCount)
    }

    @Test
    fun testSpotWithin100MetersCheck() {
        val spotLocation = GeoPoint(baseLat, baseLng)
        val stayLocationNearby = GeoPoint(baseLat + 0.0005, baseLng) // ~55 meters away
        val stayLocationFar = GeoPoint(baseLat + 0.002, baseLng) // ~222 meters away

        val spots = listOf(
            Spot(
                title = "Coffee Shop",
                location = spotLocation
            )
        )

        val existsNearby1 = spots.any { spot -> distanceMeters(spot.location, stayLocationNearby) <= 100.0 }
        val existsNearby2 = spots.any { spot -> distanceMeters(spot.location, stayLocationFar) <= 100.0 }

        assertTrue("Spot within 100m should be detected as nearby", existsNearby1)
        assertFalse("Spot further than 100m should not be detected as nearby", existsNearby2)
    }
}
