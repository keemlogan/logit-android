package com.logit.app.log

import com.logit.app.data.model.GeoPoint
import com.logit.app.data.model.Spot
import com.logit.app.util.distanceMeters
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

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

    fun start() {
        finished = null
        _recording.value = Recording(
            startedAt = System.currentTimeMillis(),
            points = emptyList(),
            distanceMeters = 0.0,
            spots = emptyList()
        )
    }

    fun addPoint(point: GeoPoint) {
        val current = _recording.value ?: return
        val newPoints = current.points + point
        val distanceDelta = if (current.points.isNotEmpty()) {
            distanceMeters(current.points.last(), point)
        } else {
            0.0
        }
        _recording.value = current.copy(
            points = newPoints,
            distanceMeters = current.distanceMeters + distanceDelta
        )
    }

    fun addSpot(spot: Spot) {
        val current = _recording.value
        if (current != null) {
            _recording.value = current.copy(
                spots = current.spots + spot
            )
        } else {
            val finishedRec = finished
            if (finishedRec != null) {
                finished = finishedRec.copy(
                    spots = finishedRec.spots + spot
                )
            }
        }
    }

    fun stop(): Recording? {
        val rec = _recording.value?.copy(finishedAt = System.currentTimeMillis())
        finished = rec
        _recording.value = null
        return rec
    }
}
