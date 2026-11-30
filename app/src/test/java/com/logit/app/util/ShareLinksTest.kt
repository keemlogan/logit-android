package com.logit.app.util

import com.logit.app.data.model.LogEntry
import org.junit.Assert.assertEquals
import org.junit.Test

class ShareLinksTest {

    @Test
    fun testLinkFor() {
        val log = LogEntry(
            id = "test-log-456",
            authorId = "user-1",
            authorName = "Test Author",
            title = "Awesome Hike"
        )
        val link = ShareLinks.linkFor(log)
        assertEquals("https://logit-jet.vercel.app/l/test-log-456", link)
    }

    @Test
    fun testTopLevelLinkFor() {
        val log = LogEntry(
            id = "test-log-789",
            authorId = "user-2",
            authorName = "Another Author",
            title = "City Stroll"
        )
        val link = linkFor(log)
        assertEquals("https://logit-jet.vercel.app/l/test-log-789", link)
    }
}
