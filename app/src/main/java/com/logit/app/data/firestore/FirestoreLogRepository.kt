package com.logit.app.data.firestore

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.GeoPoint as FirebaseGeoPoint
import com.logit.app.data.LogRepository
import com.logit.app.data.model.GeoPoint
import com.logit.app.data.model.LogEntry
import com.logit.app.data.model.Segment
import com.logit.app.data.model.Spot
import com.logit.app.data.model.SpotType
import com.logit.app.data.model.TransportMode
import com.logit.app.data.model.Visibility
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

class FirestoreLogRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) : LogRepository {

    override suspend fun publicLogs(countryCode: String): List<LogEntry> {
        val snapshot = db.collection("logs")
            .whereEqualTo("visibility", Visibility.PUBLIC.name)
            .whereEqualTo("countryCode", countryCode)
            .get()
            .await()

        if (snapshot.isEmpty && snapshot.metadata.isFromCache) {
            throw java.io.IOException("offline")
        }

        return snapshot.documents
            .mapNotNull { it.toLogEntry() }
            .sortedByDescending { it.createdAt }
    }

    override suspend fun feedLogs(viewerId: String): List<LogEntry> {
        val followeeSnapshots = db.collection("follows")
            .whereEqualTo("followerId", viewerId)
            .get()
            .await()

        val followeeIds = followeeSnapshots.documents.mapNotNull { doc ->
            doc.getString("followeeId") ?: doc.id.substringAfter('_', "").takeIf { it.isNotBlank() }
        }.filter { it != viewerId }.toSet()

        val followerSnapshots = db.collection("follows")
            .whereEqualTo("followeeId", viewerId)
            .get()
            .await()

        val followerIdsOfViewer = followerSnapshots.documents.mapNotNull { doc ->
            doc.getString("followerId") ?: doc.id.substringBefore('_', "").takeIf { it.isNotBlank() }
        }.toSet()

        val allLogs = mutableListOf<LogEntry>()

        // 1. My own logs (authorId == viewerId)
        val myLogsSnapshot = db.collection("logs")
            .whereEqualTo("authorId", viewerId)
            .get()
            .await()
        allLogs.addAll(myLogsSnapshot.documents.mapNotNull { it.toLogEntry() })

        val followeeQuerySnapshots = mutableListOf<com.google.firebase.firestore.QuerySnapshot>()
        // 2. One query per author I follow
        for (followeeId in followeeIds) {
            val isMutual = followerIdsOfViewer.contains(followeeId)
            val visibilities = if (isMutual) {
                listOf(Visibility.PUBLIC.name, Visibility.FOLLOWERS.name, Visibility.FRIENDS.name)
            } else {
                listOf(Visibility.PUBLIC.name, Visibility.FOLLOWERS.name)
            }

            val snapshot = db.collection("logs")
                .whereEqualTo("authorId", followeeId)
                .whereIn("visibility", visibilities)
                .get()
                .await()

            followeeQuerySnapshots.add(snapshot)
            allLogs.addAll(snapshot.documents.mapNotNull { it.toLogEntry() })
        }

        if (allLogs.isEmpty() && myLogsSnapshot.metadata.isFromCache && followeeQuerySnapshots.all { it.isEmpty && it.metadata.isFromCache }) {
            throw java.io.IOException("offline")
        }

        return allLogs.distinctBy { it.id }.sortedByDescending { it.createdAt }
    }

    override suspend fun profileLogs(viewerId: String, authorId: String): List<LogEntry> {
        val isOwner = viewerId == authorId
        val visibilities = if (isOwner) {
            null
        } else {
            val iFollow = db.collection("follows")
                .document("${viewerId}_${authorId}")
                .get()
                .await()
                .exists()

            val theyFollow = db.collection("follows")
                .document("${authorId}_${viewerId}")
                .get()
                .await()
                .exists()

            val isMutual = iFollow && theyFollow

            when {
                isMutual -> listOf(Visibility.PUBLIC.name, Visibility.FOLLOWERS.name, Visibility.FRIENDS.name)
                iFollow -> listOf(Visibility.PUBLIC.name, Visibility.FOLLOWERS.name)
                else -> listOf(Visibility.PUBLIC.name)
            }
        }

        val query = if (visibilities != null) {
            db.collection("logs")
                .whereEqualTo("authorId", authorId)
                .whereIn("visibility", visibilities)
        } else {
            db.collection("logs")
                .whereEqualTo("authorId", authorId)
        }

        val snapshot = query.get().await()

        if (snapshot.isEmpty && snapshot.metadata.isFromCache) {
            throw java.io.IOException("offline")
        }

        return snapshot.documents
            .mapNotNull { it.toLogEntry() }
            .sortedByDescending { it.createdAt }
    }

    override suspend fun log(id: String): LogEntry? {
        return try {
            val snapshot = db.collection("logs")
                .document(id)
                .get()
                .await()
            if (!snapshot.exists()) return null
            snapshot.toLogEntry()
        } catch (e: com.google.firebase.firestore.FirebaseFirestoreException) {
            if (e.code == com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED ||
                e.code == com.google.firebase.firestore.FirebaseFirestoreException.Code.NOT_FOUND) {
                null
            } else {
                throw e
            }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            val cause = e.cause
            if (cause is com.google.firebase.firestore.FirebaseFirestoreException) {
                if (cause.code == com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED ||
                    cause.code == com.google.firebase.firestore.FirebaseFirestoreException.Code.NOT_FOUND) {
                    return null
                }
            }
            if (e.message?.contains("PERMISSION_DENIED") == true || e.message?.contains("NOT_FOUND") == true) {
                return null
            }
            throw e
        }
    }

    override suspend fun publish(log: LogEntry): Boolean {
        val map = logToMap(log)
        val result = withTimeoutOrNull(10_000) {
            db.collection("logs")
                .document(log.id)
                .set(map)
                .await()
            true
        }
        return result != null
    }

    override suspend fun update(log: LogEntry): Boolean {
        val map = mapOf(
            "title" to log.title,
            "caption" to log.caption,
            "tags" to log.tags,
            "visibility" to log.visibility.name,
            "segments" to log.segments.map { mapOf("from" to it.from, "to" to it.to, "mode" to it.mode.name) },
            "spots" to log.spots.map { spot ->
                mapOf(
                    "id" to spot.id,
                    "title" to spot.title,
                    "location" to mapOf("lat" to spot.location.lat, "lng" to spot.location.lng),
                    "time" to spot.time,
                    "photoUrl" to spot.photoUrl,
                    "type" to spot.type?.name,
                    "note" to spot.note
                )
            }
        )
        val result = withTimeoutOrNull(10_000) {
            db.collection("logs")
                .document(log.id)
                .update(map)
                .await()
            true
        }
        return result != null
    }

    private fun logToMap(log: LogEntry): Map<String, Any?> {
        return mapOf(
            "id" to log.id,
            "authorId" to log.authorId,
            "authorName" to log.authorName,
            "title" to log.title,
            "caption" to log.caption,
            "tags" to log.tags,
            "countryCode" to log.countryCode,
            "area" to log.area,
            "route" to log.route.map { mapOf("lat" to it.lat, "lng" to it.lng) },
            "segments" to log.segments.map { mapOf("from" to it.from, "to" to it.to, "mode" to it.mode.name) },
            "spots" to log.spots.map { spot ->
                mapOf(
                    "id" to spot.id,
                    "title" to spot.title,
                    "location" to mapOf("lat" to spot.location.lat, "lng" to spot.location.lng),
                    "time" to spot.time,
                    "photoUrl" to spot.photoUrl,
                    "type" to spot.type?.name,
                    "note" to spot.note
                )
            },
            "startedAt" to log.startedAt,
            "endedAt" to log.endedAt,
            "distanceMeters" to log.distanceMeters,
            "visibility" to log.visibility.name,
            "saveCount" to log.saveCount,
            "createdAt" to log.createdAt
        )
    }

    companion object {
        fun parseLogMap(docId: String, map: Map<String, Any?>): LogEntry? {
            return runCatching {
                val id = (map["id"] as? String) ?: docId
                val authorId = (map["authorId"] as? String) ?: ""
                val authorName = (map["authorName"] as? String) ?: ""
                val title = (map["title"] as? String) ?: ""
                val caption = (map["caption"] as? String) ?: ""
                @Suppress("UNCHECKED_CAST")
                val tags = (map["tags"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                val countryCode = (map["countryCode"] as? String) ?: ""
                val area = (map["area"] as? String) ?: ""

                val rawRoute = map["route"] as? List<*>
                val route = rawRoute?.mapNotNull { item ->
                    when (item) {
                        is Map<*, *> -> {
                            val lat = (item["lat"] as? Number)?.toDouble() ?: 0.0
                            val lng = (item["lng"] as? Number)?.toDouble() ?: 0.0
                            GeoPoint(lat, lng)
                        }
                        is FirebaseGeoPoint -> {
                            GeoPoint(item.latitude, item.longitude)
                        }
                        else -> null
                    }
                } ?: emptyList()

                val rawSegments = map["segments"] as? List<*>
                val segments = rawSegments?.mapNotNull { item ->
                    val segMap = item as? Map<*, *> ?: return@mapNotNull null
                    val from = (segMap["from"] as? Number)?.toInt() ?: 0
                    val to = (segMap["to"] as? Number)?.toInt() ?: 0
                    val modeStr = segMap["mode"] as? String
                    val mode = modeStr?.let { runCatching { TransportMode.valueOf(it) }.getOrNull() } ?: TransportMode.WALK
                    Segment(from, to, mode)
                } ?: emptyList()

                val rawSpots = map["spots"] as? List<*>
                val spots = rawSpots?.mapNotNull { item ->
                    val spotMap = item as? Map<*, *> ?: return@mapNotNull null
                    val spotId = (spotMap["id"] as? String) ?: UUID.randomUUID().toString()
                    val spotTitle = (spotMap["title"] as? String) ?: ""
                    val locationObj = spotMap["location"]
                    val loc = when (locationObj) {
                        is Map<*, *> -> GeoPoint(
                            (locationObj["lat"] as? Number)?.toDouble() ?: 0.0,
                            (locationObj["lng"] as? Number)?.toDouble() ?: 0.0
                        )
                        is FirebaseGeoPoint -> GeoPoint(
                            locationObj.latitude,
                            locationObj.longitude
                        )
                        else -> GeoPoint(0.0, 0.0)
                    }
                    val time = (spotMap["time"] as? Number)?.toLong() ?: System.currentTimeMillis()
                    val photoUrl = spotMap["photoUrl"] as? String
                    val typeStr = spotMap["type"] as? String
                    val type = typeStr?.let { runCatching { SpotType.valueOf(it) }.getOrNull() }
                    val note = spotMap["note"] as? String
                    Spot(spotId, spotTitle, loc, time, photoUrl, type, note)
                } ?: emptyList()

                val startedAt = (map["startedAt"] as? Number)?.toLong() ?: System.currentTimeMillis()
                val endedAt = (map["endedAt"] as? Number)?.toLong() ?: System.currentTimeMillis()
                val distanceMeters = (map["distanceMeters"] as? Number)?.toDouble() ?: 0.0
                val visibilityStr = map["visibility"] as? String
                val visibility = visibilityStr?.let { runCatching { Visibility.valueOf(it) }.getOrNull() } ?: Visibility.FOLLOWERS
                val saveCount = (map["saveCount"] as? Number)?.toInt() ?: 0
                val createdAt = (map["createdAt"] as? Number)?.toLong() ?: System.currentTimeMillis()

                LogEntry(
                    id = id,
                    authorId = authorId,
                    authorName = authorName,
                    title = title,
                    caption = caption,
                    tags = tags,
                    countryCode = countryCode,
                    area = area,
                    route = route,
                    segments = segments,
                    spots = spots,
                    startedAt = startedAt,
                    endedAt = endedAt,
                    distanceMeters = distanceMeters,
                    visibility = visibility,
                    saveCount = saveCount,
                    createdAt = createdAt
                )
            }.getOrNull()
        }
    }

    private fun DocumentSnapshot.toLogEntry(): LogEntry? {
        if (!exists()) return null
        return runCatching {
            parseLogMap(id, data ?: emptyMap())
        }.getOrNull()
    }
}
