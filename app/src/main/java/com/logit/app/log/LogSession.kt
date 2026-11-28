package com.logit.app.log

import android.content.Context
import com.logit.app.data.model.GeoPoint
import com.logit.app.data.model.Spot
import com.logit.app.log.db.LogDatabase
import com.logit.app.log.db.RunningLogDao
import com.logit.app.log.db.RunningLogEntity
import com.logit.app.log.db.RunningPointEntity
import com.logit.app.log.db.RunningSpotEntity
import com.logit.app.util.distanceMeters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class Recording(
    val startedAt: Long,
    val points: List<GeoPoint>,
    val distanceMeters: Double,
    val spots: List<Spot> = emptyList(),
    val finishedAt: Long = System.currentTimeMillis()
)

object LogSession {
    private val _recording = MutableStateFlow<Recording?>(null)
    val recording: StateFlow<Recording?> = _recording.asStateFlow()

    var finished: Recording? = null

    val isRecording: Boolean
        get() = _recording.value != null

    private var dao: RunningLogDao? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()

    fun init(context: Context) {
        if (dao == null) {
            dao = LogDatabase.getInstance(context).runningLogDao()
        }
    }

    fun start() {
        finished = null
        val newRec = Recording(
            startedAt = System.currentTimeMillis(),
            points = emptyList(),
            distanceMeters = 0.0,
            spots = emptyList()
        )
        _recording.value = newRec
        scope.launch {
            mutex.withLock {
                dao?.insert(
                    RunningLogEntity(id = 1L, startedAt = newRec.startedAt, distanceMeters = 0.0),
                    emptyList(),
                    emptyList()
                )
            }
        }
    }

    fun addPoint(point: GeoPoint) {
        val current = _recording.value ?: return
        val newPoints = current.points + point
        val distanceDelta = if (current.points.isNotEmpty()) {
            distanceMeters(current.points.last(), point)
        } else {
            0.0
        }
        val newDistance = current.distanceMeters + distanceDelta
        val updated = current.copy(
            points = newPoints,
            distanceMeters = newDistance
        )
        _recording.value = updated

        val pointEntity = RunningPointEntity(
            lat = point.lat,
            lng = point.lng,
            time = System.currentTimeMillis()
        )
        val logEntity = RunningLogEntity(
            id = 1L,
            startedAt = updated.startedAt,
            distanceMeters = updated.distanceMeters
        )
        scope.launch {
            mutex.withLock {
                dao?.insertPoint(pointEntity)
                dao?.insertLog(logEntity)
            }
        }
    }

    fun addSpot(spot: Spot) {
        val current = _recording.value
        val spotEntity = RunningSpotEntity(
            id = spot.id,
            title = spot.title,
            lat = spot.location.lat,
            lng = spot.location.lng,
            time = spot.time,
            type = spot.type?.name,
            note = spot.note,
            photoUri = spot.photoUrl
        )
        if (current != null) {
            val updated = current.copy(
                spots = current.spots + spot
            )
            _recording.value = updated
            scope.launch {
                mutex.withLock {
                    dao?.insertSpot(spotEntity)
                }
            }
        } else {
            val finishedRec = finished
            if (finishedRec != null) {
                val updatedFinished = finishedRec.copy(
                    spots = finishedRec.spots + spot
                )
                finished = updatedFinished
                scope.launch {
                    mutex.withLock {
                        dao?.insertSpot(spotEntity)
                    }
                }
            }
        }
    }

    fun stop(): Recording? {
        val rec = _recording.value?.copy(finishedAt = System.currentTimeMillis())
        finished = rec
        _recording.value = null
        scope.launch {
            mutex.withLock {
                dao?.clearAll()
            }
        }
        return rec
    }
}
