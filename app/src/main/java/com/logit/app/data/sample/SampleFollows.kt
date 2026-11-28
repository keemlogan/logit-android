package com.logit.app.data.sample

object SampleFollows {
    private val followingMap: Map<String, Set<String>> = mapOf(
        SampleUsers.ME.id to setOf("user_minji", "user_junho", "user_dajung", "user_carlos"),
        "user_minji" to setOf(SampleUsers.ME.id, "user_junho"),
        "user_junho" to setOf(SampleUsers.ME.id, "user_minji"),
        "user_sora" to setOf(SampleUsers.ME.id),
        "user_dajung" to setOf(SampleUsers.ME.id),
        "user_carlos" to emptySet(),
        "user_maria" to emptySet()
    )

    /** Author IDs that SampleUsers.ME follows. Single source from followingMap. */
    val following: Set<String> get() = followingMap[SampleUsers.ME.id] ?: emptySet()

    /** Author IDs that follow SampleUsers.ME. Single source from followingMap. */
    val followers: Set<String> get() = followingMap.filter { (userId, targets) -> userId != SampleUsers.ME.id && targets.contains(SampleUsers.ME.id) }.keys

    fun doesFollow(followerId: String, targetId: String): Boolean {
        val targets = followingMap[followerId] ?: emptySet()
        return targets.contains(targetId)
    }

    fun isMutual(a: String, b: String): Boolean {
        return doesFollow(a, b) && doesFollow(b, a)
    }

    fun followingCount(userId: String): Int {
        return followingMap[userId]?.size ?: 0
    }

    fun followerCount(userId: String): Int {
        return followingMap.filter { (id, targets) -> id != userId && targets.contains(userId) }.keys.size
    }
}
