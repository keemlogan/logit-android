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
        val baseUrl = "https://logit-jet.vercel.app/l/"
        val link = ShareLinks.linkFor(baseUrl, log)
        assertEquals("https://logit-jet.vercel.app/l/test-log-456", link)
    }
}
