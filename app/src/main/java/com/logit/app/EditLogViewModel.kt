package com.logit.app

import androidx.lifecycle.ViewModel
import com.logit.app.data.model.LogEntry
import com.logit.app.data.model.Segment
import com.logit.app.data.model.Spot
import com.logit.app.data.model.TransportMode
import com.logit.app.data.model.Visibility

class EditLogViewModel : ViewModel() {

    var loadedLog: LogEntry? = null
    var isInitialized: Boolean = false

    var title: String = ""
    var caption: String = ""
    var selectedVisibility: Visibility = Visibility.FOLLOWERS
    val selectedTags: MutableSet<String> = mutableSetOf()
    var segments: MutableList<Segment> = mutableListOf()
    var spots: MutableList<Spot> = mutableListOf()

    var initialTitle: String = ""
    var initialCaption: String = ""
    var initialVisibility: Visibility = Visibility.FOLLOWERS
    var initialTags: Set<String> = emptySet()
    var initialSegments: List<Segment> = emptyList()
    var initialSpots: List<Spot> = emptyList()

    var isSaving: Boolean = false

    fun initFromLog(log: LogEntry) {
        if (isInitialized) return
        loadedLog = log
        isInitialized = true

        initialTitle = log.title
        initialCaption = log.caption
        initialVisibility = log.visibility
        initialTags = log.tags.toSet()
        initialSegments = log.segments.toList()
        initialSpots = log.spots.toList()

        title = log.title
        caption = log.caption
        selectedVisibility = log.visibility
        selectedTags.clear()
        selectedTags.addAll(log.tags)
        segments = log.segments.toMutableList()
        spots = log.spots.toMutableList()
    }

    fun updateSegmentMode(index: Int, mode: TransportMode) {
        val currentSegments = segments.toMutableList()
        if (index in currentSegments.indices) {
            currentSegments[index] = currentSegments[index].copy(mode = mode)
            segments = mergeAdjacent(currentSegments).toMutableList()
        }
    }

    fun mergeSegment(index: Int) {
        if (index <= 0 || index >= segments.size) return
        val prev = segments[index - 1]
        val curr = segments[index]
        segments[index - 1] = prev.copy(to = curr.to)
        segments.removeAt(index)
        segments = mergeAdjacent(segments).toMutableList()
    }

    private fun mergeAdjacent(segs: List<Segment>): List<Segment> {
        if (segs.isEmpty()) return emptyList()
        val result = mutableListOf<Segment>()
        for (seg in segs) {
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

    fun hasChanges(): Boolean {
        val currentTitle = title.trim()
        val currentCaption = caption.trim()
        return currentTitle != initialTitle ||
                currentCaption != initialCaption ||
                selectedTags != initialTags ||
                selectedVisibility != initialVisibility ||
                segments != initialSegments ||
                spots != initialSpots
    }
}
