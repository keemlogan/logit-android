package com.logit.app.util

import com.logit.app.data.model.GeoPoint
import com.logit.app.data.model.Segment
import com.logit.app.data.model.TransportMode
import org.junit.Assert.assertEquals
import org.junit.Test

class TransportClassifierTest {

    @Test
    fun testModeForSpeed() {
        assertEquals(TransportMode.WALK, modeForSpeed(1.0))
        assertEquals(TransportMode.WALK, modeForSpeed(2.4))
        assertEquals(TransportMode.BIKE, modeForSpeed(2.5))
        assertEquals(TransportMode.BIKE, modeForSpeed(6.9))
        assertEquals(TransportMode.VEHICLE, modeForSpeed(7.0))
        assertEquals(TransportMode.VEHICLE, modeForSpeed(15.0))
    }

    @Test
    fun walkingOnlyGivesOneWalkSegment() {
        val builder = SegmentBuilder()
        for (i in 0..10) {
            builder.add(i, TransportMode.WALK)
        }
        val segments = builder.build()
        assertEquals(1, segments.size)
        assertEquals(Segment(0, 10, TransportMode.WALK), segments[0])
    }

    @Test
    fun walkThenFastPointsGivesWalkThenVehicle() {
        val builder = SegmentBuilder()
        for (i in 0..9) {
            builder.add(i, TransportMode.WALK)
        }
        for (i in 10..14) {
            builder.add(i, TransportMode.VEHICLE)
        }
        val segments = builder.build()
        assertEquals(2, segments.size)
        assertEquals(Segment(0, 10, TransportMode.WALK), segments[0])
        assertEquals(Segment(10, 14, TransportMode.VEHICLE), segments[1])
    }

    @Test
    fun oneFastPointInWalkDoesNotSplit() {
        val builder = SegmentBuilder()
        builder.add(0, TransportMode.WALK)
        builder.add(1, TransportMode.WALK)
        builder.add(2, TransportMode.VEHICLE) // noisy single point
        builder.add(3, TransportMode.WALK)
        builder.add(4, TransportMode.WALK)

        val segments = builder.build()
        assertEquals(1, segments.size)
        assertEquals(Segment(0, 4, TransportMode.WALK), segments[0])
    }

    @Test
    fun shortPartIsMerged() {
        val route = mutableListOf<GeoPoint>()
        var lat = 37.0
        repeat(46) {
            route.add(GeoPoint(lat, 127.0))
            lat += 0.0001
        }

        val builder = SegmentBuilder()
        for (i in 0..20) {
            builder.add(i, TransportMode.WALK)
        }
        for (i in 21..23) {
            builder.add(i, TransportMode.BIKE) // short part
        }
        for (i in 24..45) {
            builder.add(i, TransportMode.WALK)
        }

        val initialSegments = builder.build()
        val merged = mergeShort(initialSegments, route, minMeters = 150.0)

        assertEquals(1, merged.size)
        assertEquals(TransportMode.WALK, merged[0].mode)
        assertEquals(0, merged[0].from)
        assertEquals(45, merged[0].to)
    }
}
