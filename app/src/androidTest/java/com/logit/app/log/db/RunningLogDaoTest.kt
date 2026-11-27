package com.logit.app.log.db

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException

@RunWith(AndroidJUnit4::class)
class RunningLogDaoTest {
    private lateinit var db: LogDatabase
    private lateinit var dao: RunningLogDao

    @Before
    fun createDb() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, LogDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = db.runningLogDao()
    }

    @After
    @Throws(IOException::class)
    fun closeDb() {
        db.close()
    }

    @Test
    @Throws(Exception::class)
    fun writeAndReadRunningLog() = runBlocking {
        val log = RunningLogEntity(id = 1L, startedAt = 1000L, distanceMeters = 50.5)
        val points = listOf(
            RunningPointEntity(lat = 37.7749, lng = -122.4194, time = 1001L),
            RunningPointEntity(lat = 37.7750, lng = -122.4195, time = 1002L)
        )
        val spots = listOf(
            RunningSpotEntity(id = "spot1", title = "Café", lat = 37.7749, lng = -122.4194, time = 1001L, type = "CAFE", note = "Good coffee", photoUri = null)
        )

        dao.insert(log, points, spots)

        val fetchedLog = dao.getRunning()
        assertNotNull(fetchedLog)
        assertEquals(1L, fetchedLog?.id)
        assertEquals(1000L, fetchedLog?.startedAt)
        assertEquals(50.5, fetchedLog?.distanceMeters ?: 0.0, 0.001)

        val fetchedPoints = dao.getPoints()
        assertEquals(2, fetchedPoints.size)
        assertEquals(37.7749, fetchedPoints[0].lat, 0.0001)

        val fetchedSpots = dao.getSpots()
        assertEquals(1, fetchedSpots.size)
        assertEquals("Café", fetchedSpots[0].title)

        dao.clearAll()
        assertNull(dao.getRunning())
        assertEquals(0, dao.getPoints().size)
        assertEquals(0, dao.getSpots().size)
    }
}
