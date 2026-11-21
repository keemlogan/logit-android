package com.logit.app.util

import org.junit.Assert.assertEquals
import org.junit.Test

class FormatTest {

    @Test
    fun testDistance() {
        assertEquals("0 m", Format.distance(0.0))
        assertEquals("999 m", Format.distance(999.0))
        assertEquals("1.0 km", Format.distance(1000.0))
        assertEquals("2.4 km", Format.distance(2400.0))
    }

    @Test
    fun testDuration() {
        assertEquals("1 min", Format.duration(30_000L)) // 30 seconds
        assertEquals("45 min", Format.duration(45L * 60 * 1000L)) // 45 minutes
        assertEquals("1h 05m", Format.duration(65L * 60 * 1000L)) // 65 minutes
    }
}
