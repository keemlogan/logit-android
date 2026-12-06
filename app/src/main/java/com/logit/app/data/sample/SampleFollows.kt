package com.logit.app.data.sample

object SampleFollows {
    private val followingMap: MutableMap<String, MutableSet<String>> = mutableMapOf(
        SampleUsers.ME.id to mutableSetOf("user_minji", "user_junho", "user_dajung", "user_carlos"),
        "user_minji" to mutableSetOf(SampleUsers.ME.id, "user_junho"),
        "user_junho" to mutableSetOf(SampleUsers.ME.id, "user_minji"),
        "user_sora" to mutableSetOf(SampleUsers.ME.id),
        "user_dajung" to mutableSetOf(SampleUsers.ME.id),
        "user_carlos" to mutableSetOf(),
        "user_maria" to mutableSetOf()
    )

    fun remapUserId(oldId: String, newId: String) {
        if (oldId == newId) return
        val oldFollowing = followingMap.remove(oldId)
        if (oldFollowing != null) {
            followingMap[newId] = oldFollowing
        }
        for ((_, targets) in followingMap) {
            if (targets.remove(oldId)) {
                targets.add(newId)
            }
        }
    }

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

    fun followingIds(userId: String): List<String> {
        return followingMap[userId]?.toList() ?: emptyList()
    }

    fun followerIds(userId: String): List<String> {
        return followingMap.filter { (id, targets) -> id != userId && targets.contains(userId) }.keys.toList()
    }

    fun toggleFollow(targetId: String) {
        val myFollowing = followingMap.getOrPut(SampleUsers.ME.id) { mutableSetOf() }
        if (myFollowing.contains(targetId)) {
            myFollowing.remove(targetId)
        } else {
            myFollowing.add(targetId)
        }
    }
}
