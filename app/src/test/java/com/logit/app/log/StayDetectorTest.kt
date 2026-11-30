package com.logit.app.log

import com.logit.app.data.model.GeoPoint
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StayDetectorTest {

    private val baseLat = 37.7749
    private val baseLng = -122.4194

    @Test
    fun nineMinutesStayDoesNotFire() {
        val detector = StayDetector(stayMinutes = 10)
        val startTime = 1000L

        var fired = false
        for (minute in 0..9) {
            val time = startTime + minute * 60 * 1000L
            if (detector.addPoint(baseLat, baseLng, time)) {
                fired = true
            }
        }
        assertFalse("9 minute stay should not fire", fired)
    }

    @Test
    fun tenMinuteStayFiresOnce() {
        val detector = StayDetector(stayMinutes = 10)
        val startTime = 1000L

        var fireCount = 0
        for (minute in 0..10) {
            val time = startTime + minute * 60 * 1000L
            if (detector.addPoint(baseLat, baseLng, time)) {
                fireCount++
            }
        }
        assertTrue("10 minute stay should fire exactly once, fired $fireCount times", fireCount == 1)

        val extraTime = startTime + 11 * 60 * 1000L
        assertFalse("Staying longer at the same location should not fire again", detector.addPoint(baseLat, baseLng, extraTime))
    }

    @Test
    fun walkingAwayAndStoppingAgainFiresAgain() {
        val detector = StayDetector(stayMinutes = 10)
        val startTime = 1000L

        // First 10 minute stay at location 1
        for (minute in 0..10) {
            val time = startTime + minute * 60 * 1000L
            detector.addPoint(baseLat, baseLng, time)
        }

        // Walk away (> 100m away) at t = 15 minutes
        val walkTime = startTime + 15 * 60 * 1000L
        val farPointLat = baseLat + 0.01 // ~1.1 km away
        val farPointLng = baseLng
        assertFalse(detector.addPoint(farPointLat, farPointLng, walkTime))

        // Stop at new location for 10 minutes starting at t = 20 minutes
        val newStartTime = startTime + 20 * 60 * 1000L
        var firedSecondTime = false
        for (minute in 0..10) {
            val time = newStartTime + minute * 60 * 1000L
            if (detector.addPoint(farPointLat, farPointLng, time)) {
                firedSecondTime = true
            }
        }
        assertTrue("Stopping again after walking away should fire again", firedSecondTime)
    }
}
