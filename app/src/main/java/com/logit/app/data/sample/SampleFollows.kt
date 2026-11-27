package com.logit.app.data.sample

object SampleFollows {
    /** Author IDs that SampleUsers.ME follows. */
    val following: Set<String> = setOf("user_minji", "user_junho", "user_dajung", "user_carlos")

    /** Author IDs that follow SampleUsers.ME. */
    val followers: Set<String> = setOf("user_minji", "user_junho", "user_sora")

    private val followingMap: Map<String, Set<String>> = mapOf(
        SampleUsers.ME.id to following,
        "user_minji" to setOf(SampleUsers.ME.id, "user_junho"),
        "user_junho" to setOf(SampleUsers.ME.id, "user_minji"),
        "user_sora" to setOf(SampleUsers.ME.id),
        "user_dajung" to setOf(SampleUsers.ME.id),
        "user_carlos" to emptySet(),
        "user_maria" to emptySet()
    )

    fun doesFollow(followerId: String, targetId: String): Boolean {
        val targets = when (followerId) {
            SampleUsers.ME.id -> following
            else -> followingMap[followerId] ?: emptySet()
        }
        return targets.contains(targetId)
    }

    fun isMutual(a: String, b: String): Boolean {
        return doesFollow(a, b) && doesFollow(b, a)
    }
}
