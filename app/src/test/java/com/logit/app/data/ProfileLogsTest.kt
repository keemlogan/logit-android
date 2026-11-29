package com.logit.app.data

import com.logit.app.data.model.LogEntry
import com.logit.app.data.model.Visibility
import com.logit.app.data.sample.SampleLogRepository
import com.logit.app.data.sample.SampleUsers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileLogsTest {

    private val repository = SampleLogRepository()
    private val viewerId = SampleUsers.ME.id

    @Test
    fun testOwnerSeesAllOwnLogs() = runBlocking {
        val logs = repository.profileLogs(viewerId, viewerId)
        assertTrue(logs.any { it.authorId == viewerId && it.visibility == Visibility.ONLY_ME })
    }

    @Test
    fun testOthersSeePublicAlways() = runBlocking {
        // user_sora is not followed by ME, but her public logs should show on her profile
        val soraId = "user_sora"
        val logs = repository.profileLogs(viewerId, soraId)
        assertTrue(logs.isNotEmpty())
        assertTrue(logs.all { it.authorId == soraId })
        assertTrue(logs.any { it.visibility == Visibility.PUBLIC })
    }

    @Test
    fun testOthersSeeFollowersIfFollowing() = runBlocking {
        // user_minji is followed by ME. Her FOLLOWERS logs should be visible.
        val minjiId = "user_minji"
        val logs = repository.profileLogs(viewerId, minjiId)
        assertTrue(logs.any { it.visibility == Visibility.FOLLOWERS })
    }

    @Test
    fun testOthersSeeFriendsOnlyIfMutual() = runBlocking {
        // user_carlos is followed by ME, but does not follow ME (not mutual).
        // His FRIENDS logs must NOT be visible to ME on his profile.
        val carlosId = "user_carlos"
        val logs = repository.profileLogs(viewerId, carlosId)
        assertTrue(logs.none { it.visibility == Visibility.FRIENDS })
    }

    @Test
    fun testOthersNeverSeeOnlyMe() = runBlocking {
        val otherUserId = "user_minji"
        val secretLog = LogEntry(
            id = "secret-minji-log",
            authorId = otherUserId,
            authorName = "Minji Kim",
            title = "Secret Log",
            visibility = Visibility.ONLY_ME,
            createdAt = System.currentTimeMillis()
        )
        repository.publish(secretLog)

        val logs = repository.profileLogs(viewerId, otherUserId)
        assertTrue(logs.none { it.id == "secret-minji-log" })
    }
}
