package com.logit.app.util

import android.content.Context
import androidx.annotation.StringRes
import com.logit.app.R
import com.logit.app.data.model.Visibility
import java.util.Locale
import java.util.concurrent.TimeUnit

object Format {

    fun distance(meters: Double): String {
        return if (meters < 1000.0) {
            String.format(Locale.US, "%.0f m", meters)
        } else {
            String.format(Locale.US, "%.1f km", meters / 1000.0)
        }
    }

    fun duration(context: Context, millis: Long): String {
        val hours = TimeUnit.MILLISECONDS.toHours(millis)
        val minutes = TimeUnit.MILLISECONDS.toMinutes(millis) % 60
        return if (hours > 0) {
            context.getString(R.string.duration_h_m, hours, minutes)
        } else {
            val totalMinutes = TimeUnit.MILLISECONDS.toMinutes(millis).coerceAtLeast(1L)
            context.getString(R.string.duration_min, totalMinutes)
        }
    }

    fun duration(millis: Long): String {
        val hours = TimeUnit.MILLISECONDS.toHours(millis)
        val minutes = TimeUnit.MILLISECONDS.toMinutes(millis) % 60
        return if (hours > 0) {
            String.format(Locale.US, "%dh %02dm", hours, minutes)
        } else {
            val totalMinutes = TimeUnit.MILLISECONDS.toMinutes(millis).coerceAtLeast(1L)
            String.format(Locale.US, "%d min", totalMinutes)
        }
    }

    @StringRes
    fun visibilityRes(visibility: Visibility): Int {
        return when (visibility) {
            Visibility.PUBLIC -> R.string.visibility_public
            Visibility.FOLLOWERS -> R.string.visibility_followers
            Visibility.FRIENDS -> R.string.visibility_friends
            Visibility.ONLY_ME -> R.string.visibility_only_me
        }
    }

    fun visibility(context: Context, visibility: Visibility): String {
        return context.getString(visibilityRes(visibility))
    }
}
