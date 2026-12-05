package com.logit.app

import android.app.Application
import android.location.Geocoder
import android.net.Uri
import android.util.Log
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.storage.FirebaseStorage
import com.logit.app.data.Repositories
import com.logit.app.data.firestore.FirestoreUsers
import com.logit.app.data.model.LogEntry
import com.logit.app.data.model.Segment
import com.logit.app.data.model.TransportMode
import com.logit.app.data.model.Visibility
import com.logit.app.data.sample.SampleUsers
import com.logit.app.log.LogSession
import com.logit.app.util.PhotoCompressor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.Locale

sealed class PublishUiState {
    object Idle : PublishUiState()
    data class Uploading(val done: Int, val total: Int) : PublishUiState()
    data class Done(val queued: Boolean = false, val photoSkipped: Boolean = false) : PublishUiState()
    data class Error(@param:StringRes val messageResId: Int) : PublishUiState()
}

class PublishViewModel(application: Application) : AndroidViewModel(application) {

    private val _state = MutableStateFlow<PublishUiState>(PublishUiState.Idle)
    val state: StateFlow<PublishUiState> = _state.asStateFlow()

    var selectedVisibility: Visibility = Visibility.FOLLOWERS
    var title: String = application.getString(R.string.publish_default_title)
    var caption: String = ""
    val selectedTags = mutableSetOf<String>()

    var segments: List<Segment> = emptyList()
        get() {
            if (field.isEmpty() && LogSession.finished?.segments != null) {
                field = LogSession.finished?.segments ?: emptyList()
            }
            return field
        }
        set(value) {
            field = value
        }

    fun updateSegmentMode(context: android.content.Context, index: Int, mode: TransportMode) {
        val currentSegments = segments.toMutableList()
        if (index in currentSegments.indices) {
            currentSegments[index] = currentSegments[index].copy(mode = mode)
            segments = mergeAdjacent(currentSegments)
            LogSession.updateFinishedSegments(context, segments)
        }
    }

    fun mergeSegment(context: android.content.Context, index: Int) {
        segments = mergeSegmentHelper(segments, index)
        LogSession.updateFinishedSegments(context, segments)
    }

    private fun mergeSegmentHelper(segments: List<Segment>, index: Int): List<Segment> {
        if (index <= 0 || index >= segments.size) return segments
        val mutable = segments.toMutableList()
        val prev = mutable[index - 1]
        val curr = mutable[index]
        mutable[index - 1] = prev.copy(to = curr.to)
        mutable.removeAt(index)
        return mergeAdjacent(mutable)
    }

    private fun mergeAdjacent(segments: List<Segment>): List<Segment> {
        if (segments.isEmpty()) return emptyList()
        val result = mutableListOf<Segment>()
        for (seg in segments) {
            if (result.isEmpty()) {
                result.add(seg)
            } else {
                val last = result.last()
                if (last.mode == seg.mode) {
                    result[result.size - 1] = last.copy(to = seg.to)
                } else {
                    result.add(seg)
                }
            }
        }
        return result
    }

    private val repository get() = Repositories.logs

    fun resetState() {
        _state.value = PublishUiState.Idle
    }

    fun publishLog(
        title: String,
        caption: String,
        tags: List<String>,
        visibility: Visibility
    ) {
        if (_state.value is PublishUiState.Uploading) return

        val recording = LogSession.finished
        if (recording == null || recording.points.isEmpty() || recording.distanceMeters <= 0.0) {
            _state.value = PublishUiState.Error(R.string.publish_error_no_route)
            return
        }

        viewModelScope.launch {
            val context = getApplication<Application>()
            var isUploadingPhotos = false
            var photoSkipped = false
            try {
                val firstPoint = recording.points.firstOrNull()
                val (countryCode, area) = if (firstPoint != null) {
                    withContext(Dispatchers.IO) {
                        try {
                            val geocoder = Geocoder(context, Locale.getDefault())
                            val addresses = geocoder.getFromLocation(firstPoint.lat, firstPoint.lng, 1)
                            val address = addresses?.firstOrNull()
                            val cc = address?.countryCode ?: "KR"
                            val ar = address?.subLocality?.takeIf { it.isNotBlank() }
                                ?: address?.locality?.takeIf { it.isNotBlank() }
                                ?: address?.adminArea?.takeIf { it.isNotBlank() }
                                ?: ""
                            Pair(cc, ar)
                        } catch (e: Exception) {
                            if (e is CancellationException) throw e
                            Pair("KR", "")
                        }
                    }
                } else {
                    Pair("KR", "")
                }

                val logId = "log_${System.currentTimeMillis()}"
                val uid = FirebaseAuth.getInstance().currentUser?.uid ?: SampleUsers.ME.id

                val localPhotoSpots = recording.spots.filter { spot ->
                    val uri = spot.photoUrl?.let { runCatching { Uri.parse(it) }.getOrNull() }
                    if (uri != null && (uri.scheme == "content" || uri.scheme == "file")) {
                        if (uri.scheme == "file") {
                            val path = uri.path
                            path != null && File(path).exists()
                        } else {
                            try {
                                context.contentResolver.openInputStream(uri)?.use { } != null
                            } catch (_: Exception) {
                                false
                            }
                        }
                    } else false
                }
                val totalPhotos = localPhotoSpots.size
                var currentPhotoIndex = 0

                _state.value = PublishUiState.Uploading(done = 0, total = totalPhotos)

                val updatedSpots = recording.spots.map { spot ->
                    val uri = spot.photoUrl?.let { runCatching { Uri.parse(it) }.getOrNull() }
                    if (uri != null && (uri.scheme == "content" || uri.scheme == "file")) {
                        val fileMissing = if (uri.scheme == "file") {
                            val path = uri.path
                            path == null || !File(path).exists()
                        } else {
                            try {
                                context.contentResolver.openInputStream(uri)?.use { } == null
                            } catch (e: Exception) {
                                if (e is CancellationException) throw e
                                true
                            }
                        }

                        if (fileMissing) {
                            photoSkipped = true
                            spot.copy(photoUrl = null)
                        } else {
                            currentPhotoIndex++
                            _state.value = PublishUiState.Uploading(done = currentPhotoIndex, total = totalPhotos)
                            isUploadingPhotos = true
                            val compressedBytes = PhotoCompressor.compress(context, uri)
                            val storageRef = FirebaseStorage.getInstance().reference.child("photos/$uid/$logId/${spot.id}.jpg")
                            
                            val putResult = withTimeoutOrNull(20_000) {
                                storageRef.putBytes(compressedBytes).await()
                                true
                            }
                            if (putResult == null) {
                                isUploadingPhotos = false
                                _state.value = PublishUiState.Error(R.string.publish_error_photo_upload_network)
                                return@launch
                            }

                            val downloadUrlResult = withTimeoutOrNull(20_000) {
                                storageRef.downloadUrl.await().toString()
                            }
                            if (downloadUrlResult == null) {
                                isUploadingPhotos = false
                                _state.value = PublishUiState.Error(R.string.publish_error_photo_upload_network)
                                return@launch
                            }
                            val downloadUrl = downloadUrlResult
                            spot.copy(photoUrl = downloadUrl)
                        }
                    } else {
                        spot
                    }
                }
                isUploadingPhotos = false

                val authorName = if (FirebaseAuth.getInstance().currentUser != null) {
                    try {
                        FirestoreUsers.get(uid)?.displayName ?: SampleUsers.ME.displayName
                    } catch (_: Exception) {
                        SampleUsers.ME.displayName
                    }
                } else {
                    SampleUsers.ME.displayName
                }

                val logEntry = LogEntry(
                    id = logId,
                    authorId = uid,
                    authorName = authorName,
                    title = title,
                    caption = caption,
                    tags = tags,
                    countryCode = countryCode,
                    area = area,
                    route = recording.points,
                    segments = segments.ifEmpty { recording.segments },
                    spots = updatedSpots,
                    startedAt = recording.startedAt,
                    endedAt = recording.finishedAt,
                    distanceMeters = recording.distanceMeters,
                    visibility = visibility,
                    saveCount = 0,
                    createdAt = System.currentTimeMillis()
                )

                val confirmed = repository.publish(logEntry)
                LogSession.clearFinished(context)
                _state.value = PublishUiState.Done(queued = !confirmed, photoSkipped = photoSkipped)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Log.e("PublishViewModel", "Publish failed", e)
                val errorRes = if (isUploadingPhotos) {
                    R.string.publish_error_photo_upload_failed
                } else {
                    R.string.publish_error_network
                }
                _state.value = PublishUiState.Error(errorRes)
            }
        }
    }
}
