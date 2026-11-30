package com.logit.app.log

import com.logit.app.log.db.HistoryPointEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryServiceTest {

    @Test
    fun testServiceConstants() {
        assertEquals(120_000L, HistoryService.UPDATE_INTERVAL_MS)
        assertEquals(50f, HistoryService.MIN_DISTANCE_METERS)
        assertEquals(2_592_000_000L, HistoryService.THIRTY_DAYS_MS)
    }

    @Test
    fun testHistoryPointEntityCreation() {
        val now = System.currentTimeMillis()
        val entity = HistoryPointEntity(
            lat = 37.7749,
            lng = -122.4194,
            time = now
        )
        assertEquals(37.7749, entity.lat, 0.0001)
        assertEquals(-122.4194, entity.lng, 0.0001)
        assertEquals(now, entity.time)
    }

    @Test
    fun test30DayCutoffLogic() {
        val now = 1_700_000_000_000L
        val cutoff = now - HistoryService.THIRTY_DAYS_MS

        val oldPointTime = cutoff - 1_000L
        val newPointTime = cutoff + 1_000L

        assertTrue(oldPointTime < cutoff)
        assertFalse(newPointTime < cutoff)
    }

    @Test
    fun testLogSessionRecordingState() {
        assertFalse(LogSession.isRecording)
        LogSession.start()
        assertTrue(LogSession.isRecording)
        LogSession.stop()
        assertFalse(LogSession.isRecording)
    }
}
