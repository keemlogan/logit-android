package com.logit.app.data

import com.logit.app.data.model.LogEntry
import com.logit.app.data.model.Visibility
import com.logit.app.data.sample.SampleFollows
import com.logit.app.data.sample.SampleLogRepository
import com.logit.app.data.sample.SampleUsers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

    @Test
    fun testVisibilityCasesDirectly() {
        val me = SampleUsers.ME.id
        val mutualUser = "user_minji"        // followed & follows me (mutual)
        val followedOnlyUser = "user_carlos" // followed by me, but does not follow me (not mutual)
        val stranger = "user_maria"          // not followed, not mutual

        val logFollowers = LogEntry(id = "1", authorId = followedOnlyUser, authorName = "Carlos", title = "T", visibility = Visibility.FOLLOWERS, createdAt = 200L)
        val logFriendsNotMutual = LogEntry(id = "2", authorId = followedOnlyUser, authorName = "Carlos", title = "T", visibility = Visibility.FRIENDS, createdAt = 300L)
        val logOnlyMe = LogEntry(id = "3", authorId = followedOnlyUser, authorName = "Carlos", title = "T", visibility = Visibility.ONLY_ME, createdAt = 400L)

        val mutualPublic = LogEntry(id = "4", authorId = mutualUser, authorName = "Minji", title = "T", visibility = Visibility.PUBLIC, createdAt = 150L)
        val mutualFriends = LogEntry(id = "5", authorId = mutualUser, authorName = "Minji", title = "T", visibility = Visibility.FRIENDS, createdAt = 250L)

        val strangerPublic = LogEntry(id = "6", authorId = stranger, authorName = "Maria", title = "T", visibility = Visibility.PUBLIC, createdAt = 180L)

        fun shouldInclude(log: LogEntry, viewer: String): Boolean {
            val isOwner = log.authorId == viewer
            if (isOwner) return true
            if (log.visibility == Visibility.ONLY_ME) return false
            val follows = SampleFollows.doesFollow(viewer, log.authorId)
            val mutual = SampleFollows.isMutual(viewer, log.authorId)
            return when (log.visibility) {
                Visibility.PUBLIC, Visibility.FOLLOWERS -> follows
                Visibility.FRIENDS -> mutual
                else -> false
            }
        }

        assertTrue(shouldInclude(logFollowers, me))        // followed user FOLLOWERS -> included
        assertFalse(shouldInclude(logFriendsNotMutual, me)) // followed user FRIENDS (not mutual) -> excluded
        assertFalse(shouldInclude(logOnlyMe, me))           // ONLY_ME of others -> excluded

        assertTrue(shouldInclude(mutualPublic, me))         // mutual user PUBLIC -> included
        assertTrue(shouldInclude(mutualFriends, me))        // mutual user FRIENDS -> included

        assertFalse(shouldInclude(strangerPublic, me))      // stranger PUBLIC -> excluded
    }
}
