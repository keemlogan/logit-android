package com.logit.app.log

import android.content.Context
import android.location.Geocoder
import com.logit.app.data.model.GeoPoint
import com.logit.app.data.sample.SampleLogs
import com.logit.app.util.distanceMeters
import kotlinx.coroutines.Dispatchers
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
}
