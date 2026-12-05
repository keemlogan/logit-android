package com.logit.app.ui.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CardMapTest {

    @Test
    fun testFitZoom3KmRoute() {
        // 3 km wide route bounds (approx 0.034 degrees longitude span at lat 37.0)
        val south = 37.0
        val west = -122.0
        val north = 37.02
        val east = -122.034
        val widthDp = 330f - 80f
        val heightDp = 100f - 80f

        val zoom = CardMap.fitZoom(south, west, north, east, widthDp, heightDp)
        assertTrue("Zoom should be <= 13 for 3km route on 330x100 area, got $zoom", zoom <= 13f)
        assertTrue("Zoom should be >= 3", zoom >= 3f)
    }

    @Test
    fun testFitZoomZeroSpan() {
        val lat = 37.0
        val lng = -122.0
        val zoom = CardMap.fitZoom(lat, lng, lat, lng, 250f, 100f)
        assertEquals(16f, zoom)
    }
}
