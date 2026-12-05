package com.logit.app.data.firestore

import com.logit.app.data.model.Visibility
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class FirestoreLogParserTest {

    @Test
    fun testParseValidLogMap() {
        val map = mapOf(
            "id" to "log_123",
            "authorId" to "user_1",
            "authorName" to "Alice",
            "title" to "Morning Hike",
            "caption" to "Great view",
            "tags" to listOf("Nature"),
            "countryCode" to "US",
            "area" to "San Francisco",
            "startedAt" to 1000L,
            "endedAt" to 2000L,
            "distanceMeters" to 500.0,
            "visibility" to "PUBLIC",
            "saveCount" to 3,
            "createdAt" to 1500L
        )
        val log = FirestoreLogRepository.parseLogMap("log_123", map)
        assertNotNull(log)
        assertEquals("log_123", log?.id)
        assertEquals("Morning Hike", log?.title)
        assertEquals(Visibility.PUBLIC, log?.visibility)
        assertEquals(500.0, log?.distanceMeters ?: 0.0, 1e-6)
        assertEquals(3, log?.saveCount)
    }

    @Test
    fun testParseMalformedLogMapReturnsNullOrDefaults() {
        val malformedMap = mapOf(
            "id" to 12345 // invalid type for id should trigger runCatching catch or handle gracefully
        )
        val log = FirestoreLogRepository.parseLogMap("log_456", malformedMap)
        // Since id is expecting String, `map["id"] as? String` is null, falling back to docId "log_456"
        // And other fields use safe getters with defaults, so it parses successfully with default values.
        assertNotNull(log)
        assertEquals("log_456", log?.id)
    }
}
