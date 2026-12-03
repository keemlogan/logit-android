package com.logit.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocationFilterTest {

    @Test
    fun normalWalkIsAcceptedWithDistance() {
        val p1 = LocationFix(37.0, 127.0, 5f, 1000L)
        val p2 = LocationFix(37.0001, 127.0001, 5f, 2000L)

        val result1 = filterLocation(null, p1)
        assertTrue(result1 is FilterResult.Accepted)
        assertEquals(true, (result1 as FilterResult.Accepted).startNewSegment)

        val result2 = filterLocation(p1, p2)
        assertTrue(result2 is FilterResult.Accepted)
        val accepted = result2 as FilterResult.Accepted
        assertFalse(accepted.startNewSegment)
        assertTrue(accepted.distanceDelta > 0.0)
    }

    @Test
    fun farJumpStartsNewSegmentWithoutDistance() {
        val p1 = LocationFix(37.0, 127.0, 5f, 1000L)
        val p2 = LocationFix(38.8, 127.0, 10f, 2000L) // > 60 m/s

        val result = filterLocation(p1, p2)
        assertTrue(result is FilterResult.Accepted)
        val accepted = result as FilterResult.Accepted
        assertTrue(accepted.startNewSegment)
        assertEquals(0.0, accepted.distanceDelta, 1e-6)
    }

    @Test
    fun badAccuracyFixIsIgnored() {
        val p1 = LocationFix(37.0, 127.0, 5f, 1000L)
        val p2 = LocationFix(37.001, 127.001, 60f, 2000L) // accuracy 60m > 50m

        val result = filterLocation(p1, p2)
        assertEquals(FilterResult.Ignored, result)
    }
}
