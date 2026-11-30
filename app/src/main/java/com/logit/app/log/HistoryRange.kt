package com.logit.app.log

import com.logit.app.log.db.HistoryPointEntity

object HistoryRange {
    const val THIRTY_DAYS_MS = 30L * 24 * 60 * 60 * 1000L

    /**
     * Filters a list of history points to only those whose timestamp falls within [startTime] and [endTime] (inclusive).
     */
    fun filterPointsByTimeRange(
        points: List<HistoryPointEntity>,
        startTime: Long,
        endTime: Long
    ): List<HistoryPointEntity> {
        return points.filter { it.time in startTime..endTime }
    }

    /**
     * Calculates the cutoff timestamp for 30-day history cleanup given the current time in milliseconds.
     */
    fun calculateThirtyDayCutoff(currentTime: Long): Long {
        return currentTime - THIRTY_DAYS_MS
    }

    /**
     * Filters a list of history points, keeping only those that are within 30 days of the current time
     * (i.e. time >= cutoff).
     */
    fun filterPointsWithin30Days(
        points: List<HistoryPointEntity>,
        currentTime: Long
    ): List<HistoryPointEntity> {
        val cutoff = calculateThirtyDayCutoff(currentTime)
        return points.filter { it.time >= cutoff }
    }
}
