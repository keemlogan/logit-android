package com.logit.app.ui.common

import android.content.Context
import android.location.Location
import android.util.AttributeSet
import android.widget.FrameLayout
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.GoogleMapOptions
import com.google.android.gms.maps.MapView
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.android.gms.maps.model.MarkerOptions
import com.logit.app.data.model.GeoPoint
import com.logit.app.data.model.Segment

class RouteMapView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    private val mapView: MapView = MapView(context, GoogleMapOptions().liteMode(true))
    private var googleMap: GoogleMap? = null

    private var pendingRoute: List<GeoPoint> = emptyList()
    private var pendingSpots: List<GeoPoint> = emptyList()
    private var pendingSegments: List<Segment> = emptyList()

    var onMapClick: (() -> Unit)? = null

    init {
        addView(mapView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        mapView.onCreate(null)
        mapView.getMapAsync { map ->
            googleMap = map
            map.uiSettings.isMapToolbarEnabled = false
            map.setOnMapClickListener {
                onMapClick?.invoke()
            }
            map.setOnMarkerClickListener {
                onMapClick?.invoke()
                true
            }
            renderRoute()
        }
    }

    fun setRoute(route: List<GeoPoint>, spots: List<GeoPoint>, segments: List<Segment> = emptyList()) {
        pendingRoute = route
        pendingSpots = spots
        pendingSegments = segments
        renderRoute()
    }

    private fun renderRoute() {
        val map = googleMap ?: return
        val context = context ?: return

        map.clear()
        map.uiSettings.isMapToolbarEnabled = false
        map.setOnMapClickListener {
            onMapClick?.invoke()
        }
        map.setOnMarkerClickListener {
            onMapClick?.invoke()
            true
        }

        val route = pendingRoute
        val spots = pendingSpots
        val segments = pendingSegments

        val allPoints = route + spots

        when {
            allPoints.isEmpty() -> {
                try {
                    map.moveCamera(CameraUpdateFactory.newLatLngZoom(LatLng(37.6254, 127.0731), 14f))
                } catch (_: Exception) {}
            }
            else -> {
                val first = allPoints[0]
                var allWithin10m = true
                val results = FloatArray(1)
                for (pt in allPoints) {
                    Location.distanceBetween(first.lat, first.lng, pt.lat, pt.lng, results)
                    if (results[0] > 10f) {
                        allWithin10m = false
                        break
                    }
                }

                if (allWithin10m) {
                    val latLng = LatLng(first.lat, first.lng)
                    try {
                        map.moveCamera(CameraUpdateFactory.newLatLngZoom(latLng, 16f))
                        map.addMarker(
                            MarkerOptions()
                                .position(latLng)
                                .icon(MapStyle.meDot(context))
                                .anchor(0.5f, 0.5f)
                        )
                        spots.forEachIndexed { index, spot ->
                            val number = index + 1
                            map.addMarker(
                                MarkerOptions()
                                    .position(LatLng(spot.lat, spot.lng))
                                    .icon(MapStyle.spotPin(context, number))
                                    .anchor(0.5f, 0.5f)
                            )
                        }
                    } catch (_: Exception) {}
                } else {
                    if (route.isNotEmpty()) {
                        TransportStyle.addRoutePolylines(context, map, route, segments)
                    }
                    spots.forEachIndexed { index, spot ->
                        val number = index + 1
                        map.addMarker(
                            MarkerOptions()
                                .position(LatLng(spot.lat, spot.lng))
                                .icon(MapStyle.spotPin(context, number))
                                .anchor(0.5f, 0.5f)
                        )
                    }

                    val builder = LatLngBounds.Builder()
                    for (pt in route) {
                        builder.include(LatLng(pt.lat, pt.lng))
                    }
                    for (spot in spots) {
                        builder.include(LatLng(spot.lat, spot.lng))
                    }

                    mapView.post {
                        if (googleMap == map) {
                            val density = context.resources.displayMetrics.density
                            val viewWidth = width
                            val viewHeight = height
                            val widthDp = if (viewWidth > 0 && density > 0f) viewWidth / density else 300f
                            val heightDp = if (viewHeight > 0 && density > 0f) viewHeight / density else 200f

                            val bounds = builder.build()
                            val south = bounds.southwest.latitude
                            val west = bounds.southwest.longitude
                            val north = bounds.northeast.latitude
                            val east = bounds.northeast.longitude

                            val zoom = CardMap.fitZoom(south, west, north, east, widthDp, heightDp)
                            val center = LatLng((north + south) / 2.0, (east + west) / 2.0)
                            try {
                                map.moveCamera(CameraUpdateFactory.newLatLngZoom(center, zoom))
                            } catch (_: Exception) {}
                        }
                    }
                }
            }
        }
    }
}
