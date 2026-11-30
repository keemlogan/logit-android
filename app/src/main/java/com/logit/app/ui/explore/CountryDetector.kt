package com.logit.app.ui.explore

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.Locale

object CountryDetector {

    fun chooseCountry(geocoded: String?, region: String?): String {
        listOfNotNull(geocoded, region).forEach { rawCode ->
            val code = rawCode.trim()
            if (code.isNotEmpty()) {
                Countries.byCode(code)?.let { country ->
                    return country.code
                }
            }
        }
        return "KR"
    }

    suspend fun detect(context: Context): String {
        val hasFine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        val location = if (hasFine || hasCoarse) {
            try {
                val fusedClient = LocationServices.getFusedLocationProviderClient(context)
                suspendCancellableCoroutine<android.location.Location?> { continuation ->
                    fusedClient.lastLocation
                        .addOnSuccessListener { loc -> continuation.resume(loc, null) }
                        .addOnFailureListener { _ -> continuation.resume(null, null) }
                        .addOnCanceledListener { continuation.cancel() }
                }
            } catch (_: Exception) {
                null
            }
        } else {
            null
        }

        val geocodedCode = location?.let { loc ->
            withContext(Dispatchers.IO) {
                try {
                    val geocoder = Geocoder(context, Locale.getDefault())
                    @Suppress("DEPRECATION")
                    val addresses = geocoder.getFromLocation(loc.latitude, loc.longitude, 1)
                    addresses?.firstOrNull()?.countryCode
                } catch (_: Exception) {
                    null
                }
            }
        }

        val region = Locale.getDefault().country
        return chooseCountry(geocodedCode, region)
    }
}
