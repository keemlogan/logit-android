package com.logit.app.data.model

import java.util.UUID

data class UserProfile(
    val id: String = UUID.randomUUID().toString(),
    val username: String,
    val displayName: String,
    val bio: String = "",
    val photoUrl: String? = null
)
