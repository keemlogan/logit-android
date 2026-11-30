package com.logit.app.data.firestore

import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

object FirestoreFollows {
    private val db: FirebaseFirestore get() = FirebaseFirestore.getInstance()

    suspend fun follow(me: String, them: String) {
        val docId = "${me}_${them}"
        val data = mapOf(
            "followerId" to me,
            "followeeId" to them,
            "createdAt" to System.currentTimeMillis()
        )
        db.collection("follows").document(docId).set(data).await()
    }

    suspend fun unfollow(me: String, them: String) {
        val docId = "${me}_${them}"
        db.collection("follows").document(docId).delete().await()
    }

    suspend fun doesFollow(followerId: String, targetId: String): Boolean {
        val docId = "${followerId}_${targetId}"
        val snapshot = db.collection("follows").document(docId).get().await()
        return snapshot.exists()
    }

    suspend fun isMutual(a: String, b: String): Boolean {
        return doesFollow(a, b) && doesFollow(b, a)
    }

    suspend fun followerCount(userId: String): Int {
        val snapshot = db.collection("follows")
            .whereEqualTo("followeeId", userId)
            .get()
            .await()
        return snapshot.size()
    }

    suspend fun followingCount(userId: String): Int {
        val snapshot = db.collection("follows")
            .whereEqualTo("followerId", userId)
            .get()
            .await()
        return snapshot.size()
    }
}
