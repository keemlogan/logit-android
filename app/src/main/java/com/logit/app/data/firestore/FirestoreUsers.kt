package com.logit.app.data.firestore

import com.google.firebase.firestore.FirebaseFirestore
import com.logit.app.data.model.UserProfile
import kotlinx.coroutines.tasks.await

object FirestoreUsers {
    private val db: FirebaseFirestore get() = FirebaseFirestore.getInstance()

    suspend fun save(profile: UserProfile) {
        val data = mutableMapOf<String, Any>(
            "username" to profile.username,
            "displayName" to profile.displayName,
            "bio" to profile.bio
        )
        profile.photoUrl?.let { data["photoUrl"] = it }
        db.collection("users").document(profile.id).set(data).await()
    }

    suspend fun get(uid: String): UserProfile? {
        val snapshot = db.collection("users").document(uid).get().await()
        if (!snapshot.exists()) return null
        val username = snapshot.getString("username") ?: uid.removePrefix("user_")
        val displayName = snapshot.getString("displayName") ?: username.replaceFirstChar { it.uppercase() }
        val bio = snapshot.getString("bio") ?: ""
        val photoUrl = snapshot.getString("photoUrl")
        return UserProfile(
            id = uid,
            username = username,
            displayName = displayName,
            bio = bio,
            photoUrl = photoUrl
        )
    }
}
