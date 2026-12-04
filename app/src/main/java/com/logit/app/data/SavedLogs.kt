package com.logit.app.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

object SavedLogs {
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val db: FirebaseFirestore get() = FirebaseFirestore.getInstance()

    private val _savedIds = MutableStateFlow<Set<String>>(emptySet())
    val savedIds: StateFlow<Set<String>> = _savedIds.asStateFlow()

    suspend fun load(uid: String) {
        try {
            val snapshot = db.collection("users")
                .document(uid)
                .collection("saved")
                .get()
                .await()
            val ids = snapshot.documents.map { it.id }.toSet()
            _savedIds.value = ids
        } catch (_: Exception) {}
    }

    fun toggle(id: String) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val current = _savedIds.value
        val isCurrentlySaved = id in current

        _savedIds.value = if (isCurrentlySaved) {
            current - id
        } else {
            current + id
        }

        scope.launch {
            try {
                val batch = db.batch()
                val savedRef = db.collection("users").document(uid).collection("saved").document(id)
                val logRef = db.collection("logs").document(id)

                if (isCurrentlySaved) {
                    batch.delete(savedRef)
                    batch.update(logRef, "saveCount", FieldValue.increment(-1))
                } else {
                    batch.set(savedRef, mapOf("savedAt" to System.currentTimeMillis()))
                    batch.update(logRef, "saveCount", FieldValue.increment(1))
                }
                batch.commit().await()
            } catch (_: Exception) {
                if (isCurrentlySaved) {
                    try {
                        val savedRef = db.collection("users").document(uid).collection("saved").document(id)
                        savedRef.delete().await()
                    } catch (_: Exception) {
                        _savedIds.value = current
                    }
                } else {
                    _savedIds.value = current
                }
            }
        }
    }

    fun isSaved(id: String): Boolean {
        return id in _savedIds.value
    }

    fun clear() {
        _savedIds.value = emptySet()
    }
}
