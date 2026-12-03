package com.logit.app.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object SavedLogs {
    private val _savedIds = MutableStateFlow<Set<String>>(emptySet())
    val savedIds: StateFlow<Set<String>> = _savedIds.asStateFlow()

    fun toggle(id: String) {
        val current = _savedIds.value
        _savedIds.value = if (id in current) {
            current - id
        } else {
            current + id
        }
    }

    fun isSaved(id: String): Boolean {
        return id in _savedIds.value
    }

    fun clear() {
        _savedIds.value = emptySet()
    }
}
