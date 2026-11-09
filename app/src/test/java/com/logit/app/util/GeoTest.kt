package com.logit.app.util

import com.logit.app.data.model.GeoPoint
import org.junit.Assert.assertEquals
import org.junit.Test

class GeoTest {

    @Test
    fun samePointIsZero() {
        val p = GeoPoint(37.7749, -122.4194)
        val dist = distanceMeters(p, p)
        assertEquals(0.0, dist, 1e-6)
    }

    @Test
    fun oneDegreeOfLatitudeIsAbout111Km() {
        // 1 degree of latitude is approx 111,195 meters
        val p1 = GeoPoint(0.0, 0.0)
        val p2 = GeoPoint(1.0, 0.0)
        val dist = distanceMeters(p1, p2)
        assertEquals(111194.927, dist, 50.0)
    }

    @Test
    fun routeLengthAddsEveryLeg() {
        val p1 = GeoPoint(0.0, 0.0)
        val p2 = GeoPoint(1.0, 0.0)
        val p3 = GeoPoint(1.0, 1.0)
        val route = listOf(p1, p2, p3)

        val leg1 = distanceMeters(p1, p2)
        val leg2 = distanceMeters(p2, p3)
        val expected = leg1 + leg2

        val length = routeLength(route)
        assertEquals(expected, length, 1e-6)
    }

    @Test
    fun emptyOrSinglePointRouteIsZero() {
        assertEquals(0.0, routeLength(emptyList()), 1e-6)
        assertEquals(0.0, routeLength(listOf(GeoPoint(0.0, 0.0))), 1e-6)
    }
}
