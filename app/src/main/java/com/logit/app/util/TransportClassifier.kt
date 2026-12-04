package com.logit.app.util

import com.logit.app.data.model.GeoPoint
import com.logit.app.data.model.Segment
import com.logit.app.data.model.TransportMode

fun modeForSpeed(metersPerSecond: Double): TransportMode {
    return when {
        metersPerSecond < 2.5 -> TransportMode.WALK
        metersPerSecond < 7.0 -> TransportMode.BIKE
        else -> TransportMode.VEHICLE
    }
}

class SegmentBuilder {
    private val points = mutableListOf<Pair<Int, TransportMode>>()

    fun add(pointIndex: Int, mode: TransportMode) {
        points.add(pointIndex to mode)
    }

    fun build(): List<Segment> {
        if (points.isEmpty()) return emptyList()
        if (points.size == 1) {
            return listOf(Segment(points[0].first, points[0].first, points[0].second))
        }

        val segments = mutableListOf<Segment>()
        var currentFrom = points[0].first
        var currentMode = points[0].second

        var i = 0
        while (i < points.size) {
            val (idx, mode) = points[i]
            if (mode != currentMode) {
                // Check if this new mode persists for 3 points in a row starting at i
                if (i + 2 < points.size &&
                    points[i].second == mode &&
                    points[i + 1].second == mode &&
                    points[i + 2].second == mode
                ) {
                    // Finalize current segment up to the start of the 3-point run
                    segments.add(Segment(currentFrom, idx, currentMode))
                    currentFrom = idx
                    currentMode = mode
                }
            }
            i++
        }

        // Add final segment
        segments.add(Segment(currentFrom, points.last().first, currentMode))
        return segments
    }
}

fun segmentLength(segment: Segment, route: List<GeoPoint>): Double {
    if (segment.from >= segment.to || route.isEmpty()) return 0.0
    val start = maxOf(0, segment.from)
    val end = minOf(route.size - 1, segment.to)
    if (start >= end) return 0.0
    var total = 0.0
    for (i in start until end) {
        total += distanceMeters(route[i], route[i + 1])
    }
    return total
}

fun mergeShort(segments: List<Segment>, route: List<GeoPoint>, minMeters: Double = 150.0): List<Segment> {
    if (segments.isEmpty()) return emptyList()
    val merged = mutableListOf<Segment>()
    for (seg in segments) {
        val segDist = segmentLength(seg, route)
        if (merged.isEmpty()) {
            merged.add(seg)
        } else {
            if (segDist < minMeters) {
                val prev = merged.last()
                merged[merged.size - 1] = prev.copy(to = seg.to)
            } else {
                merged.add(seg)
            }
        }
    }

    // Merge adjacent segments with the same mode
    val finalMerged = mutableListOf<Segment>()
    for (seg in merged) {
        if (finalMerged.isEmpty()) {
            finalMerged.add(seg)
        } else {
            val prev = finalMerged.last()
            if (prev.mode == seg.mode) {
                finalMerged[finalMerged.size - 1] = prev.copy(to = seg.to)
            } else {
                finalMerged.add(seg)
            }
        }
    }
    return finalMerged
}
