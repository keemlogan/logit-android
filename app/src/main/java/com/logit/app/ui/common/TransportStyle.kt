package com.logit.app.ui.common

import android.content.Context
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.model.Dash
import com.google.android.gms.maps.model.Gap
import com.google.android.gms.maps.model.JointType
import com.google.android.gms.maps.model.Polyline
import com.google.android.gms.maps.model.PolylineOptions
import com.google.android.gms.maps.model.RoundCap
import com.logit.app.R
import com.logit.app.data.model.GeoPoint
import com.logit.app.data.model.LogEntry
import com.logit.app.data.model.Segment
import com.logit.app.data.model.TransportMode

object TransportStyle {

    fun colorResForMode(mode: TransportMode): Int {
        return when (mode) {
            TransportMode.WALK -> R.color.transport_walk
            TransportMode.BIKE -> R.color.transport_bike
            TransportMode.VEHICLE, TransportMode.CAR, TransportMode.BUS -> R.color.transport_vehicle
            TransportMode.SUBWAY, TransportMode.TRAIN -> R.color.transport_subway
            TransportMode.BOAT -> R.color.transport_boat
            TransportMode.PLANE -> R.color.transport_plane
        }
    }

    @StringRes
    fun labelResForMode(mode: TransportMode): Int {
        return when (mode) {
            TransportMode.WALK -> R.string.transport_mode_walk
            TransportMode.BIKE -> R.string.transport_mode_bike
            TransportMode.VEHICLE -> R.string.transport_mode_vehicle
            TransportMode.CAR -> R.string.transport_mode_car
            TransportMode.BUS -> R.string.transport_mode_bus
            TransportMode.SUBWAY -> R.string.transport_mode_subway
            TransportMode.TRAIN -> R.string.transport_mode_train
            TransportMode.BOAT -> R.string.transport_mode_boat
            TransportMode.PLANE -> R.string.transport_mode_plane
        }
    }

    fun labelForMode(context: Context, mode: TransportMode): String {
        return context.getString(labelResForMode(mode))
    }

    fun addRoutePolylines(context: Context, map: GoogleMap, log: LogEntry): List<Polyline> {
        return addRoutePolylines(context, map, log.route, log.segments)
    }

    fun addRoutePolylines(context: Context, map: GoogleMap, route: List<GeoPoint>, segments: List<Segment>): List<Polyline> {
        val density = context.resources.displayMetrics.density
        val polylines = mutableListOf<Polyline>()

        if (route.size < 2) return polylines

        if (segments.isEmpty()) {
            val options = PolylineOptions()
                .addAll(route.map { it.toLatLng() })
                .color(ContextCompat.getColor(context, colorResForMode(TransportMode.WALK)))
                .width(5f * density)
                .startCap(RoundCap())
                .endCap(RoundCap())
                .jointType(JointType.ROUND)
            map.addPolyline(options)?.let { polylines.add(it) }
            return polylines
        }

        for (segment in segments) {
            val start = segment.from.coerceIn(0, route.size - 1)
            val end = segment.to.coerceIn(0, route.size - 1)
            if (start < end) {
                val subPoints = route.subList(start, end + 1).map { it.toLatLng() }
                if (subPoints.size >= 2) {
                    val color = ContextCompat.getColor(context, colorResForMode(segment.mode))
                    val options = PolylineOptions()
                        .addAll(subPoints)
                        .color(color)
                        .width(5f * density)
                        .startCap(RoundCap())
                        .endCap(RoundCap())
                        .jointType(JointType.ROUND)

                    if (segment.mode == TransportMode.PLANE) {
                        options.pattern(listOf(Dash(20f), Gap(10f)))
                    }

                    map.addPolyline(options)?.let { polylines.add(it) }
                }
            }
        }

        if (polylines.isEmpty()) {
            val options = PolylineOptions()
                .addAll(route.map { it.toLatLng() })
                .color(ContextCompat.getColor(context, colorResForMode(TransportMode.WALK)))
                .width(5f * density)
                .startCap(RoundCap())
                .endCap(RoundCap())
                .jointType(JointType.ROUND)
            map.addPolyline(options)?.let { polylines.add(it) }
        }

        return polylines
    }
}
