package com.logit.app.data

import com.logit.app.data.model.LogEntry
import com.logit.app.data.model.Visibility
import com.logit.app.data.sample.SampleLogRepository
import com.logit.app.data.sample.SampleUsers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedRulesTest {

    private val repository = SampleLogRepository()
    private val viewerId = SampleUsers.ME.id

    @Test
    fun testViewerOwnLogsAlwaysIncluded() = runBlocking {
        val myLog = LogEntry(
            id = "my-test-log",
            authorId = viewerId,
            authorName = "You",
            title = "My Test Log",
            visibility = Visibility.ONLY_ME,
            createdAt = System.currentTimeMillis()
        )
        repository.publish(myLog)
        val feed = repository.feedLogs(viewerId)
        val ownLogs = feed.filter { it.authorId == viewerId }
        assertTrue(ownLogs.isNotEmpty())
    }

    @Test
    fun testFollowedUserPublicAndFollowersIncluded() = runBlocking {
        val feed = repository.feedLogs(viewerId)
        val minjiLogs = feed.filter { it.authorId == "user_minji" }
        assertTrue(minjiLogs.any { it.visibility == Visibility.PUBLIC })
        assertTrue(minjiLogs.any { it.visibility == Visibility.FOLLOWERS })
    }

    @Test
    fun testMutualUserFriendsIncluded() = runBlocking {
        val feed = repository.feedLogs(viewerId)
        val junhoLogs = feed.filter { it.authorId == "user_junho" }
        assertTrue(junhoLogs.any { it.visibility == Visibility.FRIENDS })
    }

    @Test
    fun testNonMutualFollowedUserFriendsNotInFeed() = runBlocking {
        // user_carlos is followed by ME, but does not follow ME (not mutual).
        // His FRIENDS log ("feed-carlos-friends") must NOT appear in ME's feed.
        val feed = repository.feedLogs(viewerId)
        val carlosFriendsLogs = feed.filter { it.authorId == "user_carlos" && it.visibility == Visibility.FRIENDS }
        assertTrue(carlosFriendsLogs.isEmpty())
    }

    @Test
    fun testNonFollowedStrangerPublicNotInFeed() = runBlocking {
        val feed = repository.feedLogs(viewerId)
        val mariaLogs = feed.filter { it.authorId == "user_maria" }
        assertTrue(mariaLogs.isEmpty())
    }

    @Test
    fun testOnlyMeOfOthersNeverIncluded() = runBlocking {
        val feed = repository.feedLogs(viewerId)
        val othersOnlyMe = feed.filter { it.authorId != viewerId && it.visibility == Visibility.ONLY_ME }
        assertTrue(othersOnlyMe.isEmpty())
    }

    @Test
    fun testFeedSortedNewestFirst() = runBlocking {
        val feed = repository.feedLogs(viewerId)
        val createdAts = feed.map { it.createdAt }
        val sortedDesc = createdAts.sortedDescending()
        assertEquals(sortedDesc, createdAts)
    }
}
