package com.logit.app.data.firestore

import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

object FirestoreFollows {
    private val db: FirebaseFirestore get() = FirebaseFirestore.getInstance()

    suspend fun follow(me: String, them: String): Boolean {
        val docId = "${me}_${them}"
        val data = mapOf(
            "followerId" to me,
            "followeeId" to them,
            "createdAt" to System.currentTimeMillis()
        )
        val result = withTimeoutOrNull(10_000) {
            db.collection("follows").document(docId).set(data).await()
            true
        }
        return result != null
    }

    suspend fun unfollow(me: String, them: String): Boolean {
        val docId = "${me}_${them}"
        val result = withTimeoutOrNull(10_000) {
            db.collection("follows").document(docId).delete().await()
            true
        }
        return result != null
    }

    suspend fun doesFollow(followerId: String, targetId: String): Boolean {
        val docId = "${followerId}_${targetId}"
        val snapshot = withTimeoutOrNull(5_000) {
            db.collection("follows").document(docId).get().await()
        }
        return snapshot?.exists() == true
    }

    suspend fun isMutual(a: String, b: String): Boolean {
        return doesFollow(a, b) && doesFollow(b, a)
    }

    suspend fun followerCount(userId: String): Int {
        val snapshot = withTimeoutOrNull(5_000) {
            db.collection("follows")
                .whereEqualTo("followeeId", userId)
                .get()
                .await()
        }
        return snapshot?.size() ?: 0
    }

    suspend fun followingCount(userId: String): Int {
        val snapshot = withTimeoutOrNull(5_000) {
            db.collection("follows")
                .whereEqualTo("followerId", userId)
                .get()
                .await()
        }
        return snapshot?.size() ?: 0
    }

    suspend fun followerIds(userId: String): List<String> {
        val snapshot = withTimeoutOrNull(5_000) {
            db.collection("follows")
                .whereEqualTo("followeeId", userId)
                .get()
                .await()
        }
        return snapshot?.documents?.mapNotNull { it.getString("followerId") } ?: emptyList()
    }

    suspend fun followingIds(userId: String): List<String> {
        val snapshot = withTimeoutOrNull(5_000) {
            db.collection("follows")
                .whereEqualTo("followerId", userId)
                .get()
                .await()
        }
        return snapshot?.documents?.mapNotNull { it.getString("followeeId") } ?: emptyList()
    }
}
