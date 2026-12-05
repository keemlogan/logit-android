package com.logit.app.log

import android.content.Context
import android.location.Geocoder
import com.google.android.gms.maps.model.LatLng
import com.google.android.libraries.places.api.Places
import com.google.android.libraries.places.api.model.CircularBounds
import com.google.android.libraries.places.api.model.Place
import com.google.android.libraries.places.api.net.SearchNearbyRequest
import com.logit.app.data.model.GeoPoint
import com.logit.app.data.sample.SampleLogs
import com.logit.app.util.distanceMeters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.Locale

data class SpotSuggestion(
    val title: String,
    val distanceMeters: Double
) {
    val displayText: String
        get() = "$title · ${distanceMeters.toInt()} m"
}

object NearbyNames {

    fun getNearbyPinnedSpots(currentLocation: GeoPoint, maxDistanceMeters: Double = 500.0): List<SpotSuggestion> {
        val sessionSpots = LogSession.recording.value?.spots ?: emptyList()
        val sampleSpots = SampleLogs.all.flatMap { it.spots }
        val allSpots = (sessionSpots + sampleSpots).distinctBy { it.title.lowercase() }

        return allSpots.mapNotNull { spot ->
            val dist = distanceMeters(currentLocation, spot.location)
            if (dist <= maxDistanceMeters) {
                SpotSuggestion(spot.title, dist)
            } else {
                null
            }
        }.sortedBy { it.distanceMeters }
    }

    suspend fun getStreetNameSuggestion(context: Context, currentLocation: GeoPoint): SpotSuggestion? {
        return withContext(Dispatchers.IO) {
            try {
                val geocoder = Geocoder(context, Locale.getDefault())
                val addresses = geocoder.getFromLocation(currentLocation.lat, currentLocation.lng, 1)
                val address = addresses?.firstOrNull() ?: return@withContext null

                val streetName = address.thoroughfare
                    ?: address.featureName
                    ?: address.subLocality
                    ?: address.locality
                    ?: return@withContext null

                val spotLoc = if (address.hasLatitude() && address.hasLongitude()) {
                    GeoPoint(address.latitude, address.longitude)
                } else {
                    currentLocation
                }
                val dist = distanceMeters(currentLocation, spotLoc)

                SpotSuggestion(streetName, dist)
            } catch (e: Exception) {
                null
            }
        }
    }

    suspend fun placeSuggestions(context: Context, point: GeoPoint): List<SpotSuggestion> {
        return try {
            val placesClient = Places.createClient(context)
            val center = LatLng(point.lat, point.lng)
            val circle = CircularBounds.newInstance(center, 150.0)
            val placeFields = listOf(
                Place.Field.ID,
                Place.Field.DISPLAY_NAME,
                Place.Field.LOCATION
            )
            val request = SearchNearbyRequest.builder(circle, placeFields)
                .setMaxResultCount(5)
                .setRankPreference(SearchNearbyRequest.RankPreference.DISTANCE)
                .build()

            val response = placesClient.searchNearby(request).await()
            response.places.mapNotNull { place ->
                val title = place.displayName ?: place.name ?: return@mapNotNull null
                val spotLoc = place.location?.let { GeoPoint(it.latitude, it.longitude) } ?: point
                val dist = distanceMeters(point, spotLoc)
                SpotSuggestion(title, dist)
            }
        } catch (e: Exception) {
            emptyList()
        }
    }
}
