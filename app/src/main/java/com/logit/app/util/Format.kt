package com.logit.app.util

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
}
