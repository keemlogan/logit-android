package com.logit.app.log

import android.content.Context
import android.util.Log
import com.logit.app.data.model.GeoPoint
import com.logit.app.data.model.Segment
import com.logit.app.data.model.Spot
import com.logit.app.data.model.SpotType
import com.logit.app.data.model.TransportMode
import com.logit.app.log.db.LogDatabase
import com.logit.app.log.db.RunningLogDao
import com.logit.app.log.db.RunningLogEntity
import com.logit.app.log.db.RunningPointEntity
import com.logit.app.log.db.RunningSpotEntity
import com.logit.app.util.FilterResult
import com.logit.app.util.LocationFix
import com.logit.app.util.SegmentBuilder
import com.logit.app.util.distanceMeters
import com.logit.app.util.filterLocation
import com.logit.app.util.mergeShort
import com.logit.app.util.modeForSpeed
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class Recording(
    val startedAt: Long,
    val points: List<GeoPoint>,
    val distanceMeters: Double,
    val spots: List<Spot> = emptyList(),
    val finishedAt: Long = System.currentTimeMillis(),
    val segments: List<Segment> = emptyList()
)

object LogSession {
    private const val FINISHED_LOG_FILENAME = "finished_log.json"

    private val _recording = MutableStateFlow<Recording?>(null)
    val recording: StateFlow<Recording?> = _recording.asStateFlow()

    var finished: Recording? = null

    val isRecording: Boolean
        get() = _recording.value != null

    private var dao: RunningLogDao? = null
    private var lastKeptPoint: LocationFix? = null
    private var segmentBuilder = SegmentBuilder()
    private var latestActivityMode: TransportMode? = null
    private var latestActivityTime: Long = 0L
    private var appContext: Context? = null
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))

    fun setActivityRecognitionMode(mode: TransportMode) {
        latestActivityMode = mode
        latestActivityTime = System.currentTimeMillis()
    }

    fun init(context: Context) {
        appContext = context.applicationContext
        if (dao == null) {
            dao = LogDatabase.getInstance(context).runningLogDao()
        }
        if (finished == null) {
            val file = File(context.filesDir, FINISHED_LOG_FILENAME)
            if (file.exists()) {
                try {
                    val jsonStr = file.readText()
                    val rec = jsonToRecording(jsonStr)
                    if (rec != null) {
                        finished = rec
                    }
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    Log.e("LogSession", "Error restoring finished log", e)
                }
            }
        }
    }

    fun restore(running: RunningLogEntity, points: List<RunningPointEntity>, spots: List<RunningSpotEntity>) {
        val geoPoints = points.map { GeoPoint(it.lat, it.lng) }
        lastKeptPoint = points.lastOrNull()?.let { LocationFix(it.lat, it.lng, 0f, it.time) }
        segmentBuilder = SegmentBuilder()
        for (i in points.indices) {
            val speed = if (i > 0) {
                val prev = points[i - 1]
                val curr = points[i]
                val dist = distanceMeters(GeoPoint(prev.lat, prev.lng), GeoPoint(curr.lat, curr.lng))
                val timeDeltaMs = curr.time - prev.time
                if (timeDeltaMs > 0) dist / (timeDeltaMs / 1000.0) else 0.0
            } else {
                0.0
            }
            val mode = modeForSpeed(speed)
            segmentBuilder.add(i, mode)
        }
        val restoredSegments = segmentBuilder.build()

        val spotList = spots.map { s ->
            Spot(
                id = s.id,
                title = s.title,
                location = GeoPoint(s.lat, s.lng),
                time = s.time,
                photoUrl = s.photoUri,
                type = s.type?.let { typeStr ->
                    try {
                        SpotType.valueOf(typeStr)
                    } catch (e: Exception) {
                        if (e is CancellationException) throw e
                        null
                    }
                },
                note = s.note
            )
        }
        _recording.value = Recording(
            startedAt = running.startedAt,
            points = geoPoints,
            distanceMeters = running.distanceMeters,
            spots = spotList,
            segments = restoredSegments
        )
    }

    suspend fun restoreIfNeeded(context: Context): Boolean {
        init(context)
        val d = dao ?: LogDatabase.getInstance(context).runningLogDao().also { dao = it }
        val running = d.getRunning()
        if (running != null) {
            val points = d.getPoints()
            val spots = d.getSpots()
            restore(running, points, spots)
            return true
        }
        return false
    }

    fun start(context: Context? = null) {
        val ctx = context?.applicationContext ?: appContext
        clearFinished(ctx)
        lastKeptPoint = null
        segmentBuilder = SegmentBuilder()
        latestActivityMode = null
        latestActivityTime = 0L
        val newRec = Recording(
            startedAt = System.currentTimeMillis(),
            points = emptyList(),
            distanceMeters = 0.0,
            spots = emptyList(),
            segments = emptyList()
        )
        _recording.value = newRec
        ioScope.launch {
            dao?.insert(
                RunningLogEntity(id = 1L, startedAt = newRec.startedAt, distanceMeters = 0.0),
                emptyList<RunningPointEntity>(),
                emptyList<RunningSpotEntity>()
            )
        }
    }

    fun addPoint(point: GeoPoint, accuracy: Float = 0f, time: Long = System.currentTimeMillis()): Boolean {
        return addPoint(point.lat, point.lng, accuracy, time)
    }

    fun addPoint(lat: Double, lng: Double, accuracy: Float = 0f, time: Long = System.currentTimeMillis()): Boolean {
        val current = _recording.value ?: return false
        val newFix = LocationFix(lat, lng, accuracy, time)
        val filterResult = filterLocation(lastKeptPoint, newFix)
        return when (filterResult) {
            is FilterResult.Ignored -> false
            is FilterResult.Accepted -> {
                val point = GeoPoint(lat, lng)
                val arMode = latestActivityMode
                val arTime = latestActivityTime
                val useAr = arMode != null && (System.currentTimeMillis() - arTime) <= 120_000L
                val mode = if (useAr) {
                    arMode
                } else {
                    val prevFix = lastKeptPoint
                    val dist = filterResult.distanceDelta
                    val timeDeltaMs = time - (prevFix?.time ?: time)
                    val speed = if (timeDeltaMs > 0) dist / (timeDeltaMs / 1000.0) else 0.0
                    modeForSpeed(speed)
                }
                val pointIndex = current.points.size
                segmentBuilder.add(pointIndex, mode)

                val newPoints = current.points + point
                val newDistance = current.distanceMeters + filterResult.distanceDelta
                val newSegments = segmentBuilder.build()
                val updated = current.copy(
                    points = newPoints,
                    distanceMeters = newDistance,
                    segments = newSegments
                )
                _recording.value = updated
                lastKeptPoint = newFix

                val pointEntity = RunningPointEntity(
                    lat = point.lat,
                    lng = point.lng,
                    time = time
                )
                val logEntity = RunningLogEntity(
                    id = 1L,
                    startedAt = updated.startedAt,
                    distanceMeters = updated.distanceMeters
                )
                ioScope.launch {
                    dao?.insertPoint(pointEntity)
                    dao?.insertLog(logEntity)
                }
                true
            }
        }
    }

    fun addSpot(spot: Spot) {
        val current = _recording.value
        if (current != null) {
            val updated = current.copy(
                spots = current.spots + spot
            )
            _recording.value = updated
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
            ioScope.launch {
                dao?.insertSpot(spotEntity)
            }
        } else {
            val finishedRec = finished
            if (finishedRec != null) {
                val updatedFinished = finishedRec.copy(
                    spots = finishedRec.spots + spot
                )
                finished = updatedFinished
                appContext?.let { ctx ->
                    saveFinishedToFile(ctx, updatedFinished)
                }
            }
        }
    }

    fun stop(context: Context? = null): Recording? {
        val current = _recording.value ?: return null
        val segments = mergeShort(segmentBuilder.build(), current.points)
        val rec = current.copy(finishedAt = System.currentTimeMillis(), segments = segments)
        finished = rec
        _recording.value = null
        ioScope.launch {
            dao?.clearAll()
        }
        val ctx = context?.applicationContext ?: appContext
        if (ctx != null) {
            saveFinishedToFile(ctx, rec)
        }
        return rec
    }

    fun resume(context: Context, rec: Recording) {
        clearFinished(context)
        _recording.value = rec.copy(finishedAt = 0L)
        val ctx = context.applicationContext ?: appContext
        if (ctx != null) {
            LocationService.start(ctx)
        }
    }

    fun clearFinished(context: Context? = null) {
        val ctx = context?.applicationContext ?: appContext
        val rec = finished
        if (rec != null && ctx != null) {
            for (spot in rec.spots) {
                val url = spot.photoUrl ?: continue
                try {
                    val uri = android.net.Uri.parse(url)
                    val path = uri.path
                    if (path != null) {
                        val file = File(path)
                        if (file.exists()) file.delete()
                    }
                    val fileName = uri.lastPathSegment
                    if (fileName != null) {
                        File(File(ctx.cacheDir, "photos"), fileName).takeIf { it.exists() }?.delete()
                        File(File(ctx.filesDir, "photos"), fileName).takeIf { it.exists() }?.delete()
                    }
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    Log.e("LogSession", "Error deleting spot photo file", e)
                }
            }
        }
        finished = null
        if (ctx != null) {
            try {
                val file = File(ctx.filesDir, FINISHED_LOG_FILENAME)
                if (file.exists()) {
                    file.delete()
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Log.e("LogSession", "Error deleting finished log", e)
            }
        }
    }

    fun updateFinishedSegments(context: Context, newSegments: List<Segment>) {
        val ctx = context.applicationContext
        val currentRec = finished ?: return
        val updatedRec = currentRec.copy(segments = newSegments)
        finished = updatedRec
        saveFinishedToFile(ctx, updatedRec)
    }

    fun removeFinishedSpot(context: Context, index: Int) {
        val ctx = context.applicationContext
        val currentRec = finished ?: return
        if (index !in currentRec.spots.indices) return

        val spotToRemove = currentRec.spots[index]
        val newSpots = currentRec.spots.filterIndexed { i, _ -> i != index }
        val updatedRec = currentRec.copy(spots = newSpots)
        finished = updatedRec

        val url = spotToRemove.photoUrl
        if (url != null) {
            try {
                val uri = android.net.Uri.parse(url)
                val path = uri.path
                if (path != null) {
                    val file = File(path)
                    if (file.exists()) file.delete()
                }
                val fileName = uri.lastPathSegment
                if (fileName != null) {
                    File(File(ctx.cacheDir, "photos"), fileName).takeIf { it.exists() }?.delete()
                    File(File(ctx.filesDir, "photos"), fileName).takeIf { it.exists() }?.delete()
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Log.e("LogSession", "Error deleting spot photo file", e)
            }
        }

        saveFinishedToFile(ctx, updatedRec)
    }

    suspend fun clear(context: Context) {
        init(context)
        _recording.value = null
        lastKeptPoint = null
        segmentBuilder = SegmentBuilder()
        latestActivityMode = null
        latestActivityTime = 0L
        clearFinished(context)
        dao?.clearAll()
    }

    private fun saveFinishedToFile(context: Context, rec: Recording) {
        try {
            val file = File(context.filesDir, FINISHED_LOG_FILENAME)
            val json = recordingToJson(rec)
            file.writeText(json)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.e("LogSession", "Error saving finished log", e)
        }
    }

    private fun recordingToJson(rec: Recording): String {
        val obj = JSONObject()
        obj.put("startedAt", rec.startedAt)
        obj.put("finishedAt", rec.finishedAt)
        obj.put("distanceMeters", rec.distanceMeters)

        val pointsArr = JSONArray()
        for (pt in rec.points) {
            val ptObj = JSONObject()
            ptObj.put("lat", pt.lat)
            ptObj.put("lng", pt.lng)
            pointsArr.put(ptObj)
        }
        obj.put("points", pointsArr)

        val segmentsArr = JSONArray()
        for (seg in rec.segments) {
            val segObj = JSONObject()
            segObj.put("from", seg.from)
            segObj.put("to", seg.to)
            segObj.put("mode", seg.mode.name)
            segmentsArr.put(segObj)
        }
        obj.put("segments", segmentsArr)

        val spotsArr = JSONArray()
        for (sp in rec.spots) {
            val spObj = JSONObject()
            spObj.put("id", sp.id)
            spObj.put("title", sp.title)
            val locObj = JSONObject()
            locObj.put("lat", sp.location.lat)
            locObj.put("lng", sp.location.lng)
            spObj.put("location", locObj)
            spObj.put("time", sp.time)
            if (sp.photoUrl != null) spObj.put("photoUrl", sp.photoUrl)
            if (sp.type != null) spObj.put("type", sp.type.name)
            if (sp.note != null) spObj.put("note", sp.note)
            spotsArr.put(spObj)
        }
        obj.put("spots", spotsArr)

        return obj.toString()
    }

    private fun jsonToRecording(jsonStr: String): Recording? {
        return try {
            val obj = JSONObject(jsonStr)
            val startedAt = obj.getLong("startedAt")
            val finishedAt = obj.optLong("finishedAt", System.currentTimeMillis())
            val distanceMeters = obj.getDouble("distanceMeters")

            val pointsArr = obj.getJSONArray("points")
            val points = ArrayList<GeoPoint>(pointsArr.length())
            for (i in 0 until pointsArr.length()) {
                val ptObj = pointsArr.getJSONObject(i)
                points.add(GeoPoint(ptObj.getDouble("lat"), ptObj.getDouble("lng")))
            }

            val segmentsArr = obj.optJSONArray("segments")
            val segments = ArrayList<Segment>()
            if (segmentsArr != null) {
                for (i in 0 until segmentsArr.length()) {
                    val segObj = segmentsArr.getJSONObject(i)
                    val from = segObj.getInt("from")
                    val to = segObj.getInt("to")
                    val modeStr = segObj.getString("mode")
                    val mode = try {
                        TransportMode.valueOf(modeStr)
                    } catch (e: Exception) {
                        if (e is CancellationException) throw e
                        TransportMode.WALK
                    }
                    segments.add(Segment(from, to, mode))
                }
            }

            val spotsArr = obj.getJSONArray("spots")
            val spots = ArrayList<Spot>(spotsArr.length())
            for (i in 0 until spotsArr.length()) {
                val spObj = spotsArr.getJSONObject(i)
                val locObj = spObj.getJSONObject("location")
                val photoUrl = if (spObj.has("photoUrl") && !spObj.isNull("photoUrl")) spObj.getString("photoUrl") else null
                val typeStr = if (spObj.has("type") && !spObj.isNull("type")) spObj.getString("type") else null
                val spotType = typeStr?.let {
                    try {
                        SpotType.valueOf(it)
                    } catch (e: Exception) {
                        if (e is CancellationException) throw e
                        null
                    }
                }
                val note = if (spObj.has("note") && !spObj.isNull("note")) spObj.getString("note") else null

                spots.add(
                    Spot(
                        id = spObj.getString("id"),
                        title = spObj.getString("title"),
                        location = GeoPoint(locObj.getDouble("lat"), locObj.getDouble("lng")),
                        time = spObj.getLong("time"),
                        photoUrl = photoUrl,
                        type = spotType,
                        note = note
                    )
                )
            }

            Recording(
                startedAt = startedAt,
                points = points,
                distanceMeters = distanceMeters,
                spots = spots,
                finishedAt = finishedAt,
                segments = segments
            )
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            null
        }
    }
}
