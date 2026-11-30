package com.logit.app.log

import com.logit.app.log.db.HistoryPointEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryRangeTest {

    @Test
    fun testFilterPointsByTimeRange() {
        val p1 = HistoryPointEntity(id = 1, lat = 1.0, lng = 1.0, time = 1000L)
        val p2 = HistoryPointEntity(id = 2, lat = 2.0, lng = 2.0, time = 2000L)
        val p3 = HistoryPointEntity(id = 3, lat = 3.0, lng = 3.0, time = 3000L)
        val p4 = HistoryPointEntity(id = 4, lat = 4.0, lng = 4.0, time = 4000L)

        val points = listOf(p1, p2, p3, p4)

        val filtered = HistoryRange.filterPointsByTimeRange(points, 2000L, 3000L)
        assertEquals(2, filtered.size)
        assertTrue(filtered.contains(p2))
        assertTrue(filtered.contains(p3))
    }

    @Test
    fun testCalculateThirtyDayCutoff() {
        val now = 1_700_000_000_000L
        val cutoff = HistoryRange.calculateThirtyDayCutoff(now)
        assertEquals(now - HistoryRange.THIRTY_DAYS_MS, cutoff)
    }

    @Test
    fun testFilterPointsWithin30Days() {
        val now = 1_700_000_000_000L
        val thirtyDaysMs = HistoryRange.THIRTY_DAYS_MS

        val recentPoint = HistoryPointEntity(id = 1, lat = 1.0, lng = 1.0, time = now - 1000L)
        val oldPoint = HistoryPointEntity(id = 2, lat = 2.0, lng = 2.0, time = now - thirtyDaysMs - 1000L)

        val filtered = HistoryRange.filterPointsWithin30Days(listOf(recentPoint, oldPoint), now)
        assertEquals(1, filtered.size)
        assertTrue(filtered.contains(recentPoint))
    }
}
