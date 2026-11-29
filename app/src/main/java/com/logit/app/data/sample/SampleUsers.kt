package com.logit.app.data.sample

import com.logit.app.data.model.UserProfile

object SampleUsers {
    var ME = UserProfile(
        id = "me",
        username = "you",
        displayName = "You",
        bio = "Exploring the world, one log at a time."
    )

    fun updateMe(uid: String, email: String?) {
        val oldId = ME.id
        val name = email?.substringBefore("@")?.takeIf { it.isNotBlank() } ?: "user"
        ME = UserProfile(
            id = uid,
            username = name,
            displayName = name,
            bio = ME.bio
        )
        SampleFollows.remapUserId(oldId, uid)
    }

    fun resetMe() {
        val oldId = ME.id
        ME = UserProfile(
            id = "me",
            username = "you",
            displayName = "You",
            bio = "Exploring the world, one log at a time."
        )
        SampleFollows.remapUserId(oldId, "me")
    }

    private val allUsers: List<UserProfile>
        get() = listOf(
            ME,
            UserProfile(id = "user_minji", username = "minji", displayName = "Minji Kim", bio = "Architecture & Hanok wanderer"),
            UserProfile(id = "user_junho", username = "junho", displayName = "Junho Park", bio = "Indie music & nightscapes"),
            UserProfile(id = "user_sora", username = "sora", displayName = "Sora Lee", bio = "Island sunrises & city heights"),
            UserProfile(id = "user_dajung", username = "dajung", displayName = "Dajung Jung", bio = "Coastal breezes & coffee"),
            UserProfile(id = "user_carlos", username = "carlos", displayName = "Carlos Santos", bio = "Palawan sunsets & secret coves"),
            UserProfile(id = "user_maria", username = "maria", displayName = "Maria Cruz", bio = "Cebu heritage & mountain views")
        )

    fun get(id: String): UserProfile {
        if (id == ME.id) return ME
        return allUsers.find { it.id == id } ?: UserProfile(
            id = id,
            username = id.removePrefix("user_"),
            displayName = id.removePrefix("user_").replaceFirstChar { it.uppercase() },
            bio = "Explorer and log creator."
        )
    }
}
